package ru.gradebook.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.gradebook.model.GradeChange;

public interface GradeChangeRepository extends JpaRepository<GradeChange, Long> {
    Page<GradeChange> findByBookIdOrderByIdDesc(long bookId, Pageable pageable);
    void deleteByBookId(long bookId);
}
