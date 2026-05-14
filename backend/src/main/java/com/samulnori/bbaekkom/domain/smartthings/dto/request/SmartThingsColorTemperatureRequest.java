package com.samulnori.bbaekkom.domain.smartthings.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class SmartThingsColorTemperatureRequest {

    @NotNull
    @Min(1)
    @Max(30000)
    private Integer temperatureKelvin;
}
