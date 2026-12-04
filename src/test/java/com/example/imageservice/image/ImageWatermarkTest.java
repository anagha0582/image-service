package com.example.imageservice.image;

import com.example.imageservice.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageWatermarkTest {

    @Test
    void watermarkIsVisibleAndSmallOnWhiteBackground() throws IOException {
        BufferedImage result = applyWatermark(Color.WHITE);

        int darkPixels = 0;
        int minY = result.getHeight();
        int maxY = -1;
        for (int y = 0; y < result.getHeight(); y++) {
            for (int x = 0; x < result.getWidth(); x++) {
                Color pixel = new Color(result.getRGB(x, y));
                if (pixel.getRed() < 100 && pixel.getGreen() < 100 && pixel.getBlue() < 100) {
                    darkPixels++;
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        assertTrue(darkPixels > 0, "A dark watermark should be visible on a white image");
        assertTrue(maxY - minY + 1 <= 10, "The watermark text should remain small");
    }

    @Test
    void watermarkIsVisibleOnDarkBackground() throws IOException {
        BufferedImage result = applyWatermark(Color.BLACK);
        int lightPixels = 0;

        for (int y = 0; y < result.getHeight(); y++) {
            for (int x = 0; x < result.getWidth(); x++) {
                Color pixel = new Color(result.getRGB(x, y));
                if (pixel.getRed() > 150 && pixel.getGreen() > 150 && pixel.getBlue() > 150) {
                    lightPixels++;
                }
            }
        }

        assertTrue(lightPixels > 0, "A light watermark should be visible on a dark image");
    }

    private BufferedImage applyWatermark(Color background) throws IOException {
        ImageRepository imageRepository = mock(ImageRepository.class);
        StorageService storageService = mock(StorageService.class);
        Image original = Image.builder()
                .id(1L)
                .ownerId(1L)
                .originalFilename("sample.png")
                .storageKey("original")
                .contentType("image/png")
                .build();

        BufferedImage source = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = source.createGraphics();
        graphics.setColor(background);
        graphics.fillRect(0, 0, source.getWidth(), source.getHeight());
        graphics.dispose();

        ByteArrayOutputStream sourceBytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(source, "png", sourceBytes));
        when(imageRepository.findById(1L)).thenReturn(Optional.of(original));
        when(storageService.load("original")).thenReturn(sourceBytes.toByteArray());
        when(storageService.save(any(byte[].class), eq("png"))).thenReturn("watermarked.png");
        when(imageRepository.save(any(Image.class))).thenAnswer(invocation -> invocation.getArgument(0));

        new ImageService(imageRepository, storageService).watermark(1L, "WATERMARK");

        ArgumentCaptor<byte[]> savedImage = ArgumentCaptor.forClass(byte[].class);
        verify(storageService).save(savedImage.capture(), eq("png"));
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(savedImage.getValue()));
        assertNotNull(result);
        return result;
    }
}
