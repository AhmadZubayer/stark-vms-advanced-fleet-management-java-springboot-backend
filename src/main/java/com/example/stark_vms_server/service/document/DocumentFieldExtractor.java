package com.example.stark_vms_server.service.document;

import com.example.stark_vms_server.dto.document.DocumentScanResponse;
import com.example.stark_vms_server.entity.document.VehicleDocument.Type;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class DocumentFieldExtractor {
    private static final Pattern DOCUMENT_NUMBER = labeledLine(
            "(?:(?:registration|fitness)\\h+certificate|document|certificate|policy|fitness|tax\\h+token)"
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
                    + "|valid\\h+(?:till|through|thru|until)"
                    + "|(?:date\\h+of\\h+)?expir(?:y|ation)"
                    + "|expires\\h+on"
                    + "|\u09ae\u09c7\u09af\u09bc\u09be\u09a6\\h+\u09b6\u09c7\u09b7(?:\u09c7\u09b0\\h+\u09a4\u09be\u09b0\u09bf\u0996)?"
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

    private static final Map<Type, Pattern> DOCUMENT_EXPIRY_LABELS = Map.of(
            Type.REGISTRATION_CERTIFICATE, labeledLine(
                    "registration\\h+(?:validity|expiry(?:\\h+date)?|valid\\h+(?:until|upto|up\\h+to|till))"),
            Type.TAX_TOKEN, labeledLine(
                    "(?:tax(?:\\h+token)?\\h+(?:paid|valid))\\h+(?:until|upto|up\\h+to|till)"
                    + "|tax\\h+token\\h+(?:expiry(?:\\h+date)?|validity)"),
            Type.INSURANCE, labeledLine(
                    "(?:policy|insurance|coverage)\\h+(?:end\\h+date|expires\\h+on|valid\\h+(?:until|till)|expiry(?:\\h+date)?)"),
            Type.FITNESS_CERTIFICATE, labeledLine(
                    "fitness(?:\\h+certificate)?\\h+(?:validity|expiry(?:\\h+date)?|valid\\h+(?:until|upto|up\\h+to|till))")
    );

    private static final Pattern POLICY_PERIOD = Pattern.compile(
            "^\\h*(?:(?:policy|insurance|coverage)\\h+period|period\\h+of\\h+(?:insurance|cover))"
                    + "\\h*[:：=]?\\h+(?:from\\h+)?([^\\r\\n]{1,60}?)"
                    + "\\h+(?:to|until|[-–—])\\h+([^\\r\\n]{1,60})$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.MULTILINE);

    private final DocumentDateParser dateParser;

    public DocumentFieldExtractor(DocumentDateParser dateParser) {
        this.dateParser = dateParser;
    }

    public DocumentScanResponse extract(String text) {
        return extract(text, null);
    }

    public DocumentScanResponse extract(String text, Type type) {
        if (text == null || text.isBlank()) {
            return new DocumentScanResponse(
                    null, null, null, null
            );
        }

        String normalized = normalizeDigits(text)
                .replace("\r\n", "\n")
                .replace('\r', '\n');

        var issueDates = new LinkedHashSet<LocalDate>();
        var expiryDates = new LinkedHashSet<LocalDate>();
        addDates(normalized, ISSUE_DATE, issueDates);
        addDates(normalized, EXPIRY_DATE, expiryDates);
        if (type != null) {
            addDates(normalized, DOCUMENT_EXPIRY_LABELS.get(type), expiryDates);
        } else {
            DOCUMENT_EXPIRY_LABELS.values().forEach(pattern -> addDates(normalized, pattern, expiryDates));
        }
        if (type == null || type == Type.INSURANCE) {
            var periods = POLICY_PERIOD.matcher(normalized);
            while (periods.find()) {
                LocalDate start = dateParser.parse(periods.group(1));
                LocalDate end = dateParser.parse(periods.group(2));
                if (start != null && end != null && !end.isBefore(start)) {
                    // A policy coverage start is not necessarily the document issue date.
                    expiryDates.add(end);
                }
            }
        }
        LocalDate issue = onlyDate(issueDates);
        LocalDate expiry = onlyDate(expiryDates);
        if (issue != null && expiry != null && expiry.isBefore(issue)) {
            expiry = null;
        }
        return new DocumentScanResponse(
                uniqueIdentifier(normalized, DOCUMENT_NUMBER),
                uniqueIdentifier(normalized, VEHICLE_REGISTRATION), issue, expiry);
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

    private void addDates(String text, Pattern pattern, Set<LocalDate> dates) {
        if (pattern == null) {
            return;
        }
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            LocalDate date = dateParser.parse(matcher.group(1));
            if (date != null) {
                dates.add(date);
            }
        }
    }

    private static LocalDate onlyDate(Set<LocalDate> dates) {
        return dates.size() == 1 ? dates.iterator().next() : null;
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