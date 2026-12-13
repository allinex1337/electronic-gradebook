package ru.gradebook.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

public final class GradeCalculator {
    public record Component(Integer value, Integer weight) {}
    public record Result(BigDecimal score, int grade) {}

    private GradeCalculator() {}

    public static Optional<Result> calculate(List<Component> components) {
        int weightedSum = 0;
        int totalWeight = 0;
        for (Component component : components) {
            Integer value = component.value();
            Integer weight = component.weight();
            if (value == null || value < 2 || value > 5
                    || weight == null || weight < 1 || weight > 100) {
                return Optional.empty();
            }
            totalWeight += weight;
            weightedSum += value * weight;
        }
        if (totalWeight != 100) {
            return Optional.empty();
        }
        BigDecimal score = BigDecimal.valueOf(weightedSum, 2);
        return Optional.of(new Result(score, score.setScale(0, RoundingMode.HALF_UP).intValueExact()));
    }
}
