package com.avrahamart.nightscreen;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ApprovedImprovementsTest {
    @Test public void batteryDefaultsNeverBlockAutomaticStart() {
        assertFalse(BatteryProtection.blocksForLevel(false, "close", true));
        assertFalse(BatteryProtection.blocksForLevel(true, "dim", true));
        assertFalse(BatteryProtection.blocksForLevel(true, "block", false));
        assertTrue(BatteryProtection.blocksForLevel(true, "block", true));
        assertTrue(BatteryProtection.blocksForLevel(true, "close", true));
    }
    @Test public void profilesDoNotRestorePermissionsOrAutomaticActivation() {
        assertTrue(DisplayProfiles.includes("screenBrightness"));
        assertTrue(DisplayProfiles.includes("fontColor"));
        assertFalse(DisplayProfiles.includes("autoStartOnIdle"));
        assertFalse(DisplayProfiles.includes("showPlayer"));
        assertFalse(DisplayProfiles.includes("accessibilityDetection"));
        assertFalse(DisplayProfiles.includes("autoStartPaused"));
        assertFalse(DisplayProfiles.includes("batteryProtectionAction"));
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
