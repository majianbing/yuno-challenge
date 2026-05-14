package com.example.yuno.psp;

import com.example.yuno.model.PaymentMethod;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PspResult;

import java.util.Set;

public interface PspClient {
    String id();

    Set<PaymentMethod> supportedPaymentMethods();

    PspResult authorize(PaymentRequest request);

    PspMode mode();

    void setMode(PspMode mode);

    default boolean supports(PaymentMethod paymentMethod) {
        return supportedPaymentMethods().contains(paymentMethod);
    }
}
