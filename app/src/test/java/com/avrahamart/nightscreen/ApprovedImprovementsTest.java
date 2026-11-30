package com.avrahamart.nightscreen;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ApprovedImprovementsTest {
    @Test public void batteryDefaultsNeverBlockAutomaticStart() {
        assertFalse(BatteryProtection.blocksForLevel(false, BatteryProtection.CLOSE, true));
        assertFalse(BatteryProtection.blocksForLevel(true, BatteryProtection.DIM, true));
        assertFalse(BatteryProtection.blocksForLevel(true, BatteryProtection.BLOCK, false));
        assertTrue(BatteryProtection.blocksForLevel(true, BatteryProtection.BLOCK, true));
        assertTrue(BatteryProtection.blocksForLevel(true, BatteryProtection.CLOSE, true));
    }
    @Test public void everyBatteryActionCombinationCanBeSelectedIndependently() {
        for (int mask = 0; mask <= BatteryProtection.ALL; mask++) {
            assertEquals((mask & BatteryProtection.DIM) != 0, BatteryProtection.dimsForLevel(true, mask, true));
            assertEquals((mask & BatteryProtection.CLOSE) != 0, BatteryProtection.closesForLevel(true, mask, true));
            assertEquals((mask & (BatteryProtection.BLOCK | BatteryProtection.CLOSE)) != 0,
                    BatteryProtection.blocksForLevel(true, mask, true));
            assertFalse(BatteryProtection.dimsForLevel(false, mask, true));
            assertFalse(BatteryProtection.closesForLevel(false, mask, true));
            assertFalse(BatteryProtection.blocksForLevel(false, mask, true));
            assertFalse(BatteryProtection.dimsForLevel(true, mask, false));
            assertFalse(BatteryProtection.closesForLevel(true, mask, false));
            assertFalse(BatteryProtection.blocksForLevel(true, mask, false));
            for (int action : new int[]{BatteryProtection.DIM, BatteryProtection.BLOCK, BatteryProtection.CLOSE}) {
                assertEquals(mask | action, BatteryProtection.withAction(mask, action, true));
                assertEquals(mask & ~action, BatteryProtection.withAction(mask, action, false));
            }
        }
    }
    @Test public void legacyBatteryActionIsPreserved() {
        assertEquals(BatteryProtection.DIM, BatteryProtection.legacyActions("dim"));
        assertEquals(BatteryProtection.BLOCK, BatteryProtection.legacyActions("block"));
        assertEquals(BatteryProtection.CLOSE, BatteryProtection.legacyActions("close"));
        assertEquals(BatteryProtection.DIM, BatteryProtection.legacyActions(null));
    }
    @Test public void profilesDoNotRestorePermissionsOrAutomaticActivation() {
        assertTrue(DisplayProfiles.includes("screenBrightness"));
        assertTrue(DisplayProfiles.includes("fontColor"));
        assertFalse(DisplayProfiles.includes("autoStartOnIdle"));
        assertFalse(DisplayProfiles.includes("showPlayer"));
        assertFalse(DisplayProfiles.includes("accessibilityDetection"));
        assertFalse(DisplayProfiles.includes("autoStartPaused"));
        assertFalse(DisplayProfiles.includes("batteryProtectionAction"));
        assertFalse(DisplayProfiles.includes(BatteryProtection.ACTIONS_KEY));
    }
    @Test public void visibilityCombinesBothDisplayHosts() {
        try {
            ScreensaverSession.setActivityVisible(true);
            assertTrue(ScreensaverSession.isVisible());
            ScreensaverSession.setDreamVisible(true);
            ScreensaverSession.setActivityVisible(false);
            assertTrue(ScreensaverSession.isVisible());
            ScreensaverSession.setDreamVisible(false);
            assertFalse(ScreensaverSession.isVisible());
        } finally {
            ScreensaverSession.setActivityVisible(false);
            ScreensaverSession.setDreamVisible(false);
        }
    }
}
