package tr.av.lawfirm.publicbff.common.properties;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tr.av.lawfirm.publicbff.common.Texts;

public record OpeningHoursEntry(List<DayOfWeek> days, LocalTime opens, LocalTime closes) {

    private static final List<String> DAY_CODES = List.of("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su");
    private static final String DAY = "(" + String.join("|", DAY_CODES) + ")";
    private static final String TIME = "((?:[01]\\d|2[0-3]):[0-5]\\d)";
    private static final Pattern ENTRY =
            Pattern.compile(DAY + "(?:-" + DAY + ")?\\s+(?:closed|" + TIME + "-" + TIME + ")");

    public OpeningHoursEntry {
        days = List.copyOf(days);
    }

    public boolean closed() {
        return opens == null;
    }

    static List<OpeningHoursEntry> parseAll(String value) {
        if (!Texts.hasText(value)) {
            return List.of();
        }
        List<OpeningHoursEntry> entries = new ArrayList<>();
        Set<DayOfWeek> seen = EnumSet.noneOf(DayOfWeek.class);
        for (String part : value.split(";")) {
            String text = part.strip();
            // WHY: a trailing ';' must not count as a bad entry.
            if (text.isEmpty()) {
                continue;
            }
            OpeningHoursEntry entry = parseEntry(text);
            for (DayOfWeek day : entry.days()) {
                if (!seen.add(day)) {
                    throw invalid(text, "a day is listed twice");
                }
            }
            entries.add(entry);
        }
        return List.copyOf(entries);
    }

    private static OpeningHoursEntry parseEntry(String text) {
        Matcher m = ENTRY.matcher(text);
        if (!m.matches()) {
            throw invalid(text, "use a form like 'Mo-Fr 09:00-18:00', 'Sa 10:00-13:00' or 'Su closed'");
        }
        int first = DAY_CODES.indexOf(m.group(1));
        int last = m.group(2) == null ? first : DAY_CODES.indexOf(m.group(2));
        if (last < first) {
            throw invalid(text, "the day range is reversed");
        }
        List<DayOfWeek> days = List.of(DayOfWeek.values()).subList(first, last + 1);
        if (m.group(3) == null) {
            return new OpeningHoursEntry(days, null, null);
        }
        LocalTime opens = LocalTime.parse(m.group(3));
        LocalTime closes = LocalTime.parse(m.group(4));
        if (!closes.isAfter(opens)) {
            throw invalid(text, "the closing time must be after the opening time");
        }
        return new OpeningHoursEntry(days, opens, closes);
    }

    private static IllegalArgumentException invalid(String entry, String reason) {
        return new IllegalArgumentException("OFFICE_OPENING_HOURS has a bad entry '" + entry + "': " + reason);
    }
}
