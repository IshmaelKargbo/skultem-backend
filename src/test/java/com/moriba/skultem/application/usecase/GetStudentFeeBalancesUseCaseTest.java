package com.moriba.skultem.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.moriba.skultem.domain.service.FeeCollectionCalculator.Status;

class GetStudentFeeBalancesUseCaseTest {

    @Test
    void aStudentStillOwingIsNeverPaidEvenIfTheyOverpaidAnotherFee() {
        // Paid 1,500 against 1,000 + 1,000 (500 over on one fee, 500 still owed on the other).
        assertThat(GetStudentFeeBalancesUseCase.status(new BigDecimal("1500"), new BigDecimal("500")))
                .isEqualTo(Status.PARTIALLY_PAID);
        assertThat(GetStudentFeeBalancesUseCase.status(BigDecimal.ZERO, new BigDecimal("500"))).isEqualTo(Status.NO_PAYMENT);
        assertThat(GetStudentFeeBalancesUseCase.status(new BigDecimal("2000"), BigDecimal.ZERO)).isEqualTo(Status.PAID);
    }

    @Test
    void classesSortWithTheirNumbers() {
        var names = new ArrayList<>(List.of("JSS 10", "jss 2", "JSS 1 B", "JSS 1 A", "Class 3"));
        names.sort(GetStudentFeeBalancesUseCase::natural);
        assertThat(names).containsExactly("Class 3", "JSS 1 A", "JSS 1 B", "jss 2", "JSS 10");
    }
}
