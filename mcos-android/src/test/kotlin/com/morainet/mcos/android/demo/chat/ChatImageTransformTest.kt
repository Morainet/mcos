package com.morainet.mcos.android.demo.chat

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChatImageTransformTest {
    @Test
    fun doubleTapZoomsAtTheTappedPointAndClearsPanWhenToggledAgain() {
        val viewport = Size(300f, 200f)
        val image = Size(600f, 400f)
        val position = Offset(200f, 65f)
        val enlarged = ChatImageTransform().toggleZoomAt(position, viewport, image)
        val moved = enlarged.transformBy(1f, Offset(30f, 20f), position, viewport, image)

        assertEquals(2f, enlarged.scale, 0f)
        assertOffset(Offset(-50f, 35f), enlarged.constrainedTranslation(viewport, image))
        assertEquals(ChatImageTransform(), moved.toggleZoomAt(position, viewport, image))
    }

    @Test
    fun zoomKeepsThePreviousCentroidAnchoredAndFollowsNewCenter() {
        val viewport = Size(300f, 200f)
        val image = Size(600f, 400f)
        val transform = ChatImageTransform().transformBy(2f, Offset(8f, -6f), Offset(200f, 65f), viewport, image)

        assertEquals(2f, transform.scale, 0f)
        assertOffset(Offset(-42f, 29f), transform.constrainedTranslation(viewport, image))
    }

    @Test
    fun dragStopsAtTheEdgesOfTheFittedImage() {
        val viewport = Size(300f, 500f)
        val image = Size(600f, 300f)
        val drag = Offset(1000f, -1000f)
        val first = ChatImageTransform(2f).transformBy(1f, drag, viewport.center, viewport, image)
        val second = ChatImageTransform(4f).transformBy(1f, drag, viewport.center, viewport, image)

        assertOffset(Offset(150f, 0f), first.constrainedTranslation(viewport, image))
        assertOffset(Offset(450f, -50f), second.constrainedTranslation(viewport, image))
    }

    @Test
    fun zoomIsCappedAndReturningToFitClearsTheDragOffset() {
        val viewport = Size(300f, 200f)
        val image = Size(600f, 400f)
        val enlarged = ChatImageTransform().transformBy(10f, Offset(60f, 20f), viewport.center, viewport, image)
        val restored = enlarged.transformBy(0.1f, Offset(20f, 10f), viewport.center, viewport, image)

        assertEquals(4f, enlarged.scale, 0f)
        assertEquals(ChatImageTransform(), restored)
        assertFalse(restored.isZoomed)
    }

    @Test
    fun restoresZoomAndKeepsTheSameImageAreaWhenTheFittedImageGrows() {
        val portrait = Size(300f, 500f)
        val unfolded = Size(600f, 800f)
        val image = Size(300f, 400f)
        val original = ChatImageTransform().toggleZoomAt(Offset(210f, 275f), portrait, image)
        val saved = with(ChatImageTransform.Saver) { requireNotNull(SaverScope { true }.save(original)) }
        val restored = requireNotNull(ChatImageTransform.Saver.restore(saved))

        assertEquals(2f, restored.scale, 0f)
        assertOffset(Offset(-60f, -25f), restored.constrainedTranslation(portrait, image))
        assertOffset(Offset(-120f, -50f), restored.constrainedTranslation(unfolded, image))
    }

    @Test
    fun temporarilyClampsPanWhenARotatedViewportFitsMoreOfTheImage() {
        val portrait = Size(300f, 500f)
        val landscape = Size(800f, 300f)
        val image = Size(300f, 400f)
        val zoomed = ChatImageTransform().toggleZoomAt(Offset(210f, 275f), portrait, image)

        assertOffset(Offset(0f, -18.75f), zoomed.constrainedTranslation(landscape, image))
        assertOffset(Offset(-60f, -25f), zoomed.constrainedTranslation(portrait, image))
    }

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.001f)
        assertEquals(expected.y, actual.y, 0.001f)
    }
}
