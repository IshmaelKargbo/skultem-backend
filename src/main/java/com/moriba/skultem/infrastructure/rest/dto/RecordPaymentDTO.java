package com.moriba.skultem.infrastructure.rest.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record RecordPaymentDTO(

        @NotBlank(message = "Student is required")
        String studentId,

        @NotEmpty(message = "At least one payment item is required")
        @Valid
        List<PaymentItemDTO> allocations,

        @NotBlank(message = "Payment method is required")
        @Pattern(
            regexp = "CASH|BANK|MOBILE_MONEY",
            message = "Payment method must be one of: CASH, BANK, MOBILE_MONEY"
        )
        String method,

        String referenceNo,

        String note
) {

    /** The fee ids alone - what the controller's section check reads, without a SpEL projection. */
    public List<String> feeIds() {
        return allocations == null ? List.of() : allocations.stream().map(PaymentItemDTO::feeId).toList();
    }

    public record PaymentItemDTO(

            @NotBlank(message = "Fee is required")
            String feeId,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
            @Digits(integer = 12, fraction = 2, message = "Invalid money format")
            BigDecimal amount
    ) {
    }
}