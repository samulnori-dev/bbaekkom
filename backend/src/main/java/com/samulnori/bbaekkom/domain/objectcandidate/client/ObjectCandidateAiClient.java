package com.samulnori.bbaekkom.domain.objectcandidate.client;

import com.samulnori.bbaekkom.domain.objectcandidate.client.dto.request.ObjectCandidateAiRequest;
import com.samulnori.bbaekkom.domain.objectcandidate.client.dto.response.ObjectCandidateAiResponse;

public interface ObjectCandidateAiClient {

    ObjectCandidateAiResponse extractObjectCandidate(ObjectCandidateAiRequest request);
}
