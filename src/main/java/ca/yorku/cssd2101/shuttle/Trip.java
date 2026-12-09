package ca.yorku.cssd2101.shuttle;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One scheduled run between two stops. Times are minutes since midnight of the service day.
 *
 * <p>Invariants, checked in the constructor: {@code from != to},
 * {@code 0 <= depart < arrive <= 1440}, and {@code passengers >= 0}.
 *
 * @param id         trip identifier, normalized by {@link Ids#require}
 * @param from       stop the trip leaves from, normalized
 * @param to         stop the trip arrives at, normalized, and different from {@code from}
 * @param depart     departure time in minutes since midnight
 * @param arrive     arrival time in minutes since midnight; after {@code depart}, at most 1440
 * @param passengers expected number of passengers; not negative
 */
public record Trip(String id, String from, String to, int depart, int arrive, int passengers) {
    /**
     * Validates and normalizes the components.
     *
     * @throws NullPointerException     if an id or stop name is null
     * @throws IllegalArgumentException if an id or stop name has the wrong format, or an invariant is broken
     */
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

    /**
     * Length of the trip.
     *
     * @return minutes between departure and arrival
     */
    public int duration() {
        return arrive - depart;
    }

    /** Minutes since midnight (0-1440) of one service day */
    public static final class TimeOfDay {
        private static final Pattern HHMM = Pattern.compile("(\\d{1,2}):(\\d{2})");

        private TimeOfDay() { }

        /**
         * Reads a time written as HH:MM.
         *
         * @param text the time, such as {@code 08:30}; surrounding spaces are ignored
         * @return minutes since midnight
         * @throws IllegalArgumentException unless text is HH:MM between 00:00 and 24:00
         */
        public static int parse(String text) {
            Matcher m = HHMM.matcher(text.strip());
            if (!m.matches()) throw new IllegalArgumentException("time must look like 08:30: '" + text + "'");
            int minutes = Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
            if (Integer.parseInt(m.group(2)) > 59 || minutes > 1440) {
                throw new IllegalArgumentException("time out of range: '" + text + "'");
            }
            return minutes;
        }

        /**
         * Writes a time as HH:MM.
         *
         * @param minutes minutes since midnight
         * @return the time such as {@code 08:30}
         */
        public static String format(int minutes) {
            return String.format("%02d:%02d", minutes / 60, minutes % 60);
        }
    }

    /** Normalizes identifiers and stop names: stripped, upper case, 1-32 of A-Z 0-9 _ -. */
    public static final class Ids {
        private Ids() { }

        /**
         * Normalizes an identifier or stop name: stripped and upper-cased.
         *
         * @param value the text to normalize
         * @param field the field name, used in error messages
         * @return the normalized value
         * @throws NullPointerException     if {@code value} is null
         * @throws IllegalArgumentException if the format is invalid
         */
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
