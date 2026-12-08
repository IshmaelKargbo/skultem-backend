package com.moriba.skultem.infrastructure.rest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.moriba.skultem.application.dto.ClassFeeDetails;
import com.moriba.skultem.application.dto.FeeCategoryDTO;
import com.moriba.skultem.application.dto.FeeDiscountDTO;
import com.moriba.skultem.application.dto.FeeDiscountReportDTO;
import com.moriba.skultem.application.dto.FeeStructureDTO;
import com.moriba.skultem.application.dto.PlatformFeeReportDTO;
import com.moriba.skultem.application.dto.StudentFeeDTO;
import com.moriba.skultem.application.dto.StudentLedgerDTO;
import com.moriba.skultem.application.dto.StudentLedgerPagedDTO;
import com.moriba.skultem.application.dto.StudentLedgerReportDTO;
import com.moriba.skultem.application.services.FeeService;
import com.moriba.skultem.application.usecase.AssignFeeToStudentUseCase;
import com.moriba.skultem.application.usecase.AssignFeeToStudentUseCase.AssignFeeToStudentRecord;
import com.moriba.skultem.application.usecase.CountStudentByFeeUseCase;
import com.moriba.skultem.application.usecase.CountStudentFeesUseCase;
import com.moriba.skultem.application.usecase.CreateFeeCategoryUseCase;
import com.moriba.skultem.application.usecase.CreateFeeDiscountUseCase;
import com.moriba.skultem.application.usecase.CreateFeeDiscountUseCase.DiscountRecord;
import com.moriba.skultem.application.usecase.CreateFeeStructureUseCase;
import com.moriba.skultem.application.usecase.CreateFeeStructureUseCase.StructureRecord;
import com.moriba.skultem.application.usecase.DeleteFeeCategoryUseCase;
import com.moriba.skultem.application.usecase.DeleteFeeDiscountUseCase;
import com.moriba.skultem.application.usecase.DeleteFeeStructureUseCase;
import com.moriba.skultem.application.usecase.FeeDiscountReportUseCase;
import com.moriba.skultem.application.usecase.FixWrongGroupFeesUseCase;
import com.moriba.skultem.application.usecase.GetFeeStructureUseCase;
import com.moriba.skultem.application.usecase.ListFeeCategoryBySchoolUseCase;
import com.moriba.skultem.application.usecase.ListFeeDiscountBySchoolUseCase;
import com.moriba.skultem.application.usecase.ListFeeStructureBySchoolUseCase;
import com.moriba.skultem.application.usecase.ListPlatformFeeEntriesUseCase;
import com.moriba.skultem.application.usecase.ListStudentLedgerBySchoolUseCase;
import com.moriba.skultem.application.usecase.PlatformFeeReportUseCase;
import com.moriba.skultem.application.usecase.RecomputeStudentLedgerBalancesUseCase;
import com.moriba.skultem.application.usecase.StudentLedgerReportUseCase;
import com.moriba.skultem.application.usecase.UpdateFeeCategoryUseCase;
import com.moriba.skultem.application.usecase.UpdateFeeStructureUseCase;
import com.moriba.skultem.application.usecase.UpdateFeeStructureUseCase.UpdateRecord;
import com.moriba.skultem.domain.model.FeeDiscount.Kind;
import com.moriba.skultem.domain.model.FeeStructure.Type;
import com.moriba.skultem.domain.vo.Gender;
import com.moriba.skultem.infrastructure.idempotency.Idempotent;
import com.moriba.skultem.infrastructure.rest.dto.ApiResponse;
import com.moriba.skultem.infrastructure.rest.dto.AssignFeeToStudentDTO;
import com.moriba.skultem.infrastructure.rest.dto.CreateFeeCategoryDTO;
import com.moriba.skultem.infrastructure.rest.dto.CreateFeeDiscountDTO;
import com.moriba.skultem.infrastructure.rest.dto.CreateFeeStructureDTO;
import com.moriba.skultem.infrastructure.rest.dto.UpdateFeeCategoryDTO;
import com.moriba.skultem.infrastructure.rest.dto.UpdateFeeStructureDTO;
import com.moriba.skultem.infrastructure.security.SectionNeutral;
import com.moriba.skultem.infrastructure.security.SectionScoped;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/fee")
@RequiredArgsConstructor
public class FeeController {

        private final FeeService feeSvc;
        private final ListFeeCategoryBySchoolUseCase feeCategoryBySchoolUseCase;
        private final CreateFeeCategoryUseCase createFeeCategoryUseCase;
        private final ListFeeStructureBySchoolUseCase listFeeStructureBySchoolUseCase;
        private final ListStudentLedgerBySchoolUseCase listStudentLedgerBySchoolUseCase;
        private final ListFeeDiscountBySchoolUseCase listFeeDiscountBySchoolUseCase;
        private final CreateFeeStructureUseCase createFeeStructureUseCase;
        private final UpdateFeeStructureUseCase updateFeeStructureUseCase;
        private final DeleteFeeStructureUseCase deleteFeeStructureUseCase;
        private final GetFeeStructureUseCase getFeeStructureUseCase;
        private final FeeDiscountReportUseCase feeDiscountReportUseCase;
        private final CountStudentFeesUseCase countStudentFeesUseCase;
        private final CreateFeeDiscountUseCase createFeeDiscountUseCase;
        private final DeleteFeeDiscountUseCase deleteFeeDiscountUseCase;
        private final CountStudentByFeeUseCase countStudentByFeeUseCase;
        private final StudentLedgerReportUseCase studentLedgerReportUseCase;
        private final PlatformFeeReportUseCase platformFeeReportUseCase;
        private final ListPlatformFeeEntriesUseCase listPlatformFeeEntriesUseCase;
        private final AssignFeeToStudentUseCase assignFeeToStudentUseCase;
        private final RecomputeStudentLedgerBalancesUseCase recomputeStudentLedgerBalancesUseCase;
        private final UpdateFeeCategoryUseCase updateFeeCategoryUseCase;
        private final DeleteFeeCategoryUseCase deleteFeeCategoryUseCase;
        private final FixWrongGroupFeesUseCase fixWrongGroupFeesUseCase;

        // A category is just a school-wide label (Tuition, Exam Fee) with no level/class of its own -
        // see FeeCategory - so it's section-neutral like the list endpoint below, not scoped.
        @SectionNeutral
        @PostMapping("/category")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<Object> create(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @Valid @RequestBody CreateFeeCategoryDTO param) {
                var res = createFeeCategoryUseCase.execute(school, param.name(), param.description());
                return new ApiResponse<>("success", 200, "Fee category created successfully", res);
        }

        @SectionNeutral
        @PutMapping("/category/{categoryId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<Object> updateCategory(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String categoryId,
                        @Valid @RequestBody UpdateFeeCategoryDTO param) {
                var res = updateFeeCategoryUseCase.execute(school, categoryId, param.name(), param.description());
                return new ApiResponse<>("success", 200, "Fee category updated successfully", res);
        }

        @SectionNeutral
        @DeleteMapping("/category/{categoryId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<Object> deleteCategory(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String categoryId) {
                deleteFeeCategoryUseCase.execute(school, categoryId);
                return new ApiResponse<>("success", 200, "Fee category deleted successfully", null);
        }

        @Idempotent(operation = "fee.structure.create")
        @SectionScoped
        @PostMapping("/structure")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.createFee(#school, #param.type(), #param.classIds())")
        public ApiResponse<List<FeeStructureDTO>> createStructure(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @Valid @RequestBody CreateFeeStructureDTO param) {

                Gender gender = genderOf(param.gender());

                var payload = new StructureRecord(school, Type.valueOf(param.type()), param.classIds(),
                                param.studentIds(), param.feeCategory(), param.termId(),
                                param.amount(), param.dueDate(), param.allowInstallment(), param.description(),
                                param.hasSupply(), param.supplyItems(), param.newStudentsOnly(),
                                param.oldStudentsOnly(), gender, param.streamId(), installmentsOf(param.installments()));
                var res = createFeeStructureUseCase.execute(payload);
                String message = res.size() > 1
                                ? "Fee structure created for " + res.size() + " classes successfully"
                                : "Fee structure created successfully";
                return new ApiResponse<>("success", 200, message, res);
        }

        @SectionScoped
        @PutMapping("/structure/{feeId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.manageFeeStructure(#school, #feeId)")
        public ApiResponse<FeeStructureDTO> updateStructure(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String feeId,
                        @Valid @RequestBody UpdateFeeStructureDTO param) {

                Gender gender = genderOf(param.gender());

                var payload = new UpdateRecord(school, feeId, param.feeCategory(), param.termId(),
                                param.amount(), param.dueDate(), param.allowInstallment(), param.description(),
                                param.hasSupply(), param.supplyItems(), param.newStudentsOnly(), param.oldStudentsOnly(),
                                gender, installmentsOf(param.installments()));
                var res = updateFeeStructureUseCase.execute(payload);
                return new ApiResponse<>("success", 200, "Fee structure updated successfully", res);
        }

        @SectionScoped
        @GetMapping("/structure/{feeId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.feeStructure(#school, #feeId)")
        public ApiResponse<FeeStructureDTO> getStructure(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String feeId) {

                var res = getFeeStructureUseCase.execute(school, feeId);
                return new ApiResponse<>("success", 200, "Fee structure fetched successfully", res);
        }

        @SectionScoped
        @DeleteMapping("/structure/{feeId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.manageFeeStructure(#school, #feeId)")
        public ApiResponse<Object> deleteStructure(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String feeId) {

                deleteFeeStructureUseCase.execute(school, feeId);
                return new ApiResponse<>("success", 200, "Fee structure deleted successfully", null);
        }

        @Idempotent(operation = "fee.structure.assign")
        @SectionScoped
        @PostMapping("/structure/assign")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.manageFeeStructure(#school, #param.feeId()) and @sectionScope.student(#school, #param.studentId())")
        public ApiResponse<StudentFeeDTO> assignStructureToStudent(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @Valid @RequestBody AssignFeeToStudentDTO param) {
                var payload = new AssignFeeToStudentRecord(school, param.studentId(), param.feeId());
                var res = assignFeeToStudentUseCase.execute(payload);
                return new ApiResponse<>("success", 200, "Fee assigned to student successfully", res);
        }

        @SectionScoped
        @GetMapping("/structure")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<List<FeeStructureDTO>> listStructure(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page,
                        @RequestParam(required = false) String academicYearId,
                        @RequestParam(required = false) String termId,
                        @RequestParam(required = false) String classId,
                        @RequestParam(required = false) String studentType,
                        @RequestParam(required = false) String gender,
                        @RequestParam(required = false) String sortBy,
                        @RequestParam(required = false) String direction) {

                Boolean newStudentsOnly = "NEW".equalsIgnoreCase(studentType) ? Boolean.TRUE : null;
                Boolean oldStudentsOnly = "OLD".equalsIgnoreCase(studentType) ? Boolean.TRUE : null;
                Gender genderFilter = genderOf(gender);

                var res = listFeeStructureBySchoolUseCase.execute(school, academicYearId, pageIndex(page),
                                pageSize(size), termId, classId, newStudentsOnly, oldStudentsOnly, genderFilter, sortBy, direction);
                var list = res.getContent();
                Map<String, Object> meta = Map.of(
                                "page", res.getNumber() + 1,
                                "size", res.getSize(),
                                "count", res.getTotalElements(),
                                "pages", res.getTotalPages());

                return new ApiResponse<>("success", 200, "Fee structures fetched successfully",
                                list,
                                meta);
        }

        @SectionScoped
        @GetMapping("/structure/count/{feeId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.feeStructure(#school, #feeId)")
        public ApiResponse<Long> countFees(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String feeId) {

                var res = countStudentByFeeUseCase.execute(school, feeId);
                return new ApiResponse<>("success", 200, "Count student by fee structure fetched successfully",
                                res);
        }

        @SectionScoped
        @GetMapping("/student/{studentId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.student(#school, #studentId)")
        public ApiResponse<BigDecimal> countStudentFees(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String studentId) {

                var res = countStudentFeesUseCase.execute(school, studentId);
                return new ApiResponse<>("success", 200, "Count student by fee structure fetched successfully",
                                res);
        }

        @SectionScoped
        @PostMapping("/discount")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT') and @sectionScope.student(#school, #param.studentId()) and @sectionScope.feeStructures(#school, #param.feeIds())")
        public ApiResponse<Object> applyDiscount(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @Valid @RequestBody CreateFeeDiscountDTO param) {

                var kind = Kind.valueOf(param.kind());
                var payload = new DiscountRecord(school, kind, param.name(), param.expiryDate(),
                                param.studentId(),
                                param.fees().stream().map(f -> new CreateFeeDiscountUseCase.FeeValue(f.feeId(), f.value())).toList(),
                                param.reason());
                createFeeDiscountUseCase.execute(payload);
                return new ApiResponse<>("success", 200, "create fee discount successfully", null);
        }

        @SectionNeutral
        @DeleteMapping("/discount/{discountId}")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<Object> deleteDiscount(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @PathVariable String discountId) {

                deleteFeeDiscountUseCase.execute(school, discountId);
                return new ApiResponse<>("success", 200, "Fee discount deleted successfully", null);
        }

        @SectionNeutral
        @GetMapping("/discount")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<List<FeeDiscountDTO>> listAllDiscount(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page) {

                var res = listFeeDiscountBySchoolUseCase.execute(school, pageIndex(page), pageSize(size));
                var list = res.getContent();
                Map<String, Object> meta = Map.of(
                                "page", res.getNumber() + 1,
                                "size", res.getSize(),
                                "count", res.getTotalElements(),
                                "pages", res.getTotalPages());

                return new ApiResponse<>("success", 200, "Fee discounts fetch successfully", list,
                                meta);
        }

        @SectionScoped
        @GetMapping("/details")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'TEACHER') and @sectionScope.classSession(#school, #session)")
        public ApiResponse<ClassFeeDetails> getClassFeeDetails(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page,
                        @RequestParam(required = true) String term,
                        @RequestParam(required = true) String session,
                        @RequestParam(required = false) String academicYearId) {

                var res = feeSvc.getClassFeeDetail(school, session, term, academicYearId, pageIndex(page) + 1, size);

                return new ApiResponse<>("success", 200, "Class fee details fetch successfully", res);
        }

        @SectionNeutral
        @GetMapping("/discount/report")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<FeeDiscountReportDTO> calculateDiscountReport(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school) {

                var res = feeDiscountReportUseCase.calculateReport(school);

                return new ApiResponse<>("success", 200, "Fee discount report fetch successfully", res);
        }

        @SectionScoped
        @GetMapping("/ledger")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<StudentLedgerPagedDTO> listLedger(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = false) String academicYearId,
                        @RequestParam(required = false) String search,
                        @RequestParam(required = false) String classId,
                        @RequestParam(required = false) String type,
                        @RequestParam(required = false) String termId,
                        @RequestParam(required = false, defaultValue = "desc") String sort,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page) {

                var res = listStudentLedgerBySchoolUseCase.execute(school, academicYearId, pageIndex(page),
                                pageSize(size), search, classId, type, termId, "asc".equalsIgnoreCase(sort));
                Map<String, Object> meta = Map.of(
                                "page", res.page() + 1,
                                "size", res.size(),
                                "count", res.totalElements(),
                                "pages", res.totalPages());

                return new ApiResponse<>("success", 200, "Student ledger fetch successfully",
                                res,
                                meta);
        }

        @SectionNeutral
        @PostMapping("/ledger/recompute")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR')")
        public ApiResponse<RecomputeStudentLedgerBalancesUseCase.Result> recomputeLedgerBalances(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school) {

                var res = recomputeStudentLedgerBalancesUseCase.execute(school);
                return new ApiResponse<>("success", 200,
                                res.entriesCorrected() + " ledger entrie(s) corrected across "
                                                + res.studentsCorrected() + " student(s)",
                                res);
        }

        // Students charged a "new students only" fee while marked old, or the other way round (how a student ends up
        // with both the new and the old student fee). GET lists them; POST takes off the ones with no payment/discount.
        @SectionNeutral
        @GetMapping("/wrong-group-charges")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<FixWrongGroupFeesUseCase.Result> wrongGroupCharges(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school) {
                var res = fixWrongGroupFeesUseCase.preview(school);
                return new ApiResponse<>("success", 200, res.items().size() + " wrong new/old student charge(s) found", res);
        }

        @SectionNeutral
        @PostMapping("/wrong-group-charges/fix")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR')")
        public ApiResponse<FixWrongGroupFeesUseCase.Result> fixWrongGroupCharges(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school) {
                var res = fixWrongGroupFeesUseCase.fix(school);
                return new ApiResponse<>("success", 200, res.removed() + " charge(s) removed"
                                + (res.needsAttention() > 0 ? ", " + res.needsAttention() + " need a look first" : ""), res);
        }

        @SectionNeutral
        @GetMapping("/ledger/report")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<StudentLedgerReportDTO> calculateLedgerReport(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = false) String academicYearId,
                        // The list's own filters, so the totals match the rows it shows.
                        @RequestParam(required = false) String search,
                        @RequestParam(required = false) String classId,
                        @RequestParam(required = false) String type,
                        @RequestParam(required = false) String termId) {

                var res = studentLedgerReportUseCase.calculateReport(school, academicYearId, search, classId, type,
                                termId);
                return new ApiResponse<>("success", 200, "Student ledger report successfully",
                                res);
        }

        // The platform fee (Skultem's, collected by the school on its behalf) - kept off the student
        // ledger above so the two are never mistaken for each other.
        @SectionNeutral
        @GetMapping("/platform/report")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<PlatformFeeReportDTO> platformFeeReport(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = false) String academicYearId,
                        // The entries list's own filters, so the totals match the rows it shows.
                        @RequestParam(required = false) String search,
                        @RequestParam(required = false) String classId,
                        @RequestParam(required = false) String type,
                        @RequestParam(required = false) String termId) {

                var res = platformFeeReportUseCase.execute(school, academicYearId, search, classId, type, termId);
                return new ApiResponse<>("success", 200, "Platform fee report fetched successfully", res);
        }

        @SectionNeutral
        @GetMapping("/platform/entries")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<List<StudentLedgerDTO>> platformFeeEntries(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = false) String academicYearId,
                        @RequestParam(required = false) String search,
                        @RequestParam(required = false) String classId,
                        @RequestParam(required = false) String type,
                        @RequestParam(required = false) String termId,
                        @RequestParam(required = false, defaultValue = "desc") String sort,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page) {

                var res = listPlatformFeeEntriesUseCase.execute(school, academicYearId, pageIndex(page),
                                pageSize(size), search, classId, type, termId, "asc".equalsIgnoreCase(sort));
                Map<String, Object> meta = Map.of(
                                "page", res.getNumber() + 1,
                                "size", res.getSize(),
                                "count", res.getTotalElements(),
                                "pages", res.getTotalPages());

                return new ApiResponse<>("success", 200, "Platform fee entries fetched successfully",
                                res.getContent(), meta);
        }

        @SectionNeutral
        @GetMapping("/category")
        @PreAuthorize("@permissionService.hasAnySchoolRole(#school, 'OWNER', 'PRINCIPAL', 'SUPER_ADMIN', 'PROPRIETOR', 'ACCOUNTANT')")
        public ApiResponse<List<FeeCategoryDTO>> list(
                        @AuthenticationPrincipal(expression = "activeSchoolId") String school,
                        @RequestParam(required = true, defaultValue = "10") Integer size,
                        @RequestParam(required = true, defaultValue = "1") Integer page) {

                var res = feeCategoryBySchoolUseCase.execute(school, pageIndex(page), pageSize(size));
                var list = res.getContent();
                Map<String, Object> meta = Map.of(
                                "page", res.getNumber() + 1,
                                "size", res.getSize(),
                                "count", res.getTotalElements(),
                                "pages", res.getTotalPages());

                return new ApiResponse<>("success", 200, "Fee category fetched successfully", list,
                                meta);
        }

        /** 1-based page from the client to a 0-based index; page 0 or below means the first page, not a 400. */
        private static int pageIndex(Integer page) {
                return page == null || page < 1 ? 0 : page - 1;
        }

        /** At least one row a page - a size of 0 or below would make the page request throw. */
        private static int pageSize(Integer size) {
                return size == null || size < 1 ? 10 : size;
        }

        /** Gender in any case (male, MALE); blank means not set. */
        private static Gender genderOf(String gender) {
                return gender == null || gender.isBlank() ? null : Gender.valueOf(gender.trim().toUpperCase());
        }

        private static List<com.moriba.skultem.domain.vo.FeeInstallment> installmentsOf(
                        List<com.moriba.skultem.infrastructure.rest.dto.FeeInstallmentInputDTO> parts) {
                return parts == null ? List.of() : parts.stream().map(p -> p.toDomain()).toList();
        }
}
