package com.climbingapp.application.usecase;

import com.climbingapp.domain.usecase.ImageProcessorUseCase;
import com.sksamuel.scrimage.ImmutableImage;
import com.sksamuel.scrimage.ScaleMethod;
import com.sksamuel.scrimage.nio.ImageWriter;
import com.sksamuel.scrimage.nio.JpegWriter;
import com.sksamuel.scrimage.nio.PngWriter;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

@Slf4j
@Service
public class ImageProcessorUseCaseImpl implements ImageProcessorUseCase {

    private static final int MAX_SIDE_PX = 16000;

    private static final long MAX_PIXELS = 52_000_000L;

    private static final int DISPLAY_MAX_PX = 1920;

    private static final int THUMBNAIL_WIDTH_PX = 300;

    private static final List<String> allowedTypes = List.of("jpeg", "jpg");

    @Override
    public ProcessedImage processWallImage(byte[] imageData, boolean fullResolution) {
        if (!allowedTypes.contains(checkDimensions(imageData))) {
            throw new IllegalArgumentException("Only JPEG and JPG images are allowed");
        }

        ImmutableImage source = decode(imageData);
        ImmutableImage display = decodeDisplay(source);
        ImmutableImage thumbnail = decodeThumbnail(display);

        return buildProcessedImage(source, display, thumbnail, fullResolution);
    }

    private ProcessedImage buildProcessedImage(ImmutableImage source, ImmutableImage display, ImmutableImage thumbnail, boolean fullResolution) {
        return new ProcessedImage(
                fullResolution ? write(source, new JpegWriter(100, true)) : null,
                write(display, new JpegWriter(80, true)),
                write(thumbnail, new JpegWriter(70, true)),
                source.width,
                source.height);
    }

    private static ImmutableImage decodeThumbnail(ImmutableImage display) {
        return display.scale(
                Math.min(1.0, (double) THUMBNAIL_WIDTH_PX / display.width),
                ScaleMethod.Bicubic);
    }

    private static ImmutableImage decodeDisplay(ImmutableImage source) {
        return source.scale(
                Math.min(
                        1.0,
                        (double) DISPLAY_MAX_PX / Math.max(source.width, source.height)),
                ScaleMethod.Bicubic);
    }

    @Override
    public byte[] resize(byte[] imageData, int width, int height) {
        checkDimensions(imageData);
        ImmutableImage resized = decode(imageData).bound(width, height);
        return write(
                resized, resized.hasAlpha() ? PngWriter.MaxCompression : new JpegWriter(80, true));
    }

    private static ImmutableImage decode(byte[] imageData) {
        try {
            return ImmutableImage.loader().fromBytes(imageData);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unreadable image", e);
        }
    }

    private static byte[] write(ImmutableImage image, ImageWriter writer) {
        try {
            return image.bytes(writer);
        } catch (IOException e) {
            throw new RuntimeException("Error while encoding image", e);
        }
    }

    /**
     * Reads only the image header so a small file declaring a huge raster (decompression bomb) is
     * rejected before the pixels are decoded into memory.
     *
     * @return the real format found in the bytes (e.g. "JPEG"), whatever the client claimed
     */
    static String checkDimensions(byte[] imageData) {
        try (ImageInputStream in =
                ImageIO.createImageInputStream(new ByteArrayInputStream(imageData))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Unsupported image format");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE_PX
                        || height > MAX_SIDE_PX
                        || (long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException(
                            "Image dimensions "
                                    + width
                                    + "x"
                                    + height
                                    + " exceed the limit of 50 megapixels");
                }
                return reader.getFormatName().toLowerCase();
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Unreadable image", e);
        }
    }
}
