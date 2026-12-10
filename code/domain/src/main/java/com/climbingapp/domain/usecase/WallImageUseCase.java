package com.climbingapp.domain.usecase;

import com.climbingapp.domain.dto.WallImageDTO;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WallImageUseCase {

    /** {@code imageData} holds the raw upload; it is replaced by the processed copies. */
    WallImageDTO uploadWallImage(WallImageDTO wallImageDTO, boolean fullResolution);

    /** {@code fullResolution} only applies when {@code newImageData} is not null. */
    WallImageDTO updateWallImage(
            Integer id, String wallName, byte[] newImageData, boolean fullResolution);

    void deleteWallImage(Integer id);

    /** Metadata only (no blobs); null when missing. */
    WallImageDTO getWallImageById(Integer id);

    /** Null when missing. */
    byte[] getWallImageData(Integer id);

    /** Null when missing. */
    byte[] getWallImageThumbnail(Integer id);

    /** Null when missing or uploaded without full resolution. */
    byte[] getWallImageOriginal(Integer id);

    Page<WallImageDTO> getAllWallImages(Integer gymId, Pageable pageable);
}
