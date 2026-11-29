package com.avrahamart.nightscreen;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class IdleScreensaverMonitorTest {
    @Test
    public void launchesAfterIdleEvenIfAnotherAppRemainsInFront() {
        assertTrue(IdleScreensaverMonitor.shouldLaunch(
                true, true, 60_000L, 60_000L));
    }

    @Test
    public void doesNotLaunchBeforeTheSelectedIdleInterval() {
        assertFalse(IdleScreensaverMonitor.shouldLaunch(
                true, true, 59_999L, 60_000L));
    }

    @Test
    public void doesNotLaunchWhenDisabled() {
        assertFalse(IdleScreensaverMonitor.shouldLaunch(
                false, true, 90_000L, 60_000L));
    }

    @Test
    public void doesNotLaunchWhenScreenIsNotInteractive() {
        assertFalse(IdleScreensaverMonitor.shouldLaunch(
                true, false, 90_000L, 60_000L));
    }

    @Test
    public void accessibilityIdleRequiresConnectedServiceAndInteractiveScreen() {
        assertFalse(IdleScreensaverMonitor.canEvaluateAccessibilityIdle(false, true));
        assertFalse(IdleScreensaverMonitor.canEvaluateAccessibilityIdle(true, false));
        assertTrue(IdleScreensaverMonitor.canEvaluateAccessibilityIdle(true, true));
    }

    @Test
    public void accessibilitySignalsRestartTheIdleIntervalWithoutBackdatingIt() {
        assertEquals(120L, IdleScreensaverMonitor.latestIdleStart(100L, 120L, 130L));
        assertEquals(100L, IdleScreensaverMonitor.latestIdleStart(100L, 90L, 130L));
        assertEquals(130L, IdleScreensaverMonitor.latestIdleStart(100L, 150L, 130L));
    }

    @Test public void clockJumpIsDetectedWithoutConfusingNormalElapsedTime() {
        assertFalse(IdleScreensaverMonitor.clockChanged(1000, 100, 3000, 2100));
        assertTrue(IdleScreensaverMonitor.clockChanged(1000, 100, 30000, 2100));
        assertTrue(IdleScreensaverMonitor.clockChanged(30000, 100, 1000, 2100));
    }
    @Test public void failedLaunchHasBoundedWait() {
        assertFalse(IdleScreensaverMonitor.launchTimedOut(100, 10099));
        assertTrue(IdleScreensaverMonitor.launchTimedOut(100, 10100));
    }
    @Test public void accessibilityPollingApproachesTheSelectedDeadline() {
        assertEquals(30000L, IdleScreensaverMonitor.accessibilityPollDelay(1000, 1000, 60000));
        assertEquals(5000L, IdleScreensaverMonitor.accessibilityPollDelay(1000, 56000, 60000));
        assertEquals(2000L, IdleScreensaverMonitor.accessibilityPollDelay(1000, 61000, 60000));
    }
    @Test
    public void invalidIdleDurationNeverLaunches() {
        assertFalse(IdleScreensaverMonitor.shouldLaunch(
                true, true, 90_000L, 0L));
    }
}
