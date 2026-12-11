package com.climbingapp.application.usecase;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.repository.WallImageRepository;
import com.climbingapp.domain.usecase.ImageProcessorUseCase;
import com.climbingapp.domain.usecase.ImageProcessorUseCase.ProcessedImage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

class WallImageUseCaseImplTest {

    static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    static final Instant OLD = Instant.parse("2026-11-01T00:00:00Z");
    static final byte[] UPLOAD = {1};
    static final byte[] ORIGINAL = {2};
    static final byte[] DISPLAY = {3};
    static final byte[] THUMB = {4};

    WallImageRepository walls = mock(WallImageRepository.class);
    ImageProcessorUseCase processor = mock(ImageProcessorUseCase.class);
    WallImageUseCaseImpl useCase = new WallImageUseCaseImpl();

    @BeforeEach
    void setUp() {
        when(processor.processWallImage(UPLOAD, true))
                .thenReturn(new ProcessedImage(ORIGINAL, DISPLAY, THUMB, 8000, 6000));
        when(processor.processWallImage(UPLOAD, false))
                .thenReturn(new ProcessedImage(null, DISPLAY, THUMB, 8000, 6000));
        when(walls.save(any())).thenAnswer(i -> i.getArgument(0));
        ReflectionTestUtils.setField(useCase, "wallImageRepository", walls);
        ReflectionTestUtils.setField(useCase, "imageProcessorUseCase", processor);
        ReflectionTestUtils.setField(useCase, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void uploadAtFullResolutionStoresTheOriginal() {
        WallImageDTO saved = useCase.uploadWallImage(upload(), true);

        assertArrayEquals(ORIGINAL, saved.getOriginalData());
        assertTrue(saved.isHasOriginal());
        assertArrayEquals(DISPLAY, saved.getImageData());
        assertArrayEquals(THUMB, saved.getThumbnail());
        assertEquals(8000, saved.getWidthPx());
        assertEquals(6000, saved.getHeightPx());
        assertEquals("image/jpeg", saved.getMimeType());
        assertEquals(NOW, saved.getUploadedDate());
    }

    @Test
    void uploadWithoutFullResolutionHasNoOriginalButKeepsTheSize() {
        WallImageDTO saved = useCase.uploadWallImage(upload(), false);

        assertNull(saved.getOriginalData());
        assertFalse(saved.isHasOriginal());
        assertEquals(8000, saved.getWidthPx());
        assertEquals(6000, saved.getHeightPx());
    }

    @Test
    void renameWithoutPhotoKeepsOriginalAndVersion() {
        when(walls.findById(1)).thenReturn(storedWithOriginal());

        WallImageDTO saved = useCase.updateWallImage(1, "Slab", null, false);

        assertEquals("Slab", saved.getWallName());
        assertArrayEquals(new byte[] {9}, saved.getOriginalData());
        assertEquals(OLD, saved.getUploadedDate());
        verify(processor, never()).processWallImage(any(), anyBoolean());
    }

    @Test
    void newPhotoWithoutFullResolutionDropsThePreviousOriginal() {
        when(walls.findById(1)).thenReturn(storedWithOriginal());

        WallImageDTO saved = useCase.updateWallImage(1, "Cave", UPLOAD, false);

        assertNull(saved.getOriginalData());
        assertFalse(saved.isHasOriginal());
        assertArrayEquals(DISPLAY, saved.getImageData());
        assertEquals(NOW, saved.getUploadedDate());
    }

    @Test
    void readsUseTheBlobFreeAndSingleColumnQueries() {
        useCase.getWallImageById(1);
        useCase.getWallImageData(1);
        useCase.getWallImageThumbnail(1);
        useCase.getWallImageOriginal(1);

        verify(walls).findSummaryById(1);
        verify(walls).findImageDataById(1);
        verify(walls).findThumbnailById(1);
        verify(walls).findOriginalById(1);
        verify(walls, never()).findById(any());
    }

    private static WallImageDTO upload() {
        WallImageDTO dto = new WallImageDTO();
        dto.setGymId(3);
        dto.setWallName("Cave");
        dto.setImageData(UPLOAD);
        return dto;
    }

    private static WallImageDTO storedWithOriginal() {
        WallImageDTO dto = new WallImageDTO();
        dto.setId(1);
        dto.setWallName("Cave");
        dto.setOriginalData(new byte[] {9});
        dto.setHasOriginal(true);
        dto.setImageData(new byte[] {8});
        dto.setUploadedDate(OLD);
        return dto;
    }
}
