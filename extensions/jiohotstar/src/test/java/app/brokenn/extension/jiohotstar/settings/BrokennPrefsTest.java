package app.brokenn.extension.jiohotstar.settings;

import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.util.ArrayList;

/**
 * Covers the speed list pipeline in BrokennPrefs. These run without a device: the preferences are
 * unavailable in a JVM unit test, which is exactly the fallback path we want to pin down.
 */
public class BrokennPrefsTest {

    @Test
    public void applySpeedListReturnsTheStockListWhenNothingIsConfigured() {
        ArrayList<Object> stock = new ArrayList<Object>();
        stock.add("0.5x");
        stock.add("1x");

        // No preferences and no host classes here, so the rebuild cannot run and the untouched
        // stock list must come back by reference.
        ArrayList<Object> result = BrokennPrefs.applySpeedList(stock);

        assertSame(stock, result);
    }

    @Test
    public void applySpeedListToleratesAnEmptyStockList() {
        ArrayList<Object> stock = new ArrayList<Object>();
        assertSame(stock, BrokennPrefs.applySpeedList(stock));
    }

    @Test
    public void skipSecondsFallsBackToTenWhenPreferencesAreUnavailable() {
        // Defaults are 10 and 10, so a first tap is 10 seconds and a second adds another 10.
        org.junit.Assert.assertEquals(10, BrokennPrefs.skipSeconds(1));
        org.junit.Assert.assertEquals(20, BrokennPrefs.skipSeconds(2));
    }

    @Test
    public void tabAndButtonFiltersFailOpenWithoutPreferences() {
        // Unknown titles must never be dropped just because the preference store is missing.
        org.junit.Assert.assertFalse(BrokennPrefs.isPlayerButtonHidden("Speed"));
        org.junit.Assert.assertFalse(BrokennPrefs.isTabHidden("Scorecard"));
        org.junit.Assert.assertFalse(BrokennPrefs.shouldSkipTab("Scorecard", "search/BrandTab/1"));
        org.junit.Assert.assertFalse(BrokennPrefs.isSponsoredPill("swiggy_banner"));
    }
}
