package ru.gradebook;

import org.junit.jupiter.api.Test;
import ru.gradebook.model.GradeCalculator;
import ru.gradebook.model.GradeCalculator.Component;
import ru.gradebook.model.Mark;
import ru.gradebook.model.Assessment;
import ru.gradebook.model.Gradebook;
import java.time.LocalDate;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class GradeCalculatorTest {
    @Test
    void rejectsGradesOutsideScale() {
        for (int grade : List.of(1, 6)) {
            assertThat(GradeCalculator.calculate(List.of(new Component(grade, 100)))).isEmpty();
        }
    }

    @Test
    void keepsItPossibleToAllocateOnePercentPerWork() {
        Gradebook book = new Gradebook(1, "Физика", "2455", 1);
        for (int i = 1; i <= 100; i++) {
            book.addAssessment(new Assessment("Работа " + i, LocalDate.of(2026, 12, 1)));
        }
        assertThatIllegalArgumentException().isThrownBy(() ->
                book.addAssessment(new Assessment("Лишняя работа", LocalDate.of(2026, 12, 2))));
        assertThat(book.getAssessments()).hasSize(100);
    }

    @Test
    void calculatesAndRoundsHalfUp() {
        var result = GradeCalculator.calculate(List.of(new Component(4, 50), new Component(5, 50))).orElseThrow();
        assertThat(result.score()).isEqualByComparingTo(new BigDecimal("4.50"));
        assertThat(result.grade()).isEqualTo(5);
        assertThat(GradeCalculator.calculate(List.of(new Component(4, 51), new Component(5, 49)))
                .orElseThrow().grade()).isEqualTo(4);
    }

    @Test
    void needsAllMarksAndValidWeights() {
        assertThat(GradeCalculator.calculate(List.of(new Component(5, 20)))).isEmpty();
        assertThat(GradeCalculator.calculate(List.of(new Component(null, 100)))).isEmpty();
        assertThat(GradeCalculator.calculate(List.of())).isEmpty();
    }

    @Test
    void rejectsInvalidGradeAndKeepsBlankGradeDistinct() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Mark(1, ""));
        assertThatIllegalArgumentException().isThrownBy(() -> new Mark(6, ""));
        assertThat(new Mark(null, "").isEmpty()).isTrue();
        assertThat(new Mark(null, "Отсутствовал").isEmpty()).isFalse();
    }
}
