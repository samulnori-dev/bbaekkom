package com.samulnori.bbaekkom.domain.smartthings.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class SmartThingsSwitchRequest {

    @NotNull
    private Boolean on;
}
