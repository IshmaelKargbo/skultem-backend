package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import com.moriba.skultem.application.dto.SchoolFeeRowDTO;
import com.moriba.skultem.application.services.SectionScopeService;
import com.moriba.skultem.domain.model.AcademicYear;
import com.moriba.skultem.domain.repository.TermRepository;
import com.moriba.skultem.domain.service.FeeCollectionCalculator.Status;
import com.moriba.skultem.domain.vo.SectionScope;

class FinancialOverviewUseCaseTest {

    private final ResolveAcademicYearUseCase years = mock(ResolveAcademicYearUseCase.class);
    private final TermRepository terms = mock(TermRepository.class);
    private final LoadSchoolFeeRowsUseCase feeRows = mock(LoadSchoolFeeRowsUseCase.class);
    private final SectionScopeService scope = mock(SectionScopeService.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final FinancialOverviewUseCase useCase = new FinancialOverviewUseCase(years, terms, feeRows, scope, jdbc);

    private static SchoolFeeRowDTO row(String student, String clazz, long expected, long paid) {
        long balance = Math.max(0, expected - paid);
        return new SchoolFeeRowDTO(student, student, "A-" + student, clazz, clazz, "c", "Tuition", "t1", "Term 1",
                BigDecimal.valueOf(expected), BigDecimal.valueOf(paid), BigDecimal.valueOf(balance),
                paid >= expected ? Status.PAID : paid > 0 ? Status.PARTIALLY_PAID : Status.NO_PAYMENT, BigDecimal.ZERO);
    }

    private static Map<String, Object> money(String month, String key, String value, long amount, long n) {
        return key == null ? Map.of("month", month, "amount", BigDecimal.valueOf(amount))
                : Map.of("month", month, key, value, "amount", BigDecimal.valueOf(amount), "n", n);
    }

    @Test
    void incomeLessCostsMonthByMonthWithFeesFromTheFeeRows() {
        var year = AcademicYear.create("y", "s", "2025/2026", LocalDate.of(2025, 9, 1), LocalDate.of(2025, 12, 31));
        when(years.execute("s", null)).thenReturn(year);
        when(scope.current()).thenReturn(SectionScope.all());
        when(feeRows.execute("s", "y", "")).thenReturn(List.of(
                row("a", "JSS 1", 1000, 1000), row("b", "JSS 1", 1000, 400), row("c", "JSS 2", 500, 0)));

        // Fees: one paid in August (before the year starts - it shows in September) and some in October.
        when(jdbc.queryForList(argThat((String sql) -> sql != null && sql.contains("FROM payments")), any(Object[].class)))
                .thenReturn(List.of(money("2025-08", "method", "CASH", 400, 1), money("2025-10", "method", "MOBILE_MONEY", 1000, 1)));
        when(jdbc.queryForList(argThat((String sql) -> sql != null && sql.contains("FROM material_sales")), any(Object[].class)))
                .thenReturn(List.of(money("2025-10", null, null, 100, 0)));
        when(jdbc.queryForList(argThat((String sql) -> sql != null && sql.contains("FROM expenses")), any(Object[].class)))
                .thenReturn(List.of(Map.of("month", "2025-10", "category", "Utilities", "amount", BigDecimal.valueOf(300), "n", 2L)));
        when(jdbc.queryForList(argThat((String sql) -> sql != null && sql.contains("FROM payroll_runs")), any(Object[].class)))
                .thenReturn(List.of(money("2025-11", null, null, 600, 0)));

        var r = useCase.execute("s", null, null);

        var sum = r.summary();
        assertThat(sum.expected()).isEqualByComparingTo("2500");
        assertThat(sum.collected()).isEqualByComparingTo("1400");
        assertThat(sum.outstanding()).isEqualByComparingTo("1100");
        assertThat(sum.collectionRate()).isEqualTo(56.0);
        assertThat(sum.studentsOwing()).isEqualTo(2);
        assertThat(sum.studentsFullyPaid()).isEqualTo(1);
        assertThat(sum.studentsPartlyPaid()).isEqualTo(1);
        assertThat(sum.studentsNotPaid()).isEqualTo(1);
        assertThat(r.byFeeCategory()).extracting(c -> c.categoryName()).containsExactly("Tuition");
        assertThat(sum.totalIncome()).isEqualByComparingTo("1500");
        assertThat(sum.totalCosts()).isEqualByComparingTo("900");
        assertThat(sum.net()).isEqualByComparingTo("600");

        // Most owed first.
        assertThat(r.byClass()).extracting(c -> c.className()).containsExactly("JSS 1", "JSS 2");
        assertThat(r.byClass().get(0).outstanding()).isEqualByComparingTo("600");

        // Sep to Dec, each month once, in order - the August payment folded into September.
        assertThat(r.byMonth()).extracting(m -> m.month()).containsExactly("2025-09", "2025-10", "2025-11", "2025-12");
        assertThat(r.byMonth().get(0).feeIncome()).isEqualByComparingTo("400");
        assertThat(r.byMonth().get(0).label()).isEqualTo("Sep 2025");
        assertThat(r.byMonth().get(1).net()).isEqualByComparingTo("800"); // 1000 + 100 - 300
        assertThat(r.byMonth().get(2).net()).isEqualByComparingTo("-600");
        assertThat(r.paymentMethods()).extracting(m -> m.method()).containsExactly("MOBILE_MONEY", "CASH");
        assertThat(r.expensesByCategory().get(0).count()).isEqualTo(2);
        assertThat(r.costsIncluded()).isTrue();
    }

    @Test
    void sectionLimitedStaffSeeTheirFeesButNotTheSchoolsCosts() {
        var year = AcademicYear.create("y", "s", "2025/2026", LocalDate.of(2025, 9, 1), LocalDate.of(2025, 12, 31));
        when(years.execute(eq("s"), any())).thenReturn(year);
        when(scope.current()).thenReturn(SectionScope.sections(java.util.Set.of(com.moriba.skultem.domain.vo.Level.PRIMARY),
                List.of("sec"), List.of("Primary")));
        when(feeRows.execute(anyString(), anyString(), anyString())).thenReturn(List.of(row("a", "Class 1", 100, 50)));

        var r = useCase.execute("s", null, null);

        assertThat(r.costsIncluded()).isFalse();
        assertThat(r.summary().totalCosts()).isEqualByComparingTo("0");
        assertThat(r.expensesByCategory()).isEmpty();
    }

    @Test
    void termSummaryCountsStudentsByWhatTheyHavePaid() {
        var counts = GenerateFeeTermSummaryUseCase.studentCounts(List.of(
                row("a", "JSS 1", 1000, 1000), row("b", "JSS 1", 1000, 400), row("c", "JSS 1", 500, 0),
                row("a", "JSS 1", 200, 200)));
        assertThat(counts).containsExactly(3, 1, 1, 1);
    }
}
