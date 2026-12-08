package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.model.StudentLedgerEntry.Direction;
import com.moriba.skultem.domain.model.StudentLedgerEntry.TransactionType;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository.LedgerSum;

class PlatformFeeReportUseCaseTest {

    // One summed database row standing for a single entry.
    private static LedgerSum entry(String student, TransactionType type, Direction direction, String amount) {
        BigDecimal value = new BigDecimal(amount);
        return direction == Direction.DEBIT
                ? new LedgerSum(student, type, value, BigDecimal.ZERO, 1)
                : new LedgerSum(student, type, BigDecimal.ZERO, value, 1);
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
