package com.climbingapp.api.controller;

import com.climbingapp.api.dto.LogAscentRequest;
import com.climbingapp.api.dto.LogbookEntryDto;
import com.climbingapp.api.dto.LogbookEntryPageResponse;
import com.climbingapp.api.dto.UpdateAscentRequest;
import com.climbingapp.api.mapper.ApiDtoMapper;
import com.climbingapp.domain.usecase.AscentUseCase;
import com.climbingapp.jwt.utils.AuthenticatedUser;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The personal logbook. The user always comes from the token, so nobody sees another's data. */
@RestController
public class AscentController implements AscentsApi {

    @Autowired private AscentUseCase ascentUseCase;

    @Autowired private ApiDtoMapper mapper;

    @Override
    public ResponseEntity<LogbookEntryDto> logAscent(
            @PathVariable("boulderId") Integer boulderId, LogAscentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        mapper.toApiLogbookEntry(
                                ascentUseCase.logAscent(
                                        boulderId,
                                        AuthenticatedUser.current().getId(),
                                        mapper.toInstant(request.getClimbedOn()),
                                        request.getAttempts())));
    }

    @Override
    public ResponseEntity<LogbookEntryDto> updateAscent(
            @PathVariable("ascentId") Integer ascentId, UpdateAscentRequest request) {
        return ResponseEntity.ok(
                mapper.toApiLogbookEntry(
                        ascentUseCase.updateAscent(
                                ascentId,
                                AuthenticatedUser.current().getId(),
                                mapper.toInstant(request.getClimbedOn()),
                                request.getAttempts())));
    }

    @Override
    @PreAuthorize("@gymSecurity.canDeleteAscent(#ascentId, authentication)")
    public ResponseEntity<Void> deleteAscent(@PathVariable("ascentId") Integer ascentId) {
        ascentUseCase.deleteAscent(ascentId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<LogbookEntryDto>> getMyLogbook() {
        return ResponseEntity.ok(
                mapper.toApiLogbook(ascentUseCase.getLogbook(AuthenticatedUser.current().getId())));
    }

    @Override
    public ResponseEntity<LogbookEntryPageResponse> getMyFlashes(Integer page, Integer size) {
        return ResponseEntity.ok(
                mapper.toLogbookEntryPage(
                        ascentUseCase.getFlashes(
                                AuthenticatedUser.current().getId(), PageRequest.of(page, size))));
    }
}
