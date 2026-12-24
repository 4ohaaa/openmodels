package dev.coha;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

final class Cloud {
    record Entry(String id, int category, String name, String author) {}
    record Category(int id, String name, String target) {
        String label() { return id<3 ? Words.t(id+1) : name; }
        boolean matches(String query) {
            return (label()+" "+name+" "+target).toLowerCase(Locale.ROOT).contains(query);
        }
    }
    static final List<Category> defaults = List.of(
            new Category(0,"Мечи","netherite_sword"), new Category(2,"Золотые яблоки","golden_apple"),
            new Category(1,"Булавы","mace"));
    static volatile List<Category> categories = defaults;

    static final Gson JSON = new Gson();
    static final Path cache = FabricLoader.getInstance().getGameDir().resolve("openmodels-cache");
    static final ExecutorService workers = Executors.newFixedThreadPool(3,Thread.ofPlatform().daemon().factory());
    static final ExecutorService writer = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().factory());
    static final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    static final Map<String,Skin> skins = new LinkedHashMap<>(128,.75f,true);
    static final Set<String> pending = new HashSet<>();
    static final Map<String,Long> failures = new HashMap<>();
    static volatile Map<String,Map<String,String>> remote = Map.of();
    static volatile List<Entry> catalog = List.of();
    static volatile boolean offline, syncing, unconfirmed;
    static final Queue<Runnable> uploads = new ConcurrentLinkedQueue<>();

    static String request(String path,Object body) throws IOException,InterruptedException {
        return request(path,body,null);
    }

    static volatile String playerId;
    private static String sessionToken, sessionOwner;
    private static long renewAt;

    private static synchronized String session(String id,String rejected) throws IOException,InterruptedException {
        if (id==null) throw new IOException("Missing profile UUID");
        if (!id.equals(sessionOwner) || sessionToken==null || sessionToken.equals(rejected) || System.currentTimeMillis()>=renewAt) {
            var req=HttpRequest.newBuilder(URI.create("https://open-models.ru/api/session"))
                    .timeout(Duration.ofSeconds(10)).header("X-OpenModels-Client","mod")
                    .header("X-OpenModels-UUID",id).build();
            var response=http.send(req,HttpResponse.BodyHandlers.ofString());
            if (response.statusCode()!=200) throw new IOException("Session HTTP "+response.statusCode());
            sessionToken=JsonParser.parseString(response.body()).getAsJsonObject().get("token").getAsString();
            sessionOwner=id;
            renewAt=System.currentTimeMillis()+900000;
        }
        return sessionToken;
    }

    private static String request(String path,Object body,String playerName) throws IOException,InterruptedException {
        String id=path.startsWith("players/") ? path.substring(8) : playerId;
        return send(path,body,playerName,id,session(id,null),true);
    }

    private static String send(String path,Object body,String playerName,String id,String token,boolean retry) throws IOException,InterruptedException {
        var builder = HttpRequest.newBuilder(URI.create("https://open-models.ru/api/"+path))
                .timeout(Duration.ofSeconds(12));
        builder.header("Authorization","Bearer "+token);
        if (path.startsWith("players/")) builder.header("X-OpenModels-Lease",OpenModels.profile.lease);
        if (playerName!=null) builder.header("X-OpenModels-Name",playerName);
        if (body!=null) builder.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body)));
        var response = http.send(builder.build(),HttpResponse.BodyHandlers.ofInputStream());
        if (retry && response.statusCode()==401 && response.headers().firstValue("X-Session-Expired").isPresent()) {
            response.body().close();
            return send(path,body,playerName,id,session(id,token),false);
        }
        try (var stream = response.body()) {
            if (response.statusCode()!=200) throw new IOException("HTTP "+response.statusCode());
            byte[] data = stream.readNBytes(2097153);
            if (data.length>2097152) throw new IOException("Too large");
            return new String(data,java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    static void refresh() {
        workers.execute(()->{
            try {
                var groups = JSON.fromJson(request("categories",null),Category[].class);
                var entries = JSON.fromJson(request("models",null),Entry[].class);
                categories = List.of(groups);
                catalog = List.of(entries);
                offline = false;
            } catch (Exception e) { offline = true; }
        });
    }

    static Skin load(String key) {
        if (key==null || key.isEmpty()) return null;
        var found = skins.get(key);
        if (found!=null || pending.size()>=128 || failures.getOrDefault(key,0L)>System.currentTimeMillis()
                || !key.matches("[a-z0-9-]{1,48}") || !pending.add(key)) return found;
        workers.execute(()->{
            var file = cache.resolve(key+".json");
            try {
                Files.createDirectories(cache);
                String raw = Files.exists(file) ? Files.readString(file) : request("model/"+key,null);
                var skin = new Skin(key,raw);
                if (!Files.exists(file)) Files.writeString(file,raw);
                uploads.add(()->{
                    skin.upload();
                    skins.put(key,skin);
                    pending.remove(key);
                    if (skins.size()>128) skins.remove(skins.keySet().iterator().next()).release();
                });
            } catch (Exception e) {
                try { Files.deleteIfExists(file); } catch (IOException ignored) {}
                LoggerFactory.getLogger("OpenModels").warn("Cannot load "+key,e);
                uploads.add(()->{
                    pending.remove(key);
                    failures.put(key,System.currentTimeMillis()+30000);
                });
            }
        });
        return null;
    }

    static void publish(Map<String,String> picks) {
        var mc = Minecraft.getInstance();
        if (mc.player==null) return;
        String id = mc.player.getUUID().toString().replace("-","");
        String name = mc.getUser().getName();
        String visible = OpenModels.config.showName && name.matches("[A-Za-z0-9_]{1,16}") ? name : "-";
        writer.execute(()->{
            try {
                request("players/"+id,picks,visible);
                unconfirmed = false;
            } catch (Exception e) {
                unconfirmed = true;
                LoggerFactory.getLogger("OpenModels").warn("Publish failed: {}",e instanceof IOException ? e.getMessage() : e.getClass().getSimpleName());
            }
        });
    }

    static void poll(List<String> ids) {
        if (syncing) return;
        syncing = true;
        workers.execute(()->{
            try {
                Map<String,Map<String,String>> next = new HashMap<>();
                for (int i=0;i<ids.size();i+=128) {
                    var batch = ids.subList(i,Math.min(ids.size(),i+128));
                    var entries = JsonParser.parseString(request("players?format=items",batch)).getAsJsonObject();
                    entries.entrySet().forEach(e->{
                        Map<String,String> picks = new HashMap<>();
                        e.getValue().getAsJsonObject().entrySet().forEach(pair->
                                picks.put(pair.getKey(),pair.getValue().getAsString()));
                        next.put(e.getKey(),Map.copyOf(picks));
                    });
                }
                remote = next;
                Minecraft.getInstance().execute(()->next.values().forEach(p->{
                    for (String id:p.values()) load(id);
                }));
            } catch (Exception ignored) {
                // Keep the last known choices until the next successful poll.
            } finally { syncing = false; }
        });
    }
}
