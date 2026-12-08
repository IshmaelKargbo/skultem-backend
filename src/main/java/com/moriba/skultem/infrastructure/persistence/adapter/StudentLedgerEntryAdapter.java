package com.moriba.skultem.infrastructure.persistence.adapter;

import com.moriba.skultem.domain.vo.Level;

import java.math.BigDecimal;
import java.util.Collection;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.moriba.skultem.domain.model.StudentLedgerEntry;
import com.moriba.skultem.domain.repository.StudentLedgerEntryRepository;
import com.moriba.skultem.domain.vo.Filter;
import com.moriba.skultem.infrastructure.persistence.entity.StudentLedgerEntryEntity;
import com.moriba.skultem.infrastructure.persistence.jpa.StudentLedgerEntryJpaRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Path;
import com.moriba.skultem.infrastructure.persistence.mapper.StudentLedgerEntryMapper;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class StudentLedgerEntryAdapter implements StudentLedgerEntryRepository {

    private final StudentLedgerEntryJpaRepository repo;

    @PersistenceContext
    private EntityManager em;

    @Override
    public void save(StudentLedgerEntry domain) {
        var entity = StudentLedgerEntryMapper.toEntity(domain);
        repo.save(entity);
    }

    @Override
    public void deleteAll(List<StudentLedgerEntry> domains) {
        repo.deleteAllById(domains.stream().map(StudentLedgerEntry::getId).toList());
    }

    @Override
    public void saveAll(List<StudentLedgerEntry> domains) {
        var entities = domains.stream().map(StudentLedgerEntryMapper::toEntity).toList();
        repo.saveAll(entities);
    }

    @Override
    public List<StudentLedgerEntry> findAllByStudentIdAndSchoolIdOrderByPaidAtAscCreatedAtAsc(String studentId,
            String schoolId) {
        return repo.findAllByStudentIdAndSchoolIdOrderByPaidAtAscCreatedAtAsc(studentId, schoolId).stream()
                .map(StudentLedgerEntryMapper::toDomain)
                .toList();
    }

    @Override
    public Page<StudentLedgerEntry> findAllBySchoolIdOrderByPaidAtDesc(String schoolId, Pageable pageable) {
        return repo.findAllBySchoolIdOrderByPaidAtDesc(schoolId, pageable).map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> findAllByAcademicYearAndStudentAndSchool(String academicYearId, String studentId,
            String schoolId,
            Pageable pageable) {
        return repo.findAllByStudentIdAndAcademicYearIdAndSchoolId(studentId, academicYearId, schoolId, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> findAllByStudentAndSchool(String studentId, String schoolId, Pageable pageable) {
        return repo.findAllByStudentIdAndSchoolId(studentId, schoolId, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> findAllByAcademicYearAndSchool(String academicYearId, String schoolId,
            Pageable pageable) {
        return repo.findAllByAcademicYearIdAndSchoolId(academicYearId, schoolId, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Optional<StudentLedgerEntry> findTopByStudentIdAndSchoolIdOrderByPaidAtDesc(String studentId,
            String schoolId) {
        return repo.findTopByStudentIdAndSchoolIdOrderByPaidAtDesc(studentId, schoolId)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> findSchoolEntries(String academicYearId, String schoolId, Pageable pageable) {
        return repo.findSchoolEntries(academicYearId, schoolId, pageable).map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> searchSchoolEntries(String academicYearId, String schoolId, String search,
            String classId, StudentLedgerEntry.TransactionType type, String termId, Pageable pageable) {
        return repo.searchSchoolEntries(academicYearId, schoolId, search, classId, type, termId, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> searchSchoolEntries(String academicYearId, String schoolId, String search,
            String classId, StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels,
            Pageable pageable) {
        return repo.searchSchoolEntries(academicYearId, schoolId, search, classId, type, termId, levels, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> searchPlatformEntries(String academicYearId, String schoolId, String search,
            String classId, StudentLedgerEntry.TransactionType type, String termId, Pageable pageable) {
        return repo.searchPlatformEntries(academicYearId, schoolId, search, classId, type, termId, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> searchPlatformEntries(String academicYearId, String schoolId, String search,
            String classId, StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels,
            Pageable pageable) {
        return repo.searchPlatformEntries(academicYearId, schoolId, search, classId, type, termId, levels, pageable)
                .map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public List<LedgerSum> sumSchoolEntries(String academicYearId, String schoolId, String search, String classId,
            StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels) {
        return sum(StudentLedgerEntryJpaRepository.searchSchoolSpec(academicYearId, schoolId, search, classId, type,
                termId, levels));
    }

    @Override
    public List<LedgerSum> sumPlatformEntries(String academicYearId, String schoolId, String search, String classId,
            StudentLedgerEntry.TransactionType type, String termId, Collection<Level> levels) {
        return sum(StudentLedgerEntryJpaRepository.searchPlatformSpec(academicYearId, schoolId, search, classId, type,
                termId, levels));
    }

    /**
     * SUM(amount), COUNT(*) GROUP BY student, type, direction over the entries the spec picks - one row per
     * group rather than one per entry, so a school with years of payments is summed in the database.
     */
    private List<LedgerSum> sum(Specification<StudentLedgerEntryEntity> spec) {
        var cb = em.getCriteriaBuilder();
        var query = cb.createTupleQuery();
        var root = query.from(StudentLedgerEntryEntity.class);
        Path<String> student = root.get("studentId");
        Path<StudentLedgerEntry.TransactionType> entryType = root.get("transactionType");
        Path<StudentLedgerEntry.Direction> direction = root.get("direction");

        query.multiselect(student, entryType, direction, cb.sum(root.<BigDecimal>get("amount")), cb.count(root));
        var where = spec.toPredicate(root, query, cb);
        if (where != null) {
            query.where(where);
        }
        query.groupBy(student, entryType, direction);

        return em.createQuery(query).getResultList().stream().map(row -> {
            BigDecimal amount = row.get(3, BigDecimal.class);
            if (amount == null) {
                amount = BigDecimal.ZERO;
            }
            boolean debit = row.get(2, StudentLedgerEntry.Direction.class) == StudentLedgerEntry.Direction.DEBIT;
            return new LedgerSum(row.get(0, String.class), row.get(1, StudentLedgerEntry.TransactionType.class),
                    debit ? amount : BigDecimal.ZERO, debit ? BigDecimal.ZERO : amount, row.get(4, Long.class));
        }).toList();
    }

    @Override
    public Page<StudentLedgerEntry> findPlatformEntries(String academicYearId, String schoolId,
            Pageable pageable) {
        return repo.findPlatformEntries(academicYearId, schoolId, pageable).map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> runSchoolReport(String schoolId, List<Filter> filters, Pageable pageable) {
        return repo.runSchoolReport(schoolId, filters, pageable).map(StudentLedgerEntryMapper::toDomain);
    }

    @Override
    public Page<StudentLedgerEntry> runReport(String schoolId, List<Filter> filters, Pageable pageable) {
        return repo.runReport(schoolId, filters, pageable).map(StudentLedgerEntryMapper::toDomain);
    }
}
