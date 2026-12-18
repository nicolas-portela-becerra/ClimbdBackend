package com.climbingapp.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WallImageDTO {

    private Integer id;

    private Integer gymId;

    private String wallName;

    private byte[] imageData;

    private byte[] thumbnail;

    private byte[] originalData;

    private boolean hasOriginal;

    private String mimeType;

    private Integer widthPx;

    private Integer heightPx;

    private Integer uploadedBy;

    private Instant uploadedDate;

    private Instant holdsUpdatedDate;

    private Integer holdsLockedBy;

    private Instant holdsLockExpires;
}
