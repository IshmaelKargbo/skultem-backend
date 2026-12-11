package com.moriba.skultem.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.vo.FeeInstallment;

class PlatformFeeFirstTermExemptionTest {

    private final AcademicYear year = AcademicYear.create("y1", "s", "2026/2027", LocalDate.of(2026, 9, 1),
            LocalDate.of(2027, 7, 31));
    private final AcademicYear nextYear = AcademicYear.create("y2", "s", "2027/2028", LocalDate.of(2027, 9, 1),
            LocalDate.of(2028, 7, 31));

    private List<Term> terms() {
        return List.of(
                Term.create("t1", "s", year, "Term 1", 1, Term.Status.ACTIVE, LocalDate.of(2026, 9, 1),
                        LocalDate.of(2026, 12, 15)),
                Term.create("t2", "s", year, "Term 2", 2, Term.Status.ACTIVE, LocalDate.of(2027, 1, 5),
                        LocalDate.of(2027, 4, 1)),
                Term.create("t3", "s", year, "Term 3", 3, Term.Status.ACTIVE, LocalDate.of(2027, 4, 20),
                        LocalDate.of(2027, 7, 31)));
    }

    private static BigDecimal sum(List<FeeInstallment> plan) {
        return plan.stream().map(FeeInstallment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void withoutAWaiverStudentsAreChargedInFullOverThreeTerms() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("150.00"));
        assertThat(setting.chargeFor(new BigDecimal("150.00"), year)).isEqualByComparingTo("150.00");
        assertThat(setting.planFor(new BigDecimal("150.00"), terms(), year)).hasSize(3);
    }

    @Test
    void aWaivedFirstTermDropsItsPartFromTheChargeAndThePlan() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("100.00"));
        setting.exemptFirstTermOf("y1");

        var charge = setting.chargeFor(new BigDecimal("100.00"), year);
        var plan = setting.planFor(new BigDecimal("100.00"), terms(), year);

        assertThat(charge).isEqualByComparingTo("66.67");
        assertThat(plan).extracting(FeeInstallment::label).containsExactly("Term 2", "Term 3");
        assertThat(sum(plan)).isEqualByComparingTo(charge);
    }

    @Test
    void aWeightedSplitWaivesTheFirstTermsShare() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("200.00"));
        setting.updatePlan(PlatformFeeSetting.InstallmentMode.BY_TERM, List.of(50, 30, 20));
        setting.exemptFirstTermOf("y1");

        assertThat(setting.chargeFor(new BigDecimal("200.00"), year)).isEqualByComparingTo("100.00");
        assertThat(sum(setting.planFor(new BigDecimal("200.00"), terms(), year))).isEqualByComparingTo("100.00");
    }

    @Test
    void theWaiverIsOnlyForItsOwnYearAndCanBeTakenOff() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("150.00"));
        setting.exemptFirstTermOf("y1");
        assertThat(setting.chargeFor(new BigDecimal("150.00"), nextYear)).isEqualByComparingTo("150.00");

        setting.exemptFirstTermOf(null);
        assertThat(setting.chargeFor(new BigDecimal("150.00"), year)).isEqualByComparingTo("150.00");
    }

    @Test
    void paidInFullTheWaivedAmountIsStillOnePayment() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("150.00"));
        setting.updatePlan(PlatformFeeSetting.InstallmentMode.FULL, null);
        setting.exemptFirstTermOf("y1");
        assertThat(setting.chargeFor(new BigDecimal("150.00"), year)).isEqualByComparingTo("100.00");
        assertThat(setting.planFor(new BigDecimal("150.00"), terms(), year)).isEmpty();
    }

    @Test
    void aWaivedFirstTermIsChargedInTermTwoAndMovesBackWhenTakenOff() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("150.00"));
        assertThat(setting.chargeTermFor(terms(), year).getTermNumber()).isEqualTo(1);

        setting.exemptFirstTermOf("y1");
        assertThat(setting.chargeTermFor(terms(), year).getTermNumber()).isEqualTo(2);
        assertThat(setting.chargeTermFor(terms(), nextYear).getTermNumber()).isEqualTo(1);
        assertThat(setting.chargeTermFor(List.of(), year)).isNull();
    }

    @Test
    void movingThePlatformFeeToTermTwoKeepsItsPlanValid() {
        var setting = PlatformFeeSetting.create("s", new BigDecimal("150.00"));
        setting.exemptFirstTermOf("y1");
        var fee = FeeStructure.createSystemFee("s", terms().get(0), null, year, terms().get(0).getEndDate(),
                setting.chargeFor(new BigDecimal("150.00"), year), "Platform fee");

        fee.changePlatformTerm(setting.chargeTermFor(terms(), year));
        fee.applyPlatformPlan(setting.planFor(new BigDecimal("150.00"), terms(), year));

        assertThat(fee.getTerm().getTermNumber()).isEqualTo(2);
        assertThat(fee.getInstallments()).hasSize(2);
        assertThat(fee.getDueDate()).isEqualTo(LocalDate.of(2027, 7, 31));
    }
}
