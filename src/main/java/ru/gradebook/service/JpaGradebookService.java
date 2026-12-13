package ru.gradebook.service;

import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.gradebook.model.*;
import ru.gradebook.repository.*;

import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class JpaGradebookService implements GradebookService {
    private static final int PAGE_SIZE = 10;
    private final AccountRepository accounts;
    private final GradebookRepository books;
    private final GradeChangeRepository changes;

    public JpaGradebookService(AccountRepository accounts, GradebookRepository books, GradeChangeRepository changes) {
        this.accounts = accounts;
        this.books = books;
        this.changes = changes;
    }

    @Override
    public PageView<Summary> list(String login, int page) {
        Account user = account(login);
        Pageable first = pageRequest(page, Sort.by("subject", "id"));
        Page<Gradebook> result = user.getRole() == Account.Role.TEACHER
                ? books.findByOwnerId(user.getId(), first) : books.findForStudent(user.getId(), first);
        if (page > 0 && page >= result.getTotalPages()) {
            return list(login, Math.max(0, result.getTotalPages() - 1));
        }
        return new PageView<>(result.stream().map(this::summary).toList(), result.getNumber(),
                result.getTotalPages(), result.getTotalElements());
    }

    @Override
    public Detail detail(String login, long id, int page) {
        Account user = account(login);
        Gradebook book = book(id);
        boolean editable = isOwner(user, book);
        List<Account> students;
        if (editable) {
            students = roster(book);
        } else if (user.getRole() == Account.Role.STUDENT && book.getStudentIds().contains(user.getId())) {
            students = List.of(user);
        } else {
            throw denied();
        }
        int pages = (students.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int current = Math.min(Math.max(0, page), Math.max(0, pages - 1));
        int offset = current * PAGE_SIZE;
        List<Row> rows = students.subList(offset, Math.min(offset + PAGE_SIZE, students.size()))
                .stream().map(student -> row(book, student)).toList();
        List<Work> works = book.getAssessments().stream()
                .map(a -> new Work(a.getId(), a.getTitle(), a.getDueDate(), a.getWeight())).toList();
        return new Detail(summary(book), editable, works, new PageView<>(rows, current, pages, students.size()));
    }

    @Override
    public List<Person> availableStudents(String login, long id) {
        Gradebook book = book(id);
        requireOwner(account(login), book);
        return accounts.findByRoleOrderByDisplayNameAscIdAsc(Account.Role.STUDENT).stream()
                .filter(student -> !book.getStudentIds().contains(student.getId())).map(this::person).toList();
    }

    @Override @Transactional
    public Summary create(String login, BookInput input) {
        Account user = account(login);
        if (user.getRole() != Account.Role.TEACHER) {
            throw denied();
        }
        Gradebook book = new Gradebook(user.getId(), required(input.subject(), 100, "предмет"),
                required(input.groupName(), 20, "группу"), semester(input.semester()));
        return summary(books.save(book));
    }

    @Override @Transactional
    public void revise(String login, long id, long revision, BookInput input) {
        changing(login, id, revision).revise(required(input.subject(), 100, "предмет"),
                required(input.groupName(), 20, "группу"), semester(input.semester()));
    }

    @Override @Transactional
    public void delete(String login, long id, long revision) {
        Gradebook book = changing(login, id, revision);
        changes.deleteByBookId(id);
        books.delete(book);
    }

    @Override @Transactional
    public void addStudent(String login, long id, long revision, long studentId) {
        Gradebook book = changing(login, id, revision);
        student(studentId);
        book.addStudent(studentId);
    }

    @Override @Transactional
    public void removeStudent(String login, long id, long revision, long studentId) {
        changing(login, id, revision).removeStudent(studentId);
    }

    @Override @Transactional
    public void addWork(String login, long id, long revision, WorkInput input) {
        changing(login, id, revision).addAssessment(new Assessment(
                required(input.title(), 100, "название работы"), date(input.dueDate())));
    }

    @Override @Transactional
    public void reviseWork(String login, long id, long revision, long workId, WorkInput input) {
        changing(login, id, revision).assessment(workId)
                .revise(required(input.title(), 100, "название работы"), date(input.dueDate()));
    }

    @Override @Transactional
    public void removeWork(String login, long id, long revision, long workId) {
        changing(login, id, revision).removeAssessment(workId);
    }

    @Override @Transactional
    public void updateCell(String login, long id, long revision, long studentId, long workId, CellInput input) {
        Account actor = account(login);
        Gradebook book = changing(actor, id, revision);
        Assessment work = book.assessment(workId);
        Mark previous = book.mark(studentId, workId);
        Mark next = new Mark(input.value(), input.comment());
        book.putMark(studentId, workId, next);
        if (!Objects.equals(previous.getValue(), next.getValue())) {
            changes.save(new GradeChange(id, actor.getDisplayName(), student(studentId).getDisplayName(),
                    work.getTitle(), previous.getValue(), next.getValue()));
        }
    }

    @Override @Transactional
    public void setWeights(String login, long id, long revision, Map<Long, Integer> weights) {
        Gradebook book = changing(login, id, revision);
        List<Assessment> works = book.getAssessments();
        if (weights.size() != works.size() || works.stream().anyMatch(a -> {
            Integer weight = weights.get(a.getId());
            return weight == null || weight < 1 || weight > 100;
        })) {
            throw new IllegalArgumentException("Задайте целый вес от 1 до 100 для каждой работы.");
        }
        if (weights.values().stream().mapToInt(Integer::intValue).sum() != 100) {
            throw new IllegalArgumentException("Сумма весов должна равняться 100%.");
        }
        works.forEach(a -> a.setWeight(weights.get(a.getId())));
    }

    @Override
    public PageView<History> history(String login, long id, int page) {
        requireOwner(account(login), book(id));
        Page<GradeChange> result = changes.findByBookIdOrderByIdDesc(id, pageRequest(page, Sort.unsorted()));
        if (page > 0 && page >= result.getTotalPages()) {
            return history(login, id, Math.max(0, result.getTotalPages() - 1));
        }
        return new PageView<>(result.stream().map(c -> new History(c.getChangedAt(), c.getAuthor(),
                c.getStudent(), c.getAssessment(), c.getBeforeValue(), c.getAfterValue())).toList(),
                result.getNumber(), result.getTotalPages(), result.getTotalElements());
    }

    @Override
    public String exportCsv(String login, long id) {
        Gradebook book = book(id);
        requireOwner(account(login), book);
        StringBuilder out = new StringBuilder("\uFEFF");
        List<Object> headings = new ArrayList<>(List.of("Студент"));
        book.getAssessments().forEach(a -> {
            headings.add(a.getTitle() + " (" + a.getDueDate() + ")");
            headings.add("Комментарий: " + a.getTitle());
        });
        headings.addAll(List.of("Взвешенный балл", "Итог"));
        Csv.line(out, headings.toArray());
        for (Account account : roster(book)) {
            Row row = row(book, account);
            List<Object> values = new ArrayList<>(List.of(row.student().name()));
            row.cells().forEach(cell -> {
                values.add(cell.value());
                values.add(cell.comment());
            });
            values.add(row.score() == null ? "" : row.score().toPlainString().replace('.', ','));
            values.add(row.finalGrade());
            Csv.line(out, values.toArray());
        }
        return out.toString();
    }

    private PageRequest pageRequest(int page, Sort sort) {
        return PageRequest.of(Math.max(0, Math.min(page, Integer.MAX_VALUE / PAGE_SIZE)), PAGE_SIZE, sort);
    }

    private List<Account> roster(Gradebook book) {
        return accounts.findAllById(book.getStudentIds()).stream()
                .sorted(Comparator.comparing(Account::getDisplayName).thenComparing(Account::getId)).toList();
    }

    private Account account(String login) {
        return accounts.findByLogin(login).orElseThrow(this::denied);
    }

    private Account student(long id) {
        return accounts.findById(id).filter(user -> user.getRole() == Account.Role.STUDENT)
                .orElseThrow(() -> new NoSuchElementException("Учётная запись студента не найдена."));
    }

    private Gradebook book(long id) {
        return books.findById(id).orElseThrow(this::missing);
    }

    private Gradebook changing(String login, long id, long revision) {
        return changing(account(login), id, revision);
    }

    private Gradebook changing(Account user, long id, long revision) {
        Gradebook book = books.findForChange(id).orElseThrow(this::missing);
        requireOwner(user, book);
        if (book.getRevision() != revision) {
            throw new VersionConflictException();
        }
        book.advanceRevision();
        return book;
    }

    private void requireOwner(Account user, Gradebook book) {
        if (!isOwner(user, book)) {
            throw denied();
        }
    }

    private boolean isOwner(Account user, Gradebook book) {
        return user.getRole() == Account.Role.TEACHER && user.getId().equals(book.getOwnerId());
    }

    private AccessDeniedException denied() { return new AccessDeniedException("Нет доступа к ведомости."); }
    private NoSuchElementException missing() { return new NoSuchElementException("Ведомость не найдена."); }
    private Person person(Account user) { return new Person(user.getId(), user.getDisplayName()); }

    private Summary summary(Gradebook book) {
        return new Summary(book.getId(), book.getSubject(), book.getGroupName(), book.getSemester(), book.getRevision());
    }

    private Row row(Gradebook book, Account student) {
        List<Cell> cells = new ArrayList<>();
        List<GradeCalculator.Component> components = new ArrayList<>();
        for (Assessment a : book.getAssessments()) {
            Mark mark = book.mark(student.getId(), a.getId());
            cells.add(new Cell(a.getId(), mark.getValue(), mark.getNote()));
            components.add(new GradeCalculator.Component(mark.getValue(), a.getWeight()));
        }
        GradeCalculator.Result result = GradeCalculator.calculate(components).orElse(null);
        return new Row(person(student), cells, result == null ? null : result.score(),
                result == null ? null : result.grade());
    }

    private String required(String value, int max, String label) {
        String trimmed = value == null ? "" : value.strip();
        if (trimmed.isEmpty() || trimmed.length() > max) {
            throw new IllegalArgumentException("Укажите " + label + " (от 1 до " + max + " символов).");
        }
        return trimmed;
    }

    private int semester(Integer semester) {
        if (semester == null) {
            throw new IllegalArgumentException("Укажите семестр.");
        }
        return semester;
    }

    private LocalDate date(LocalDate date) {
        if (date == null || date.getYear() < 1900 || date.getYear() > 2100) {
            throw new IllegalArgumentException("Укажите корректную дату работы с 1900 по 2100 год.");
        }
        return date;
    }
}
