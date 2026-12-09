package ca.yorku.cssd2101.shuttle;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One scheduled run. Times are minutes since midnight of the service day.
 * Invariants: from != to, 0 <= depart < arrive <= 1440, passengers >= 0.
 */
public record Trip(String id, String from, String to, int depart, int arrive, int passengers) {
    public Trip {
        id = Ids.require(id, "trip id");
        from = Ids.require(from, "from");
        to = Ids.require(to, "to");
        if (from.equals(to)) throw new IllegalArgumentException("trip must go somewhere else");
        if (depart < 0 || arrive > 1440 || depart >= arrive) {
            throw new IllegalArgumentException("need 0 <= depart < arrive <= 24:00");
        }
        if (passengers < 0) throw new IllegalArgumentException("passengers must not be negative");
    }

    public int duration() {
        return arrive - depart;
    }

    /** Minutes since midnight (0-1440) of one service day */
    public static final class TimeOfDay {
        private static final Pattern HHMM = Pattern.compile("(\\d{1,2}):(\\d{2})");

        private TimeOfDay() { }

        /** @throws IllegalArgumentException unless text is HH:MM between 00:00 and 24:00 */
        public static int parse(String text) {
            Matcher m = HHMM.matcher(text.strip());
            if (!m.matches()) throw new IllegalArgumentException("time must look like 08:30: '" + text + "'");
            int minutes = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
            if (Integer.parseInt(m.group(2)) > 59 || minutes > 1440) {
                throw new IllegalArgumentException("time out of range: '" + text + "'");
            }
            return minutes;
        }

        public static String format(int minutes) {
            return String.format("%02d:%02d", minutes / 60, minutes % 60);
        }
    }

    /** Normalizes identifiers and stop names: stripped, upper case, 1-32 of A-Z 0-9 _ -. */
    public static final class Ids {
        private Ids() { }

        /** @throws NullPointerException if null; IllegalArgumentException if the format is invalid */
        public static String require(String value, String field) {
            Objects.requireNonNull(value, field);
            String s = value.strip().toUpperCase(Locale.ROOT);
            if (!s.matches("[A-Z0-9_-]{1,32}")) {
                throw new IllegalArgumentException(field + " must be 1-32 letters, digits, '_' or '-': '" + value + "'");
            }
            return s;
        }
    }
}
