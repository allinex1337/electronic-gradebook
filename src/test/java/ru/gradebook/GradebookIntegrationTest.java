package ru.gradebook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import ru.gradebook.model.Account;
import ru.gradebook.repository.AccountRepository;
import ru.gradebook.service.GradebookService;
import ru.gradebook.service.GradebookService.*;
import ru.gradebook.service.VersionConflictException;

import java.time.LocalDate;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:gradebook-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class GradebookIntegrationTest {
    @Autowired AccountRepository accounts;
    @Autowired GradebookService service;
    @Autowired PasswordEncoder encoder;
    @Autowired MockMvc mvc;

    @BeforeEach
    void seed() {
        if (accounts.count() > 0) return;
        account("owner", Account.Role.TEACHER);
        account("other-teacher", Account.Role.TEACHER);
        account("outsider", Account.Role.STUDENT);
        IntStream.rangeClosed(1, 12).forEach(i -> account("student%02d".formatted(i), Account.Role.STUDENT));
    }

    @Test
    void persistsEditsAcrossTransactionsAndRejectsStaleVersions() {
        long book = create("Математика");
        long student = accountId("student01");
        service.addStudent("owner", book, revision(book), student);
        service.addWork("owner", book, revision(book), new WorkInput("Проект", LocalDate.of(2026, 12, 15)));
        long work = service.detail("owner", book, 0).works().get(0).id();
        service.reviseWork("owner", book, revision(book), work, new WorkInput("Итоговый проект", LocalDate.of(2026, 12, 16)));

        long stale = revision(book);
        assertThatIllegalArgumentException().isThrownBy(() -> service.setWeights("owner", book, stale, Map.of(work, 90)));
        assertThat(revision(book)).isEqualTo(stale);
        service.setWeights("owner", book, stale, Map.of(work, 100));
        assertThatThrownBy(() -> service.updateCell("owner", book, stale, student, work, new CellInput(4, "")))
                .isInstanceOf(VersionConflictException.class);

        service.updateCell("owner", book, revision(book), student, work, new CellInput(5, "Отлично"));
        Row row = service.detail("student01", book, 0).rows().items().get(0);
        assertThat(row.finalGrade()).isEqualTo(5);
        assertThat(row.cells().get(0).comment()).isEqualTo("Отлично");
        service.updateCell("owner", book, revision(book), student, work, new CellInput(null, ""));
        assertThat(service.detail("student01", book, 0).rows().items().get(0).finalGrade()).isNull();
        assertThat(service.history("owner", book, 0).items()).extracting(History::before).containsExactly(5, null);
        service.removeWork("owner", book, revision(book), work);
        service.removeStudent("owner", book, revision(book), student);
        service.delete("owner", book, revision(book));
        assertThatThrownBy(() -> service.detail("owner", book, 0)).isInstanceOf(java.util.NoSuchElementException.class);
    }

    @Test
    void limitsStudentToOwnRowAndExportsFullRoster() {
        long book = create("Физика");
        for (int i = 1; i <= 12; i++) {
            service.addStudent("owner", book, revision(book), accountId("student%02d".formatted(i)));
        }
        assertThat(service.detail("owner", book, 0).rows().items()).hasSize(10);
        assertThat(service.detail("owner", book, 1).rows().items()).hasSize(2);
        assertThat(service.detail("student01", book, 0).rows().items())
                .extracting(row -> row.student().name()).containsExactly("student01");
        assertThat(service.list("student01", 0).items()).extracting(Summary::id).contains(book);
        assertThat(service.exportCsv("owner", book)).contains("student12");
        assertThatThrownBy(() -> service.exportCsv("student01", book)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.detail("outsider", book, 0)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.delete("other-teacher", book, revision(book))).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void authenticatesWithSessionAndEnforcesCsrfAndRoles() throws Exception {
        long book = create("Алгоритмы");
        mvc.perform(get("/api/books")).andExpect(status().isUnauthorized());
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user("owner").password("test-password"))
                .andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/books/" + book).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.editable").value(true));
        mvc.perform(delete("/api/books/" + book).param("revision", "0").session(session))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/books/" + book).param("revision", "0").with(user("student01")).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void returnsToTheRequestedGradebookAfterLogin() throws Exception {
        long book = create("История");
        MockHttpSession session = (MockHttpSession) mvc.perform(get("/").queryParam("book", String.valueOf(book)))
                .andExpect(status().isFound()).andReturn().getRequest().getSession(false);

        mvc.perform(get("/api/books/" + book).session(session)).andExpect(status().isUnauthorized());
        mvc.perform(post("/login").session(session).with(csrf())
                        .param("username", "owner").param("password", "test-password"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("?book=" + book)));
    }

    @Test
    void recalculatesAfterWorkRemovalAndClearsMarksOnReenrollment() {
        long book = create("Информатика");
        long student = accountId("student02");
        service.addStudent("owner", book, revision(book), student);
        for (String title : java.util.List.of("Тест", "Практика")) {
            service.addWork("owner", book, revision(book), new WorkInput(title, LocalDate.of(2026, 12, 1)));
        }
        var works = service.detail("owner", book, 0).works();
        long first = works.get(0).id();
        long second = works.get(1).id();
        service.setWeights("owner", book, revision(book), Map.of(first, 50, second, 50));
        service.updateCell("owner", book, revision(book), student, first, new CellInput(4, "Зачёт"));
        service.updateCell("owner", book, revision(book), student, second, new CellInput(5, ""));
        assertThat(studentRow(book).finalGrade()).isEqualTo(5);
        service.removeWork("owner", book, revision(book), second);
        assertThat(studentRow(book).finalGrade()).isNull();
        service.setWeights("owner", book, revision(book), Map.of(first, 100));
        assertThat(studentRow(book).finalGrade()).isEqualTo(4);
        service.removeStudent("owner", book, revision(book), student);
        assertThatThrownBy(() -> studentRow(book)).isInstanceOf(AccessDeniedException.class);
        service.addStudent("owner", book, revision(book), student);
        Cell cell = studentRow(book).cells().get(0);
        assertThat(cell.value()).isNull();
        assertThat(cell.comment()).isEmpty();
    }

    private Row studentRow(long book) {
        return service.detail("student02", book, 0).rows().items().get(0);
    }

    private long create(String subject) {
        return service.create("owner", new BookInput(subject, "2455", 3)).id();
    }

    private long revision(long book) { return service.detail("owner", book, 0).book().revision(); }
    private long accountId(String login) { return accounts.findByLogin(login).orElseThrow().getId(); }

    private void account(String login, Account.Role role) {
        accounts.save(new Account(login, login, encoder.encode("test-password"), role));
    }
}
