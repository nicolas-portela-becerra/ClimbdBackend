package com.climbingapp.domain.usecase;

public interface ImageProcessorUseCase {

    /**
     * Decodes a wall photo once and returns every stored copy. Rejects non-JPEG files and images
     * over the size limit.
     *
     * @param fullResolution when false, {@code original} is null (skips the costly encode)
     */
    ProcessedImage processWallImage(byte[] imageData, boolean fullResolution);

    byte[] resize(byte[] imageData, int width, int height);

    /** Width and height are the original's, after EXIF orientation. */
    record ProcessedImage(
            byte[] original, byte[] display, byte[] thumbnail, int width, int height) {}
}
