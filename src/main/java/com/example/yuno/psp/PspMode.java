package com.example.yuno.psp;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PspMode {
    HEALTHY,
    DEGRADED,
    DOWN;

    @JsonCreator
    public static PspMode fromJson(String value) {
        return PspMode.valueOf(value.trim().toUpperCase());
    }

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}
