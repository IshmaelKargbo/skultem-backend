package com.moriba.skultem.domain.repository;

import java.time.Instant;

import com.moriba.skultem.domain.model.Payment;

// The permanent record of a payment that was reversed (see ReversePaymentUseCase).
public interface PaymentReversalRepository {

    void record(Payment payment, String reason, String reversedByUserId, Instant reversedAt);

    // Reversals, newest first, narrowed by whichever are given: when they were reversed [from, to), the year /
    // term of the fee they paid, one student, or only these students (studentIds null = everyone).
    java.util.List<com.moriba.skultem.application.dto.PaymentReversalRowDTO> find(String schoolId, Instant from,
            Instant to, String academicYearId, String termId, String studentId, java.util.Collection<String> studentIds);
}
