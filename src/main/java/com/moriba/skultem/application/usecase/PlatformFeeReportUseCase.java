package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.PlatformFeeReportDTO;
import com.moriba.skultem.application.services.SectionScopeService;
import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository;
import com.moriba.skultem.domain.service.FeeCollectionCalculator;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * A school's platform fee for one academic year: what its students were charged (expected), what they've paid
 * (collected) and what's still to collect - from the platform fee's own ledger entries, for the same filters and
 * sections as the entries listed on the platform fee page, so the two always agree.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PlatformFeeReportUseCase {

    private final StudentLedgerEntryRepository repo;
    private final ResolveAcademicYearUseCase resolveAcademicYearUseCase;
    private final SectionScopeService sectionScopeService;

    public PlatformFeeReportDTO execute(String schoolId, String academicYearId, String search, String classId,
            String type, String termId) {
        var academicYear = resolveAcademicYearUseCase.execute(schoolId, academicYearId);
        StudentLedgerEntry.TransactionType entryType = null;
        if (type != null && !type.isBlank()) {
            try {
                entryType = StudentLedgerEntry.TransactionType.valueOf(type.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Unknown ledger entry type: " + type);
            }
        }
        var entries = repo.searchPlatformEntries(academicYear.getId(), schoolId, search, classId, entryType, termId,
                sectionScopeService.restrictedLevels(), Pageable.unpaged()).getContent();
        return totals(entries);
    }

    static PlatformFeeReportDTO totals(List<StudentLedgerEntry> entries) {
        BigDecimal expected = BigDecimal.ZERO, collected = BigDecimal.ZERO, discounts = BigDecimal.ZERO;
        Map<String, BigDecimal> owedByStudent = new HashMap<>();
        for (var e : entries) {
            BigDecimal d = e.getDebit() == null ? BigDecimal.ZERO : e.getDebit();
            BigDecimal c = e.getCredit() == null ? BigDecimal.ZERO : e.getCredit();
            if (e.getTransactionType() == StudentLedgerEntry.TransactionType.DISCOUNT) {
                discounts = discounts.add(c).subtract(d);
            } else if (e.getTransactionType() == StudentLedgerEntry.TransactionType.FEE_ASSINMENT) {
                expected = expected.add(d).subtract(c);
            } else {
                collected = collected.add(c).subtract(d);
            }
            owedByStudent.merge(e.getStudentId() == null ? "" : e.getStudentId(), d.subtract(c), BigDecimal::add);
        }
        BigDecimal outstanding = BigDecimal.ZERO;
        long owing = 0;
        for (var balance : owedByStudent.values()) {
            if (balance.signum() > 0) {
                outstanding = outstanding.add(balance);
                owing++;
            }
        }
        BigDecimal net = expected.subtract(discounts);
        return new PlatformFeeReportDTO(expected, collected, outstanding, discounts,
                FeeCollectionCalculator.rate(collected, net), owedByStudent.size(), owing, owedByStudent.size() - owing);
    }
}
