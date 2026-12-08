package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * The Transactions page's totals, for the same year and filters as its list, by what the entries are rather than
 * raw debit/credit (the ledger also records fee charges and reversals, which aren't cash):
 * moneyIn - fee payments and material sales, less refunds and reversed payments; moneyOut - expenses and payroll,
 * less corrections; feesCharged - fees put on students' accounts; reversed - payments taken back as mistakes
 * (ReversePaymentUseCase posts each as an ADJUSTMENT); adjustments - anything else (net).
 */
public record TransactionSummaryDTO(
        BigDecimal moneyIn,
        BigDecimal moneyOut,
        BigDecimal net,
        BigDecimal feesCharged,
        BigDecimal reversed,
        BigDecimal adjustments,
        long count,
        List<TypeRow> byType) {

    // One transaction type: what came in (credit) and went out (debit) under it.
    public record TypeRow(String type, BigDecimal credit, BigDecimal debit, long count) {
    }
}
