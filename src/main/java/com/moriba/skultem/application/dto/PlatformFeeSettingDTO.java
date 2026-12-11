package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

// installmentMode: BY_TERM (default, one part per term) or FULL; termShares: percent per term, empty = equal parts.
// firstTermExempt: the first term of the school's current academic year is waived (students pay the rest).
public record PlatformFeeSettingDTO(String schoolId, BigDecimal amount, Instant updatedAt, String installmentMode,
        java.util.List<Integer> termShares, boolean firstTermExempt) {

    public static PlatformFeeSettingDTO of(String schoolId, com.moriba.skultem.domain.model.PlatformFeeSetting s) {
        return of(schoolId, s, null);
    }

    // currentYearId: the school's active academic year - a waiver for any other year no longer applies.
    public static PlatformFeeSettingDTO of(String schoolId, com.moriba.skultem.domain.model.PlatformFeeSetting s,
            String currentYearId) {
        if (s == null) {
            return new PlatformFeeSettingDTO(schoolId, null, null, "BY_TERM", java.util.List.of(), false);
        }
        return new PlatformFeeSettingDTO(schoolId, s.getAmount(), s.getUpdatedAt(), s.getInstallmentMode().name(),
                s.getTermShares(), s.isFirstTermExempt(currentYearId));
    }
}
