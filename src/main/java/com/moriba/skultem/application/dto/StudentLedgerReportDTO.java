package com.moriba.skultem.application.dto;

import java.math.BigDecimal;

/**
 * The student ledger's totals for the school's own fees, for the same year and filters as the list (the platform
 * fee is reported separately - see PlatformFeeReportDTO). totalDebit = fees charged (+ refunds); totalCredit =
 * payments and discounts; netBalance = what the ledger still has owed. The rest break those down by entry type.
 */
public record StudentLedgerReportDTO(
        BigDecimal totalDebit,
        BigDecimal totalCredit,
        BigDecimal netBalance,
        BigDecimal feesCharged,
        BigDecimal discounts,
        BigDecimal payments,
        BigDecimal refunds,
        BigDecimal adjustments,
        long entries,
        long students) {
}
