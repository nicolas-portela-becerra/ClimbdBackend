package com.climbingapp.api.controller;

import com.climbingapp.api.dto.SaveWallHoldMapRequest;
import com.climbingapp.api.dto.WallHoldLock;
import com.climbingapp.api.dto.WallHoldMap;
import com.climbingapp.api.mapper.ApiDtoMapper;
import com.climbingapp.domain.usecase.WallHoldUseCase;
import com.climbingapp.jwt.utils.AuthenticatedUser;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WallHoldController implements WallHoldsApi {

    @Autowired private WallHoldUseCase wallHoldUseCase;

    @Autowired private ApiDtoMapper mapper;

    @Override
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<WallHoldMap> getWallHoldMap(
            @PathVariable("wallImageId") Integer wallImageId) {
        return ResponseEntity.ok(mapper.toApiWallHoldMap(wallHoldUseCase.getMap(wallImageId)));
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<WallHoldMap> saveWallHoldMap(
            @PathVariable("wallImageId") Integer wallImageId,
            Integer gymId,
            SaveWallHoldMapRequest request,
            Boolean release) {
        return ResponseEntity.ok(
                mapper.toApiWallHoldMap(
                        wallHoldUseCase.saveMap(
                                wallImageId,
                                gymId,
                                mapper.toDomainWallHolds(request.getHolds()),
                                AuthenticatedUser.current().getId(),
                                Boolean.TRUE.equals(release))));
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<WallHoldLock> lockWallHoldMap(
            @PathVariable("wallImageId") Integer wallImageId, Integer gymId) {
        return ResponseEntity.ok(
                new WallHoldLock()
                        .expiresAt(
                                mapper.toOffset(
                                        wallHoldUseCase.lock(
                                                wallImageId,
                                                gymId,
                                                AuthenticatedUser.current().getId()))));
    }

    @Override
    @PreAuthorize("@gymSecurity.isStaff(#gymId, authentication)")
    public ResponseEntity<Void> unlockWallHoldMap(
            @PathVariable("wallImageId") Integer wallImageId, Integer gymId) {
        wallHoldUseCase.unlock(wallImageId, gymId, AuthenticatedUser.current().getId());
        return ResponseEntity.noContent().build();
    }
}
