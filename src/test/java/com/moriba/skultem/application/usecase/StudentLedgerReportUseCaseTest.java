package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.model.StudentLedgerEntry.Direction;
import com.moriba.skultem.domain.model.StudentLedgerEntry.TransactionType;

class StudentLedgerReportUseCaseTest {

    private static StudentLedgerEntry entry(String student, TransactionType type, Direction direction, long amount) {
        return StudentLedgerEntry.create("e", "s", "y", student, "t", type, direction, BigDecimal.valueOf(amount), "r",
                "x", Instant.now(), BigDecimal.ZERO);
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
}
