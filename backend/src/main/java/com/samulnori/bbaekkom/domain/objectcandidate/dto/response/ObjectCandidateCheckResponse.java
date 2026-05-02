package com.samulnori.bbaekkom.domain.objectcandidate.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ObjectCandidateCheckResponse {

    private final Long profileId;
    private final ObjectCandidateResponse candidate;

    public static ObjectCandidateCheckResponse empty(Long profileId) {
        return ObjectCandidateCheckResponse.builder()
                .profileId(profileId)
                .candidate(null)
                .build();
    }
}
