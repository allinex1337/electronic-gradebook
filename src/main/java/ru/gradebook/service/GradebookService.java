package ru.gradebook.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface GradebookService {
    record BookInput(String subject, String groupName, Integer semester) {}
    record WorkInput(String title, LocalDate dueDate) {}
    record CellInput(Integer value, String comment) {}
    record Person(long id, String name) {}
    record Summary(long id, String subject, String groupName, int semester, long revision) {}
    record Work(long id, String title, LocalDate dueDate, Integer weight) {}
    record Cell(long workId, Integer value, String comment) {}
    record Row(Person student, List<Cell> cells, BigDecimal score, Integer finalGrade) {}
    record History(Instant at, String author, String student, String work, Integer before, Integer after) {}
    record PageView<T>(List<T> items, int page, int pages, long total) {}
    record Detail(Summary book, boolean editable, List<Work> works, PageView<Row> rows) {}

    PageView<Summary> list(String login, int page);
    Detail detail(String login, long id, int page);
    List<Person> availableStudents(String login, long id);
    Summary create(String login, BookInput input);
    void revise(String login, long id, long revision, BookInput input);
    void delete(String login, long id, long revision);
    void addStudent(String login, long id, long revision, long studentId);
    void removeStudent(String login, long id, long revision, long studentId);
    void addWork(String login, long id, long revision, WorkInput input);
    void reviseWork(String login, long id, long revision, long workId, WorkInput input);
    void removeWork(String login, long id, long revision, long workId);
    void updateCell(String login, long id, long revision, long studentId, long workId, CellInput input);
    void setWeights(String login, long id, long revision, Map<Long, Integer> weights);
    PageView<History> history(String login, long id, int page);
    String exportCsv(String login, long id);
}
