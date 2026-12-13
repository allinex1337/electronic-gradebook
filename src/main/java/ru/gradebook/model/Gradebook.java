package ru.gradebook.model;

import jakarta.persistence.*;
import java.util.*;

@Entity
public class Gradebook {
    @Id @GeneratedValue
    private Long id;
    @Column(nullable = false)
    private Long ownerId;
    @Column(nullable = false, length = 100)
    private String subject;
    @Column(nullable = false, length = 20)
    private String groupName;
    @Column(nullable = false)
    private int semester;
    private long revision;

    @ElementCollection
    @CollectionTable(name = "gradebook_students", joinColumns = @JoinColumn(name = "book_id"))
    @Column(name = "student_id", nullable = false)
    private Set<Long> studentIds = new HashSet<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "book_id")
    @OrderBy("id ASC")
    private List<Assessment> assessments = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "gradebook_marks", joinColumns = @JoinColumn(name = "book_id"))
    @MapKeyColumn(name = "cell_key", length = 50)
    private Map<String, Mark> marks = new HashMap<>();

    protected Gradebook() {}

    public Gradebook(long ownerId, String subject, String groupName, int semester) {
        this.ownerId = ownerId;
        revise(subject, groupName, semester);
    }

    public void revise(String subject, String groupName, int semester) {
        if (semester < 1 || semester > 12) {
            throw new IllegalArgumentException("Укажите семестр от 1 до 12.");
        }
        this.subject = subject;
        this.groupName = groupName;
        this.semester = semester;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getSubject() { return subject; }
    public String getGroupName() { return groupName; }
    public int getSemester() { return semester; }
    public long getRevision() { return revision; }
    public void advanceRevision() { revision++; }
    public Set<Long> getStudentIds() { return Collections.unmodifiableSet(studentIds); }
    public List<Assessment> getAssessments() { return Collections.unmodifiableList(assessments); }

    public void addStudent(long studentId) {
        if (!studentIds.add(studentId)) {
            throw new IllegalArgumentException("Этот студент уже добавлен.");
        }
    }

    public void removeStudent(long studentId) {
        if (!studentIds.remove(studentId)) {
            throw new NoSuchElementException("Студент не найден в ведомости.");
        }
        marks.keySet().removeIf(key -> key.startsWith(studentId + ":"));
    }

    public void addAssessment(Assessment assessment) {
        if (assessments.size() >= 100) {
            throw new IllegalArgumentException(
                    "В ведомости может быть до 100 работ, поскольку минимальный вес работы равен 1%.");
        }
        assessments.add(assessment);
    }

    public Assessment assessment(long assessmentId) {
        return assessments.stream().filter(work -> Objects.equals(work.getId(), assessmentId))
                .findFirst().orElseThrow(() -> new NoSuchElementException("Работа не найдена."));
    }

    public void removeAssessment(long assessmentId) {
        assessments.remove(assessment(assessmentId));
        marks.keySet().removeIf(key -> key.endsWith(":" + assessmentId));
    }

    public Mark mark(long studentId, long assessmentId) {
        return marks.getOrDefault(studentId + ":" + assessmentId, new Mark(null, ""));
    }

    public void putMark(long studentId, long assessmentId, Mark mark) {
        if (!studentIds.contains(studentId)) {
            throw new NoSuchElementException("Студент не найден в ведомости.");
        }
        assessment(assessmentId);
        String key = studentId + ":" + assessmentId;
        if (mark.isEmpty()) {
            marks.remove(key);
        } else {
            marks.put(key, mark);
        }
    }
}
