package com.samulnori.bbaekkom.domain.objectcandidate.cache;

import com.samulnori.bbaekkom.domain.objectcandidate.dto.response.ObjectCandidateBoundingBoxResponse;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ObjectCandidateCacheValue {

    private final Long profileId;
    private final String candidateId;
    private final String objectName;
    private final Double confidence;
    private final Integer imageWidth;
    private final Integer imageHeight;
    private final Integer originalImageWidth;
    private final Integer originalImageHeight;
    private final ObjectCandidateBoundingBoxResponse boundingBox;
    private final ObjectCandidateBoundingBoxResponse originalBoundingBox;
    private final String cutoutImageS3Key;
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
}
