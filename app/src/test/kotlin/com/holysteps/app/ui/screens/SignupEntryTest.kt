package com.holysteps.app.ui.screens

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import kotlinx.coroutines.*
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import com.holysteps.app.data.AgeGate
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.*
import com.holysteps.app.ui.theme.HolyStepsTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignupEntryTest {
    @Test fun signupOpensCredentialsBeforeChecks() {
        val owner = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = owner.get()
        // Own the frame clock so other Robolectric activities cannot consume our frames.
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + clock)
        val recomposer = Recomposer(scope.coroutineContext)
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            var confirmed: AgeGate.Outcome? = null
            val compose = ComposeView(activity)
            compose.setParentCompositionContext(recomposer)
            compose.setContent {
                HolyStepsTheme {
                    WelcomeAuthScreen(fresh=true,checks={ AgeGroupChoice { confirmed = it } }) { fail("Unexpected signup") }
                }
            }
            activity.setContentView(compose)
            fun layout() {
                repeat(3) {
                    androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    clock.sendFrame(System.nanoTime())
                }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(180))
                compose.measure(View.MeasureSpec.makeMeasureSpec(390, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(844, View.MeasureSpec.EXACTLY))
                compose.layout(0,0,390,844)
            }
            layout()
            fun nodes() = (compose.getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
            fun label(node: SemanticsNode) = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            val signup = nodes().first { label(it)=="Sign up" }
            assertTrue(signup.config[SemanticsActions.OnClick].action!!.invoke())
            layout()
            assertTrue(nodes().any { label(it) == "Create your account" })
            val labels=nodes().mapNotNull { label(it) }
            assertFalse(labels.contains("13–17"))
            assertEquals(3,nodes().count { it.config.contains(SemanticsActions.SetText) })
            val image=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888)
            compose.draw(Canvas(image))
            val out=File("build/dashboard-renders/signup.png")
            out.parentFile?.mkdirs()
            out.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
            for ((index,value) in listOf("signupfixture","ExampleFixture42!","ExampleFixture42!").withIndex()) {
                val field=nodes().filter { it.config.contains(SemanticsActions.SetText) }[index]
                assertTrue(field.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(value)))
                layout()
            }
            val agreement=nodes().first { it.config.contains(SemanticsProperties.ToggleableState) }
            assertTrue(agreement.config[SemanticsActions.OnClick].action!!.invoke())
            layout()
            val create=nodes().first { label(it)=="Create account" }
            assertTrue(create.config[SemanticsActions.OnClick].action!!.invoke())
            layout()
            val groups = nodes().filter { it.config.contains(SemanticsProperties.Selected) }
            assertEquals(listOf("0–12","13–17","18+"), groups.map { label(it) })
            assertTrue(groups.none { it.config[SemanticsProperties.Selected] })
            fun next() = nodes().first { label(it)=="Continue" }
            assertTrue(next().config.contains(SemanticsProperties.Disabled))
            assertTrue(groups[1].config[SemanticsActions.OnClick].action!!.invoke())
            layout()
            assertNull(confirmed)
            assertTrue(next().config[SemanticsActions.OnClick].action!!.invoke())
            assertEquals(AgeGate.Outcome.TEEN, confirmed)
        } finally { recomposer.cancel(); scope.cancel(); owner.pause().stop().destroy() }
    }
}
