package com.smartclinic.billing.dto;

import com.smartclinic.billing.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PaymentRequest(@NotNull PaymentMethod method, @NotNull BigDecimal amount) {
}
