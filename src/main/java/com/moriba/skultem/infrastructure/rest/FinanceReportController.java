package com.moriba.skultem.infrastructure.rest;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moriba.skultem.application.dto.OutstandingBalanceDTO;
import com.moriba.skultem.application.dto.PaymentDTO;
import com.moriba.skultem.application.dto.TransactionDTO;
import com.moriba.skultem.application.usecase.FinanceReportUseCase;
import com.moriba.skultem.application.usecase.SearchTransactionsUseCase;
import com.moriba.skultem.infrastructure.rest.dto.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/report/finance")
@RequiredArgsConstructor
public class FinanceReportController {
    private final FinanceReportUseCase reportUseCase;
    private final SearchTransactionsUseCase searchTransactionsUseCase;
    private final com.moriba.skultem.application.usecase.SummarizeTransactionsUseCase summarizeTransactionsUseCase;

    // The totals above the Transactions list, for the same year and filters - money in, money out, fees charged
    // and adjustments, rather than raw debits and credits.
    @com.moriba.skultem.infrastructure.security.SectionNeutral
    @GetMapping("/transactions/summary")
    @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
    public ApiResponse<com.moriba.skultem.application.dto.TransactionSummaryDTO> transactionSummary(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String referenceType,
            @RequestParam(required = false) String academicYearId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return new ApiResponse<>("success", 200, "Transaction summary fetched successfully",
                summarizeTransactionsUseCase.execute(school, academicYearId, type, direction, referenceType, from, to));
    }
    private final com.moriba.skultem.application.usecase.FinancialOverviewUseCase financialOverviewUseCase;

    // The Reports section: fees expected, collected and owed, money in and out by month, expenses by category and
    // payment methods, for the academic year (default: the one being viewed / active) or one term of it.
    @com.moriba.skultem.infrastructure.security.SectionNeutral
    @GetMapping("/overview")
    @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
    public ApiResponse<com.moriba.skultem.application.dto.FinancialOverviewDTO> overview(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = false) String academicYearId,
            @RequestParam(required = false) String termId) {
        return new ApiResponse<>("success", 200, "Financial overview fetched successfully",
                financialOverviewUseCase.execute(school, academicYearId, termId));
    }

    // The Transactions page's list, narrowed by type / direction / what it relates to / date range.
@com.moriba.skultem.infrastructure.security.SectionNeutral
    @GetMapping("/transactions")
    @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
    public ApiResponse<List<TransactionDTO>> transactions(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String referenceType,
            @RequestParam(required = false) String academicYearId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false, defaultValue = "desc") String sort,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "1") Integer page) {

        var res = searchTransactionsUseCase.execute(school, academicYearId, page - 1, size, type, direction,
                referenceType, from, to, "asc".equalsIgnoreCase(sort));
        Map<String, Object> meta = Map.of(
                "page", res.getNumber() + 1,
                "size", res.getSize(),
                "count", res.getTotalElements(),
                "pages", res.getTotalPages());

        return new ApiResponse<>("success", 200, "Transactions fetched successfully", res.getContent(), meta);
    }

@com.moriba.skultem.infrastructure.security.SectionNeutral
    @GetMapping("/total")
    @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'ADMIN', 'PRINCIPAL', 'SUPER_ADMIN', 'OWNER', 'PROPRIETOR', 'ACCOUNTANT')")
    public ApiResponse<Object> totalCollected(@AuthenticationPrincipal(expression = "activeSchoolId") String school) {
        var total = reportUseCase.totalCollected(school);
        return new ApiResponse<>("success", 200, "Total fees collected fetched successfully", total);
    }

    @com.moriba.skultem.infrastructure.security.SectionScoped
    @GetMapping("/outstanding")
    @PreAuthorize("(@permissionService.hasAnySchoolRole(#school, 'ADMIN', 'PRINCIPAL', 'SUPER_ADMIN', 'OWNER', 'PROPRIETOR', 'ACCOUNTANT') or @permissionService.isParentOfStudent(#school, #studentId)) and @sectionScope.student(#school, #studentId)")
    public ApiResponse<List<OutstandingBalanceDTO>> outstanding(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = true) String studentId,
            @RequestParam(required = false) String academicYearId) {
        var res = reportUseCase.outstandingForStudent(school, studentId, academicYearId);
        return new ApiResponse<>("success", 200, "Outstanding balances fetched successfully",
                res);
    }

    @com.moriba.skultem.infrastructure.security.SectionScoped
    @GetMapping("/outstanding/list")
    @PreAuthorize("(@permissionService.hasAnySchoolRole(#school, 'ADMIN', 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') or @permissionService.isParentOfStudent(#school, #studentId)) and @sectionScope.student(#school, #studentId)")
    public ApiResponse<List<OutstandingBalanceDTO>> outstandingList(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = true) String studentId,
            @RequestParam(required = false) String academicYearId) {
        var res = reportUseCase.outstandingOnlyForStudent(school, studentId, academicYearId);
        return new ApiResponse<>("success", 200, "Outstanding balances fetched successfully",
                res);
    }

    @com.moriba.skultem.infrastructure.security.SectionScoped
    @GetMapping("/payments")
    @PreAuthorize("(@permissionService.hasAnySchoolRole(#school, 'ADMIN', 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') or @permissionService.isParentOfStudent(#school, #studentId)) and @sectionScope.student(#school, #studentId)")
    public ApiResponse<List<PaymentDTO>> paymentHistory(
            @AuthenticationPrincipal(expression = "activeSchoolId") String school,
            @RequestParam(required = true) String studentId,
            @RequestParam(required = false) String academicYearId,
            @RequestParam(required = true, defaultValue = "10") Integer size,
            @RequestParam(required = true, defaultValue = "1") Integer page) {
        var res = reportUseCase.paymentHistory(school, studentId, academicYearId, page - 1, size);
        var list = res.getContent();
        Map<String, Object> meta = Map.of(
                "page", res.getNumber() + 1,
                "size", res.getSize(),
                "count", res.getTotalElements(),
                "pages", res.getTotalPages());

        return new ApiResponse<>("success", 200, "Payment history fetched successfully", list, meta);
    }
}
