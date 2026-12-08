package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moriba.skultem.application.dto.FinancialOverviewDTO;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.CategoryRow;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.ClassRow;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.FeeCategoryRow;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.MethodRow;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.MonthRow;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.Summary;
import com.moriba.skultem.application.dto.FinancialOverviewDTO.TermRow;
import com.moriba.skultem.application.dto.SchoolFeeRowDTO;
import com.moriba.skultem.application.error.NotFoundException;
import com.moriba.skultem.application.services.SectionScopeService;
import com.moriba.skultem.domain.repository.TermRepository;

import lombok.RequiredArgsConstructor;

/**
 * The financial reports, built from the records themselves rather than the general ledger: the ledger also holds
 * fee charges and reversal adjustments as "money out", which made revenue, expenses and profit wrong. See
 * FinancialOverviewDTO for what each figure means.
 */
@Service
@RequiredArgsConstructor
public class FinancialOverviewUseCase {

    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final ResolveAcademicYearUseCase resolveAcademicYearUseCase;
    private final TermRepository termRepo;
    private final LoadSchoolFeeRowsUseCase feeRowsUseCase;
    private final SectionScopeService sectionScopeService;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public FinancialOverviewDTO execute(String schoolId, String academicYearId, String termId) {
        var year = resolveAcademicYearUseCase.execute(schoolId, academicYearId);
        boolean oneTerm = termId != null && !termId.isBlank();
        var term = oneTerm ? termRepo.findByIdAndAcademicYearIdAndSchoolId(termId, year.getId(), schoolId)
                .orElseThrow(() -> new NotFoundException("Term not found")) : null;
        LocalDate from = term != null ? term.getStartDate() : year.getStartDate();
        LocalDate to = term != null ? term.getEndDate() : year.getEndDate();

        var scope = sectionScopeService.current();
        boolean costsIncluded = scope.wholeSchool();

        // ---- Fees: the same rows as every fee screen ----
        List<SchoolFeeRowDTO> rows = feeRowsUseCase.execute(schoolId, year.getId(), oneTerm ? termId : "");
        BigDecimal expected = BigDecimal.ZERO, collected = BigDecimal.ZERO, outstanding = BigDecimal.ZERO;
        Set<String> students = new HashSet<>(), owing = new HashSet<>();
        Map<String, Acc> byClass = new LinkedHashMap<>();
        Map<String, Acc> byTerm = new LinkedHashMap<>();
        Map<String, Acc> byCategory = new LinkedHashMap<>();
        Map<String, BigDecimal[]> perStudent = new HashMap<>(); // [expected, paid]
        for (var r : rows) {
            expected = expected.add(r.expected());
            collected = collected.add(r.paid());
            outstanding = outstanding.add(r.balance());
            students.add(r.studentId());
            if (r.balance().signum() > 0) owing.add(r.studentId());
            // By class session (class + section + stream), never by label alone.
            byClass.computeIfAbsent(r.classSessionKey(), k -> new Acc(r.className())).add(r);
            byCategory.computeIfAbsent(r.feeCategoryName() == null ? "Other" : r.feeCategoryName(), k -> new Acc(k)).add(r);
            var st = perStudent.computeIfAbsent(r.studentId(), k -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
            st[0] = st[0].add(r.expected());
            st[1] = st[1].add(r.paid());
            if (r.termId() != null) byTerm.computeIfAbsent(r.termId() + "|" + r.termName(), k -> new Acc(r.termName())).add(r);
        }

        List<ClassRow> classRows = byClass.entrySet().stream()
                .map(e -> new ClassRow(e.getValue().label, e.getValue().students.size(), e.getValue().owing.size(),
                        e.getValue().expected, e.getValue().collected, e.getValue().outstanding,
                        rate(e.getValue().collected, e.getValue().expected)))
                .sorted(Comparator.comparing(ClassRow::outstanding).reversed().thenComparing(ClassRow::className))
                .toList();

        List<FeeCategoryRow> categoryRows = byCategory.entrySet().stream()
                .map(e -> new FeeCategoryRow(e.getKey(), e.getValue().expected, e.getValue().collected,
                        e.getValue().outstanding, rate(e.getValue().collected, e.getValue().expected)))
                .sorted(Comparator.comparing(FeeCategoryRow::expected).reversed()).toList();
        long fullyPaid = 0, partlyPaid = 0, notPaid = 0;
        for (var st : perStudent.values()) {
            if (st[1].compareTo(st[0]) >= 0) fullyPaid++;
            else if (st[1].signum() > 0) partlyPaid++;
            else notPaid++;
        }

        // Terms in the year's own order.
        Map<String, Integer> termOrder = new HashMap<>();
        for (var t : termRepo.findByAcademicYearIdAndSchool(year.getId(), schoolId)) {
            termOrder.put(t.getId(), t.getStartDate() == null ? Integer.MAX_VALUE : (int) t.getStartDate().toEpochDay());
        }
        List<TermRow> termRows = byTerm.entrySet().stream().map(e -> {
            String[] key = e.getKey().split("\\|", 2);
            var a = e.getValue();
            return new TermRow(key[0], key.length > 1 ? key[1] : null, a.expected, a.collected, a.outstanding,
                    rate(a.collected, a.expected));
        }).sorted(Comparator.comparingInt(t -> termOrder.getOrDefault(t.termId(), Integer.MAX_VALUE))).toList();

        // ---- Money in and out, month by month ----
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate last = to.isAfter(today) ? today : to;
        Map<String, BigDecimal[]> months = new LinkedHashMap<>(); // [fees, sales, expenses, payroll]
        if (!last.isBefore(from)) {
            for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(last)); m = m.plusMonths(1)) {
                months.put(m.toString(), zeros());
            }
        }

        Map<String, long[]> methodCounts = new LinkedHashMap<>();
        Map<String, BigDecimal> methodAmounts = new LinkedHashMap<>();
        BigDecimal feeIncome = BigDecimal.ZERO;
        for (var r : feePayments(schoolId, year.getId(), oneTerm ? termId : null, scope)) {
            String month = (String) r.get("month");
            BigDecimal amount = (BigDecimal) r.get("amount");
            String method = (String) r.get("method");
            feeIncome = feeIncome.add(amount);
            // A payment dated before the period still counts toward its fees; it shows in the period's first month.
            add(months, notBefore(months, month), 0, amount);
            methodAmounts.merge(method == null ? "OTHER" : method, amount, BigDecimal::add);
            methodCounts.computeIfAbsent(method == null ? "OTHER" : method, k -> new long[1])[0] += ((Number) r.get("n")).longValue();
        }

        BigDecimal salesIncome = BigDecimal.ZERO, expenses = BigDecimal.ZERO, payroll = BigDecimal.ZERO;
        Map<String, BigDecimal> categoryAmounts = new LinkedHashMap<>();
        Map<String, Long> categoryCounts = new HashMap<>();
        if (costsIncluded) {
            Timestamp start = Timestamp.from(from.atStartOfDay(ZoneOffset.UTC).toInstant());
            Timestamp end = Timestamp.from(to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());

            for (var r : jdbc.queryForList("""
                    SELECT to_char(created_at AT TIME ZONE 'UTC', 'YYYY-MM') AS month, SUM(amount_paid) AS amount
                    FROM material_sales
                    WHERE school_id = ? AND status <> 'CANCELLED' AND created_at >= ? AND created_at < ?
                    GROUP BY 1
                    """, schoolId, start, end)) {
                BigDecimal amount = nz((BigDecimal) r.get("amount"));
                salesIncome = salesIncome.add(amount);
                add(months, (String) r.get("month"), 1, amount);
            }

            for (var r : jdbc.queryForList("""
                    SELECT to_char(e.created_at AT TIME ZONE 'UTC', 'YYYY-MM') AS month, c.name AS category,
                           SUM(e.amount) AS amount, COUNT(*) AS n
                    FROM expenses e JOIN expense_categories c ON c.id = e.category_id
                    WHERE e.school_id = ? AND e.created_at >= ? AND e.created_at < ?
                    GROUP BY 1, 2
                    """, schoolId, start, end)) {
                BigDecimal amount = nz((BigDecimal) r.get("amount"));
                expenses = expenses.add(amount);
                add(months, (String) r.get("month"), 2, amount);
                String category = (String) r.get("category");
                categoryAmounts.merge(category, amount, BigDecimal::add);
                categoryCounts.merge(category, ((Number) r.get("n")).longValue(), Long::sum);
            }

            // Net pay (gross less deductions) of each generated run, on its pay date - what CreateExpense-style
            // costs and GeneratePayrollRunUseCase count as paid out.
            for (var r : jdbc.queryForList("""
                    SELECT to_char(r.pay_date, 'YYYY-MM') AS month,
                           SUM(ps.basic_salary + ps.allowances - ps.deductions) AS amount
                    FROM payroll_runs r JOIN payslips ps ON ps.payroll_run_id = r.id AND ps.included
                    WHERE r.school_id = ? AND r.status IN ('GENERATED', 'PUBLISHED') AND r.pay_date BETWEEN ? AND ?
                    GROUP BY 1
                    """, schoolId, Date.valueOf(from), Date.valueOf(to))) {
                BigDecimal amount = nz((BigDecimal) r.get("amount"));
                payroll = payroll.add(amount);
                add(months, (String) r.get("month"), 3, amount);
            }
        }

        List<MonthRow> monthRows = months.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> {
            BigDecimal[] v = e.getValue();
            return new MonthRow(e.getKey(), YearMonth.parse(e.getKey()).format(MONTH_LABEL), v[0], v[1], v[2], v[3],
                    v[0].add(v[1]).subtract(v[2]).subtract(v[3]));
        }).toList();

        List<CategoryRow> categories = categoryAmounts.entrySet().stream()
                .map(e -> new CategoryRow(e.getKey(), e.getValue(), categoryCounts.getOrDefault(e.getKey(), 0L)))
                .sorted(Comparator.comparing(CategoryRow::amount).reversed()).toList();
        List<MethodRow> methods = methodAmounts.entrySet().stream()
                .map(e -> new MethodRow(e.getKey(), e.getValue(), methodCounts.get(e.getKey())[0]))
                .sorted(Comparator.comparing(MethodRow::amount).reversed()).toList();

        BigDecimal totalIncome = feeIncome.add(salesIncome);
        BigDecimal totalCosts = expenses.add(payroll);
        var summary = new Summary(expected, collected, outstanding, rate(collected, expected), students.size(),
                owing.size(), fullyPaid, partlyPaid, notPaid, feeIncome, salesIncome, totalIncome, expenses, payroll, totalCosts,
                totalIncome.subtract(totalCosts));

        return new FinancialOverviewDTO(year.getId(), year.getName(), term != null ? term.getId() : null,
                term != null ? term.getName() : null, from, to, costsIncluded, summary, classRows, categoryRows, termRows, monthRows,
                categories, methods);
    }

    // School-fee payments for the year's (or term's) fees, by month and method. For section-limited staff, only
    // students enrolled that year in a class of their sections.
    private List<Map<String, Object>> feePayments(String schoolId, String yearId, String termId,
            com.moriba.skultem.domain.vo.SectionScope scope) {
        StringBuilder sql = new StringBuilder("""
                SELECT to_char(p.paid_at AT TIME ZONE 'UTC', 'YYYY-MM') AS month, p.method AS method,
                       SUM(p.amount) AS amount, COUNT(*) AS n
                FROM payments p JOIN fee_structures f ON f.id = p.fee_id
                WHERE p.school_id = ? AND NOT f.system AND f.academic_year_id = ?
                """);
        List<Object> args = new ArrayList<>(List.of(schoolId, yearId));
        if (termId != null) {
            sql.append(" AND f.term_id = ?");
            args.add(termId);
        }
        if (!scope.wholeSchool()) {
            var levels = scope.queryLevels().stream().map(Enum::name).toList();
            if (levels.isEmpty()) return List.of();
            sql.append(" AND EXISTS (SELECT 1 FROM enrollments e JOIN classes c ON c.id = e.class_id"
                    + " WHERE e.student_id = p.student_id AND e.academic_year_id = f.academic_year_id AND c.level IN (")
                    .append(String.join(",", levels.stream().map(l -> "?").toList())).append("))");
            args.addAll(levels);
        }
        sql.append(" GROUP BY 1, 2");
        return jdbc.queryForList(sql.toString(), args.toArray());
    }

    private static final class Acc {
        final String label;
        BigDecimal expected = BigDecimal.ZERO, collected = BigDecimal.ZERO, outstanding = BigDecimal.ZERO;
        final Set<String> students = new HashSet<>(), owing = new HashSet<>();

        Acc(String label) {
            this.label = label;
        }

        void add(SchoolFeeRowDTO r) {
            expected = expected.add(r.expected());
            collected = collected.add(r.paid());
            outstanding = outstanding.add(r.balance());
            students.add(r.studentId());
            if (r.balance().signum() > 0) owing.add(r.studentId());
        }
    }

    static double rate(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() <= 0) return 0;
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(100)).doubleValue();
    }

    // The period's first month for a month before it (a fee paid early); else the month itself.
    private static String notBefore(Map<String, BigDecimal[]> months, String month) {
        if (month == null || months.isEmpty()) return month;
        String first = months.keySet().iterator().next();
        return month.compareTo(first) < 0 ? first : month;
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO };
    }

    private static void add(Map<String, BigDecimal[]> months, String month, int i, BigDecimal amount) {
        months.computeIfAbsent(month, k -> zeros())[i] = months.get(month)[i].add(amount);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
