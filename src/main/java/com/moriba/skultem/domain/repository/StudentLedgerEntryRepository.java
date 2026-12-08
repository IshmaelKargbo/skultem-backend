package com.moriba.skultem.domain.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.vo.Filter;
import com.moriba.skultem.domain.vo.Level;

public interface StudentLedgerEntryRepository {
        void save(StudentLedgerEntry domain);

        void saveAll(List<StudentLedgerEntry> domains);

        void deleteAll(List<StudentLedgerEntry> domains);

        List<StudentLedgerEntry> findAllByStudentIdAndSchoolIdOrderByPaidAtAscCreatedAtAsc(String studentId,
                        String schoolId);

        Optional<StudentLedgerEntry> findTopByStudentIdAndSchoolIdOrderByPaidAtDesc(String studentId, String schoolId);

        Page<StudentLedgerEntry> findAllBySchoolIdOrderByPaidAtDesc(String schoolId, Pageable pageable);

        Page<StudentLedgerEntry> findAllByAcademicYearAndStudentAndSchool(String academicYearId, String studentId,
                        String schoolId,
                        Pageable pageable);

        Page<StudentLedgerEntry> findAllByAcademicYearAndSchool(String academicYearId, String schoolId,
                        Pageable pageable);

        /**
         * The school's own ledger entries for a year - everything except the platform fee (see
         * FeeStructure#system), which is Skultem's and lives on its own page.
         */
        Page<StudentLedgerEntry> findSchoolEntries(String academicYearId, String schoolId, Pageable pageable);

        /**
         * {@link #findSchoolEntries} narrowed by any of: the student's name or admission number, the
         * class they're enrolled in, the entry type, and its term - each ignored when null/blank.
         */
        Page<StudentLedgerEntry> searchSchoolEntries(String academicYearId, String schoolId, String search,
                        String classId, StudentLedgerEntry.TransactionType type, String termId, Pageable pageable);

        /** Section-limited variant - only students enrolled that year at these levels (null = no filter). */
        Page<StudentLedgerEntry> searchSchoolEntries(String academicYearId, String schoolId, String search,
                        String classId, StudentLedgerEntry.TransactionType type, String termId,
                        Collection<Level> levels, Pageable pageable);

        /** {@link #searchSchoolEntries} for the platform fee's entries instead of the school's own. */
        Page<StudentLedgerEntry> searchPlatformEntries(String academicYearId, String schoolId, String search,
                        String classId, StudentLedgerEntry.TransactionType type, String termId, Pageable pageable);

        /** Section-limited variant - only students enrolled that year at these levels (null = no filter). */
        Page<StudentLedgerEntry> searchPlatformEntries(String academicYearId, String schoolId, String search,
                        String classId, StudentLedgerEntry.TransactionType type, String termId,
                        Collection<Level> levels, Pageable pageable);

        /**
         * Ledger amounts summed in the database for one student and entry type: what the report totals are built
         * from, so a report never loads the entries themselves. A student/type can come back as more than one row
         * (e.g. one for its debits, one for its credits) - callers just add them up.
         */
        record LedgerSum(String studentId, StudentLedgerEntry.TransactionType type, BigDecimal debit,
                        BigDecimal credit, long entries) {
        }

        /** {@link #searchSchoolEntries} (section-limited, levels null = whole school), summed - see {@link LedgerSum}. */
        List<LedgerSum> sumSchoolEntries(String academicYearId, String schoolId, String search, String classId,
                        StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels);

        /** {@link #searchPlatformEntries} (section-limited, levels null = whole school), summed - see {@link LedgerSum}. */
        List<LedgerSum> sumPlatformEntries(String academicYearId, String schoolId, String search, String classId,
                        StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels);

        /** Only the platform fee's entries for a year: the fee charged to students and payments towards it. */
        Page<StudentLedgerEntry> findPlatformEntries(String academicYearId, String schoolId, Pageable pageable);

        Page<StudentLedgerEntry> findAllByStudentAndSchool(String studentId, String schoolId, Pageable pageable);

        Page<StudentLedgerEntry> runReport(String schoolId, List<Filter> filters, Pageable pageable);

        /** {@link #runReport} for the school's own fees only - the platform fee's entries left out. */
        Page<StudentLedgerEntry> runSchoolReport(String schoolId, List<Filter> filters, Pageable pageable);
}
