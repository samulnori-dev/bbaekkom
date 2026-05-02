package com.samulnori.bbaekkom.domain.objectcandidate.client.dto.response;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ObjectCandidateAiResponse {

    @JsonAlias("image_width")
    private Integer imageWidth;
    @JsonAlias("image_height")
    private Integer imageHeight;
    @JsonAlias("original_image_width")
    private Integer originalImageWidth;
    @JsonAlias("original_image_height")
    private Integer originalImageHeight;
    private String model;
    private List<ObjectCandidateAiCandidateResponse> candidates;
}
