package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.dto.document.DocumentScanResponse;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class DocumentFieldExtractor {
    private static final Pattern DOCUMENT_NUMBER = labeledLine(
            "(?:document|certificate|policy|fitness|tax\\h+token)"
                    + "\\h+(?:number|no\\.?)"
                    + "|(?:\u09a1\u0995\u09c1\u09ae\u09c7\u09a8\u09cd\u099f"
                    + "|\u09b8\u09a8\u09a6"
                    + "|\u09aa\u09b2\u09bf\u09b8\u09bf"
                    + "|\u09ab\u09bf\u099f\u09a8\u09c7\u09b8)"
                    + "\\h*(?:\u09a8\u09ae\u09cd\u09ac\u09b0|\u09a8\u0982)"
    );

    private static final Pattern VEHICLE_REGISTRATION = labeledLine(
            "(?:vehicle\\h+)?registration\\h+(?:number|no\\.?)"
                    + "|vehicle\\h+(?:number|no\\.?)"
                    + "|\u09b0\u09c7\u099c\u09bf\u09b8\u09cd\u099f\u09cd"
                    + "\u09b0\u09c7\u09b6\u09a8"
                    + "\\h*(?:\u09a8\u09ae\u09cd\u09ac\u09b0|\u09a8\u0982)"
    );

    private static final Pattern ISSUE_DATE = labeledLine(
            "issue\\h+date"
                    + "|date\\h+of\\h+issue"
                    + "|issued\\h+on"
                    + "|\u0987\u09b8\u09cd\u09af\u09c1\u09b0"
                    + "\\h+\u09a4\u09be\u09b0\u09bf\u0996"
                    + "|\u09aa\u09cd\u09b0\u09a6\u09be\u09a8\u09c7\u09b0"
                    + "\\h+\u09a4\u09be\u09b0\u09bf\u0996"
    );

    private static final Pattern EXPIRY_DATE = labeledLine(
            "expiry\\h+date"
                    + "|expiration\\h+date"
                    + "|date\\h+of\\h+expiry"
                    + "|valid\\h+until"
                    + "|valid\\h+upto"
                    + "|valid\\h+up\\h+to"
                    + "|\u09ae\u09c7\u09af\u09bc\u09be\u09a6"
                    + "\\h+\u0989\u09a4\u09cd\u09a4\u09c0\u09b0\u09cd\u09a3\u09c7\u09b0"
                    + "\\h+\u09a4\u09be\u09b0\u09bf\u0996"
                    + "|\u09ae\u09c7\u09af\u09bc\u09be\u09a6\u09cb"
                    + "\u09a4\u09cd\u09a4\u09c0\u09b0\u09cd\u09a3\u09c7\u09b0"
                    + "\\h+\u09a4\u09be\u09b0\u09bf\u0996"
    );



    private static final Pattern IDENTIFIER = Pattern.compile(
            "[\\p{L}\\p{M}0-9 ./-]{1,64}"
    );

    private final DocumentDateParser dateParser;

    public DocumentFieldExtractor(DocumentDateParser dateParser) {
        this.dateParser = dateParser;
    }

    public DocumentScanResponse extract(String text) {
        if (text == null || text.isBlank()) {
            return new DocumentScanResponse(
                    null, null, null, null
            );
        }

        String normalized = normalizeDigits(text)
                .replace("\r\n", "\n")
                .replace('\r', '\n');

        return new DocumentScanResponse(
                uniqueIdentifier(normalized, DOCUMENT_NUMBER),
                uniqueIdentifier(normalized, VEHICLE_REGISTRATION),
                uniqueDate(normalized, ISSUE_DATE),
                uniqueDate(normalized, EXPIRY_DATE)
        );
    }

    private String uniqueIdentifier(String text, Pattern pattern) {
        Set<String> values = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {
            String value = matcher.group(1)
                    .strip()
                    .replaceAll("\\h+", " ");

            if (IDENTIFIER.matcher(value).matches()) {
                values.add(value);
            }
        }

        return values.size() == 1
                ? values.iterator().next()
                : null;
    }

    private LocalDate uniqueDate(String text, Pattern pattern) {
        Set<LocalDate> values = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {
            LocalDate date = dateParser.parse(matcher.group(1));

            if (date != null) {
                values.add(date);
            }
        }

        return values.size() == 1
                ? values.iterator().next()
                : null;
    }

    private String normalizeDigits(String text) {
        StringBuilder result = new StringBuilder(text.length());

        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);

            if (character >= '\u09E6' && character <= '\u09EF') {
                int digit = character - '\u09E6';
                result.append((char) ('0' + digit));
            } else {
                result.append(character);
            }
        }

        return result.toString();
    }

    private static Pattern labeledLine(String labels) {
        return Pattern.compile(
                "^\\h*(?:" + labels + ")"
                        + "(?:\\h*[:：=]\\h*|\\h+)"
                        + "([^\\r\\n]{1,200})$",
                Pattern.CASE_INSENSITIVE
                        | Pattern.UNICODE_CASE
                        | Pattern.MULTILINE
        );
    }
}