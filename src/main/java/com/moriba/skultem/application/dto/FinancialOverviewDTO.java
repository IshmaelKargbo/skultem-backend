package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The Reports section (financial reports) for one academic year, or one term of it: what the school expected,
 * collected and is still owed in fees (the same rules as every fee screen - school fees only, net of discounts,
 * see LoadSchoolFeeRowsUseCase), the money that came in and went out each month, and where it went.
 *
 * Income is school-fee payments (reversed payments are gone from the record) plus money collected on material
 * sales; costs are recorded expenses plus the net pay of generated payroll runs. Fee figures belong to the fees of
 * the chosen year/term; the dated figures (sales, expenses, payroll) fall between from and to.
 *
 * costsIncluded is false for staff limited to some sections: they see their sections' fees, and the school-wide
 * money (expenses, payroll, sales, profit) is left out rather than shown against fees it doesn't match.
 */
public record FinancialOverviewDTO(
        String academicYearId,
        String academicYearName,
        String termId,
        String termName,
        LocalDate from,
        LocalDate to,
        boolean costsIncluded,
        Summary summary,
        List<ClassRow> byClass,
        List<FeeCategoryRow> byFeeCategory,
        List<TermRow> byTerm,
        List<MonthRow> byMonth,
        List<CategoryRow> expensesByCategory,
        List<MethodRow> paymentMethods) {

    public record Summary(
            BigDecimal expected,
            BigDecimal collected,
            BigDecimal outstanding,
            double collectionRate,
            long students,
            long studentsOwing,
            // Each student's fees together: all paid, some paid, nothing paid yet.
            long studentsFullyPaid,
            long studentsPartlyPaid,
            long studentsNotPaid,
            BigDecimal feeIncome,
            BigDecimal salesIncome,
            BigDecimal totalIncome,
            BigDecimal expenses,
            BigDecimal payroll,
            BigDecimal totalCosts,
            BigDecimal net) {
    }

    // className: class + section + stream, e.g. "SSS 1 Science".
    public record ClassRow(String className, long students, long studentsOwing, BigDecimal expected,
            BigDecimal collected, BigDecimal outstanding, double collectionRate) {
    }

    // categoryName: the fee category, e.g. "Tuition".
    public record FeeCategoryRow(String categoryName, BigDecimal expected, BigDecimal collected,
            BigDecimal outstanding, double collectionRate) {
    }

    public record TermRow(String termId, String termName, BigDecimal expected, BigDecimal collected,
            BigDecimal outstanding, double collectionRate) {
    }

    // month: "2026-09"; label: "Sep 2026". Every month from `from` up to now is listed, empty ones as zero.
    public record MonthRow(String month, String label, BigDecimal feeIncome, BigDecimal salesIncome,
            BigDecimal expenses, BigDecimal payroll, BigDecimal net) {
    }

    public record CategoryRow(String category, BigDecimal amount, long count) {
    }

    public record MethodRow(String method, BigDecimal amount, long count) {
    }
}
