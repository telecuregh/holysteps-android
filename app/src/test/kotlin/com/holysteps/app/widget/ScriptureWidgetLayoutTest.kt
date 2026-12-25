package com.holysteps.app.widget

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.holysteps.app.R
import com.holysteps.app.data.MotivationContent
import com.holysteps.app.data.ScriptureWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Inflates the widget's RemoteViews the way a launcher does (RemoteViews.apply), at the smallest size the widget
 * allows and at the large size, fills them with the longest motivational message of every language, lays them out
 * with real text measuring, and checks that the text fits (auto-size shrinks it; nothing is cut off). Writes PNGs to
 * build/widget-renders for a look.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScriptureWidgetLayoutTest {
    @Test fun faithWidgetHomeSizes() {
        val art = com.holysteps.app.data.FaithArt(style="Glow",clock=true,kind="Prayer")
        val card = art.pool().maxBy { art.message(it).length }
        for ((w,h) in listOf(160 to 150,300 to 120,300 to 300)) {
            val v = render(art.views(ctx,card),w,h,"faith-$w-$h")
            val text = v.findViewById<TextView>(R.id.faith_message)
            assertEquals(art.message(card),text.text.toString())
            assertTrue(text.layout.height <= text.height)
            assertEquals(View.VISIBLE,v.findViewById<View>(R.id.faith_clock).visibility)
        }
    }
    private val ctx: Application get() = RuntimeEnvironment.getApplication()
    private fun file(path: String) = File(path).takeIf { it.exists() } ?: File("app/$path")
    private val content = MotivationContent.parse(file("src/main/assets/motivation/motivation_v1.json").readText())
    private val out = File(file("build").path, "widget-renders").apply { mkdirs() }

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    private fun render(rv: RemoteViews, wDp: Int, hDp: Int, name: String): View {
        val host = FrameLayout(ctx)
        val v = rv.apply(ctx, host)
        val w = dp(wDp); val h = dp(hDp)
        v.layoutParams = ViewGroup.LayoutParams(w, h)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        runCatching {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return v
    }

    /** The text's lines fit inside its view: nothing is cut off at the bottom and no line is ellipsized. */
    private fun fits(v: View, id: Int): Pair<Boolean, String> {
        val tv = v.findViewById<TextView>(id)
        val layout = tv.layout ?: return false to "no layout"
        val room = tv.height - tv.compoundPaddingTop - tv.compoundPaddingBottom
        val cut = (0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 }
        return (room > 0 && layout.height <= room + 1 && !cut) to "${layout.height}px of text in ${room}px at ${tv.textSize}px"
    }

    private fun assertFits(v: View, id: Int, what: String) {
        val (ok, why) = fits(v, id)
        assertTrue("$what: $why", ok)
    }

    private fun longest(lang: String) = content.messages.maxBy { MotivationContent.text(it.text, lang).length }
    private val longestVerse = (ScriptureWidget.MORNING_VERSES + ScriptureWidget.AFTERNOON_VERSES + ScriptureWidget.EVENING_VERSES).maxBy { it.text.length }

    private fun compact(text: String, ref: String) = RemoteViews(ctx.packageName, R.layout.widget_scripture).apply {
        setTextViewText(R.id.widget_slot, "AFTERNOON")
        setTextViewText(R.id.widget_kind, "MOTIVATION")
        setTextViewText(R.id.widget_text, text)
        setTextViewText(R.id.widget_ref, ref)
    }

    @Test fun compactWidgetFitsMessagesWhereverItFitsTodaysVerses() {
        // From the smallest resize (110 x 70 dp) and the placed minimum (180 x 110) to a typical 4 x 2 widget.
        val sizes = listOf(110 to 70, 180 to 110, 250 to 110, 250 to 150, 300 to 160, 320 to 180)
        for (lang in MotivationContent.LANGS) {
            val m = longest(lang)
            for ((w, h) in sizes) {
                val verse = render(compact("“${longestVerse.text}”", longestVerse.reference), w, h, "compact-${w}x$h-verse")
                val msg = render(compact(ScriptureWidget.motivationText(m, lang), ScriptureWidget.motivationRef(m, content, lang)), w, h, "compact-${w}x$h-$lang")
                val (verseFits, _) = fits(verse, R.id.widget_text)
                val (msgFits, why) = fits(msg, R.id.widget_text)
                // A message is never worse off than the widget's own longest verse at the same size.
                if (verseFits) assertTrue("compact $w x $h $lang ${m.id}: $why", msgFits)
                // At a typical 4 x 2 size the whole message shows in every language.
                if (w >= 300) assertTrue("compact $w x $h $lang ${m.id}: $why", msgFits)
            }
        }
    }

    @Test fun largeWidgetShowsVerseAndMessageTogether() {
        // The large layout is used from 250 x 300 dp (about 4 x 3 cells), see ScriptureWidget.updateAll.
        for (lang in MotivationContent.LANGS) {
            val m = longest(lang)
            for ((w, h) in listOf(250 to 300, 320 to 300, 360 to 400)) {
                val rv = RemoteViews(ctx.packageName, R.layout.widget_scripture_both).apply {
                    setTextViewText(R.id.widget_slot, "MORNING")
                    setTextViewText(R.id.widget_kind, "SCRIPTURE")
                    setTextViewText(R.id.widget_text, "“${longestVerse.text}”")
                    setTextViewText(R.id.widget_ref, longestVerse.reference)
                    setTextViewText(R.id.widget_motivation_kind, "MOTIVATION")
                    setTextViewText(R.id.widget_motivation_text, ScriptureWidget.motivationText(m, lang))
                    setTextViewText(R.id.widget_motivation_ref, ScriptureWidget.motivationRef(m, content, lang))
                }
                val v = render(rv, w, h, "large-${w}x$h-$lang")
                assertFits(v, R.id.widget_text, "large verse $w x $h")
                assertFits(v, R.id.widget_motivation_text, "large message $w x $h $lang ${m.id}")
            }
        }
    }
}
