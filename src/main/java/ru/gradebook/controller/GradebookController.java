package ru.gradebook.controller;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import ru.gradebook.service.GradebookService;
import ru.gradebook.service.GradebookService.*;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/books")
public class GradebookController {
    private final GradebookService books;

    public GradebookController(GradebookService books) { this.books = books; }

    @GetMapping
    public PageView<Summary> list(Principal user, @RequestParam(defaultValue = "0") int page) {
        return books.list(user.getName(), page);
    }

    @GetMapping("/{id}")
    public Detail detail(Principal user, @PathVariable long id, @RequestParam(defaultValue = "0") int page) {
        return books.detail(user.getName(), id, page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Summary create(Principal user, @RequestBody BookInput input) {
        return books.create(user.getName(), input);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revise(Principal user, @PathVariable long id, @RequestParam long revision, @RequestBody BookInput input) {
        books.revise(user.getName(), id, revision, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal user, @PathVariable long id, @RequestParam long revision) {
        books.delete(user.getName(), id, revision);
    }

    @GetMapping("/{id}/available-students")
    public List<Person> available(Principal user, @PathVariable long id) {
        return books.availableStudents(user.getName(), id);
    }

    @PutMapping("/{id}/students/{student}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addStudent(Principal user, @PathVariable long id, @PathVariable long student, @RequestParam long revision) {
        books.addStudent(user.getName(), id, revision, student);
    }

    @DeleteMapping("/{id}/students/{student}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStudent(Principal user, @PathVariable long id, @PathVariable long student, @RequestParam long revision) {
        books.removeStudent(user.getName(), id, revision, student);
    }

    @PostMapping("/{id}/works")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addWork(Principal user, @PathVariable long id, @RequestParam long revision, @RequestBody WorkInput input) {
        books.addWork(user.getName(), id, revision, input);
    }

    @PutMapping("/{id}/works/{work}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reviseWork(Principal user, @PathVariable long id, @PathVariable long work,
                           @RequestParam long revision, @RequestBody WorkInput input) {
        books.reviseWork(user.getName(), id, revision, work, input);
    }

    @DeleteMapping("/{id}/works/{work}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeWork(Principal user, @PathVariable long id, @PathVariable long work, @RequestParam long revision) {
        books.removeWork(user.getName(), id, revision, work);
    }

    @PutMapping("/{id}/students/{student}/works/{work}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCell(Principal user, @PathVariable long id, @PathVariable long student, @PathVariable long work,
                           @RequestParam long revision, @RequestBody CellInput input) {
        books.updateCell(user.getName(), id, revision, student, work, input);
    }

    @PutMapping("/{id}/weights")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setWeights(Principal user, @PathVariable long id, @RequestParam long revision,
                           @RequestBody Map<Long, Integer> input) {
        books.setWeights(user.getName(), id, revision, input);
    }

    @GetMapping("/{id}/history")
    public PageView<History> history(Principal user, @PathVariable long id, @RequestParam(defaultValue = "0") int page) {
        return books.history(user.getName(), id, page);
    }

    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(Principal user, @PathVariable long id) {
        byte[] csv = books.exportCsv(user.getName(), id).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"gradebook-" + id + ".csv\"")
                .body(csv);
    }
}
