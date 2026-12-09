package ca.yorku.cssd2101.shuttle;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * When a vehicle must be serviced, as a tree (Composite). Operations over the tree live in
 * {@link MaintenanceVisitor} implementations (Visitor), so adding a node type means one new
 * record plus one new method in each visitor, and no change to the service.
 */
public sealed interface MaintenanceRule
        permits MaintenanceRule.EveryMinutes, MaintenanceRule.EveryTrips, MaintenanceRule.Whichever {

    /**
     * Visitor entry point (double dispatch): calls the visit method that matches this node's type.
     *
     * @param visitor the operation to run over this rule
     * @param <R>     the result type of the operation
     * @return whatever the visitor's visit method returns
     */
    <R> R accept(MaintenanceVisitor<R> visitor);

    /**
     * Service due once driven minutes would exceed the limit (exactly the limit is still allowed).
     *
     * @param limit minutes allowed between services; positive
     */
    record EveryMinutes(int limit) implements MaintenanceRule {
        /**
         * Checks the limit.
         *
         * @throws IllegalArgumentException if the limit is not positive
         */
        public EveryMinutes {
            if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        }
        public <R> R accept(MaintenanceVisitor<R> v) { return v.visit(this); }
    }

    /**
     * Service due once completed trips would exceed the limit.
     *
     * @param limit trips allowed between services; positive
     */
    record EveryTrips(int limit) implements MaintenanceRule {
        /**
         * Checks the limit.
         *
         * @throws IllegalArgumentException if the limit is not positive
         */
        public EveryTrips {
            if (limit <= 0) throw new IllegalArgumentException("limit must be positive");
        }
        public <R> R accept(MaintenanceVisitor<R> v) { return v.visit(this); }
    }

    /**
     * Whichever child limit is reached first. All children must hold.
     *
     * @param rules the child rules; at least one
     */
    record Whichever(List<MaintenanceRule> rules) implements MaintenanceRule {
        /**
         * Copies the child list defensively and checks it.
         *
         * @throws NullPointerException     if the list or an element is null
         * @throws IllegalArgumentException if the list is empty
         */
        public Whichever {
            rules = List.copyOf(rules);   // defensive copy, rejects nulls
            if (rules.isEmpty()) throw new IllegalArgumentException("Whichever needs at least one rule");
        }
        public <R> R accept(MaintenanceVisitor<R> v) { return v.visit(this); }
    }

    /**
     * One method per node type. Double dispatch: accept() picks the node, visit() picks the operation.
     *
     * @param <R> the result type of the operation
     */
    public interface MaintenanceVisitor<R> {
        /**
         * Handles a minutes limit.
         *
         * @param rule the node
         * @return the result for that node
         */
        R visit(MaintenanceRule.EveryMinutes rule);
        /**
         * Handles a trips limit.
         *
         * @param rule the node
         * @return the result for that node
         */
        R visit(MaintenanceRule.EveryTrips rule);
        /**
         * Handles a group of rules, usually by visiting each child.
         *
         * @param rule the node
         * @return the result for that node
         */
        R visit(MaintenanceRule.Whichever rule);
    }

    /** Visitor 1: answers yes/no, "is this usage still within every limit?" */
    public static final class LimitCheck implements MaintenanceVisitor<Boolean> {
        private final Usage usage;

        /**
         * Creates a check for one usage.
         *
         * @param usage the wear to test
         */
        public LimitCheck(Usage usage) { this.usage = usage; }

        /**
         * Tests a rule.
         *
         * @param rule  the rule
         * @param usage the wear to test
         * @return true if the usage is within every limit (exactly at a limit passes)
         */
        public static boolean within(MaintenanceRule rule, Usage usage) {
            return rule.accept(new LimitCheck(usage));
        }

        @Override public Boolean visit(MaintenanceRule.EveryMinutes r) { return usage.minutes() <= r.limit(); }
        @Override public Boolean visit(MaintenanceRule.EveryTrips r) { return usage.trips() <= r.limit(); }
        @Override public Boolean visit(MaintenanceRule.Whichever r) {
            for (MaintenanceRule child : r.rules()) {          // recursion into the tree
                if (!child.accept(this)) return false;
            }
            return true;
        }
    }

    /** Visitor 2: explains the margin in words, e.g. "30 min left of 240; exceeded trips by 2 (limit 6)". */
    public static final class MarginExplainer implements MaintenanceVisitor<String> {
        private final Usage usage;

        /**
         * Creates an explainer for one usage.
         *
         * @param usage the wear to explain
         */
        public MarginExplainer(Usage usage) { this.usage = usage; }

        /**
         * Explains the margin of a rule.
         *
         * @param rule  the rule
         * @param usage the wear
         * @return text such as {@code 30 min left of 240; exceeded trips by 2 (limit 6)}
         */
        public static String explain(MaintenanceRule rule, Usage usage) {
            return rule.accept(new MarginExplainer(usage));
        }

        @Override public String visit(MaintenanceRule.EveryMinutes r) {
            int left = r.limit() - usage.minutes();
            return left >= 0 ? left + " min left of " + r.limit()
                             : "minutes exceeded by " + (-left) + " (limit " + r.limit() + ")";
        }
        @Override public String visit(MaintenanceRule.EveryTrips r) {
            int left = r.limit() - usage.trips();
            return left >= 0 ? left + " trips left of " + r.limit()
                             : "trips exceeded by " + (-left) + " (limit " + r.limit() + ")";
        }
        @Override public String visit(MaintenanceRule.Whichever r) {
            List<String> parts = new ArrayList<>();
            for (MaintenanceRule child : r.rules()) parts.add(child.accept(this));
            return String.join("; ", parts);
        }
    }

    /** Visitor 3: writes a rule as text such as {@code any(M240,T6)}. Inverse of {@link RuleParser}. */
    public static final class RuleFormatter implements MaintenanceVisitor<String> {
        /**
         * Writes a rule as text.
         *
         * @param rule the rule
         * @return text such as {@code any(M240,T6)} that {@link RuleParser#parse} reads back
         */
        public static String format(MaintenanceRule rule) { return rule.accept(new RuleFormatter()); }

        @Override public String visit(MaintenanceRule.EveryMinutes r) { return "M" + r.limit(); }
        @Override public String visit(MaintenanceRule.EveryTrips r) { return "T" + r.limit(); }
        @Override public String visit(MaintenanceRule.Whichever r) {
            List<String> parts = new ArrayList<>();
            for (MaintenanceRule child : r.rules()) parts.add(child.accept(this));
            return "any(" + String.join(",", parts) + ")";
        }
    }

    /**
     * Parses the rule text. Grammar: {@code rule := M<n> | T<n> | any(rule {, rule})}.
     * Recursive descent: the grammar is recursive, so the parser is too.
     */
    public static final class RuleParser {
        private final String text;
        private int pos;

        private RuleParser(String text) { this.text = text; }

        /**
         * Reads a rule written as text. Case and surrounding spaces are ignored.
         *
         * @param input the text, such as {@code any(M240,T6)}
         * @return the rule
         * @throws IllegalArgumentException if the text is not a valid rule
         */
        public static MaintenanceRule parse(String input) {
            RuleParser p = new RuleParser(input.strip().toUpperCase(Locale.ROOT));
            MaintenanceRule rule = p.rule();
            if (p.pos != p.text.length()) throw p.error("unexpected text");
            return rule;
        }

        private MaintenanceRule rule() {
            if (text.startsWith("ANY(", pos)) {
                pos += 4;
                List<MaintenanceRule> children = new ArrayList<>();
                children.add(rule());
                while (pos < text.length() && text.charAt(pos) == ',') {
                    pos++;
                    children.add(rule());
                }
                if (pos >= text.length() || text.charAt(pos) != ')') throw error("expected ')'");
                pos++;
                return new MaintenanceRule.Whichever(children);
            }
            if (pos < text.length() && (text.charAt(pos) == 'M' || text.charAt(pos) == 'T')) {
                char kind = text.charAt(pos++);
                int start = pos;
                while (pos < text.length() && Character.isDigit(text.charAt(pos))) pos++;
                if (start == pos || pos - start > 6) throw error("expected a number");
                int n = Integer.parseInt(text.substring(start, pos));
                return kind == 'M' ? new MaintenanceRule.EveryMinutes(n) : new MaintenanceRule.EveryTrips(n);
            }
            throw error("expected M<n>, T<n> or any(...)");
        }

        private IllegalArgumentException error(String msg) {
            return new IllegalArgumentException("bad rule '" + text + "' at position " + pos + ": " + msg);
        }
    }

    /**
     * Visitor 4: describes a rule in plain English for people, e.g.
     * {@code 240 minutes of driving or 6 trips, whichever comes first}.
     */
    public static final class RuleDescriber implements MaintenanceVisitor<String> {
        /**
         * Describes a rule in plain English.
         *
         * @param rule the rule
         * @return text such as {@code 240 minutes of driving or 6 trips, whichever comes first}
         */
        public static String describe(MaintenanceRule rule) { return rule.accept(new RuleDescriber()); }

        @Override public String visit(MaintenanceRule.EveryMinutes r) { return r.limit() + " minutes of driving"; }
        @Override public String visit(MaintenanceRule.EveryTrips r) { return r.limit() + " trips"; }
        @Override public String visit(MaintenanceRule.Whichever r) {
            List<String> parts = new ArrayList<>();
            for (MaintenanceRule child : r.rules()) {
                String text = child.accept(this);
                parts.add(child instanceof MaintenanceRule.Whichever ? "(" + text + ")" : text);
            }
            return String.join(" or ", parts) + ", whichever comes first";
        }
    }
}
