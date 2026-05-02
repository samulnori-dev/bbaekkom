package com.samulnori.bbaekkom.domain.objectcandidate.client.dto.response;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ObjectCandidateAiCandidateResponse {

    @JsonAlias("object_name")
    private String objectName;
    private Double confidence;
    @JsonAlias("bounding_box")
    private ObjectCandidateAiBoundingBoxResponse boundingBox;
    @JsonAlias("original_bounding_box")
    private ObjectCandidateAiBoundingBoxResponse originalBoundingBox;
    @JsonAlias("cutout_image")
    private ObjectCandidateAiImageResponse cutoutImage;
}
