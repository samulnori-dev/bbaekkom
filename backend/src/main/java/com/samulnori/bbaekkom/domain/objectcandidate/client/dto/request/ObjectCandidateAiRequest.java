package com.samulnori.bbaekkom.domain.objectcandidate.client.dto.request;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ObjectCandidateAiRequest {

    private final byte[] fileContent;
    private final String fileName;
    private final String contentType;
}
