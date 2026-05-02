package com.samulnori.bbaekkom.domain.objectcandidate.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ObjectCandidateResponse {

    private final String candidateId;
    private final String objectName;
    private final Double confidence;
    private final String previewImageUrl;
    private final Integer imageWidth;
    private final Integer imageHeight;
    private final Integer originalImageWidth;
    private final Integer originalImageHeight;
    private final ObjectCandidateBoundingBoxResponse boundingBox;
    private final ObjectCandidateBoundingBoxResponse originalBoundingBox;
    private final Long expiresInSeconds;
}
