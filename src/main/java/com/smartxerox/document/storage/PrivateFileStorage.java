package com.smartxerox.document.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Component
public class PrivateFileStorage {
    private final Path root;

    public PrivateFileStorage(@Value("${smartxerox.document.storage-root:./private-storage}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public String storeClean(UUID id, byte[] content) { return store("clean", id, content); }
    public String storeQuarantine(UUID id, byte[] content) { return store("quarantine", id, content); }

    private String store(String folder, UUID id, byte[] content) {
        String key = folder + "/" + id + ".pdf";
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return key;
        } catch (IOException e) {
            throw new StorageException("Unable to store document", e);
        }
    }

    public byte[] read(String key) {
        Path target = resolve(key);
        try { return Files.readAllBytes(target); }
        catch (IOException e) { throw new StorageException("Stored document is unavailable", e); }
    }

    public void delete(String key) {
        Path target = resolve(key);
        try { Files.deleteIfExists(target); }
        catch (IOException e) { throw new StorageException("Unable to delete stored document", e); }
    }

    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) throw new IllegalArgumentException("Invalid storage key");
        return target;
    }
}
