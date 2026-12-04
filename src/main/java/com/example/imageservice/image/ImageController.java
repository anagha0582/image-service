package com.example.imageservice.image;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/images")
@RequiredArgsConstructor
public class ImageController {

    private final ImageService imageService;

    @PostMapping
    public ImageResponse upload(
            @RequestParam("file")
            MultipartFile file
    ) {
        return imageService.upload(file);
    }

    @GetMapping
    public List<ImageResponse> getImages() {
        return imageService.getAllImages();
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> downloadImage(@PathVariable Long id) {
        ImageService.ImageFile file = imageService.getImageFile(id);

        MediaType mediaType = (file.contentType() != null)
                ? MediaType.parseMediaType(file.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.filename() + "\"")
                .body(file.data());
    }

    @PostMapping("/{id}/resize")
    public ImageResponse resize(
            @PathVariable Long id,
            @RequestParam int width,
            @RequestParam int height
    ) {
        return imageService.resize(id, width, height);
    }

    @PostMapping("/{id}/crop")
    public ImageResponse crop(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int x,
            @RequestParam(defaultValue = "0") int y,
            @RequestParam int width,
            @RequestParam int height
    ) {
        return imageService.crop(id, x, y, width, height);
    }

    @PostMapping("/{id}/rotate")
    public ImageResponse rotate(
            @PathVariable Long id,
            @RequestParam(defaultValue = "90") int angle
    ) {
        return imageService.rotate(id, angle);
    }

    @PostMapping("/{id}/grayscale")
    public ImageResponse grayscale(@PathVariable Long id) {
        return imageService.grayscale(id);
    }

    @PostMapping("/{id}/sepia")
    public ImageResponse sepia(@PathVariable Long id) {
        return imageService.sepia(id);
    }

    @PostMapping("/{id}/watermark")
    public ImageResponse watermark(
            @PathVariable Long id,
            @RequestParam(defaultValue = "WATERMARK") String text
    ) {
        return imageService.watermark(id, text);
    }
}