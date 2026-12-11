package com.moriba.skultem.application.usecase;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import com.moriba.skultem.application.dto.PlatformFeeSettingDTO;
import com.moriba.skultem.application.error.NotFoundException;
import com.moriba.skultem.application.error.RuleException;
import com.moriba.skultem.domain.audit.AuditLogAnnotation;
import com.moriba.skultem.domain.model.AcademicYear;
import com.moriba.skultem.domain.model.PlatformFeeSetting;
import com.moriba.skultem.domain.repository.PlatformFeeSettingRepository;
import com.moriba.skultem.domain.repository.SchoolRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * SYSTEM_ADMIN-only: sets the amount a specific school's platform fee is seeded with (see
 * SeedPlatformFeeForAcademicYearUseCase) - each school has its own, independent amount. A new amount
 * also applies to this academic year's platform fee: every student charged it has their account updated
 * (see ReconcileFeeChargesUseCase) - refused if a student already paid more than the new amount. Skultem can
 * also waive the first term of the school's current academic year: students are then charged the amount less the
 * first part and pay the rest over the remaining terms; taking the waiver off charges them in full again. Not logged to that school's own activity feed (this isn't something the
 * school did) - the {@code @AuditLogAnnotation} still records who made the change in the system
 * audit log.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class UpdatePlatformFeeSettingUseCase {
    private final PlatformFeeSettingRepository repo;
    private final SchoolRepository schoolRepo;
    private final com.moriba.skultem.domain.repository.TermRepository termRepo;
    private final com.moriba.skultem.domain.repository.AcademicYearRepository academicYearRepo;
    private final com.moriba.skultem.domain.repository.FeeStructureRepository feeStructureRepo;
    private final ReconcileFeeChargesUseCase reconcileCharges;

    @AuditLogAnnotation(action = "PLATFORM_FEE_SETTING_UPDATED")
    public PlatformFeeSettingDTO execute(String schoolId, BigDecimal amount) {
        return execute(schoolId, amount, null, null, null);
    }

    @AuditLogAnnotation(action = "PLATFORM_FEE_SETTING_UPDATED")
    public PlatformFeeSettingDTO execute(String schoolId, BigDecimal amount, PlatformFeeSetting.InstallmentMode mode,
            java.util.List<Integer> shares) {
        return execute(schoolId, amount, mode, shares, null);
    }

    // mode/shares/exemptFirstTerm null keep what is set. The amount, plan and first-term waiver are applied straight
    // away to this academic year's platform fee if it already exists, and students' accounts follow the new charge.
    @AuditLogAnnotation(action = "PLATFORM_FEE_SETTING_UPDATED")
    public PlatformFeeSettingDTO execute(String schoolId, BigDecimal amount, PlatformFeeSetting.InstallmentMode mode,
            java.util.List<Integer> shares, Boolean exemptFirstTerm) {
        if (amount == null || amount.signum() <= 0) {
            throw new RuleException("Platform fee amount must be greater than zero");
        }

        schoolRepo.findById(schoolId).orElseThrow(() -> new NotFoundException("School not found"));

        AcademicYear currentYear = currentYear(schoolId);

        var setting = repo.findBySchool(schoolId).orElseGet(() -> PlatformFeeSetting.create(schoolId, amount));
        setting.updateAmount(amount);
        setting.updatePlan(mode, shares);
        boolean waiverToggled = false;
        if (exemptFirstTerm != null) {
            boolean exemptNow = currentYear != null && setting.isFirstTermExempt(currentYear.getId());
            if (exemptFirstTerm && !exemptNow) {
                if (currentYear == null) {
                    throw new RuleException("This school has no active academic year yet - waive its first term "
                            + "once a term is active");
                }
                setting.exemptFirstTermOf(currentYear.getId());
                waiverToggled = true;
            } else if (!exemptFirstTerm && setting.getFirstTermExemptYearId() != null) {
                setting.exemptFirstTermOf(null);
                waiverToggled = exemptNow;
            }
        }
        repo.save(setting);

        boolean moveTerm = waiverToggled;
        if (currentYear != null) {
            feeStructureRepo.findSystemFeeBySchoolAndAcademicYear(schoolId, currentYear.getId())
                    .ifPresent(fee -> {
                        // What students are charged: the full amount, or less the first part when it is waived.
                        BigDecimal charge = setting.chargeFor(amount, fee.getAcademicYear());
                        boolean amountChanged = fee.getAmount() == null || fee.getAmount().compareTo(charge) != 0;
                        if (amountChanged) {
                            fee.changePlatformAmount(charge);
                        }
                        var terms = termRepo.findByAcademicYearIdAndSchool(fee.getAcademicYear().getId(), schoolId);
                        // Waiving the first term moves the charge to term 2; taking the waiver off moves it back.
                        boolean termChanged = false;
                        if (moveTerm) {
                            var target = setting.chargeTermFor(terms, fee.getAcademicYear());
                            if (target != null && !target.getId().equals(fee.getTerm().getId())) {
                                fee.changePlatformTerm(target);
                                termChanged = true;
                            }
                        }
                        fee.applyPlatformPlan(setting.planFor(amount, terms, fee.getAcademicYear()));
                        feeStructureRepo.save(fee);
                        if (amountChanged || termChanged) {
                            // Every student charged it gets the new amount and term on their account, payments
                            // included (refused if any has already paid more than it - that has to be refunded first).
                            reconcileCharges.execute(fee, false);
                        }
                    });
        }

        return PlatformFeeSettingDTO.of(schoolId, setting, currentYear == null ? null : currentYear.getId());
    }

    // The academic year of the school's active term, or its active academic year before any term is active.
    private AcademicYear currentYear(String schoolId) {
        return termRepo.findFirstBySchoolIdAndStatus(schoolId, com.moriba.skultem.domain.model.Term.Status.ACTIVE)
                .map(com.moriba.skultem.domain.model.Term::getAcademicYear)
                .or(() -> academicYearRepo.findActiveBySchool(schoolId))
                .orElse(null);
    }
}
