package com.climbingapp.application.usecase;

import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.BoulderRepository;
import com.climbingapp.domain.repository.CompetitionResultRepository;
import com.climbingapp.domain.repository.HoldRepository;
import com.climbingapp.domain.repository.WallHoldRepository;
import com.climbingapp.domain.repository.WallImageRepository;
import com.climbingapp.domain.usecase.BoulderUseCase;
import com.climbingapp.domain.usecase.ImageProcessorUseCase;
import com.climbingapp.domain.usecase.ImageProcessorUseCase.ProcessedImage;
import com.climbingapp.domain.usecase.WallImageUseCase;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Slf4j
@Service
public class WallImageUseCaseImpl implements WallImageUseCase {

    @Autowired private WallImageRepository wallImageRepository;

    @Autowired private BoulderRepository boulderRepository;

    @Autowired private HoldRepository holdRepository;

    @Autowired private WallHoldRepository wallHoldRepository;

    @Autowired private CompetitionResultRepository competitionResultRepository;

    @Autowired private ImageProcessorUseCase imageProcessorUseCase;

    @Autowired private Clock clock;

    @Override
    public WallImageDTO uploadWallImage(WallImageDTO wallImageDTO, boolean fullResolution) {
        try {
            setPhoto(wallImageDTO, wallImageDTO.getImageData(), fullResolution);
            return wallImageRepository.save(wallImageDTO);
        } catch (IllegalArgumentException e) {
            log.error("Invalid wall image data: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("Error uploading wall image: {}", e.getMessage());
            throw new RuntimeException("Failed to upload wall image", e);
        }
    }

    @Override
    @Transactional
    public WallImageDTO updateWallImage(
            Integer id, String wallName, byte[] newImageData, boolean fullResolution) {
        WallImageDTO wallImage = wallImageRepository.findById(id);
        if (wallImage == null) {
            throw new NotFoundException("Wall image with id " + id + " does not exist.");
        }
        wallImage.setWallName(wallName);
        if (newImageData != null) {
            setPhoto(wallImage, newImageData, fullResolution);
        }
        // save() writes every column, no uploaded image wipes the current one.
        return wallImageRepository.save(wallImage);
    }

    /**
     * Always overwrites originalData, null included, so a new photo never leaves the previous
     * photo's original behind.
     */
    private void setPhoto(WallImageDTO wallImage, byte[] upload, boolean fullResolution) {
        ProcessedImage processed = imageProcessorUseCase.processWallImage(upload, fullResolution);
        wallImage.setOriginalData(processed.original());
        wallImage.setHasOriginal(processed.original() != null);
        wallImage.setImageData(processed.display());
        wallImage.setThumbnail(processed.thumbnail());
        wallImage.setWidthPx(processed.width());
        wallImage.setHeightPx(processed.height());
        wallImage.setMimeType("image/jpeg");
        wallImage.setUploadedDate(Instant.now(clock));
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = BoulderUseCase.COMPETITION_BOULDERS_CACHE, allEntries = true)
    public void deleteWallImage(Integer id) {
        competitionResultRepository.deleteByWallImageId(id);
        holdRepository.deleteByWallImageId(id);
        boulderRepository.deleteByWallImageId(id);
        wallHoldRepository.deleteByWallImageId(id);
        wallImageRepository.deleteById(id);
        log.info("Wall image with id {} deleted successfully", id);
    }

    @Override
    public WallImageDTO getWallImageById(Integer id) {
        try {
            return wallImageRepository.findSummaryById(id);
        } catch (Exception e) {
            log.error("Error retrieving wall image: {}", e.getMessage());
            throw new RuntimeException("Failed to retrieve wall image", e);
        }
    }

    @Override
    public byte[] getWallImageData(Integer id) {
        try {
            return wallImageRepository.findImageDataById(id);
        } catch (Exception e) {
            log.error("Error retrieving wall image data: {}", e.getMessage());
            throw new RuntimeException("Failed to retrieve wall data", e);
        }
    }

    @Override
    public byte[] getWallImageThumbnail(Integer id) {
        try {
            return wallImageRepository.findThumbnailById(id);
        } catch (Exception e) {
            log.error("Error retrieving wall image thumbnail: {}", e.getMessage());
            throw new RuntimeException("Failed to retrieve wall image thumbnail", e);
        }
    }

    @Override
    public byte[] getWallImageOriginal(Integer id) {
        try {
            return wallImageRepository.findOriginalById(id);
        } catch (Exception e) {
            log.error("Error retrieving wall image original: {}", e.getMessage());
            throw new RuntimeException("Failed to retrieve wall image original", e);
        }
    }

    @Override
    public Page<WallImageDTO> getAllWallImages(Integer gymId, Pageable pageable) {
        try {
            return wallImageRepository.findByGymId(gymId, pageable);
        } catch (Exception e) {
            log.error("Error retrieving wall images by gym id: {}", e.getMessage());
            throw new RuntimeException("Failed to retrieve wall images", e);
        }
    }
}
