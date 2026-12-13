package ru.gradebook.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class Assessment {
    @Id @GeneratedValue
    private Long id;
    @Column(nullable = false, length = 100)
    private String title;
    @Column(nullable = false)
    private LocalDate dueDate;
    private Integer weight;

    protected Assessment() {}

    public Assessment(String title, LocalDate dueDate) {
        revise(title, dueDate);
    }

    public void revise(String title, LocalDate dueDate) {
        this.title = title;
        this.dueDate = dueDate;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public LocalDate getDueDate() { return dueDate; }
    public Integer getWeight() { return weight; }
    public void setWeight(Integer weight) { this.weight = weight; }
}
