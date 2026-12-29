package com.morainet.mcos.android.demo.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerMotionTest {
    @Test
    fun batchedFlickUsesTravelButNeverOverridesAReversalOrHold() {
        assertTrue(drawerVelocity(-900f, 120f, 180, reversed = false) > 600f)
        assertTrue(drawerVelocity(0f, 120f, 150, reversed = true) == 0f)
        assertTrue(drawerVelocity(0f, 100f, 110, reversed = false) > 600f)
        assertTrue(drawerVelocity(0f, -100f, 110, reversed = false) < -600f)
        assertTrue(drawerVelocity(-100f, 100f, 110, reversed = true) < 0f)
        assertTrue(drawerVelocity(0f, 120f, 400, reversed = false) == 0f)
    }

    @Test
    fun tianyiBatchedReleaseIncludesMissingMovementInBothDirections() {
        val quick = drawerReleaseProgress(0.091f, 224f, 950f, 203)
        assertTrue(drawerDestination(0f, quick, 550f))
        val close = drawerReleaseProgress(0.909f, -224f, 950f, 203)
        assertFalse(drawerDestination(1f, close, -550f))
        val slow = drawerReleaseProgress(0.091f, 224f, 950f, 500)
        assertFalse(drawerDestination(0f, slow, 0f))
        assertTrue(drawerDestination(0f, drawerReleaseProgress(0.165f, 154f, 950f, 283), 0f))
    }

    @Test
    fun slowDragRequiresDeliberateTravelFromEitherEnd() {
        assertFalse(drawerDestination(0f, 0.25f, 90f))
        assertTrue(drawerDestination(0f, 0.40f, 0f))
        assertTrue(drawerDestination(1f, 0.75f, -90f))
        assertFalse(drawerDestination(1f, 0.60f, 0f))
    }

    @Test
    fun interruptingSpringUsesWhereThePanelWasGrabbed() {
        assertTrue(drawerDestination(0.4f, 0.52f, 100f))
        assertFalse(drawerDestination(0.6f, 0.48f, -100f))
        assertFalse(drawerDestination(0.5f, 0.49f, -80f))
        assertTrue(drawerDestination(0.5f, 0.51f, 80f))
    }

    @Test
    fun flickCanReverseDirectionNearEitherEdge() {
        assertTrue(drawerDestination(0f, 0.12f, 900f))
        assertFalse(drawerDestination(1f, 0.88f, -900f))
        assertFalse(drawerDestination(0f, 0.70f, -900f))
        assertTrue(drawerDestination(1f, 0.30f, 900f))
    }
}
