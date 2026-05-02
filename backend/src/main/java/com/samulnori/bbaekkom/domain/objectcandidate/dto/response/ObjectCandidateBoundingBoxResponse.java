package com.samulnori.bbaekkom.domain.objectcandidate.dto.response;

import com.samulnori.bbaekkom.domain.objectcandidate.client.dto.response.ObjectCandidateAiBoundingBoxResponse;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ObjectCandidateBoundingBoxResponse {

    private final Integer x;
    private final Integer y;
    private final Integer width;
    private final Integer height;

    public static ObjectCandidateBoundingBoxResponse from(ObjectCandidateAiBoundingBoxResponse boundingBox) {
        if (boundingBox == null) {
            return null;
        }
        return ObjectCandidateBoundingBoxResponse.builder()
                .x(boundingBox.getX())
                .y(boundingBox.getY())
                .width(boundingBox.getWidth())
                .height(boundingBox.getHeight())
                .build();
    }
}
