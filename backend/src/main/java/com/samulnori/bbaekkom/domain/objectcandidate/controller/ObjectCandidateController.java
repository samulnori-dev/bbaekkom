package com.samulnori.bbaekkom.domain.objectcandidate.controller;

import com.samulnori.bbaekkom.common.dto.ApiResponse;
import com.samulnori.bbaekkom.domain.objectcandidate.dto.request.ObjectCandidateCheckRequest;
import com.samulnori.bbaekkom.domain.objectcandidate.dto.response.ObjectCandidateCheckResponse;
import com.samulnori.bbaekkom.domain.objectcandidate.service.ObjectCandidateService;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/profiles/{profile_id}/objects")
@Validated
public class ObjectCandidateController {

    private final ObjectCandidateService objectCandidateService;

    @PostMapping(value = "/candidates", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ObjectCandidateCheckResponse>> checkObjectCandidate(
            @AuthenticationPrincipal Long currentUserId,
            @PathVariable("profile_id") @Min(1) Long profileId,
            @RequestPart("image") MultipartFile image) {

        ObjectCandidateCheckResponse response = objectCandidateService.checkObjectCandidate(
                currentUserId,
                profileId,
                ObjectCandidateCheckRequest.from(image));

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(ApiResponse.success(
                        HttpStatus.OK.value(),
                        "사물 이미지 객체 후보 확인 성공",
                        response));
    }
}
