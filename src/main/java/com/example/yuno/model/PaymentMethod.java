package com.example.yuno.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PaymentMethod {
    CREDIT_CARD,
    PIX,
    BOLETO;

    @JsonCreator
    public static PaymentMethod fromJson(String value) {
        return PaymentMethod.valueOf(value.trim().toUpperCase().replace('-', '_'));
    }

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}
