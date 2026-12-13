package ru.gradebook.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(indexes = @Index(name = "idx_grade_change_book", columnList = "book_id"))
public class GradeChange {
    @Id @GeneratedValue
    private Long id;
    @Column(name = "book_id", nullable = false)
    private Long bookId;
    private Instant changedAt;
    private String author;
    private String student;
    private String assessment;
    private Integer beforeValue;
    private Integer afterValue;

    protected GradeChange() {}

    public GradeChange(Long bookId, String author, String student, String assessment,
                       Integer beforeValue, Integer afterValue) {
        this.bookId = bookId;
        this.changedAt = Instant.now();
        this.author = author;
        this.student = student;
        this.assessment = assessment;
        this.beforeValue = beforeValue;
        this.afterValue = afterValue;
    }

    public Instant getChangedAt() { return changedAt; }
    public String getAuthor() { return author; }
    public String getStudent() { return student; }
    public String getAssessment() { return assessment; }
    public Integer getBeforeValue() { return beforeValue; }
    public Integer getAfterValue() { return afterValue; }
}
