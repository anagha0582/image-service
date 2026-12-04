package com.example.imageservice.image;

import com.example.imageservice.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ImageService {

    private final ImageRepository imageRepository;
    private final StorageService storageService;

    public ImageResponse upload(MultipartFile file) {
        try {
            BufferedImage image = ImageIO.read(file.getInputStream());

            if (image == null) {
                throw new RuntimeException("Invalid image file");
            }

            String extension = getExtension(file.getOriginalFilename());
            String storageKey = storageService.save(file.getBytes(), extension);

            Image entity = Image.builder()
                    .ownerId(1L)
                    .originalFilename(file.getOriginalFilename())
                    .storageKey(storageKey)
                    .contentType(file.getContentType())
                    .width(image.getWidth())
                    .height(image.getHeight())
                    .sizeBytes(file.getSize())
                    .createdAt(LocalDateTime.now())
                    .build();

            imageRepository.save(entity);

            return new ImageResponse(
                    entity.getId(),
                    entity.getOriginalFilename(),
                    entity.getContentType(),
                    entity.getSizeBytes()
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to upload image");
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "png";
        }

        return filename.substring(filename.lastIndexOf('.') + 1);
    }

    public List<ImageResponse> getAllImages() {
        return imageRepository.findAll()
                .stream()
                .map(image -> new ImageResponse(
                        image.getId(),
                        image.getOriginalFilename(),
                        image.getContentType(),
                        image.getSizeBytes()
                ))
                .toList();
    }

    public record ImageFile(
            byte[] data,
            String filename,
            String contentType
    ) {
    }

    public ImageFile getImageFile(Long id) {
        Image image = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        byte[] data = storageService.load(image.getStorageKey());

        return new ImageFile(
                data,
                image.getOriginalFilename(),
                image.getContentType()
        );
    }

    public ImageResponse resize(Long id, int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Width and height must be positive");
        }

        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            String extension = getExtension(original.getOriginalFilename());
            int imageType = sourceImage.getType() != 0
                    ? sourceImage.getType()
                    : ("png".equalsIgnoreCase(extension) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

            BufferedImage resizedImage = new BufferedImage(width, height, imageType);
            Graphics2D g2d = resizedImage.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.drawImage(sourceImage, 0, 0, width, height, null);
            g2d.dispose();

            return saveTransformedImage(
                    original,
                    resizedImage,
                    width,
                    height,
                    extension,
                    "_" + width + "x" + height
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to resize image");
        }
    }

    public ImageResponse crop(Long id, int x, int y, int width, int height) {
        if (x < 0 || y < 0) {
            throw new IllegalArgumentException("x and y must be non-negative");
        }
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Crop width and height must be positive");
        }

        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            if (x + width > sourceImage.getWidth() || y + height > sourceImage.getHeight()) {
                throw new IllegalArgumentException(
                        "Crop area exceeds image dimensions (" + sourceImage.getWidth() + "x" + sourceImage.getHeight() + ")"
                );
            }

            String extension = getExtension(original.getOriginalFilename());
            BufferedImage croppedSubimage = sourceImage.getSubimage(x, y, width, height);

            int imageType = sourceImage.getType() != 0
                    ? sourceImage.getType()
                    : ("png".equalsIgnoreCase(extension) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

            BufferedImage croppedImage = new BufferedImage(width, height, imageType);
            Graphics2D g2d = croppedImage.createGraphics();
            g2d.drawImage(croppedSubimage, 0, 0, null);
            g2d.dispose();

            return saveTransformedImage(
                    original,
                    croppedImage,
                    width,
                    height,
                    extension,
                    "_crop_" + x + "_" + y + "_" + width + "x" + height
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to crop image");
        }
    }

    public ImageResponse rotate(Long id, int angle) {
        int normalizedAngle = ((angle % 360) + 360) % 360;
        if (normalizedAngle != 90 && normalizedAngle != 180 && normalizedAngle != 270) {
            throw new IllegalArgumentException("Supported rotation angles are 90, 180, and 270 degrees");
        }

        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            int srcWidth = sourceImage.getWidth();
            int srcHeight = sourceImage.getHeight();
            boolean swapDimensions = (normalizedAngle == 90 || normalizedAngle == 270);
            int targetWidth = swapDimensions ? srcHeight : srcWidth;
            int targetHeight = swapDimensions ? srcWidth : srcHeight;

            String extension = getExtension(original.getOriginalFilename());
            int imageType = sourceImage.getType() != 0
                    ? sourceImage.getType()
                    : ("png".equalsIgnoreCase(extension) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

            BufferedImage rotatedImage = new BufferedImage(targetWidth, targetHeight, imageType);
            Graphics2D g2d = rotatedImage.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            if (normalizedAngle == 90) {
                g2d.translate(targetWidth, 0);
                g2d.rotate(Math.toRadians(90));
            } else if (normalizedAngle == 180) {
                g2d.translate(targetWidth, targetHeight);
                g2d.rotate(Math.toRadians(180));
            } else if (normalizedAngle == 270) {
                g2d.translate(0, targetHeight);
                g2d.rotate(Math.toRadians(270));
            }

            g2d.drawImage(sourceImage, 0, 0, null);
            g2d.dispose();

            return saveTransformedImage(
                    original,
                    rotatedImage,
                    targetWidth,
                    targetHeight,
                    extension,
                    "_rot_" + normalizedAngle
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to rotate image");
        }
    }

    public ImageResponse grayscale(Long id) {
        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            int width = sourceImage.getWidth();
            int height = sourceImage.getHeight();
            String extension = getExtension(original.getOriginalFilename());

            ColorConvertOp grayOp = new ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null);
            BufferedImage grayImage = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
            grayOp.filter(sourceImage, grayImage);

            BufferedImage outputImage = grayImage;
            if ("png".equalsIgnoreCase(extension) && sourceImage.getColorModel().hasAlpha()) {
                outputImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2d = outputImage.createGraphics();
                g2d.drawImage(grayImage, 0, 0, null);
                g2d.dispose();
            }

            return saveTransformedImage(
                    original,
                    outputImage,
                    width,
                    height,
                    extension,
                    "_grayscale"
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to convert image to grayscale");
        }
    }

    public ImageResponse sepia(Long id) {
        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            int width = sourceImage.getWidth();
            int height = sourceImage.getHeight();
            String extension = getExtension(original.getOriginalFilename());
            boolean hasAlpha = "png".equalsIgnoreCase(extension) && sourceImage.getColorModel().hasAlpha();
            int imageType = hasAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;

            BufferedImage sepiaImage = new BufferedImage(width, height, imageType);

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = sourceImage.getRGB(x, y);
                    int alpha = (argb >> 24) & 0xff;
                    int red = (argb >> 16) & 0xff;
                    int green = (argb >> 8) & 0xff;
                    int blue = argb & 0xff;

                    int newRed = clamp((int) (0.393 * red + 0.769 * green + 0.189 * blue));
                    int newGreen = clamp((int) (0.349 * red + 0.686 * green + 0.168 * blue));
                    int newBlue = clamp((int) (0.272 * red + 0.534 * green + 0.131 * blue));

                    int newPixel = hasAlpha
                            ? ((alpha << 24) | (newRed << 16) | (newGreen << 8) | newBlue)
                            : ((newRed << 16) | (newGreen << 8) | newBlue);

                    sepiaImage.setRGB(x, y, newPixel);
                }
            }

            return saveTransformedImage(
                    original,
                    sepiaImage,
                    width,
                    height,
                    extension,
                    "_sepia"
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to apply sepia filter");
        }
    }

    public ImageResponse watermark(Long id, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Watermark text must not be blank");
        }

        Image original = imageRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Image not found with id: " + id));

        try {
            byte[] originalBytes = storageService.load(original.getStorageKey());
            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(originalBytes));

            if (sourceImage == null) {
                throw new RuntimeException("Could not decode stored image");
            }

            int width = sourceImage.getWidth();
            int height = sourceImage.getHeight();
            String extension = getExtension(original.getOriginalFilename());
            int imageType = sourceImage.getType() != 0
                    ? sourceImage.getType()
                    : ("png".equalsIgnoreCase(extension) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

            BufferedImage watermarkedImage = new BufferedImage(width, height, imageType);
            Graphics2D g2d = watermarkedImage.createGraphics();
            g2d.drawImage(sourceImage, 0, 0, null);

            int fontSize = Math.max(10, Math.min(width, height) / 32);
            Font font = new Font("SansSerif", Font.BOLD, fontSize);
            g2d.setFont(font);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.8f));

            FontMetrics metrics = g2d.getFontMetrics(font);
            int padding = Math.max(10, fontSize / 2);
            int x = Math.max(padding, width - metrics.stringWidth(text) - padding);
            int y = Math.max(fontSize + padding, height - padding);

            g2d.setColor(getContrastingWatermarkColor(sourceImage, x, y, metrics, text));
            g2d.drawString(text, x, y);
            g2d.dispose();

            return saveTransformedImage(
                    original,
                    watermarkedImage,
                    width,
                    height,
                    extension,
                    "_watermark"
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to apply watermark");
        }
    }

    private Color getContrastingWatermarkColor(
            BufferedImage image,
            int x,
            int baselineY,
            FontMetrics metrics,
            String text
    ) {
        int left = Math.max(0, x);
        int right = Math.min(image.getWidth(), x + metrics.stringWidth(text));
        int top = Math.max(0, baselineY - metrics.getAscent());
        int bottom = Math.min(image.getHeight(), baselineY + metrics.getDescent());
        if (right <= left || bottom <= top) {
            return Color.WHITE;
        }

        int stepX = Math.max(1, (right - left + 7) / 8);
        int stepY = Math.max(1, (bottom - top + 7) / 8);
        long brightnessTotal = 0;
        int sampleCount = 0;
        for (int sampleY = top; sampleY < bottom; sampleY += stepY) {
            for (int sampleX = left; sampleX < right; sampleX += stepX) {
                int rgb = image.getRGB(sampleX, sampleY);
                int red = (rgb >> 16) & 0xff;
                int green = (rgb >> 8) & 0xff;
                int blue = rgb & 0xff;
                brightnessTotal += 299L * red + 587L * green + 114L * blue;
                sampleCount++;
            }
        }

        double averageBrightness = brightnessTotal / (double) sampleCount / 1000;
        return averageBrightness >= 128 ? Color.BLACK : Color.WHITE;
    }

    private ImageResponse saveTransformedImage(
            Image original,
            BufferedImage image,
            int width,
            int height,
            String extension,
            String suffix
    ) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        String formatName = "jpg".equalsIgnoreCase(extension) ? "jpeg" : extension;
        ImageIO.write(image, formatName, baos);
        byte[] bytes = baos.toByteArray();

        String newStorageKey = storageService.save(bytes, extension);
        String newFilename = addSuffix(original.getOriginalFilename(), suffix);

        Image entity = Image.builder()
                .ownerId(original.getOwnerId())
                .parentId(original.getId())
                .originalFilename(newFilename)
                .storageKey(newStorageKey)
                .contentType(original.getContentType())
                .width(width)
                .height(height)
                .sizeBytes((long) bytes.length)
                .createdAt(LocalDateTime.now())
                .build();

        imageRepository.save(entity);

        return new ImageResponse(
                entity.getId(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getSizeBytes()
        );
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private String addSuffix(String filename, String suffix) {
        if (filename == null || !filename.contains(".")) {
            return (filename == null ? "image" : filename) + suffix;
        }
        int dotIndex = filename.lastIndexOf('.');
        return filename.substring(0, dotIndex) + suffix + filename.substring(dotIndex);
    }
}