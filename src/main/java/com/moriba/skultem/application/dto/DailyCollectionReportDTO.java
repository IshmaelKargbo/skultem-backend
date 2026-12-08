package com.moriba.skultem.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// School-fee payments received from `from` to `to` (both inclusive, the school's time zone), with the same
// total broken down by method, by day, by fee type and by who recorded them (to check each cashier's takings).
public record DailyCollectionReportDTO(
        LocalDate from,
        LocalDate to,
        BigDecimal totalCollected,
        int paymentCount,
        int studentCount,
        List<PaymentMethodAmountDTO> byMethod,
        List<Group> byDay,
        List<Group> byFeeType,
        List<Group> byRecorder) {

    // key: the day (yyyy-MM-dd), fee category id or user id; label: what to show.
    public record Group(String key, String label, BigDecimal amount, int count, double percentage) {
    }
}
