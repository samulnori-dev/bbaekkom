package com.samulnori.bbaekkom.domain.report.dto.response;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class DailyChatSessionDto {
    private final String chatSessionId;
    private final Long characterId;
    private final String characterName;
    private final String characterImageUrl;
    private final String thumbnailImageUrl;
    private final LocalDateTime startedAt;
    private final LocalDateTime endedAt;
    private final String conversationSummary;
}
