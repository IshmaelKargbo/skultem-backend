package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * How fees were paid. byDates: the payments received from `from` to `to`; otherwise the payments toward the
 * academic year's (or term's) fees, whenever they were made - the Fees Dashboard's "collected".
 */
public record PaymentMethodSummaryDTO(
        BigDecimal totalCollected,
        List<PaymentMethodAmountDTO> methods,
        int paymentCount,
        int studentCount,
        boolean byDates,
        LocalDate from,
        LocalDate to,
        String academicYearName,
        String termName,
        List<MonthRow> byMonth) {

    // month: "2026-09"; label: "Sep 2026"; amounts by method, in the order of `methods`.
    public record MonthRow(String month, String label, BigDecimal cash, BigDecimal bank, BigDecimal mobileMoney,
            BigDecimal total) {
    }
}
