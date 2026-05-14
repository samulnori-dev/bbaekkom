package com.samulnori.bbaekkom.domain.smartthings.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import com.samulnori.bbaekkom.domain.smartthings.config.SmartThingsProperties;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Component
@RequiredArgsConstructor
public class SmartThingsHttpClient implements SmartThingsClient {

    private final WebClient smartThingsWebClient;
    private final SmartThingsProperties properties;

    @Override
    public TokenResponse exchangeCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("redirect_uri", properties.getRedirectUri());
        form.add("code", code);
        return requestToken(form);
    }

    @Override
    public TokenResponse refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("refresh_token", refreshToken);
        return requestToken(form);
    }

    @Override
    public DeviceListResponse getDevices(String accessToken) {
        return smartThingsWebClient.get()
                .uri("/v1/devices")
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .retrieve()
                .bodyToMono(DeviceListResponse.class)
                .onErrorMap(this::mapError)
                .block();
    }

    @Override
    public JsonNode getDeviceStatus(String accessToken, String deviceId) {
        return smartThingsWebClient.get()
                .uri("/v1/devices/{deviceId}/status", deviceId)
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .retrieve()
                .bodyToMono(JsonNode.class)
                .onErrorMap(this::mapError)
                .block();
    }

    @Override
    public int executeCommand(String accessToken, String deviceId, List<Map<String, Object>> commands) {
        return smartThingsWebClient.post()
                .uri("/v1/devices/{deviceId}/commands", deviceId)
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("commands", commands))
                .exchangeToMono(response -> response.releaseBody().thenReturn(response.statusCode().value()))
                .onErrorMap(this::mapError)
                .block();
    }

    private TokenResponse requestToken(MultiValueMap<String, String> form) {
        return WebClient.create()
                .post()
                .uri(properties.getTokenUrl())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form))
                .retrieve()
                .bodyToMono(TokenResponse.class)
                .onErrorMap(this::mapError)
                .block();
    }

    private String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    private Throwable mapError(Throwable throwable) {
        if (throwable instanceof BbaekkomException) {
            return throwable;
        }
        if (throwable instanceof WebClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                return new BbaekkomException(ErrorCode.SMARTTHINGS_API_REQUEST_FAILED);
            }
        }
        return new BbaekkomException(ErrorCode.SMARTTHINGS_API_CONNECTION_FAILED);
    }
}
