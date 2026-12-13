package ru.gradebook.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ru.gradebook.model.Gradebook;
import java.util.Optional;

public interface GradebookRepository extends JpaRepository<Gradebook, Long> {
    Page<Gradebook> findByOwnerId(long ownerId, Pageable pageable);

    @Query("select b from Gradebook b where :id member of b.studentIds")
    Page<Gradebook> findForStudent(@Param("id") long studentId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Gradebook b where b.id = :id")
    Optional<Gradebook> findForChange(@Param("id") long bookId);
}
