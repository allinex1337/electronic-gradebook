package ru.gradebook.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.gradebook.model.Account;
import ru.gradebook.repository.AccountRepository;
import ru.gradebook.service.GradebookService;
import ru.gradebook.service.GradebookService.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@Configuration
@ConditionalOnProperty(name = "gradebook.demo", havingValue = "true")
public class DemoData {
    private static final Logger LOG = LoggerFactory.getLogger(DemoData.class);
    private static final String TEACHER = "teacher";

    @Bean
    ApplicationRunner loadDemo(AccountRepository accounts, GradebookService service, PasswordEncoder encoder,
                               PlatformTransactionManager transactionManager) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        return args -> {
            transaction.executeWithoutResult(status -> seed(accounts, service, encoder));
            LOG.info("Demo data is ready");
        };
    }

    private void seed(AccountRepository accounts, GradebookService service, PasswordEncoder encoder) {
        if (accounts.count() != 0) {
            return;
        }
        accounts.save(new Account(TEACHER, "Анна Волкова", encoder.encode("teacher-demo"), Account.Role.TEACHER));
        List<String> names = List.of("Алексей Алексеев", "Борис Белов", "Вера Васильева", "Глеб Громов",
                "Дарья Данилова", "Ева Егорова", "Иван Иванов", "Кира Крылова", "Лев Лебедев",
                "Мария Морозова", "Нина Никитина", "Олег Орлов");
        List<Account> students = accounts.saveAll(IntStream.range(0, names.size())
                .mapToObj(i -> new Account(i == 0 ? "student" : "student" + (i + 1), names.get(i),
                        encoder.encode("student-demo"), Account.Role.STUDENT)).toList());
        long id = service.create(TEACHER, new BookInput("Технологии программирования", "2455", 3)).id();
        service.create(TEACHER, new BookInput("Объектно-ориентированное программирование", "2455", 3));
        for (Account student : students) {
            service.addStudent(TEACHER, id, revision(service, id), student.getId());
        }
        service.addWork(TEACHER, id, revision(service, id), new WorkInput("Лабораторная 1", LocalDate.of(2026, 10, 12)));
        service.addWork(TEACHER, id, revision(service, id), new WorkInput("Лабораторная 2", LocalDate.of(2026, 10, 26)));
        service.addWork(TEACHER, id, revision(service, id), new WorkInput("Курсовой проект", LocalDate.of(2026, 12, 14)));
        List<Work> works = service.detail(TEACHER, id, 0).works();
        service.setWeights(TEACHER, id, revision(service, id),
                Map.of(works.get(0).id(), 20, works.get(1).id(), 20, works.get(2).id(), 60));
        for (int i = 0; i < students.size(); i++) {
            long student = students.get(i).getId();
            service.updateCell(TEACHER, id, revision(service, id), student, works.get(0).id(), new CellInput(5 - i % 3, ""));
            if (i % 4 != 3) {
                service.updateCell(TEACHER, id, revision(service, id), student, works.get(1).id(),
                        new CellInput(4 + i % 2, i == 0 ? "Работа зачтена с замечаниями." : ""));
            }
            if (i % 2 == 0) {
                service.updateCell(TEACHER, id, revision(service, id), student, works.get(2).id(), new CellInput(5, ""));
            }
        }
    }

    private long revision(GradebookService service, long id) {
        return service.detail(TEACHER, id, 0).book().revision();
    }
}
