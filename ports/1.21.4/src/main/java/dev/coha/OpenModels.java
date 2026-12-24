package dev.coha;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.util.*;

public final class OpenModels implements ClientModInitializer {
    static final Path file = FabricLoader.getInstance().getConfigDir().resolve("openmodels.json");
    static class Config {
        boolean main = true, pause = true, welcome = true, showName = true;
        int language = Locale.getDefault().getLanguage().equals("ru") ? 1 : 0;
        Map<String,String> selected = new HashMap<>();
        String[] picks; // Legacy configuration, before categories had item IDs.
    }
    static Profile profile;
    static Path profileFile;

    static Config config = new Config();
    static KeyMapping key;
    private long nextPoll, nextPublish;
    private UUID activePlayer;

    static void save() {
        try { Files.writeString(file,Cloud.JSON.toJson(config)); }
        catch (Exception e) { org.slf4j.LoggerFactory.getLogger("OpenModels").warn("Config",e); }
    }

    static void initProfile() {
        if (profile!=null) return;
        String name=Minecraft.getInstance().getUser().getName().toLowerCase(Locale.ROOT);
        var id=UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        profileFile=file.resolveSibling("openmodels").resolve(id+".json");
        profile=Profile.read(profileFile,config.selected);
        if (saveProfile() && !config.selected.isEmpty()) {
            config.selected.clear();
            save();
        }
    }

    static boolean saveProfile() {
        try {
            profile.write(profileFile);
            return true;
        } catch (java.io.IOException e) {
            org.slf4j.LoggerFactory.getLogger("OpenModels").warn("Cannot save model profile",e);
            return false;
        }
    }

    @Override public void onInitializeClient() {
        if (Files.exists(file)) try {
            var c = Cloud.JSON.fromJson(Files.readString(file),Config.class);
            if (c.picks!=null && c.picks.length==3) {
                for (var category:Cloud.defaults) {
                    var value=c.picks[category.id()];
                    if (value!=null && !value.isBlank()) c.selected.put(category.target(),value);
                }
                c.picks=null;
            }
            if (c.selected!=null && c.language>=0 && c.language<10) config=c;
        } catch (Exception ignored) {}
        key = KeyBindingHelper.registerKeyBinding(new KeyMapping("OpenModels",InputConstants.Type.KEYSYM,-1,"key.categories.misc"));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            initProfile();
            UUID currentId=mc.player==null ? mc.getUser().getProfileId() : mc.player.getUUID();
            if (currentId!=null) Cloud.playerId=currentId.toString().replace("-","");
            for (int i=0;i<3;i++) {
                var upload = Cloud.uploads.poll();
                if (upload!=null) upload.run();
            }
            while (key.consumeClick()) if (mc.screen==null) mc.setScreen(new Gallery(null));
            if (mc.getConnection()==null || mc.level==null || mc.player==null) {
                activePlayer = null;
                Cloud.remote = Map.of();
                return;
            }
            long now = System.currentTimeMillis();
            UUID id = mc.player.getUUID();
            boolean joined = !id.equals(activePlayer);
            if (joined) {
                activePlayer = id;
                nextPoll = 0;
            }
            if (joined || now>=nextPublish) {
                nextPublish = now+45000;
                Cloud.publish(Map.copyOf(profile.selected));
            }
            if (now>=nextPoll) {
                nextPoll = now+5000;
                var ids = new LinkedHashSet<String>();
                mc.level.players().forEach(p->ids.add(p.getUUID().toString().replace("-","")));
                mc.getConnection().getOnlinePlayers().forEach(p->ids.add(p.getProfile().getId().toString().replace("-","")));
                Cloud.poll(List.copyOf(ids));
            }
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            boolean title = screen instanceof TitleScreen && config.main;
            if (!title && !(screen instanceof PauseScreen pause && pause.showsPauseMenu() && config.pause)) return;
            var buttons = Screens.getButtons(screen);
            String label = Component.translatable(title?"menu.singleplayer":"menu.returnToGame").getString();
            var anchor = buttons.stream().filter(b->b.getMessage().getString().equals(label)).findFirst().orElse(null);
            if (anchor!=null) buttons.add(Button.builder(Component.literal("OpenModels"),b->mc.setScreen(new Gallery(screen)))
                    .bounds(anchor.getX(),anchor.getY()-24,anchor.getWidth(),20).build());
        });
    }

    // Adapted from TalismanModelOverride.renderCopy: never edit the inventory stack.
    static ItemStack previewStack;
    static ItemStack preview(Cloud.Entry entry) {
        ItemStack copy = new ItemStack(switch(entry.category()) {
            case 1 -> Items.MACE;
            case 2 -> Items.GOLDEN_APPLE;
            default -> Items.NETHERITE_SWORD;
        }).copy();
        copy.set(DataComponents.ITEM_MODEL, ResourceLocation.fromNamespaceAndPath("openmodels",entry.id()));
        return copy;
    }

    public static boolean render(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, LivingEntity owner) {
        var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (item==null || !item.getNamespace().equals("minecraft")) return false;
        String target = item.getPath();
        initProfile();
        Map<String,String> picks = profile.selected;
        if (owner instanceof Player player && player!=Minecraft.getInstance().player) {
            picks = Cloud.remote.get(player.getUUID().toString().replace("-",""));
            if (picks==null) return false;
        }
        String choice = picks.get(target);
        if (stack==previewStack) choice=stack.get(DataComponents.ITEM_MODEL).getPath();
        Skin skin = Cloud.load(choice);
        if (skin==null) return false;
        if (stack!=previewStack && !skin.accepts(target)) return false;
        skin.draw(state,stack,context);
        return true;
    }
}
