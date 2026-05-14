package com.samulnori.bbaekkom.domain.smartthings.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class SmartThingsThermostatSetpointRequest {

    @NotNull
    @DecimalMin("-460.0")
    @DecimalMax("10000.0")
    private Double setpoint;
}
