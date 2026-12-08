package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.PaymentMethodSummaryDTO;
import com.moriba.skultem.application.dto.PaymentMethodSummaryDTO.MonthRow;
import com.moriba.skultem.application.error.NotFoundException;
import com.moriba.skultem.application.mapper.PaymentMethodRowMapper;
import com.moriba.skultem.domain.model.Payment;
import com.moriba.skultem.domain.repository.PaymentRepository;
import com.moriba.skultem.domain.repository.TermRepository;
import com.moriba.skultem.domain.shared.SchoolTimeZone;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * How the school's fees were paid - cash, bank or mobile money - in total and month by month. Dates given: the
 * payments received in that range. Otherwise the payments toward the year's (or term's) fees, whenever they were
 * made, so the total is the Fees Dashboard's "collected". Every figure comes from the same payments.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class GetPaymentMethodSummaryUseCase {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final PaymentRepository paymentRepo;

    // Section-limited staff see only their sections' students' payments.
    private final com.moriba.skultem.application.services.SectionStudentScope studentScope;
    private final ResolveAcademicYearUseCase resolveAcademicYearUseCase;
    private final TermRepository termRepo;

    public PaymentMethodSummaryDTO execute(String schoolId, String academicYearId, String termId, LocalDate from,
            LocalDate to) {
        boolean byDates = from != null || to != null;
        var scope = studentScope.studentIds(schoolId);
        List<Payment> payments;
        LocalDate rangeFrom = null, rangeTo = null;
        String yearName = null, termName = null;
        if (byDates) {
            rangeFrom = from != null ? from : LocalDate.EPOCH;
            rangeTo = to != null ? to : LocalDate.now(SchoolTimeZone.ZONE);
            if (rangeTo.isBefore(rangeFrom)) {
                var swap = rangeFrom;
                rangeFrom = rangeTo;
                rangeTo = swap;
            }
            Instant start = rangeFrom.atStartOfDay(SchoolTimeZone.ZONE).toInstant();
            Instant end = rangeTo.plusDays(1).atStartOfDay(SchoolTimeZone.ZONE).toInstant();
            payments = paymentRepo.searchSchoolPayments(schoolId, start, end, null, null, null, null, null, null, null,
                    null, scope, Pageable.unpaged()).getContent();
            if (from == null) rangeFrom = null;
        } else {
            var academicYear = resolveAcademicYearUseCase.execute(schoolId, academicYearId);
            yearName = academicYear.getName();
            String term = null;
            if (termId != null && !termId.isBlank()) {
                var t = termRepo.findByIdAndAcademicYearIdAndSchoolId(termId, academicYear.getId(), schoolId)
                        .orElseThrow(() -> new NotFoundException("Term not found"));
                term = t.getId();
                termName = t.getName();
            }
            payments = paymentRepo.searchSchoolPayments(schoolId, null, null, academicYear.getId(), term, null, null,
                    null, null, null, null, scope, Pageable.unpaged()).getContent();
        }

        Map<Payment.PaymentMethod, Object[]> methods = new LinkedHashMap<>();
        Map<String, BigDecimal[]> months = new TreeMap<>(); // [cash, bank, mobile money]
        Set<String> students = new HashSet<>();
        for (var p : payments) {
            BigDecimal amount = p.getAmount() == null ? BigDecimal.ZERO : p.getAmount();
            var m = methods.computeIfAbsent(p.getMethod(), k -> new Object[] { k, BigDecimal.ZERO, 0 });
            m[1] = ((BigDecimal) m[1]).add(amount);
            m[2] = (int) m[2] + 1;
            if (p.getStudent() != null) students.add(p.getStudent().getId());
            String month = YearMonth.from(p.getPaidAt().atZone(SchoolTimeZone.ZONE)).toString();
            var row = months.computeIfAbsent(month, k -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO });
            int i = p.getMethod() == Payment.PaymentMethod.CASH ? 0 : p.getMethod() == Payment.PaymentMethod.BANK ? 1 : 2;
            row[i] = row[i].add(amount);
        }

        var rows = new ArrayList<>(methods.values());
        var totals = PaymentMethodRowMapper.totals(rows);
        List<MonthRow> byMonth = months.entrySet().stream().map(e -> {
            BigDecimal[] v = e.getValue();
            return new MonthRow(e.getKey(), YearMonth.parse(e.getKey()).format(MONTH), v[0], v[1], v[2],
                    v[0].add(v[1]).add(v[2]));
        }).toList();

        return new PaymentMethodSummaryDTO(totals.amount(), PaymentMethodRowMapper.toRows(rows, totals.amount()),
                payments.size(), students.size(), byDates, rangeFrom, rangeTo, yearName, termName, byMonth);
    }
}
