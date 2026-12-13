package ru.gradebook.model;

import jakarta.persistence.*;

@Entity
@Table(name = "accounts")
public class Account {
    public enum Role { TEACHER, STUDENT }

    @Id @GeneratedValue
    private Long id;
    @Column(nullable = false, unique = true, length = 80)
    private String login;
    @Column(nullable = false)
    private String displayName;
    @Column(nullable = false)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    protected Account() {}

    public Account(String login, String displayName, String passwordHash, Role role) {
        this.login = login;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getLogin() { return login; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
}
