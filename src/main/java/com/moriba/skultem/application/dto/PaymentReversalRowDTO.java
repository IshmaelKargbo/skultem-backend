package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

// A payment that was reversed (recorded by mistake): what it was, and who reversed it, when and why. The
// payment itself is gone from every balance and report; this is its permanent record (payment_reversals).
public record PaymentReversalRowDTO(
        String paymentId,
        String receiptNo,
        String studentId,
        String studentName,
        String feeName,
        String termName,
        BigDecimal amount,
        String method,
        Instant paidAt,
        String recordedBy,
        String reason,
        String reversedBy,
        Instant reversedAt) {
}
