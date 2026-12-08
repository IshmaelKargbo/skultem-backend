package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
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

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.DailyCollectionReportDTO;
import com.moriba.skultem.application.dto.DailyCollectionReportDTO.Group;
import com.moriba.skultem.application.mapper.PaymentMethodRowMapper;
import com.moriba.skultem.domain.model.Payment;
import com.moriba.skultem.domain.repository.PaymentRepository;
import com.moriba.skultem.domain.repository.UserRepository;
import com.moriba.skultem.domain.shared.SchoolTimeZone;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * What came in over a day or a date range: school-fee payments only (the platform fee is never included; a
 * reversed payment is gone from the record), by method, by day, by fee type and by who recorded them. Every
 * breakdown is built from the same payments, so they always add up to the same total.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class GetDailyCollectionReportUseCase {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

    private final PaymentRepository paymentRepo;
    private final UserRepository userRepo;

    // Section-limited staff see only their sections' students' payments.
    private final com.moriba.skultem.application.services.SectionStudentScope studentScope;

    public DailyCollectionReportDTO execute(String schoolId, LocalDate from, LocalDate to) {
        LocalDate resolvedFrom = from != null ? from : LocalDate.now(SchoolTimeZone.ZONE);
        LocalDate resolvedTo = to != null ? to : resolvedFrom;
        if (resolvedTo.isBefore(resolvedFrom)) {
            var swap = resolvedFrom;
            resolvedFrom = resolvedTo;
            resolvedTo = swap;
        }

        Instant start = resolvedFrom.atStartOfDay(SchoolTimeZone.ZONE).toInstant();
        Instant end = resolvedTo.plusDays(1).atStartOfDay(SchoolTimeZone.ZONE).toInstant();

        List<Payment> payments = paymentRepo.searchSchoolPayments(schoolId, start, end, null, null, null, null, null,
                null, null, null, studentScope.studentIds(schoolId), Pageable.unpaged()).getContent();

        BigDecimal total = BigDecimal.ZERO;
        Set<String> students = new HashSet<>();
        Map<Payment.PaymentMethod, Object[]> methods = new LinkedHashMap<>();
        Map<String, Acc> days = new LinkedHashMap<>(), fees = new LinkedHashMap<>(), recorders = new LinkedHashMap<>();
        for (var p : payments) {
            BigDecimal amount = p.getAmount() == null ? BigDecimal.ZERO : p.getAmount();
            total = total.add(amount);
            if (p.getStudent() != null) students.add(p.getStudent().getId());

            var m = methods.computeIfAbsent(p.getMethod(), k -> new Object[] { k, BigDecimal.ZERO, 0 });
            m[1] = ((BigDecimal) m[1]).add(amount);
            m[2] = (int) m[2] + 1;

            LocalDate day = p.getPaidAt().atZone(SchoolTimeZone.ZONE).toLocalDate();
            days.computeIfAbsent(day.toString(), k -> new Acc(day.format(DAY))).add(amount);

            var category = p.getFee() != null ? p.getFee().getCategory() : null;
            String feeKey = category != null ? category.getId() : "";
            fees.computeIfAbsent(feeKey, k -> new Acc(category != null ? category.getName() : "Other")).add(amount);

            String userId = p.getRecordedByUserId() == null ? "" : p.getRecordedByUserId();
            recorders.computeIfAbsent(userId, k -> new Acc(null)).add(amount);
        }

        // Recorders' names, once each.
        Map<String, String> names = new HashMap<>();
        for (String id : recorders.keySet()) {
            names.put(id, id.isEmpty() ? "Not recorded" : userRepo.findById(id).map(u -> u.getName()).orElse("Former staff"));
        }

        var totals = PaymentMethodRowMapper.totals(new ArrayList<>(methods.values()));
        var byMethod = PaymentMethodRowMapper.toRows(new ArrayList<>(methods.values()), totals.amount());

        final BigDecimal grand = total;
        List<Group> byDay = days.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> e.getValue().group(e.getKey(), e.getValue().label, grand)).toList();
        List<Group> byFeeType = fees.entrySet().stream()
                .map(e -> e.getValue().group(e.getKey(), e.getValue().label, grand))
                .sorted(Comparator.comparing(Group::amount).reversed()).toList();
        List<Group> byRecorder = recorders.entrySet().stream()
                .map(e -> e.getValue().group(e.getKey(), names.get(e.getKey()), grand))
                .sorted(Comparator.comparing(Group::amount).reversed()).toList();

        return new DailyCollectionReportDTO(resolvedFrom, resolvedTo, total, payments.size(), students.size(), byMethod,
                byDay, byFeeType, byRecorder);
    }

    private static final class Acc {
        final String label;
        BigDecimal amount = BigDecimal.ZERO;
        int count;

        Acc(String label) {
            this.label = label;
        }

        void add(BigDecimal value) {
            amount = amount.add(value);
            count++;
        }

        Group group(String key, String name, BigDecimal grand) {
            double pct = grand.signum() > 0
                    ? amount.multiply(BigDecimal.valueOf(100)).divide(grand, 1, RoundingMode.HALF_UP).doubleValue()
                    : 0;
            return new Group(key, name, amount, count, pct);
        }
    }
}
