package app.notinone;

import static app.notinone.Rules.Decision.*;
import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class RulesTest {
    @Test public void allowListRequiresAtLeastOnePhraseAnywhereInAField() {
        Rules rules = new Rules("delivery, out for pickup", "");
        assertEquals(ALLOWED, rules.decide(Arrays.asList("Shop", "OUT FOR PICKUP today")));
        assertEquals(ALLOWED, rules.decide(Arrays.asList("Delivery delayed", null)));
        assertEquals(NOT_ON_ALLOW_LIST, rules.decide(Arrays.asList("Out for", "pickup")));
        assertTrue(rules.decide(Collections.singleton("New sale")).dismiss());
    }

    @Test public void disallowOnlyLeavesUnmatchedMessagesAndTreatsPunctuationLiterally() {
        Rules rules = new Rules("", "Deal!, 50% off\nA+B");
        assertFalse(rules.decide(Collections.singleton("AAAB")).dismiss());
        assertTrue(rules.decide(Collections.singleton("a+b")).dismiss());
        assertEquals(DISALLOWED, rules.decide(Collections.singleton("Up to 50% OFF today")));
        assertEquals(NO_BLOCK, rules.decide(Collections.singleton("Order confirmed")));
    }

    @Test public void aDisallowMatchWinsEvenInAnotherField() {
        Rules rules = new Rules("order, shipping", "promo");
        assertEquals(DISALLOWED, rules.decide(Arrays.asList("Order", "Your promo code")));
        assertEquals(DISALLOWED, rules.decide(Arrays.asList("Promo", "Shipping")));
        assertEquals(ALLOWED, rules.decide(Arrays.asList("Shop", "Your order shipped")));
        assertEquals(NOT_ON_ALLOW_LIST, rules.decide(Collections.singleton("New arrivals")));
    }

    @Test public void blankEntriesCannotBecomeAccidentalWildcardRules() {
        Rules rules = new Rules(" , \r\n ", " , ");
        assertTrue(rules.isEmpty());
        assertFalse(rules.decide(Collections.singleton("Any notification")).dismiss());
        rules = new Rules("  Train  , train, ,\nBus", " \r\n ");
        assertEquals(Arrays.asList("Train", "Bus"), rules.allow);
        assertEquals(UNREADABLE, rules.decide(Arrays.asList(null, "", " ")));
        assertFalse(UNREADABLE.dismiss());
    }
}
