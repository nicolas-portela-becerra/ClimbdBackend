package com.climbingapp.api.controller;

import com.climbingapp.api.dto.WallImageDetail;
import com.climbingapp.api.dto.WallImagePageResponse;
import com.climbingapp.api.mapper.ApiDtoMapper;
import com.climbingapp.domain.dto.WallImageDTO;
import com.climbingapp.domain.exception.NotFoundException;
import com.climbingapp.domain.repository.UserRepository;
import com.climbingapp.domain.usecase.GymUseCase;
import com.climbingapp.domain.usecase.WallImageUseCase;
import com.climbingapp.jwt.utils.AuthenticatedUser;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.ObjectUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;

@RestController
public class WallImageController implements WallImagesApi {

    private static final long MAX_IMAGE_BYTES = 25L * 1024 * 1024;

    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg");

    @Autowired private WallImageUseCase wallImageUseCase;

    @Autowired private GymUseCase gymUseCase;

    @Autowired private UserRepository userRepository;

    @Autowired private ApiDtoMapper mapper;

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<WallImagePageResponse> listWallImages(
            @PathVariable("gymId") Integer gymId, Integer page, Integer size) {
        return ResponseEntity.ok(
                mapper.toWallImagePage(
                        wallImageUseCase.getAllWallImages(gymId, PageRequest.of(page, size))));
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<Void> uploadWallImage(
            @PathVariable("gymId") Integer gymId,
            MultipartFile image,
            String wallName,
            Boolean fullResolution) {
        if (gymUseCase.getGymById(gymId) == null) {
            throw new NotFoundException("Gym with id " + gymId + " does not exist.");
        }
        validateImage(image);
        try {
            WallImageDTO wallImage = buildImage(gymId, image, wallName);
            wallImageUseCase.uploadWallImage(wallImage, fullResolution);
        } catch (IllegalArgumentException e) {
            throw e; // rejected image (e.g. too many pixels) -> 400
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<WallImageDetail> getWallImageById(
            @PathVariable("wallImageId") Integer wallImageId) {
        WallImageDTO wallImage = wallImageUseCase.getWallImageById(wallImageId);
        if (wallImage == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(mapper.toWallImageDetail(wallImage));
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<Resource> getWallImageData(
            @PathVariable("wallImageId") Integer wallImageId, Long v, String ifNoneMatch) {
        return imageResponse(
                wallImageId, v, ifNoneMatch, false, wallImageUseCase::getWallImageData);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<Resource> getWallImageThumbnail(
            @PathVariable("wallImageId") Integer wallImageId, Long v, String ifNoneMatch) {
        return imageResponse(
                wallImageId, v, ifNoneMatch, false, wallImageUseCase::getWallImageThumbnail);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<Resource> getWallImageOriginal(
            @PathVariable("wallImageId") Integer wallImageId, Long v, String ifNoneMatch) {
        return imageResponse(
                wallImageId, v, ifNoneMatch, true, wallImageUseCase::getWallImageOriginal);
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<Void> updateWallImage(
            @PathVariable("wallImageId") Integer wallImageId,
            Integer gymId,
            String wallName,
            MultipartFile image,
            Boolean fullResolution) {
        if (!existsInGym(wallImageId, gymId)) {
            return ResponseEntity.notFound().build();
        }
        boolean hasImage = image != null && !image.isEmpty();
        if (hasImage) {
            validateImage(image);
        }
        wallImageUseCase.updateWallImage(
                wallImageId,
                wallName.trim(),
                hasImage ? readBytes(image) : null,
                Boolean.TRUE.equals(fullResolution));
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<Void> deleteWallImage(
            @PathVariable("wallImageId") Integer wallImageId, Integer gymId) {
        if (!existsInGym(wallImageId, gymId)) {
            return ResponseEntity.notFound().build();
        }
        wallImageUseCase.deleteWallImage(wallImageId);
        return ResponseEntity.noContent().build();
    }

    private boolean existsInGym(Integer wallImageId, Integer gymId) {
        WallImageDTO wallImage = wallImageUseCase.getWallImageById(wallImageId);
        return wallImage != null && ObjectUtils.nullSafeEquals(wallImage.getGymId(), gymId);
    }

    private WallImageDTO buildImage(Integer gymId, MultipartFile image, String wallName) {
        WallImageDTO wallImage = new WallImageDTO();
        wallImage.setGymId(gymId);
        wallImage.setWallName(wallName.trim());
        wallImage.setImageData(readBytes(image));
        wallImage.setThumbnail(new byte[0]);
        wallImage.setMimeType(image.getContentType());
        wallImage.setUploadedBy(AuthenticatedUser.current().getId());
        return wallImage;
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("Image file is required");
        }
        if (!ALLOWED_TYPES.contains(image.getContentType())) {
            throw new IllegalArgumentException("Unsupported image type: " + image.getContentType());
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image exceeds the 25MB limit");
        }
    }

    private byte[] readBytes(MultipartFile image) {
        try {
            return image.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read image file", e);
        }
    }

    /**
     * Serves one image blob with an ETag built from id + version (uploadedDate), so a matching
     * If-None-Match answers 304 without reading the blob. Only a request for the current version is
     * cached as immutable: a stale URL must not pin an old photo in the browser forever.
     */
    private ResponseEntity<Resource> imageResponse(
            Integer wallImageId,
            Long requestedVersion,
            String ifNoneMatch,
            boolean original,
            IntFunction<byte[]> blob) {
        WallImageDTO wallImage = wallImageUseCase.getWallImageById(wallImageId);
        if (wallImage == null || (original && !wallImage.isHasOriginal())) {
            return ResponseEntity.notFound().build();
        }
        long version = wallImage.getUploadedDate().getEpochSecond();
        String etag = "\"" + wallImageId + "-" + version + "\"";
        CacheControl cacheControl =
                Long.valueOf(version).equals(requestedVersion)
                        ? CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable()
                        : CacheControl.noCache().cachePrivate();
        if (etagMatches(ifNoneMatch, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .eTag(etag)
                    .cacheControl(cacheControl)
                    .build();
        }
        byte[] data = blob.apply(wallImageId);
        if (data == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .eTag(etag)
                .cacheControl(cacheControl)
                .contentType(MediaType.IMAGE_JPEG)
                .contentLength(data.length)
                .body(new ByteArrayResource(data));
    }

    /** If-None-Match may be a list, "*" or weak ("W/") tags. */
    private static boolean etagMatches(String ifNoneMatch, String etag) {
        return ifNoneMatch != null
                && Arrays.stream(ifNoneMatch.split(","))
                        .map(String::trim)
                        .map(tag -> tag.startsWith("W/") ? tag.substring(2) : tag)
                        .anyMatch(tag -> tag.equals(etag) || tag.equals("*"));
    }
}
