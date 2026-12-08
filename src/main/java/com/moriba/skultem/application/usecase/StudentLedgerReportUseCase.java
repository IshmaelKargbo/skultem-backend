package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.StudentLedgerReportDTO;
import com.moriba.skultem.application.services.SectionScopeService;
import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository.LedgerSum;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * Totals for the school's own student ledger (the platform fee is left out - see PlatformFeeReportUseCase), for the
 * same entries the list shows: the same year, search, class, type and term, and the caller's own sections - so
 * the totals above and below the list always add up to its rows.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class StudentLedgerReportUseCase {

    private final StudentLedgerEntryRepository repo;
    private final ResolveAcademicYearUseCase resolveAcademicYearUseCase;
    private final SectionScopeService sectionScopeService;

    public StudentLedgerReportDTO calculateReport(String schoolId, String academicYearId, String search,
            String classId, String type, String termId) {
        var academicYear = resolveAcademicYearUseCase.execute(schoolId, academicYearId);
        StudentLedgerEntry.TransactionType entryType = null;
        if (type != null && !type.isBlank()) {
            try {
                entryType = StudentLedgerEntry.TransactionType.valueOf(type.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Unknown ledger entry type: " + type);
            }
        }

        // Summed in the database (one row per student/type/direction), not loaded entry by entry.
        var sums = repo.sumSchoolEntries(academicYear.getId(), schoolId, search, classId, entryType, termId,
                sectionScopeService.restrictedLevels());
        return totals(sums);
    }

    static StudentLedgerReportDTO totals(List<LedgerSum> sums) {
        BigDecimal debit = BigDecimal.ZERO, credit = BigDecimal.ZERO, charged = BigDecimal.ZERO,
                discounts = BigDecimal.ZERO, payments = BigDecimal.ZERO, refunds = BigDecimal.ZERO,
                adjustments = BigDecimal.ZERO;
        long entries = 0;
        Set<String> students = new HashSet<>();
        for (var e : sums) {
            BigDecimal d = e.debit() == null ? BigDecimal.ZERO : e.debit();
            BigDecimal c = e.credit() == null ? BigDecimal.ZERO : e.credit();
            debit = debit.add(d);
            credit = credit.add(c);
            entries += e.entries();
            if (e.studentId() != null) students.add(e.studentId());
            BigDecimal net = d.subtract(c);
            switch (e.type()) {
                case FEE_ASSINMENT -> charged = charged.add(net);
                case DISCOUNT -> discounts = discounts.subtract(net);
                case PAYMENT -> payments = payments.subtract(net);
                case REFUND -> refunds = refunds.add(net);
                default -> adjustments = adjustments.add(net);
            }
        }
        return new StudentLedgerReportDTO(debit, credit, debit.subtract(credit), charged, discounts, payments,
                refunds, adjustments, entries, students.size());
    }
}
