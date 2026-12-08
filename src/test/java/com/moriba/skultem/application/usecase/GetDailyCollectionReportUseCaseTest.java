package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.moriba.skultem.application.services.SectionStudentScope;
import com.moriba.skultem.domain.model.FeeCategory;
import com.moriba.skultem.domain.model.FeeStructure;
import com.moriba.skultem.domain.model.Payment;
import com.moriba.skultem.domain.model.Student;
import com.moriba.skultem.domain.model.User;
import com.moriba.skultem.domain.repository.PaymentRepository;
import com.moriba.skultem.domain.repository.UserRepository;
import com.moriba.skultem.domain.shared.SchoolTimeZone;

class GetDailyCollectionReportUseCaseTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SectionStudentScope scope = mock(SectionStudentScope.class);
    private final GetDailyCollectionReportUseCase useCase = new GetDailyCollectionReportUseCase(payments, users, scope);

    private Payment payment(String student, String fee, long amount, Payment.PaymentMethod method, LocalDate day,
            String by) {
        var s = mock(Student.class);
        when(s.getId()).thenReturn(student);
        var category = mock(FeeCategory.class);
        when(category.getId()).thenReturn(fee);
        when(category.getName()).thenReturn(fee.equals("t") ? "Tuition" : "Uniform");
        var f = mock(FeeStructure.class);
        when(f.getCategory()).thenReturn(category);
        return Payment.create("s", s, f, BigDecimal.valueOf(amount), method, "R", null, null,
                day.atTime(10, 0).atZone(SchoolTimeZone.ZONE).toInstant(), by);
    }

    @Test
    void everyBreakdownAddsUpToTheSameTotal() {
        LocalDate mon = LocalDate.of(2026, 11, 23), tue = mon.plusDays(1);
        var list = List.of(
                payment("a", "t", 500, Payment.PaymentMethod.CASH, mon, "u1"),
                payment("a", "u", 100, Payment.PaymentMethod.CASH, mon, "u1"),
                payment("b", "t", 400, Payment.PaymentMethod.MOBILE_MONEY, tue, "u2"));
        when(payments.searchSchoolPayments(eq("s"), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any())).thenReturn(new PageImpl<>(list));
        var mary = mock(User.class);
        when(mary.getName()).thenReturn("Mary");
        when(users.findById(anyString())).thenReturn(Optional.empty());
        when(users.findById("u1")).thenReturn(Optional.of(mary));

        var r = useCase.execute("s", tue, mon); // given backwards: still Monday to Tuesday

        assertThat(r.from()).isEqualTo(mon);
        assertThat(r.totalCollected()).isEqualByComparingTo("1000");
        assertThat(r.paymentCount()).isEqualTo(3);
        assertThat(r.studentCount()).isEqualTo(2);
        assertThat(r.byDay()).extracting(g -> g.key()).containsExactly("2026-11-23", "2026-11-24");
        assertThat(r.byDay().get(0).amount()).isEqualByComparingTo("600");
        assertThat(r.byFeeType().get(0).label()).isEqualTo("Tuition");
        assertThat(r.byFeeType().get(0).amount()).isEqualByComparingTo("900");
        assertThat(r.byRecorder()).extracting(g -> g.label()).containsExactly("Mary", "Former staff");
        assertThat(r.byMethod().get(0).method()).isEqualTo("CASH");
        assertThat(r.byMethod().get(0).percentage()).isEqualTo(60.0);
    }
}
