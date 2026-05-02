package com.samulnori.bbaekkom.domain.objectcandidate.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import com.samulnori.bbaekkom.domain.objectcandidate.cache.ObjectCandidateCacheValue;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ObjectCandidateCacheRepository {

    private static final String KEY_PREFIX = "object:candidate:";

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public void save(ObjectCandidateCacheValue cacheValue, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(
                    createKey(cacheValue.getProfileId(), cacheValue.getCandidateId()),
                    objectMapper.writeValueAsString(cacheValue),
                    ttl);
        } catch (JsonProcessingException e) {
            throw new BbaekkomException(ErrorCode.OBJECT_CANDIDATE_STORAGE_FAILED);
        } catch (RuntimeException e) {
            throw new BbaekkomException(ErrorCode.OBJECT_CANDIDATE_STORAGE_FAILED);
        }
    }

    private String createKey(Long profileId, String candidateId) {
        return KEY_PREFIX + profileId + ":" + candidateId;
    }
}
