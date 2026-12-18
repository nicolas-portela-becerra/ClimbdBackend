package com.climbingapp.api.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.usecase.WallImageUseCase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Instant;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WallImageControllerTest {

    static final Instant UPLOADED = Instant.parse("2026-12-09T10:00:00Z");
    static final long VERSION = UPLOADED.getEpochSecond();
    static final String ETAG = "\"42-" + VERSION + "\"";

    @Mock private WallImageUseCase wallImageUseCase;

    @InjectMocks private WallImageController controller;

    private final WallImageDTO wall = new WallImageDTO();

    @BeforeEach
    void setUp() {
        wall.setId(42);
        wall.setGymId(3);
        wall.setUploadedDate(UPLOADED);
        when(wallImageUseCase.getWallImageById(42)).thenReturn(wall);
        when(wallImageUseCase.getWallImageData(42)).thenReturn(new byte[] {1, 2, 3});
    }

    @Test
    void matchingEtagAnswers304WithoutReadingTheBlob() {
        ResponseEntity<Resource> response = controller.getWallImageData(42, VERSION, ETAG);

        assertEquals(HttpStatus.NOT_MODIFIED, response.getStatusCode());
        assertEquals(ETAG, response.getHeaders().getETag());
        verify(wallImageUseCase, never()).getWallImageData(anyInt());
    }

    @Test
    void weakOrListedEtagAlsoMatches() {
        assertEquals(
                HttpStatus.NOT_MODIFIED,
                controller.getWallImageData(42, null, "\"other\", W/" + ETAG).getStatusCode());
    }

    @Test
    void currentVersionIsCachedAsImmutable() {
        ResponseEntity<Resource> response = controller.getWallImageData(42, VERSION, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ETAG, response.getHeaders().getETag());
        String cacheControl = response.getHeaders().getCacheControl();
        assertTrue(cacheControl.contains("immutable"), cacheControl);
        assertTrue(cacheControl.contains("private"), cacheControl);
        assertTrue(cacheControl.contains("max-age=31536000"), cacheControl);
        assertEquals(3, response.getHeaders().getContentLength());
    }

    @Test
    void staleOrMissingVersionIsRevalidated() {
        for (Long v : new Long[] {VERSION - 1, null}) {
            String cacheControl =
                    controller.getWallImageData(42, v, null).getHeaders().getCacheControl();
            assertTrue(cacheControl.contains("no-cache"), cacheControl);
            assertTrue(!cacheControl.contains("immutable"), cacheControl);
        }
    }

    @Test
    void unknownWallIs404() {
        assertEquals(
                HttpStatus.NOT_FOUND,
                controller.getWallImageThumbnail(7, null, null).getStatusCode());
    }

    @Test
    void originalOfWallWithoutOneIs404WithoutReadingTheBlob() {
        assertEquals(
                HttpStatus.NOT_FOUND,
                controller.getWallImageOriginal(42, VERSION, null).getStatusCode());
        verify(wallImageUseCase, never()).getWallImageOriginal(anyInt());
    }

    @Test
    void originalIsServedWhenStored() {
        wall.setHasOriginal(true);
        when(wallImageUseCase.getWallImageOriginal(42)).thenReturn(new byte[] {9});

        assertEquals(
                HttpStatus.OK, controller.getWallImageOriginal(42, VERSION, null).getStatusCode());
    }

    @Test
    void fullResolutionIsPassedThroughOnUpdate() {
        byte[] photo = {7};
        MockMultipartFile image = new MockMultipartFile("image", "wall.jpg", "image/jpeg", photo);

        controller.updateWallImage(42, 3, " Cave ", image, true);
        verify(wallImageUseCase).updateWallImage(42, "Cave", photo, true);

        controller.updateWallImage(42, 3, "Cave", null, null);
        verify(wallImageUseCase).updateWallImage(42, "Cave", null, false);
    }

    @Test
    void unsupportedUploadTypeIsRejected() {
        MockMultipartFile webp =
                new MockMultipartFile("image", "wall.webp", "image/webp", new byte[] {7});

        assertThrows(
                IllegalArgumentException.class,
                () -> controller.updateWallImage(42, 3, "Cave", webp, false));
        verify(wallImageUseCase, never()).updateWallImage(anyInt(), any(), any(), anyBoolean());
    }
}
