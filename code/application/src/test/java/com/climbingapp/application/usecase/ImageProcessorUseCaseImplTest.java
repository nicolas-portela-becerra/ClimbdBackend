package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.climbingapp.domain.usecase.ImageProcessorUseCase.ProcessedImage;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

class ImageProcessorUseCaseImplTest {

    private final ImageProcessorUseCaseImpl processor = new ImageProcessorUseCaseImpl();

    @Test
    void rejectsImageDeclaringHugeRasterBeforeDecoding() {
        byte[] bomb = pngHeader(30_000, 30_000);

        assertThrows(IllegalArgumentException.class, () -> processor.processWallImage(bomb, true));
        assertThrows(IllegalArgumentException.class, () -> processor.resize(bomb, 100, 100));
    }

    @Test
    void rejectsUnknownFormat() {
        assertThrows(
                IllegalArgumentException.class,
                () -> processor.processWallImage("not an image".getBytes(), false));
    }

    @Test
    void acceptsPngWallPhotoAndStoresItAsJpeg() throws Exception {
        byte[] png = image(20, 10, BufferedImage.TYPE_INT_RGB, "png");

        ProcessedImage result = processor.processWallImage(png, false);

        assertEquals(20, result.width());
        assertEquals("JPEG", formatOf(result.display()));
        assertDoesNotThrow(() -> processor.resize(png, 10, 10)); // gym logos keep PNG
    }

    @Test
    void rejectsSupportedButDisallowedFormat() throws Exception {
        byte[] gif = image(20, 10, BufferedImage.TYPE_INT_RGB, "gif");

        assertThrows(IllegalArgumentException.class, () -> processor.processWallImage(gif, false));
    }

    @Test
    void rejectsJpegOverTheSideLimit() throws Exception {
        byte[] jpeg =
                image(
                        ImageProcessorUseCaseImpl.MAX_SIDE_PX + 1,
                        1,
                        BufferedImage.TYPE_BYTE_GRAY,
                        "jpg");

        assertThrows(IllegalArgumentException.class, () -> processor.processWallImage(jpeg, false));
    }

    @Test
    void rejectsJpegOverThePixelLimit() throws Exception {
        int height = (int) (ImageProcessorUseCaseImpl.MAX_PIXELS / 10_000) + 1;
        byte[] jpeg = image(10_000, height, BufferedImage.TYPE_BYTE_GRAY, "jpg");

        assertThrows(IllegalArgumentException.class, () -> processor.processWallImage(jpeg, false));
    }

    @Test
    void fullResolutionKeepsTheOriginalSizeAndScalesTheDisplayCopy() throws Exception {
        ProcessedImage result =
                processor.processWallImage(
                        image(3000, 2000, BufferedImage.TYPE_INT_RGB, "jpg"), true);

        assertEquals(3000, result.width());
        assertEquals(2000, result.height());
        BufferedImage original = ImageIO.read(new ByteArrayInputStream(result.original()));
        assertEquals(3000, original.getWidth());
        assertEquals(2000, original.getHeight());
        BufferedImage display = ImageIO.read(new ByteArrayInputStream(result.display()));
        assertEquals(ImageProcessorUseCaseImpl.DISPLAY_MAX_PX, display.getWidth());
        assertEquals(1280, display.getHeight());
        BufferedImage thumbnail = ImageIO.read(new ByteArrayInputStream(result.thumbnail()));
        assertEquals(ImageProcessorUseCaseImpl.THUMBNAIL_WIDTH_PX, thumbnail.getWidth());
    }

    @Test
    void withoutFullResolutionThereIsNoOriginal() throws Exception {
        ProcessedImage result =
                processor.processWallImage(
                        image(400, 200, BufferedImage.TYPE_INT_RGB, "jpg"), false);

        assertNull(result.original());
        assertNotNull(result.display());
        assertEquals(400, result.width());
        assertEquals(200, result.height());
    }

    @Test
    void appliesExifOrientationAndStripsExif() throws Exception {
        byte[] withExif = withExifOrientation(image(40, 20, BufferedImage.TYPE_INT_RGB, "jpg"), 6);
        assertTrue(containsExif(withExif));

        ProcessedImage result = processor.processWallImage(withExif, true);

        // Orientation 6 = rotate 90°, so the stored photo is portrait.
        assertEquals(20, result.width());
        assertEquals(40, result.height());
        assertFalse(containsExif(result.original()));
        assertFalse(containsExif(result.display()));
    }

    private static String formatOf(byte[] data) throws Exception {
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            return ImageIO.getImageReaders(in).next().getFormatName().toUpperCase();
        }
    }

    private static byte[] image(int width, int height, int type, String format) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(width, height, type), format, out));
        return out.toByteArray();
    }

    /** Inserts an APP1 Exif segment holding only an Orientation tag right after SOI. */
    private static byte[] withExifOrientation(byte[] jpeg, int orientation) {
        ByteBuffer tiff = ByteBuffer.allocate(26);
        tiff.put(new byte[] {'I', 'I', 0x2A, 0})
                .put(new byte[] {8, 0, 0, 0}); // little endian, IFD at 8
        tiff.put(new byte[] {1, 0}); // one entry
        tiff.put(new byte[] {0x12, 0x01, 3, 0, 1, 0, 0, 0, (byte) orientation, 0, 0, 0});
        tiff.put(new byte[] {0, 0, 0, 0}); // no next IFD
        byte[] payload =
                ByteBuffer.allocate(6 + 26).put("Exif\0\0".getBytes()).put(tiff.array()).array();
        return ByteBuffer.allocate(jpeg.length + 4 + payload.length)
                .put(jpeg, 0, 2)
                .put(new byte[] {(byte) 0xFF, (byte) 0xE1})
                .putShort((short) (payload.length + 2))
                .put(payload)
                .put(jpeg, 2, jpeg.length - 2)
                .array();
    }

    private static boolean containsExif(byte[] jpeg) {
        return new String(jpeg, StandardCharsets.ISO_8859_1).contains("Exif\0\0");
    }

    /** PNG signature + IHDR only: claims the given size without any pixel data. */
    private static byte[] pngHeader(int width, int height) {
        ByteBuffer ihdr = ByteBuffer.allocate(17);
        ihdr.put("IHDR".getBytes()).putInt(width).putInt(height);
        ihdr.put(new byte[] {8, 2, 0, 0, 0}); // 8-bit RGB
        CRC32 crc = new CRC32();
        crc.update(ihdr.array());
        return ByteBuffer.allocate(8 + 4 + 17 + 4)
                .put(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'})
                .putInt(13)
                .put(ihdr.array())
                .putInt((int) crc.getValue())
                .array();
    }
}
