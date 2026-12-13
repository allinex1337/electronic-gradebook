package ru.gradebook.service;

import java.util.Arrays;
import java.util.stream.Collectors;

final class Csv {
    private Csv() {}

    static void line(StringBuilder out, Object... values) {
        out.append(Arrays.stream(values).map(Csv::cell).collect(Collectors.joining(";")))
                .append("\r\n");
    }

    private static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        String trimmed = text.stripLeading();
        if (value instanceof String && (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0
                || !text.isEmpty() && "\t\r\n".indexOf(text.charAt(0)) >= 0)) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
