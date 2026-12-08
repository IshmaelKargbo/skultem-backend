package com.moriba.skultem.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.moriba.skultem.domain.model.Payment;
import com.moriba.skultem.domain.repository.PaymentReversalRepository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class PaymentReversalAdapter implements PaymentReversalRepository {

    private final JdbcTemplate jdbc;

    @Override
    public java.util.List<com.moriba.skultem.application.dto.PaymentReversalRowDTO> find(String schoolId, Instant from,
            Instant to, String academicYearId, String termId, String studentId, java.util.Collection<String> studentIds) {
        if (studentIds != null && studentIds.isEmpty()) return java.util.List.of();
        StringBuilder sql = new StringBuilder("""
                SELECT r.payment_id, r.receipt_no, r.student_id, st.given_names, st.family_name, r.fee_name,
                       r.term_name, r.amount, r.method, r.paid_at, r.reason, r.reversed_at,
                       rec.given_name AS rec_given, rec.family_name AS rec_family,
                       rev.given_name AS rev_given, rev.family_name AS rev_family
                FROM payment_reversals r
                LEFT JOIN students st ON st.id = r.student_id
                LEFT JOIN users rec ON rec.id = r.recorded_by_user_id
                LEFT JOIN users rev ON rev.id = r.reversed_by_user_id
                LEFT JOIN fee_structures f ON f.id = r.fee_id
                WHERE r.school_id = ?
                """);
        java.util.List<Object> args = new java.util.ArrayList<>(java.util.List.of(schoolId));
        if (from != null) { sql.append(" AND r.reversed_at >= ?"); args.add(Timestamp.from(from)); }
        if (to != null) { sql.append(" AND r.reversed_at < ?"); args.add(Timestamp.from(to)); }
        if (academicYearId != null && !academicYearId.isBlank()) { sql.append(" AND f.academic_year_id = ?"); args.add(academicYearId); }
        if (termId != null && !termId.isBlank()) { sql.append(" AND f.term_id = ?"); args.add(termId); }
        if (studentId != null && !studentId.isBlank()) { sql.append(" AND r.student_id = ?"); args.add(studentId); }
        if (studentIds != null) {
            sql.append(" AND r.student_id IN (").append(String.join(",", studentIds.stream().map(x -> "?").toList())).append(")");
            args.addAll(studentIds);
        }
        sql.append(" ORDER BY r.reversed_at DESC");
        return jdbc.query(sql.toString(), (rs, n) -> new com.moriba.skultem.application.dto.PaymentReversalRowDTO(
                rs.getString("payment_id"), rs.getString("receipt_no"), rs.getString("student_id"),
                name(rs.getString("given_names"), rs.getString("family_name")), rs.getString("fee_name"),
                rs.getString("term_name"), rs.getBigDecimal("amount"), rs.getString("method"),
                rs.getTimestamp("paid_at") == null ? null : rs.getTimestamp("paid_at").toInstant(),
                name(rs.getString("rec_given"), rs.getString("rec_family")), rs.getString("reason"),
                name(rs.getString("rev_given"), rs.getString("rev_family")),
                rs.getTimestamp("reversed_at").toInstant()), args.toArray());
    }

    private static String name(String given, String family) {
        String n = ((given == null ? "" : given) + " " + (family == null ? "" : family)).trim();
        return n.isEmpty() ? null : n;
    }

    @Override
    public void record(Payment p, String reason, String reversedByUserId, Instant reversedAt) {
        var fee = p.getFee();
        jdbc.update("""
                INSERT INTO payment_reversals (id, school_id, payment_id, student_id, fee_id, fee_name, term_name,
                    amount, method, receipt_no, external_reference, paid_at, recorded_by_user_id, reason,
                    reversed_by_user_id, reversed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(), p.getSchoolId(), p.getId(), p.getStudent().getId(), fee.getId(),
                fee.getCategory() == null ? null : fee.getCategory().getName(),
                fee.getTerm() == null ? null : fee.getTerm().getName(),
                p.getAmount(), p.getMethod() == null ? null : p.getMethod().name(), p.getReferenceNo(),
                p.getExternalReference(), p.getPaidAt() == null ? null : Timestamp.from(p.getPaidAt()),
                p.getRecordedByUserId(), reason, reversedByUserId, Timestamp.from(reversedAt));
    }
}
