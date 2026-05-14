package com.samulnori.bbaekkom.domain.smartthings.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class SmartThingsColorRequest {

    @NotNull
    @Min(0)
    @Max(100)
    private Double hue;

    @NotNull
    @Min(0)
    @Max(100)
    private Double saturation;
}
