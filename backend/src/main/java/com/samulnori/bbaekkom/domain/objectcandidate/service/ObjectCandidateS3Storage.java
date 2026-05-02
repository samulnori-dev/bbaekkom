package com.samulnori.bbaekkom.domain.objectcandidate.service;

import com.amazonaws.HttpMethod;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ObjectCandidateS3Storage {

    private static final String DEFAULT_CONTENT_TYPE = "image/png";

    private final AmazonS3 amazonS3;

    @Value("${cloud.aws.s3.bucket}")
    private String bucket;

    public void uploadBase64Image(String objectKey, String base64Image, String contentType) {
        try {
            byte[] imageBytes = Base64.getDecoder().decode(base64Image);

            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(imageBytes.length);
            metadata.setContentType(resolveContentType(contentType));

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    bucket,
                    objectKey,
                    new ByteArrayInputStream(imageBytes),
                    metadata);

            amazonS3.putObject(putObjectRequest);
        } catch (IllegalArgumentException e) {
            throw new BbaekkomException(ErrorCode.AI_SERVER_RESPONSE_ERROR);
        } catch (RuntimeException e) {
            throw new BbaekkomException(ErrorCode.OBJECT_CANDIDATE_STORAGE_FAILED);
        }
    }

    public String generatePreviewUrl(String objectKey, Duration ttl) {
        try {
            Date expiration = Date.from(Instant.now().plus(ttl));
            return amazonS3.generatePresignedUrl(bucket, objectKey, expiration, HttpMethod.GET).toString();
        } catch (RuntimeException e) {
            throw new BbaekkomException(ErrorCode.OBJECT_CANDIDATE_STORAGE_FAILED);
        }
    }

    public void deleteQuietly(String objectKey) {
        try {
            amazonS3.deleteObject(bucket, objectKey);
        } catch (RuntimeException e) {
            log.warn("Failed to delete object candidate image - objectKey: {}", objectKey, e);
        }
    }

    private String resolveContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return DEFAULT_CONTENT_TYPE;
        }
        return contentType;
    }
}
