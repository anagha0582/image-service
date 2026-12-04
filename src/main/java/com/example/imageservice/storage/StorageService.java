package com.example.imageservice.storage;

public interface StorageService {

    String save(byte[] data, String extension);

    byte[] load(String key);

    void delete(String key);
}