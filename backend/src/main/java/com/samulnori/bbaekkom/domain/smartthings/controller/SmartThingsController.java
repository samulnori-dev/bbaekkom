package com.samulnori.bbaekkom.domain.smartthings.controller;

import com.samulnori.bbaekkom.common.dto.ApiResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsColorRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsColorTemperatureRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsOAuthCallbackRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsSwitchRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsThermostatModeRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsThermostatSetpointRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsAuthorizationUrlResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsCommandResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsConnectionResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsDeviceResponse;
import com.samulnori.bbaekkom.domain.smartthings.service.SmartThingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/smartthings")
public class SmartThingsController {

    private final SmartThingsService smartThingsService;

    @GetMapping("/authorization-url")
    public ResponseEntity<ApiResponse<SmartThingsAuthorizationUrlResponse>> getAuthorizationUrl() {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                "SmartThings authorization URL created.",
                smartThingsService.getAuthorizationUrl()));
    }

    @GetMapping("/connection")
    public ResponseEntity<ApiResponse<SmartThingsConnectionResponse>> getConnection(
            @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                "SmartThings connection fetched.",
                smartThingsService.getConnection(userId)));
    }

    @PostMapping("/connection")
    public ResponseEntity<ApiResponse<SmartThingsConnectionResponse>> connect(
            @AuthenticationPrincipal Long userId,
            @RequestBody @Valid SmartThingsOAuthCallbackRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                HttpStatus.CREATED.value(),
                "SmartThings connected.",
                smartThingsService.connect(userId, request.getCode())));
    }

    @DeleteMapping("/connection")
    public ResponseEntity<ApiResponse<Void>> disconnect(@AuthenticationPrincipal Long userId) {
        smartThingsService.disconnect(userId);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "SmartThings disconnected."));
    }

    @PostMapping("/devices/sync")
    public ResponseEntity<ApiResponse<List<SmartThingsDeviceResponse>>> syncDevices(
            @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                "SmartThings devices synced.",
                smartThingsService.syncDevices(userId)));
    }

    @GetMapping("/devices")
    public ResponseEntity<ApiResponse<List<SmartThingsDeviceResponse>>> getDevices(
            @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                "SmartThings devices fetched.",
                smartThingsService.getDevices(userId)));
    }

    @GetMapping("/devices/{device_id}/status")
    public ResponseEntity<ApiResponse<Object>> getDeviceStatus(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId) {
        return ResponseEntity.ok(ApiResponse.success(
                HttpStatus.OK.value(),
                "SmartThings device status fetched.",
                smartThingsService.getDeviceStatus(userId, deviceId)));
    }

    @PostMapping("/devices/{device_id}/switch")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> switchPower(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsSwitchRequest request) {
        return commandResponse(smartThingsService.switchPower(userId, deviceId, request));
    }

    @PostMapping("/devices/{device_id}/color")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> setColor(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsColorRequest request) {
        return commandResponse(smartThingsService.setColor(userId, deviceId, request));
    }

    @PostMapping("/devices/{device_id}/color-temperature")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> setColorTemperature(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsColorTemperatureRequest request) {
        return commandResponse(smartThingsService.setColorTemperature(userId, deviceId, request));
    }

    @PostMapping("/devices/{device_id}/thermostat/cooling-setpoint")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> setCoolingSetpoint(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsThermostatSetpointRequest request) {
        return commandResponse(smartThingsService.setCoolingSetpoint(userId, deviceId, request));
    }

    @PostMapping("/devices/{device_id}/thermostat/heating-setpoint")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> setHeatingSetpoint(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsThermostatSetpointRequest request) {
        return commandResponse(smartThingsService.setHeatingSetpoint(userId, deviceId, request));
    }

    @PostMapping("/devices/{device_id}/thermostat/mode")
    public ResponseEntity<ApiResponse<SmartThingsCommandResponse>> setThermostatMode(
            @AuthenticationPrincipal Long userId,
            @PathVariable("device_id") @Positive Long deviceId,
            @RequestBody @Valid SmartThingsThermostatModeRequest request) {
        return commandResponse(smartThingsService.setThermostatMode(userId, deviceId, request));
    }

    private ResponseEntity<ApiResponse<SmartThingsCommandResponse>> commandResponse(SmartThingsCommandResponse response) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(
                HttpStatus.ACCEPTED.value(),
                "SmartThings command accepted.",
                response));
    }
}
