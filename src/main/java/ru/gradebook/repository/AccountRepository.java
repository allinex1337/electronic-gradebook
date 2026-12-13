package ru.gradebook.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.gradebook.model.Account;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByLogin(String login);
    List<Account> findByRoleOrderByDisplayNameAscIdAsc(Account.Role role);
}
