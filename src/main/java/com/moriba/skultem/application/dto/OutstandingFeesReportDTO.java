package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.util.List;

// Money still owed for the year (or a term): totalOverdue is the part already past its due date.
public record OutstandingFeesReportDTO(
        BigDecimal totalOutstanding,
        int studentsWithOutstanding,
        BigDecimal totalOverdue,
        int studentsOverdue,
        BigDecimal totalExpected,
        List<ClassOutstandingRowDTO> byClass,
        List<FeeTypeOutstandingRowDTO> byFeeType,
        List<StudentFeeBalanceDTO> topStudents) {

    public record ClassOutstandingRowDTO(
            String classSessionId,
            String className,
            BigDecimal outstanding,
            int studentsWithOutstanding,
            BigDecimal overdue,
            int totalStudents,
            BigDecimal expected,
            double collectionRate) {
    }

    public record FeeTypeOutstandingRowDTO(
            String feeCategoryId,
            String feeCategoryName,
            BigDecimal outstanding,
            int studentsWithOutstanding,
            BigDecimal overdue,
            BigDecimal expected) {
    }
}
