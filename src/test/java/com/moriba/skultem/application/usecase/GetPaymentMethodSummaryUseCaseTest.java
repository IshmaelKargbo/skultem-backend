package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.moriba.skultem.application.services.SectionStudentScope;
import com.moriba.skultem.domain.model.AcademicYear;
import com.moriba.skultem.domain.model.Payment;
import com.moriba.skultem.domain.model.Student;
import com.moriba.skultem.domain.repository.PaymentRepository;
import com.moriba.skultem.domain.repository.TermRepository;
import com.moriba.skultem.domain.shared.SchoolTimeZone;

class GetPaymentMethodSummaryUseCaseTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final ResolveAcademicYearUseCase years = mock(ResolveAcademicYearUseCase.class);
    private final GetPaymentMethodSummaryUseCase useCase = new GetPaymentMethodSummaryUseCase(payments,
            mock(SectionStudentScope.class), years, mock(TermRepository.class));

    private Payment payment(String student, long amount, Payment.PaymentMethod method, LocalDate day) {
        var s = mock(Student.class);
        when(s.getId()).thenReturn(student);
        return Payment.create("s", s, null, BigDecimal.valueOf(amount), method, "R", null, null,
                day.atTime(9, 0).atZone(SchoolTimeZone.ZONE).toInstant(), null);
    }

    @Test
    void theYearsFeePaymentsByMethodAndMonth() {
        when(years.execute("s", null)).thenReturn(
                AcademicYear.create("y", "s", "2026/2027", LocalDate.of(2026, 9, 1), LocalDate.of(2027, 7, 31)));
        var list = List.of(
                payment("a", 600, Payment.PaymentMethod.CASH, LocalDate.of(2026, 8, 28)), // paid early, still counts
                payment("a", 200, Payment.PaymentMethod.MOBILE_MONEY, LocalDate.of(2026, 10, 2)),
                payment("b", 200, Payment.PaymentMethod.MOBILE_MONEY, LocalDate.of(2026, 10, 9)));
        when(payments.searchSchoolPayments(eq("s"), isNull(), isNull(), eq("y"), isNull(), any(), any(), any(), any(),
                any(), any(), any(), any())).thenReturn(new PageImpl<>(list));

        var r = useCase.execute("s", null, null, null, null);

        assertThat(r.byDates()).isFalse();
        assertThat(r.academicYearName()).isEqualTo("2026/2027");
        assertThat(r.totalCollected()).isEqualByComparingTo("1000");
        assertThat(r.paymentCount()).isEqualTo(3);
        assertThat(r.studentCount()).isEqualTo(2);
        assertThat(r.methods().get(0).method()).isEqualTo("CASH");
        assertThat(r.methods().get(0).percentage()).isEqualTo(60.0);
        assertThat(r.byMonth()).extracting(m -> m.label()).containsExactly("Aug 2026", "Oct 2026");
        assertThat(r.byMonth().get(1).mobileMoney()).isEqualByComparingTo("400");
    }
}
