package com.samulnori.bbaekkom.domain.objectcandidate.client;

import com.samulnori.bbaekkom.common.dto.AiApiResponse;
import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import com.samulnori.bbaekkom.domain.objectcandidate.client.dto.request.ObjectCandidateAiRequest;
import com.samulnori.bbaekkom.domain.objectcandidate.client.dto.response.ObjectCandidateAiResponse;
import java.util.concurrent.TimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Slf4j
@Component
public class ObjectCandidateAiHttpClient implements ObjectCandidateAiClient {

    private static final String OBJECT_CANDIDATE_URI = "/api/v1/vision/detect/object-candidates";
    private static final String FILE_PART_NAME = "file";
    private static final String DEFAULT_FILE_NAME = "object-image";
    private static final MediaType DEFAULT_CONTENT_TYPE = MediaType.APPLICATION_OCTET_STREAM;
    private static final ParameterizedTypeReference<AiApiResponse<ObjectCandidateAiResponse>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final WebClient aiWebClient;

    public ObjectCandidateAiHttpClient(@Qualifier("aiWebClient") WebClient aiWebClient) {
        this.aiWebClient = aiWebClient;
    }

    @Override
    public ObjectCandidateAiResponse extractObjectCandidate(ObjectCandidateAiRequest request) {
        try {
            MultipartBodyBuilder multipartBodyBuilder = new MultipartBodyBuilder();
            multipartBodyBuilder
                    .part(FILE_PART_NAME, createFileResource(request))
                    .filename(resolveFileName(request.getFileName()))
                    .contentType(resolveContentType(request.getContentType()));

            AiApiResponse<ObjectCandidateAiResponse> response = aiWebClient.post()
                    .uri(OBJECT_CANDIDATE_URI)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .bodyValue(multipartBodyBuilder.build())
                    .retrieve()
                    .bodyToMono(RESPONSE_TYPE)
                    .block();

            return resolveResponse(response);
        } catch (RuntimeException e) {
            throw mapException(e);
        }
    }

    private ObjectCandidateAiResponse resolveResponse(AiApiResponse<ObjectCandidateAiResponse> response) {
        if (response == null || !response.isSuccess() || response.getData() == null) {
            throw new BbaekkomException(ErrorCode.AI_SERVER_RESPONSE_ERROR);
        }
        return response.getData();
    }

    private ByteArrayResource createFileResource(ObjectCandidateAiRequest request) {
        return new ByteArrayResource(request.getFileContent()) {
            @Override
            public String getFilename() {
                return resolveFileName(request.getFileName());
            }
        };
    }

    private String resolveFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return DEFAULT_FILE_NAME;
        }
        return fileName;
    }

    private MediaType resolveContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return DEFAULT_CONTENT_TYPE;
        }
        return MediaType.parseMediaType(contentType);
    }

    private BbaekkomException mapException(Throwable e) {
        if (e instanceof BbaekkomException bbaekkomException) {
            return bbaekkomException;
        }
        if (e instanceof WebClientResponseException responseException) {
            log.warn(
                    "AI object candidate response error - status: {}, body: {}",
                    responseException.getStatusCode(),
                    responseException.getResponseBodyAsString());
            return new BbaekkomException(ErrorCode.AI_SERVER_RESPONSE_ERROR);
        }
        if (isTimeout(e)) {
            return new BbaekkomException(ErrorCode.AI_SERVER_TIMEOUT);
        }
        if (e instanceof WebClientRequestException) {
            return new BbaekkomException(ErrorCode.AI_SERVER_CONNECTION_FAILED);
        }
        return new BbaekkomException(ErrorCode.AI_SERVER_RESPONSE_ERROR);
    }

    private boolean isTimeout(Throwable e) {
        Throwable current = e;
        while (current != null) {
            if (current instanceof TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
