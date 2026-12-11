package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.model.AcademicYear;
import com.moriba.skultem.domain.model.FeeCategory;
import com.moriba.skultem.domain.model.FeeStructure;
import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.model.StudentLedgerEntry.Direction;
import com.moriba.skultem.domain.model.StudentLedgerEntry.TransactionType;
import com.moriba.skultem.domain.model.Term;
import com.moriba.skultem.domain.repository.EnrollmentRepository;
import com.moriba.skultem.domain.repository.FeeChargePurgeRepository;
import com.moriba.skultem.domain.repository.FeeChargePurgeRepository.Charge;
import com.moriba.skultem.domain.repository.FeeDiscountRepository;
import com.moriba.skultem.domain.repository.StudentFeeRepository;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository;

class ReconcileFeeChargesUseCaseTest {

    private final FeeChargePurgeRepository chargeRepo = mock(FeeChargePurgeRepository.class);
    private final EnrollmentRepository enrollmentRepo = mock(EnrollmentRepository.class);
    private final StudentLedgerEntryRepository ledgerRepo = mock(StudentLedgerEntryRepository.class);
    private final RecomputeStudentLedgerBalancesUseCase recompute = mock(RecomputeStudentLedgerBalancesUseCase.class);
    private final ReconcileFeeChargesUseCase useCase = new ReconcileFeeChargesUseCase(chargeRepo, enrollmentRepo,
            mock(StudentFeeRepository.class), mock(FeeDiscountRepository.class), ledgerRepo,
            mock(CreateStudentLedgerUsercase.class), recompute);

    private FeeStructure feeMovedToTermTwo(boolean system) {
        var term = mock(Term.class);
        when(term.getId()).thenReturn("t2");
        when(term.getName()).thenReturn("Second Term");
        var year = mock(AcademicYear.class);
        when(year.getId()).thenReturn("y");
        var fee = mock(FeeStructure.class);
        when(fee.getSchoolId()).thenReturn("s");
        when(fee.getId()).thenReturn("fee1");
        when(fee.getAmount()).thenReturn(new BigDecimal("500"));
        when(fee.isSystem()).thenReturn(system);
        when(fee.getTerm()).thenReturn(term);
        when(fee.getAcademicYear()).thenReturn(year);
        when(fee.getCategory()).thenReturn(FeeCategory.create("c", "s", "Tuition", null));
        return fee;
    }

    private static StudentLedgerEntry entry(String id, TransactionType type, Direction direction, String amount,
            String ref) {
        return StudentLedgerEntry.create(id, "s", "y", "st1", "t1", type, direction, new BigDecimal(amount), ref,
                "First Term " + type, Instant.now(), BigDecimal.ZERO);
    }

    private void run(boolean system) {
        var fee = feeMovedToTermTwo(system);
        var charge = entry("l1", TransactionType.FEE_ASSINMENT, Direction.DEBIT, "500", "fee1");
        var paid = entry("l2", TransactionType.PAYMENT, Direction.CREDIT, "200", "p1");
        var otherFeePaid = entry("l3", TransactionType.PAYMENT, Direction.CREDIT, "50", "p9");
        when(chargeRepo.charges("s", "fee1")).thenReturn(List.of(new Charge("st1", "e1", new BigDecimal("200"))));
        when(chargeRepo.paymentIds("s", "fee1")).thenReturn(List.of("p1"));
        when(ledgerRepo.findAllByStudentIdAndSchoolIdOrderByPaidAtAscCreatedAtAsc("st1", "s"))
                .thenReturn(List.of(charge, paid, otherFeePaid));

        useCase.execute(fee, false);

        assertThat(charge.getTermId()).isEqualTo("t2");
        assertThat(paid.getTermId()).isEqualTo("t2");
        assertThat(paid.getAmount()).isEqualByComparingTo("200");
        assertThat(otherFeePaid.getTermId()).isEqualTo("t1");
        verify(recompute).recomputeForStudent("st1", "s");
    }

    @Test
    void aSchoolFeeMovedToAnotherTermTakesItsPaymentsWithIt() {
        run(false);
    }

    @Test
    void thePlatformFeeMovedToTermTwoTakesItsPaymentsWithIt() {
        run(true);
    }
}
