package com.example.imageservice.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class LocalStorageService implements StorageService {

    @Value("${app.storage.path}")
    private String storagePath;

    @Override
    public String save(byte[] data, String extension) {

        try {

            Files.createDirectories(Path.of(storagePath));

            String key = UUID.randomUUID() + "." + extension;

            Files.write(
                    Path.of(storagePath, key),
                    data
            );

            return key;

        } catch (IOException e) {
            throw new RuntimeException("Failed to save file");
        }
    }

    @Override
    public byte[] load(String key) {

        try {

            return Files.readAllBytes(
                    Path.of(storagePath, key)
            );

        } catch (IOException e) {
            throw new RuntimeException("Failed to load file");
        }
    }

    @Override
    public void delete(String key) {

        try {

            Files.deleteIfExists(
                    Path.of(storagePath, key)
            );

        } catch (IOException e) {
            throw new RuntimeException("Failed to delete file");
        }
    }
}