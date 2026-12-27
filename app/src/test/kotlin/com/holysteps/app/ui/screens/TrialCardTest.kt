package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.*
import androidx.compose.ui.unit.*
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.WebStore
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
class TrialCardTest {
    @Test fun monthlyTrialButtons() {
        val width = 390
        val now = 1800000000000L
        val end = now + 7 * 86400000L
        val trial = PlanEnds(end,end,end,end)
        val owned = trial.ownedForPricing(now,now)
        assertTrue(owned.isEmpty())
        val routes = mutableListOf<String>()
        val owner = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = owner.get()
        try {
            val compose = ComposeView(activity)
            val plans = listOf(WebStore.planItem(Plan.FAITH,WebStore.Term.MONTH),WebStore.complete(WebStore.Term.MONTH))
            assertEquals(listOf(3.0,10.0),plans.map { it.priceUsd })
            compose.setContent {
                HolyStepsTheme {
                    Column(Modifier.background(Color(0xFF102136)).padding(14.dp)) {
                        Text("Your free week",color=Color.White,fontSize=23.sp)
                        Text("7 days Complete free. No card. Does not auto charge.",color=Color.White,modifier=Modifier.padding(vertical=12.dp))
                        plans.forEachIndexed { idx, item ->
                            val name = if(idx==0) "Faith" else "Complete"
                            val amount = String.format(java.util.Locale.US,"$%.2f",item.priceUsd)
                            OfferCard(if(idx==0) "📖" else "✨",name,if(idx==0) "Pray, rest and grow in the Word" else "All four plans, working together",amount+" / month",idx==1,null,emptyList(),null,
                                playLabel(amount,owned.isNotEmpty(),idx==1),true,{routes.add(name)},Modifier.onGloballyPositioned { positions[name]=it.boundsInRoot().bottom })
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
            activity.setContentView(compose)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70))
            compose.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST))
            compose.layout(0, 0, width, compose.measuredHeight)
            val image = Bitmap.createBitmap(width, compose.height, Bitmap.Config.ARGB_8888)
            compose.draw(Canvas(image))
            val out = File("build/dashboard-renders/trial-cards.png")
            out.parentFile?.mkdirs()
            out.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            for(name in listOf("Faith","Complete")) {
                val y=positions.getValue(name)-40f
                val time=SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
                    val e=MotionEvent.obtain(time,time,action,180f,y,0)
                    try { compose.dispatchTouchEvent(e) } finally { e.recycle() }
                }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80))
            }
            assertEquals(listOf("Faith","Complete"),routes)
        } finally { owner.pause().stop().destroy() }
    }
    private val positions=mutableMapOf<String,Float>()
}
