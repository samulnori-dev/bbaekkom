package com.samulnori.bbaekkom.domain.objectcandidate.dto.request;

import lombok.Builder;
import lombok.Getter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Builder
public class ObjectCandidateCheckRequest {

    private final MultipartFile image;

    public static ObjectCandidateCheckRequest from(MultipartFile image) {
        return ObjectCandidateCheckRequest.builder()
                .image(image)
                .build();
    }
}
