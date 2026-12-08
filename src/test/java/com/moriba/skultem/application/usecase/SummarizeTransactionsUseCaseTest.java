package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class SummarizeTransactionsUseCaseTest {

    private static Map<String, Object> row(String type, String direction, long amount, long n) {
        return Map.of("transaction_type", type, "direction", direction, "amount", BigDecimal.valueOf(amount), "n", n);
    }

    @Test
    void feeChargesAndReversalsAreNotCountedAsMoneyOut() {
        var s = SummarizeTransactionsUseCase.summarize(List.of(
                row("PAYMENT", "CREDIT", 192_920, 264),
                row("ADJUSTMENT", "DEBIT", 1_200, 2), // two reversed payments
                row("FEE_ASSIGNMENT", "DEBIT", 50_000, 40),
                row("EXPENSE", "DEBIT", 3_000, 3),
                row("PAYROLL", "DEBIT", 10_000, 1),
                row("PAYROLL", "CREDIT", 500, 1), // a payroll correction
                row("SALE", "CREDIT", 800, 4)));

        // 192,920 recorded - 1,200 reversed + 800 sales: the 191,720 of fees really received, plus the sales.
        assertThat(s.moneyIn()).isEqualByComparingTo("192520");
        assertThat(s.reversed()).isEqualByComparingTo("1200");
        assertThat(s.moneyOut()).isEqualByComparingTo("12500");
        assertThat(s.net()).isEqualByComparingTo("180020");
        assertThat(s.feesCharged()).isEqualByComparingTo("50000");
        assertThat(s.adjustments()).isEqualByComparingTo("0");
        assertThat(s.count()).isEqualTo(315);
        assertThat(s.byType()).hasSize(6);
    }
}
