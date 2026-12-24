package dev.coha;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

final class Profile {
    private static final Gson gson = new Gson();
    String lease = UUID.randomUUID().toString().replace("-","");
    Map<String,String> selected = new HashMap<>();

    static Profile read(Path file,Map<String,String> legacy) {
        if (Files.exists(file)) try {
            Profile saved = gson.fromJson(Files.readString(file),Profile.class);
            if (saved!=null && saved.selected!=null) {
                saved.selected.values().removeIf(Objects::isNull);
                if (saved.lease==null || !saved.lease.matches("[a-f0-9]{32}"))
                    saved.lease=UUID.randomUUID().toString().replace("-","");
                return saved;
            }
        } catch (IOException | com.google.gson.JsonParseException e) {
            System.getLogger("OpenModels").log(System.Logger.Level.WARNING,"Cannot read model profile",e);
        }
        Profile first = new Profile();
        first.selected.putAll(legacy);
        return first;
    }

    void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp=Files.createTempFile(file.getParent(),"profile-",".tmp");
        try {
            Files.writeString(temp,gson.toJson(this));
            try {
                Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
