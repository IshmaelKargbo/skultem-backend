package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.model.StudentLedgerEntry.Direction;
import com.moriba.skultem.domain.model.StudentLedgerEntry.TransactionType;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository.LedgerSum;

class StudentLedgerReportUseCaseTest {

    // One summed database row standing for a single entry.
    private static LedgerSum entry(String student, TransactionType type, Direction direction, long amount) {
        BigDecimal value = BigDecimal.valueOf(amount);
        return direction == Direction.DEBIT
                ? new LedgerSum(student, type, value, BigDecimal.ZERO, 1)
                : new LedgerSum(student, type, BigDecimal.ZERO, value, 1);
    }

    @Test
    void theTotalsSplitByWhatTheEntriesAre() {
        var r = StudentLedgerReportUseCase.totals(List.of(
                entry("a", TransactionType.FEE_ASSINMENT, Direction.DEBIT, 1000),
                entry("a", TransactionType.DISCOUNT, Direction.CREDIT, 100),
                entry("a", TransactionType.PAYMENT, Direction.CREDIT, 600),
                entry("b", TransactionType.FEE_ASSINMENT, Direction.DEBIT, 500),
                entry("b", TransactionType.PAYMENT, Direction.CREDIT, 500)));

        assertThat(r.feesCharged()).isEqualByComparingTo("1500");
        assertThat(r.discounts()).isEqualByComparingTo("100");
        assertThat(r.payments()).isEqualByComparingTo("1100");
        assertThat(r.netBalance()).isEqualByComparingTo("300");
        assertThat(r.entries()).isEqualTo(5);
        assertThat(r.students()).isEqualTo(2);
    }

    @Test
    void groupedRowsCountEveryEntryInThem() {
        // Three payments by the same student come back from the database as one row.
        var r = StudentLedgerReportUseCase.totals(List.of(
                new LedgerSum("a", TransactionType.FEE_ASSINMENT, BigDecimal.valueOf(900), BigDecimal.ZERO, 1),
                new LedgerSum("a", TransactionType.PAYMENT, BigDecimal.ZERO, BigDecimal.valueOf(600), 3)));

        assertThat(r.payments()).isEqualByComparingTo("600");
        assertThat(r.netBalance()).isEqualByComparingTo("300");
        assertThat(r.entries()).isEqualTo(4);
        assertThat(r.students()).isEqualTo(1);
    }
}
