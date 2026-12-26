package com.holysteps.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.ComposeView
import com.holysteps.app.R
import com.holysteps.app.data.AppState
import com.holysteps.app.ui.theme.HolyStepsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Render actual Compose components at phone and tablet sizes with no account or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignatureLayoutTest {
    private fun render(width: Int, faith: Boolean, goal: Int) {
        val owner = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = owner.get()
        try {
            val state = AppState(todaySteps = 6880)
            val routes = mutableListOf<String>()
            val compose = ComposeView(activity)
            compose.setContent {
                HolyStepsTheme {
                    Column {
                        SignatureSummary(state, goal, faith) { routes.add(it) }
                        CalendarWeek(state, goal) { routes.add("weekly_report") }
                        WeeklyPatterns(state)
                        SignatureTrainingWeek(state)
                        SignatureHeader(R.drawable.prem_strength, "Fitness", "Move with purpose",
                            { routes.add(it) }, "My training") { routes.add("studio") }
                    }
                }
            }
            activity.setContentView(compose)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70))
            compose.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST))
            compose.layout(0, 0, width, compose.measuredHeight)
            assertTrue("The dashboard must be visible", compose.height in 500..1500)
            val image = Bitmap.createBitmap(width, compose.height, Bitmap.Config.ARGB_8888)
            compose.draw(Canvas(image))
            val out = File("build/dashboard-renders/$width-$faith.png")
            out.parentFile?.mkdirs()
            out.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, now, action, 55f, 55f, 0)
                try { compose.dispatchTouchEvent(event) } finally { event.recycle() }
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70))
            assertEquals(listOf("weekly_report"), routes)
        } finally {
            owner.pause().stop().destroy()
        }
    }

    @Test fun phoneSingleColumn() = render(360, true, 8000)
    @Test fun tabletMetricsAcross() = render(900, true, 8000)
    @Test fun restDayAndNoFaithTile() = render(320, false, 0)
}
