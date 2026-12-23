package app.brokenn.extension.jiohotstar.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;

/** Covers the pure logic behind the Brokenn overrides, including the fallback paths. */
public class BrokennLogicTest {

    // --- speeds -------------------------------------------------------------

    @Test
    public void parseSpeedLinesTakesOneValuePerLine() {
        ArrayList<Float> speeds = BrokennLogic.parseSpeedLines("0.5\n1.81\n2.65\n");
        assertEquals(3, speeds.size());
        assertEquals(0.5f, speeds.get(0), 0.0001f);
        assertEquals(2.65f, speeds.get(2), 0.0001f);
    }

    @Test
    public void parseSpeedLinesRejectsCommaSeparatedInput() {
        // A stray comma makes the line invalid rather than silently splitting it.
        assertEquals(0, BrokennLogic.parseSpeedLines("0.5,1.5").size());
    }

    @Test
    public void parseSpeedsSortsAndDeduplicates() {
        ArrayList<Float> speeds = BrokennLogic.parseSpeeds("2,0.5,1.5,0.5");
        assertEquals(3, speeds.size());
        assertEquals(0.5f, speeds.get(0), 0.0001f);
        assertEquals(2f, speeds.get(2), 0.0001f);
    }

    @Test
    public void parseSpeedsClampsToRangeAndToleratesSuffix() {
        // Out-of-range values are kept at the nearest bound instead of being dropped.
        ArrayList<Float> speeds = BrokennLogic.parseSpeeds("0.1,1.5x,99,abc");
        assertEquals(3, speeds.size());
        assertEquals(0.25f, speeds.get(0), 0.0001f);
        assertEquals(1.5f, speeds.get(1), 0.0001f);
        assertEquals(10f, speeds.get(2), 0.0001f);
    }

    @Test
    public void parseSpeedsKeepsTheStockFallbackForEmptyInput() {
        assertEquals(0, BrokennLogic.parseSpeeds("").size());
        assertEquals(0, BrokennLogic.parseSpeeds("abc\n").size());
        assertEquals(0, BrokennLogic.parseSpeeds(null).size());
    }

    @Test
    public void serializeRoundTripsNearIdenticalSpeeds() {
        // 1.0004 and 1.00049 must survive storage as two distinct values.
        ArrayList<Float> speeds = new ArrayList<Float>();
        speeds.add(1.0004f);
        speeds.add(1.00049f);
        StringBuilder csv = new StringBuilder();
        for (Float speed : speeds) {
            if (csv.length() > 0) csv.append(',');
            csv.append(BrokennLogic.serialize(speed));
        }
        ArrayList<Float> restored = BrokennLogic.parseSpeeds(csv.toString());
        assertEquals(2, restored.size());
    }

    @Test
    public void numberTrimsTrailingZeros() {
        assertEquals("1", BrokennLogic.number(1.0f));
        assertEquals("0.5", BrokennLogic.number(0.5f));
        assertEquals("1.125", BrokennLogic.number(1.125f));
    }

    // --- double tap skip ----------------------------------------------------

    @Test
    public void skipSecondsUsesInitialThenIncrement() {
        assertEquals(5, BrokennLogic.skipSeconds(1, 5, 13));
        assertEquals(18, BrokennLogic.skipSeconds(2, 5, 13));
        assertEquals(31, BrokennLogic.skipSeconds(3, 5, 13));
    }

    @Test
    public void skipSecondsTreatsZeroTapsAsFirstTap() {
        assertEquals(10, BrokennLogic.skipSeconds(0, 10, 10));
        assertEquals(10, BrokennLogic.skipSeconds(-2, 10, 10));
    }

    @Test
    public void clampSkipKeepsValuesInRange() {
        assertEquals(1, BrokennLogic.clampSkip(0));
        assertEquals(60, BrokennLogic.clampSkip(600));
        assertEquals(15, BrokennLogic.clampSkip(15));
    }

    // --- watch page filtering ----------------------------------------------

    @Test
    public void brandTabWinsWhenEnabled() {
        assertTrue(BrokennLogic.shouldSkipTab(true, "search/BrandTab/1", false));
        assertFalse(BrokennLogic.shouldSkipTab(false, "search/BrandTab/1", false));
    }

    @Test
    public void hiddenTitleAppliesWhenUrlIsMissing() {
        assertTrue(BrokennLogic.shouldSkipTab(true, null, true));
        assertFalse(BrokennLogic.shouldSkipTab(true, null, false));
    }

    @Test
    public void sponsoredPillNeedsTheToggle() {
        assertTrue(BrokennLogic.isSponsoredPill("swiggy_banner", true));
        assertTrue(BrokennLogic.isSponsoredPill("INSTAMART_pill", true));
        assertFalse(BrokennLogic.isSponsoredPill("swiggy_banner", false));
        assertFalse(BrokennLogic.isSponsoredPill(null, true));
        assertFalse(BrokennLogic.isSponsoredPill("jiohotstar", true));
    }

    @Test
    public void askPillMatchesTheOrbSegment() {
        assertTrue(BrokennLogic.isAskPill("cvd_ask_illustration"));
        assertFalse(BrokennLogic.isAskPill("cvd_orb"));
        assertFalse(BrokennLogic.isAskPill(null));
    }
}
