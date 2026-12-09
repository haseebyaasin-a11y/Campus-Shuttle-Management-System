package ca.yorku.cssd2101.shuttle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.yorku.cssd2101.shuttle.Vehicle.Usage;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.LimitCheck;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.MarginExplainer;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.RuleFormatter;
import ca.yorku.cssd2101.shuttle.MaintenanceRule.RuleParser;
import org.junit.jupiter.api.Test;

class RuleTest {
    // R1: boundary: exactly at the limit passes, one over fails
    @Test
    void minutesLimitBoundary() {
        var rule = RuleParser.parse("M60");
        assertTrue(LimitCheck.within(rule, new Usage(60, 0)));
        assertFalse(LimitCheck.within(rule, new Usage(61, 0)));
    }

    @Test
    void tripsLimitBoundary() {
        var rule = RuleParser.parse("T3");
        assertTrue(LimitCheck.within(rule, new Usage(0, 3)));
        assertFalse(LimitCheck.within(rule, new Usage(0, 4)));
    }

    // R2: whichever-first means ALL limits must hold
    @Test
    void whicheverFailsWhenAnyChildIsExceeded() {
        var rule = RuleParser.parse("any(M100,T2)");
        assertTrue(LimitCheck.within(rule, new Usage(100, 2)));
        assertFalse(LimitCheck.within(rule, new Usage(101, 2)));
        assertFalse(LimitCheck.within(rule, new Usage(50, 3)));
    }

    // R3: nesting (recursion)
    @Test
    void nestedRulesAreEvaluated() {
        var rule = RuleParser.parse("any(M100,any(T2,M50))");
        assertFalse(LimitCheck.within(rule, new Usage(51, 1)));
        assertTrue(LimitCheck.within(rule, new Usage(50, 2)));
    }

    // R4: explainer names every child
    @Test
    void explainerNamesEveryLimit() {
        var rule = RuleParser.parse("any(M100,T2)");
        assertEquals("70 min left of 100; 1 trips left of 2",
                MarginExplainer.explain(rule, new Usage(30, 1)));
        assertEquals("minutes exceeded by 5 (limit 100); trips exceeded by 1 (limit 2)",
                MarginExplainer.explain(rule, new Usage(105, 3)));
    }

    // R5: text round trip
    @Test
    void formatAndParseAreInverse() {
        String text = "any(M240,T6,any(M10,T1))";
        assertEquals(text, RuleFormatter.format(RuleParser.parse(text)));
    }

    @Test
    void parserIsCaseInsensitive() {
        assertEquals(RuleParser.parse("ANY(M5,T1)"), RuleParser.parse("any(m5,t1)"));
    }

    // R6: bad rule text rejected
    @Test
    void parserRejectsGarbage() {
        for (String bad : new String[] {"", "X5", "M", "M0", "any()", "any(M5", "M5T5", "any(M5,)", "M5)"}) {
            assertThrows(IllegalArgumentException.class, () -> RuleParser.parse(bad));
        }
    }

    @Test
    void usageRejectsNegatives() {
        assertThrows(IllegalArgumentException.class, () -> new Usage(-1, 0));
    }

    // R7: plain-English description for people
    @Test
    void describerWritesPlainEnglish() {
        assertEquals("240 minutes of driving", MaintenanceRule.RuleDescriber.describe(RuleParser.parse("M240")));
        assertEquals("6 trips", MaintenanceRule.RuleDescriber.describe(RuleParser.parse("T6")));
        assertEquals("240 minutes of driving or 6 trips, whichever comes first",
                MaintenanceRule.RuleDescriber.describe(RuleParser.parse("any(M240,T6)")));
        assertEquals("100 minutes of driving or (2 trips or 50 minutes of driving, whichever comes first), whichever comes first",
                MaintenanceRule.RuleDescriber.describe(RuleParser.parse("any(M100,any(T2,M50))")));
    }
}
