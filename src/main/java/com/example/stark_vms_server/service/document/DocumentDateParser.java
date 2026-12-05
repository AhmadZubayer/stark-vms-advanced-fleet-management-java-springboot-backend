package com.example.stark_vms_server.service.document;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class DocumentDateParser {

    private static final List<DateTimeFormatter> FORMATS = List.of(
            formatter("uuuu-MM-dd"),
            formatter("d/M/uuuu"),
            formatter("d-M-uuuu"),
            formatter("d.M.uuuu"),
            formatter("d-MMM-uuuu"),
            formatter("d MMM uuuu"),
            formatter("d MMMM uuuu")
    );

    public LocalDate parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = normalize(value);

        for (DateTimeFormatter format : FORMATS) {
            try {
                return LocalDate.parse(normalized, format);
            } catch (DateTimeParseException ignored) {
                // Try the next supported format.
            }
        }

        return null;
    }

    private String normalize(String value) {
        String normalized = Normalizer.normalize(
                value, Normalizer.Form.NFKC
        );

        StringBuilder result = new StringBuilder();

        for (int index = 0; index < normalized.length(); index++) {
            char character = normalized.charAt(index);

            if (character >= '\u09E6' && character <= '\u09EF') {
                int digit = character - '\u09E6';
                result.append((char) ('0' + digit));
            } else if (Character.isWhitespace(character)
                    || Character.isSpaceChar(character)) {
                result.append(' ');
            } else {
                result.append(character);
            }
        }

        return result.toString().strip().replaceAll(" +", " ")
                .replaceAll("(?<=\\d)\\h*([/.-])\\h*(?=\\d)", "$1");
    }

    private static DateTimeFormatter formatter(String pattern) {
        return new DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH)
                .withResolverStyle(ResolverStyle.STRICT);
    }
}