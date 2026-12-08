package com.moriba.skultem.application.dto;

import java.math.BigDecimal;

/**
 * A school's platform fee for one academic year (and the same filters as the entries list): what was charged to
 * its students, what they've paid, and what's left. outstanding is each student's own balance added up, so one
 * student paying extra never hides what another still owes. The platform fee is Skultem's, collected by the school
 * on its behalf, and is kept out of the school's own student ledger.
 */
public record PlatformFeeReportDTO(
        BigDecimal expected,
        BigDecimal collected,
        BigDecimal outstanding,
        BigDecimal discounts,
        double collectionRate,
        long students,
        long studentsOwing,
        long studentsPaid) {
}
