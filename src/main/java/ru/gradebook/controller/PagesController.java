package ru.gradebook.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import ru.gradebook.model.Account;
import ru.gradebook.repository.AccountRepository;
import java.security.Principal;

@Controller
public class PagesController {
    private final AccountRepository accounts;
    private final boolean demo;

    public PagesController(AccountRepository accounts, @Value("${gradebook.demo:false}") boolean demo) {
        this.accounts = accounts;
        this.demo = demo;
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("demo", demo);
        return "login";
    }

    @GetMapping("/")
    public String home(Principal principal, Model model) {
        Account user = accounts.findByLogin(principal.getName()).orElseThrow();
        model.addAttribute("teacher", user.getRole() == Account.Role.TEACHER);
        model.addAttribute("name", user.getDisplayName());
        return "index";
    }
}
