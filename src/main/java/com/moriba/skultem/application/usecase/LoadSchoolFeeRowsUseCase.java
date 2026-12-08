package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.SchoolFeeRowDTO;
import com.moriba.skultem.domain.repository.PaymentRepository;
import com.moriba.skultem.domain.repository.StudentFeeRepository;
import com.moriba.skultem.domain.service.FeeCollectionCalculator;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * The shared building block behind every Fees Reporting use case (dashboard, term summary,
 * student balances, outstanding fees): every school-fee charge for one academic year (optionally
 * one term), net of any discount, matched against what's actually been paid. The platform fee
 * (FeeStructure#system) is never included - see StudentFeeJpaRepository#findSchoolFeeRows and
 * PaymentJpaRepository#sumSchoolPaymentsGroupedByStudentAndFee, the only two queries this touches.
 *
 * Two queries total regardless of how many students/fees the school has (a fetch-joined list of
 * StudentFee rows, and one grouped sum of payments) - not one query per row - so a school-wide
 * dashboard stays fast.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class LoadSchoolFeeRowsUseCase {

    private final com.moriba.skultem.domain.repository.FeeDiscountRepository discountRepo;
    private final StudentFeeRepository studentFeeRepo;
    private final PaymentRepository paymentRepo;
    // Section-limited staff (an accountant for one section) see only their sections' classes.
    private final com.moriba.skultem.application.services.SectionScopeService sectionScopeService;

    public List<SchoolFeeRowDTO> execute(String schoolId, String academicYearId, String termId) {
        var fees = studentFeeRepo.findSchoolFeeRows(schoolId, academicYearId, termId);

        Map<String, BigDecimal> paidByStudentAndFee = new HashMap<>();
        for (Object[] row : paymentRepo.sumSchoolPaymentsGroupedByStudentAndFee(schoolId, academicYearId, termId)) {
            paidByStudentAndFee.put(row[0] + "|" + row[1], (BigDecimal) row[2]);
        }

        var scope = sectionScopeService.current();
        java.time.LocalDate today = java.time.LocalDate.now(com.moriba.skultem.domain.shared.SchoolTimeZone.ZONE);
        // A class taught in more than one section is labelled with the section ("JSS 1 A", "JSS 1 B"), so two
        // sections never read as one class; a class with a single section keeps its plain name.
        Map<String, java.util.Set<String>> sectionsByClass = new HashMap<>();
        for (var studentFee : fees) {
            var e = studentFee.getEnrollment();
            if (e == null || e.getClazz() == null) continue;
            sectionsByClass.computeIfAbsent(e.getClazz().getId(), k -> new java.util.HashSet<>())
                    .add(e.getSection() != null ? e.getSection().getId() : "");
        }
        List<SchoolFeeRowDTO> rows = new ArrayList<>();
        for (var studentFee : fees) {
            var fee = studentFee.getFee();
            var student = studentFee.getStudent();
            var enrollment = studentFee.getEnrollment();
            var clazz = enrollment.getClazz();
            if (!scope.wholeSchool() && !scope.allows(clazz.getLevel())) {
                continue;
            }
            var section = enrollment.getSection();
            var stream = enrollment.getStream();

            // The linked discount, or - for a discount recorded without that link - every discount on this
            // student's fee (the same rule the student fee screens use), never more than the fee itself.
            BigDecimal discount = (studentFee.getDiscount() != null
                    ? studentFee.getDiscount().computeSavings()
                    : discountRepo.findBySchoolAndStudentIdAndFeeId(schoolId, student.getId(), fee.getId()).stream()
                            .map(d -> d.computeSavings()).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .min(fee.getAmount());
            BigDecimal netPayable = fee.getAmount().subtract(discount);
            BigDecimal paid = paidByStudentAndFee.getOrDefault(student.getId() + "|" + fee.getId(), BigDecimal.ZERO);
            BigDecimal balance = FeeCollectionCalculator.balance(netPayable, paid);
            BigDecimal overdue = fee.overdueAmount(paid, discount, today);
            var status = FeeCollectionCalculator.resolveStatus(netPayable, paid);

            String classSessionKey = clazz.getId() + "|" + (section != null ? section.getId() : "")
                    + "|" + (stream != null ? stream.getId() : "");
            String base = clazz.getName();
            if (section != null && section.getName() != null && !section.getName().isBlank()
                    && sectionsByClass.getOrDefault(clazz.getId(), java.util.Set.of()).size() > 1) {
                base = base + " " + section.getName();
            }
            String className = stream != null ? base + " (" + stream.getName() + ")" : base;

            rows.add(new SchoolFeeRowDTO(
                    student.getId(),
                    student.getGivenNames() + " " + student.getFamilyName(),
                    student.getAdmissionNumber(),
                    classSessionKey,
                    className,
                    fee.getCategory().getId(),
                    fee.getCategory().getName(),
                    fee.getTerm().getId(),
                    fee.getTerm().getName(),
                    netPayable,
                    paid,
                    balance,
                    status,
                    overdue));
        }

        return rows;
    }
}
