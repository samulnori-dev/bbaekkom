package com.samulnori.bbaekkom.domain.chat.dto.response;

import com.samulnori.bbaekkom.domain.character.entity.Character;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ChatReportCharacterResponse {

    private final Long characterId;
    private final String characterName;
    private final String characterImageUrl;
    private final String thumbnailImageUrl;

    public static ChatReportCharacterResponse from(Character character) {
        return ChatReportCharacterResponse.builder()
                .characterId(character.getId())
                .characterName(character.getCharacterName())
                .characterImageUrl(character.getCharacterImageUrl())
                .thumbnailImageUrl(character.getThumbnailImageUrl())
                .build();
    }
}
