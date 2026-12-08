package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moriba.skultem.application.dto.TransactionSummaryDTO;
import com.moriba.skultem.application.dto.TransactionSummaryDTO.TypeRow;
import com.moriba.skultem.application.error.NotFoundException;
import com.moriba.skultem.domain.model.Transaction.Direction;
import com.moriba.skultem.domain.model.Transaction.ReferenceType;
import com.moriba.skultem.domain.model.Transaction.TransactionType;
import com.moriba.skultem.domain.shared.SchoolTimeZone;

import lombok.RequiredArgsConstructor;

/** The totals above the Transactions list - same year and filters as SearchTransactionsUseCase. */
@Service
@RequiredArgsConstructor
public class SummarizeTransactionsUseCase {

    private final ResolveAcademicYearUseCase resolveAcademicYearUseCase;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public TransactionSummaryDTO execute(String schoolId, String academicYearId, String type, String direction,
            String referenceType, LocalDate from, LocalDate to) {
        String yearId;
        try {
            yearId = resolveAcademicYearUseCase.execute(schoolId, academicYearId).getId();
        } catch (NotFoundException e) {
            if (academicYearId != null && !academicYearId.isBlank()) throw e;
            return summarize(List.of());
        }

        StringBuilder sql = new StringBuilder("""
                SELECT transaction_type, direction, COALESCE(SUM(amount), 0) AS amount, COUNT(*) AS n
                FROM transactions WHERE school_id = ? AND academic_year_id = ?
                """);
        List<Object> args = new ArrayList<>(List.of(schoolId, yearId));
        var t = parse(TransactionType.class, type, "transaction type");
        var d = parse(Direction.class, direction, "direction");
        var r = parse(ReferenceType.class, referenceType, "reference type");
        if (t != null) { sql.append(" AND transaction_type = ?"); args.add(t.name()); }
        if (d != null) { sql.append(" AND direction = ?"); args.add(d.name()); }
        if (r != null) { sql.append(" AND reference_type = ?"); args.add(r.name()); }
        if (from != null) {
            sql.append(" AND created_at >= ?");
            args.add(java.sql.Timestamp.from(from.atStartOfDay(SchoolTimeZone.ZONE).toInstant()));
        }
        if (to != null) {
            sql.append(" AND created_at < ?");
            args.add(java.sql.Timestamp.from(to.plusDays(1).atStartOfDay(SchoolTimeZone.ZONE).toInstant()));
        }
        sql.append(" GROUP BY transaction_type, direction");
        return summarize(jdbc.queryForList(sql.toString(), args.toArray()));
    }

    // Rows of {transaction_type, direction, amount, n}.
    static TransactionSummaryDTO summarize(List<Map<String, Object>> rows) {
        BigDecimal in = BigDecimal.ZERO, out = BigDecimal.ZERO, charged = BigDecimal.ZERO, adjust = BigDecimal.ZERO,
                reversed = BigDecimal.ZERO;
        long count = 0;
        Map<String, Object[]> byType = new LinkedHashMap<>(); // [credit, debit, count]
        for (var row : rows) {
            String type = String.valueOf(row.get("transaction_type"));
            boolean credit = "CREDIT".equals(String.valueOf(row.get("direction")));
            BigDecimal amount = (BigDecimal) row.get("amount");
            long n = ((Number) row.get("n")).longValue();
            count += n;
            var acc = byType.computeIfAbsent(type, k -> new Object[] { BigDecimal.ZERO, BigDecimal.ZERO, 0L });
            if (credit) acc[0] = ((BigDecimal) acc[0]).add(amount);
            else acc[1] = ((BigDecimal) acc[1]).add(amount);
            acc[2] = (long) acc[2] + n;
            switch (type) {
                case "PAYMENT", "SALE" -> in = credit ? in.add(amount) : in.subtract(amount);
                case "EXPENSE", "PAYROLL" -> out = credit ? out.subtract(amount) : out.add(amount);
                case "FEE_ASSIGNMENT" -> charged = credit ? charged.subtract(amount) : charged.add(amount);
                // A reversed payment (ReversePaymentUseCase): money that was recorded but never received.
                case "ADJUSTMENT" -> {
                    BigDecimal signed = credit ? amount.negate() : amount;
                    reversed = reversed.add(signed);
                    in = in.subtract(signed);
                }
                default -> adjust = credit ? adjust.add(amount) : adjust.subtract(amount);
            }
        }
        List<TypeRow> types = byType.entrySet().stream().map(e -> new TypeRow(e.getKey(), (BigDecimal) e.getValue()[0],
                (BigDecimal) e.getValue()[1], (long) e.getValue()[2])).toList();
        return new TransactionSummaryDTO(in, out, in.subtract(out), charged, reversed, adjust, count, types);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String what) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown " + what + ": " + value);
        }
    }
}
