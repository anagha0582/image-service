package com.example.imageservice.image;

public record ImageResponse(
        Long id,
        String filename,
        String contentType,
        Long size
) {
}