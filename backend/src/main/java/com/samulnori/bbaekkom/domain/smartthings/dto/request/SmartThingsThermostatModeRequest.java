package com.samulnori.bbaekkom.domain.smartthings.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class SmartThingsThermostatModeRequest {

    @NotNull
    private ThermostatMode mode;

    public enum ThermostatMode {
        AUTO("auto"),
        COOL("cool"),
        HEAT("heat"),
        OFF("off"),
        EMERGENCY_HEAT("emergencyHeat");

        private final String command;

        ThermostatMode(String command) {
            this.command = command;
        }

        public String getCommand() {
            return command;
        }
    }
}
