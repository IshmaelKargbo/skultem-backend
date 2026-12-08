package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.model.StudentLedgerEntry.Direction;
import com.moriba.skultem.domain.model.StudentLedgerEntry.TransactionType;

class PlatformFeeReportUseCaseTest {

    private static StudentLedgerEntry entry(String student, TransactionType type, Direction direction, String amount) {
        return StudentLedgerEntry.create("e", "s", "y", student, "t", type, direction, new BigDecimal(amount), "r",
                "x", Instant.now(), BigDecimal.ZERO);
    }

    @Test
    void oneStudentPayingExtraNeverHidesWhatAnotherOwes() {
        var r = PlatformFeeReportUseCase.totals(List.of(
                entry("a", TransactionType.FEE_ASSINMENT, Direction.DEBIT, "20.50"),
                entry("a", TransactionType.PAYMENT, Direction.CREDIT, "41.00"), // paid twice over
                entry("b", TransactionType.FEE_ASSINMENT, Direction.DEBIT, "20.50"),
                entry("c", TransactionType.FEE_ASSINMENT, Direction.DEBIT, "20.50"),
                entry("c", TransactionType.PAYMENT, Direction.CREDIT, "10.00")));

        assertThat(r.expected()).isEqualByComparingTo("61.50");
        assertThat(r.collected()).isEqualByComparingTo("51.00");
        // b's 20.50 and c's 10.50 - not 61.50 - 51.00 = 10.50.
        assertThat(r.outstanding()).isEqualByComparingTo("31.00");
        assertThat(r.studentsOwing()).isEqualTo(2);
        assertThat(r.studentsPaid()).isEqualTo(1);
        assertThat(r.students()).isEqualTo(3);
    }
}
