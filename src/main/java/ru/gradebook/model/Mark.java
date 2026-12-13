package ru.gradebook.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class Mark {
    @Column(name = "numeric_grade")
    private Integer value;
    @Column(length = 500)
    private String note;

    protected Mark() {}

    public Mark(Integer value, String note) {
        if (value != null && (value < 2 || value > 5)) {
            throw new IllegalArgumentException("Оценка должна быть от 2 до 5.");
        }
        if (note != null && note.length() > 500) {
            throw new IllegalArgumentException("Комментарий должен содержать не более 500 символов.");
        }
        this.value = value;
        this.note = note == null ? "" : note.strip();
    }

    public Integer getValue() { return value; }
    public String getNote() { return note; }
    public boolean isEmpty() { return value == null && note.isEmpty(); }
}
