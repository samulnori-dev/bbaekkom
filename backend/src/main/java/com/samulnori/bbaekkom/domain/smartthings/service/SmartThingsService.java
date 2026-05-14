package com.samulnori.bbaekkom.domain.smartthings.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.samulnori.bbaekkom.common.exception.BbaekkomException;
import com.samulnori.bbaekkom.common.exception.ErrorCode;
import com.samulnori.bbaekkom.domain.smartthings.client.SmartThingsClient;
import com.samulnori.bbaekkom.domain.smartthings.client.SmartThingsClient.DeviceResponse;
import com.samulnori.bbaekkom.domain.smartthings.config.SmartThingsProperties;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsColorRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsColorTemperatureRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsSwitchRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsThermostatModeRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.request.SmartThingsThermostatSetpointRequest;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsAuthorizationUrlResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsCommandResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsConnectionResponse;
import com.samulnori.bbaekkom.domain.smartthings.dto.response.SmartThingsDeviceResponse;
import com.samulnori.bbaekkom.domain.smartthings.entity.SmartThingsCommandLog;
import com.samulnori.bbaekkom.domain.smartthings.entity.SmartThingsConnection;
import com.samulnori.bbaekkom.domain.smartthings.entity.SmartThingsDevice;
import com.samulnori.bbaekkom.domain.smartthings.repository.SmartThingsCommandLogRepository;
import com.samulnori.bbaekkom.domain.smartthings.repository.SmartThingsConnectionRepository;
import com.samulnori.bbaekkom.domain.smartthings.repository.SmartThingsDeviceRepository;
import com.samulnori.bbaekkom.domain.user.entity.User;
import com.samulnori.bbaekkom.domain.user.repository.UserRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SmartThingsService {

    private static final String SMARTTHINGS_SCOPES =
            "r:devices:* x:devices:* r:locations:*";

    private final SmartThingsProperties properties;
    private final SmartThingsClient smartThingsClient;
    private final SmartThingsTokenCryptoService cryptoService;
    private final SmartThingsConnectionRepository connectionRepository;
    private final SmartThingsDeviceRepository deviceRepository;
    private final SmartThingsCommandLogRepository commandLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public SmartThingsAuthorizationUrlResponse getAuthorizationUrl() {
        requireConfig();
        String url = properties.getAuthBaseUrl()
                + "?response_type=code"
                + "&client_id=" + encode(properties.getClientId())
                + "&redirect_uri=" + encode(properties.getRedirectUri())
                + "&scope=" + encode(SMARTTHINGS_SCOPES);
        return SmartThingsAuthorizationUrlResponse.builder()
                .authorizationUrl(url)
                .build();
    }

    public SmartThingsConnectionResponse getConnection(Long userId) {
        return connectionRepository.findByUserId(userId)
                .map(SmartThingsConnectionResponse::connected)
                .orElseGet(SmartThingsConnectionResponse::disconnected);
    }

    @Transactional
    public SmartThingsConnectionResponse connect(Long userId, String code) {
        requireConfig();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BbaekkomException(ErrorCode.USER_NOT_FOUND));
        SmartThingsClient.TokenResponse token = smartThingsClient.exchangeCode(code);
        SmartThingsConnection connection = connectionRepository.findByUserId(userId)
                .orElse(null);
        LocalDateTime expiresAt = expiresAt(token.expires_in());
        String encryptedAccessToken = cryptoService.encrypt(token.access_token());
        String encryptedRefreshToken = cryptoService.encrypt(token.refresh_token());

        if (connection == null) {
            connection = SmartThingsConnection.create(
                    user,
                    encryptedAccessToken,
                    encryptedRefreshToken,
                    token.scope(),
                    expiresAt);
        } else {
            connection.updateTokens(encryptedAccessToken, encryptedRefreshToken, token.scope(), expiresAt);
        }
        SmartThingsConnection saved = connectionRepository.save(connection);
        syncDevicesInternal(saved, token.access_token());
        return SmartThingsConnectionResponse.connected(saved);
    }

    @Transactional
    public void disconnect(Long userId) {
        connectionRepository.deleteByUserId(userId);
    }

    @Transactional
    public List<SmartThingsDeviceResponse> syncDevices(Long userId) {
        SmartThingsConnection connection = getRequiredConnection(userId);
        String accessToken = validAccessToken(connection);
        syncDevicesInternal(connection, accessToken);
        return getDevices(userId);
    }

    public List<SmartThingsDeviceResponse> getDevices(Long userId) {
        return deviceRepository.findAllByConnectionUserIdAndIsActiveTrue(userId).stream()
                .map(SmartThingsDeviceResponse::from)
                .toList();
    }

    public Object getDeviceStatus(Long userId, Long deviceId) {
        SmartThingsConnection connection = getRequiredConnection(userId);
        SmartThingsDevice device = getRequiredDevice(userId, deviceId);
        return smartThingsClient.getDeviceStatus(validAccessToken(connection), device.getExternalDeviceId());
    }

    @Transactional
    public SmartThingsCommandResponse switchPower(Long userId, Long deviceId, SmartThingsSwitchRequest request) {
        String value = Boolean.TRUE.equals(request.getOn()) ? "on" : "off";
        return execute(userId, deviceId, "SWITCH", List.of(command("main", "switch", value)));
    }

    @Transactional
    public SmartThingsCommandResponse setColor(Long userId, Long deviceId, SmartThingsColorRequest request) {
        return execute(userId, deviceId, "COLOR", List.of(command(
                "main",
                "colorControl",
                "setColor",
                List.of(Map.of("hue", request.getHue(), "saturation", request.getSaturation())))));
    }

    @Transactional
    public SmartThingsCommandResponse setColorTemperature(Long userId, Long deviceId,
                                                          SmartThingsColorTemperatureRequest request) {
        return execute(userId, deviceId, "COLOR_TEMPERATURE", List.of(command(
                "main",
                "colorTemperature",
                "setColorTemperature",
                List.of(request.getTemperatureKelvin()))));
    }

    @Transactional
    public SmartThingsCommandResponse setCoolingSetpoint(Long userId, Long deviceId,
                                                         SmartThingsThermostatSetpointRequest request) {
        return execute(userId, deviceId, "THERMOSTAT_COOLING_SETPOINT", List.of(command(
                "main",
                "thermostatCoolingSetpoint",
                "setCoolingSetpoint",
                List.of(request.getSetpoint()))));
    }

    @Transactional
    public SmartThingsCommandResponse setHeatingSetpoint(Long userId, Long deviceId,
                                                         SmartThingsThermostatSetpointRequest request) {
        return execute(userId, deviceId, "THERMOSTAT_HEATING_SETPOINT", List.of(command(
                "main",
                "thermostatHeatingSetpoint",
                "setHeatingSetpoint",
                List.of(request.getSetpoint()))));
    }

    @Transactional
    public SmartThingsCommandResponse setThermostatMode(Long userId, Long deviceId,
                                                        SmartThingsThermostatModeRequest request) {
        return execute(userId, deviceId, "THERMOSTAT_MODE", List.of(command(
                "main",
                "thermostatMode",
                request.getMode().getCommand())));
    }

    private SmartThingsCommandResponse execute(Long userId, Long deviceId, String commandType,
                                               List<Map<String, Object>> commands) {
        SmartThingsConnection connection = getRequiredConnection(userId);
        SmartThingsDevice device = getRequiredDevice(userId, deviceId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BbaekkomException(ErrorCode.USER_NOT_FOUND));
        String payload = toJson(Map.of("commands", commands));
        int statusCode;
        try {
            statusCode = smartThingsClient.executeCommand(
                    validAccessToken(connection),
                    device.getExternalDeviceId(),
                    commands);
        } catch (BbaekkomException e) {
            SmartThingsCommandLog failed = commandLogRepository.save(SmartThingsCommandLog.create(
                    user, device, commandType, payload, false, null, e.getMessage()));
            throw e;
        }
        boolean success = statusCode >= 200 && statusCode < 300;
        SmartThingsCommandLog log = commandLogRepository.save(SmartThingsCommandLog.create(
                user,
                device,
                commandType,
                payload,
                success,
                statusCode,
                success ? null : "SmartThings command was not accepted."));
        if (!success) {
            throw new BbaekkomException(ErrorCode.SMARTTHINGS_API_REQUEST_FAILED);
        }
        return SmartThingsCommandResponse.builder()
                .commandLogId(log.getId())
                .deviceId(device.getId())
                .commandType(commandType)
                .accepted(true)
                .build();
    }

    private void syncDevicesInternal(SmartThingsConnection connection, String accessToken) {
        SmartThingsClient.DeviceListResponse response = smartThingsClient.getDevices(accessToken);
        Set<String> activeExternalIds = new HashSet<>();
        for (DeviceResponse deviceResponse : response.items()) {
            String capabilities = toJson(deviceResponse.components());
            String deviceType = resolveDeviceType(capabilities);
            SmartThingsDevice device = deviceRepository
                    .findByConnectionAndExternalDeviceId(connection, deviceResponse.deviceId())
                    .orElseGet(() -> SmartThingsDevice.create(
                            connection,
                            deviceResponse.deviceId(),
                            labelOf(deviceResponse),
                            deviceResponse.roomName(),
                            deviceType,
                            capabilities));
            device.update(labelOf(deviceResponse), deviceResponse.roomName(), deviceType, capabilities);
            deviceRepository.save(device);
            activeExternalIds.add(deviceResponse.deviceId());
        }
        for (SmartThingsDevice device : deviceRepository.findAllByConnection(connection)) {
            if (!activeExternalIds.contains(device.getExternalDeviceId())) {
                device.deactivate();
            }
        }
    }

    private String validAccessToken(SmartThingsConnection connection) {
        if (connection.getAccessTokenExpiresAt() == null
                || connection.getAccessTokenExpiresAt().isAfter(LocalDateTime.now().plusMinutes(1))) {
            return cryptoService.decrypt(connection.getAccessTokenEncrypted());
        }
        String refreshToken = cryptoService.decrypt(connection.getRefreshTokenEncrypted());
        if (refreshToken == null) {
            throw new BbaekkomException(ErrorCode.SMARTTHINGS_NOT_CONNECTED);
        }
        SmartThingsClient.TokenResponse token = smartThingsClient.refresh(refreshToken);
        connection.updateTokens(
                cryptoService.encrypt(token.access_token()),
                cryptoService.encrypt(token.refresh_token()),
                token.scope(),
                expiresAt(token.expires_in()));
        return token.access_token();
    }

    private SmartThingsConnection getRequiredConnection(Long userId) {
        return connectionRepository.findByUserId(userId)
                .orElseThrow(() -> new BbaekkomException(ErrorCode.SMARTTHINGS_NOT_CONNECTED));
    }

    private SmartThingsDevice getRequiredDevice(Long userId, Long deviceId) {
        return deviceRepository.findByIdAndConnectionUserIdAndIsActiveTrue(deviceId, userId)
                .orElseThrow(() -> new BbaekkomException(ErrorCode.SMARTTHINGS_DEVICE_NOT_FOUND));
    }

    private Map<String, Object> command(String component, String capability, String command) {
        return command(component, capability, command, List.of());
    }

    private Map<String, Object> command(String component, String capability, String command, List<?> arguments) {
        return Map.of(
                "component", component,
                "capability", capability,
                "command", command,
                "arguments", arguments);
    }

    private String labelOf(DeviceResponse deviceResponse) {
        return deviceResponse.label() != null ? deviceResponse.label() : deviceResponse.name();
    }

    private String resolveDeviceType(String capabilities) {
        if (capabilities.contains("thermostat")) {
            return "THERMOSTAT";
        }
        if (capabilities.contains("switch")) {
            return "LIGHT";
        }
        return "OTHER";
    }

    private LocalDateTime expiresAt(Integer expiresIn) {
        if (expiresIn == null) {
            return null;
        }
        return LocalDateTime.now().plusSeconds(expiresIn);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BbaekkomException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    private void requireConfig() {
        if (properties.getClientId() == null || properties.getClientSecret() == null
                || properties.getRedirectUri() == null || properties.getTokenSecret() == null) {
            throw new BbaekkomException(ErrorCode.SMARTTHINGS_CONFIG_MISSING);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
