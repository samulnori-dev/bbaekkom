package com.samulnori.bbaekkom.domain.character.dto.response;

import com.samulnori.bbaekkom.domain.character.entity.Character;
import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CharacterSummaryResponse {
    private final Long characterId;
    private final String characterName;
    private final String characterImageUrl;
    private final String thumbnailImageUrl;
    private final LocalDateTime lastChatAt;
    private final LocalDateTime createdAt;

    public static CharacterSummaryResponse from(Character character) {
        return CharacterSummaryResponse.builder()
                .characterId(character.getId())
                .characterName(character.getCharacterName())
                .characterImageUrl(character.getCharacterImageUrl())
                .thumbnailImageUrl(character.getThumbnailImageUrl())
                .lastChatAt(character.getLastChatAt())
                .createdAt(character.getCreatedAt())
                .build();
    }
}
