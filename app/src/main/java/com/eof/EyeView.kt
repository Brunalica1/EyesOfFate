package com.eof

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

val RARITY = listOf("Common","Uncommon","Rare","Epic","Legendary","Mythic","Ultra","Pattern")
val RCOL = listOf("#AAAAAA","#55DD66","#3399FF","#AA55FF","#FFAA00","#FF3355","#00FFEE","#FFFFFF").map { Color.parseColor(it) }

data class Eye(val id: Long = 0, val rarity: Int = 0, val color: Int = 137, val shape: Int = 1,
    val pattern: Int = -1, val anim: Int = 0, val price: Long = 0, val ends: Long = 0, val top: Boolean = false, val who: String = "")

fun hue(i: Int, shift: Float = 0f) = Color.HSVToColor(floatArrayOf((i * 137.508f + shift) % 360,
    .65f + (i / 500) * .3f, .75f + (i % 4) * .08f))

/** Preprosto ploščato oko. shape: 0 romb, 1 zaobljen kvadrat, 2 krog. */
fun drawEye(c: Canvas, e: Eye, x: Float, y: Float, r: Float, dx: Float, dy: Float, open: Float, t: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    val outer = Path().apply {
        if (e.shape == 2) addCircle(0f, 0f, r, Path.Direction.CW)
        else addRoundRect(-r, -r, r, r, r * .5f, r * .5f, Path.Direction.CW)
    }
    val pupil = Path().apply {
        if (e.shape == 0) { moveTo(0f, -r * .72f); lineTo(r * .34f, 0f); lineTo(0f, r * .72f); lineTo(-r * .34f, 0f); close() }
        else addRoundRect(-r * .46f, -r * .53f, r * .46f, r * .53f, r * .4f, r * .4f, Path.Direction.CW)
    }
    c.save(); c.translate(x + dx * .35f, y + dy * .35f); c.scale(1f, max(.06f, open))
    val marbleOuter = e.pattern >= 0 && e.pattern % 2 == 0
    if (marbleOuter) marble(c, outer, e.pattern, r, t)
    else { p.color = if (e.rarity == 0 && e.color % 3 == 0) Color.WHITE else hue(e.color); c.drawPath(outer, p) }
    c.translate(dx * .65f, dy * .65f)
    if (e.pattern >= 0 && !marbleOuter) marble(c, pupil, e.pattern, r * .6f, t)
    else {
        p.color = if (e.rarity < 2 || marbleOuter) Color.BLACK else hue(e.color, 150f)
        if (e.shape == 0) { p.pathEffect = CornerPathEffect(r * .15f); if (p.color == Color.BLACK) p.color = hue(e.color, 180f) }
        c.drawPath(pupil, p)
    }
    c.restore()
    // posebni učinki za najredkejše
    if (e.rarity >= 4) {
        p.pathEffect = null; p.color = RCOL[e.rarity]
        if (e.rarity >= 5) { p.style = Paint.Style.STROKE; p.strokeWidth = r * .05f
            for (k in 0..1) { val f = (t * .6f + k * .5f) % 1f; p.alpha = (200 * (1 - f)).toInt(); c.drawCircle(x, y, r * (1.15f + f * .4f), p) }
            p.style = Paint.Style.FILL; p.alpha = 255 }
        for (k in 0 until e.rarity - 1) {
            val a = t * 1.4f + k * 6.283f / (e.rarity - 1); val s = r * .045f
            val px = x + cos(a) * r * 1.35f; val py = y + sin(a) * r * 1.2f
            c.drawRect(px - s, py - s, px + s, py + s, p)
        }
    }
}

private fun marble(c: Canvas, clip: Path, n: Int, r: Float, t: Float) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    c.save(); c.clipPath(clip); c.drawColor(0xFFEEF0F5.toInt())
    c.rotate(t * if (n % 4 < 2) 25f else -25f)
    p.style = Paint.Style.STROKE; p.strokeWidth = r * .16f; p.strokeCap = Paint.Cap.ROUND
    val arms = 3 + n % 7
    for (i in 0 until arms) {
        p.color = Color.HSVToColor(floatArrayOf((n / 100 * 72f + if (i % 2 == 0) 0f else 220f) % 360, .9f, 1f))
        val q = Path()
        for (k in 0..16) {
            val f = k / 16f * 1.4f
            val a = i * 6.283f / arms + f * (2 + n / 10 % 10 * .5f)
            if (k == 0) q.moveTo(0f, 0f) else q.lineTo(cos(a) * f * r, sin(a) * f * r)
        }
        c.drawPath(q, p)
    }
    p.style = Paint.Style.FILL; p.color = Color.WHITE
    val s = r * (.12f + .04f * sin(t * 4))
    c.drawRect(-r * .5f - s, -r * .5f - s / 5, -r * .5f + s, -r * .5f + s / 5, p)
    c.drawRect(-r * .5f - s / 5, -r * .5f - s, -r * .5f + s / 5, -r * .5f + s, p)
    c.restore()
}

fun drawChest(c: Canvas, x: Float, y: Float, s: Float, tier: Int, open: Float) {
    val p = Paint()
    val body = listOf(0xFF7A4A22, 0xFF2456A8, 0xFF6A2AA8)[tier].toInt()
    val trim = listOf(0xFFC9CCD6, 0xFFFFD23F, 0xFF00FFEE)[tier].toInt()
    fun box(l: Float, t: Float, r: Float, b: Float, col: Int) { p.color = col; c.drawRect(x + l * s, y + t * s, x + r * s, y + b * s, p) }
    if (open > 0) { p.color = trim; p.alpha = (open * 110).toInt()
        c.drawPath(Path().apply { moveTo(x - s * .8f, y); lineTo(x - s * 1.8f, y - s * 2.5f); lineTo(x + s * 1.8f, y - s * 2.5f); lineTo(x + s * .8f, y); close() }, p); p.alpha = 255 }
    box(-1f, 0f, 1f, .9f, body); box(-1f, 0f, 1f, .14f, trim); box(-1f, .76f, 1f, .9f, trim)
    if (open > 0) box(-.86f, -.12f, .86f, .08f, Color.BLACK)
    val up = -open * .9f
    box(-.9f, up - .65f, .9f, up - .5f, body); box(-1f, up - .5f, 1f, up, body); box(-1f, up - .12f, 1f, up, trim)
    for (side in floatArrayOf(-.72f, .56f)) { box(side, up - .65f, side + .16f, up, trim); box(side, 0f, side + .16f, .9f, trim) }
    box(-.18f, up - .2f, .18f, up + .22f, trim); box(-.05f, up - .06f, .05f, up + .1f, Color.BLACK)
}

class EyeView(c: Context, private val icon: Eye? = null) : View(c) {
    var eye = icon ?: Eye()
    var tiltX = 0f
    var tiltY = 0f
    private var loot: Eye? = null
    private var tier = 0
    private var at = 0L
    private var spinAt = -10000L
    private var painAt = -10000L
    private var rub = 0f
    private var lx = 0f
    private var ly = 0f
    private var gx = 0f
    private var gy = 0f
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.createFromAsset(c.assets, "font.ttf"); textAlign = Paint.Align.CENTER }
    fun openChest(e: Eye, t: Int) { loot = e; tier = t; at = SystemClock.uptimeMillis() }
    fun shake() { spinAt = SystemClock.uptimeMillis() }

    override fun onTouchEvent(m: MotionEvent): Boolean {
        if (icon != null) return super.onTouchEvent(m)
        if (m.action == MotionEvent.ACTION_DOWN) rub = 0f
        else if (m.action == MotionEvent.ACTION_MOVE && abs(m.y - height * .5f) < height * .28f && abs(abs(m.x - width / 2f) - width * .18f) < width * .14f) {
            rub += hypot(m.x - lx, m.y - ly)
            if (rub > width * .12f) { painAt = SystemClock.uptimeMillis(); rub = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        }
        lx = m.x; ly = m.y
        return true
    }

    private fun say(c: Canvas, s: String, color: Int) {
        text.color = color; text.textSize = height * .07f; c.drawText(s, width / 2f, height * .14f, text) }

    override fun onDraw(c: Canvas) {
        if (icon != null) { drawEye(c, icon, width / 2f, height / 2f, min(width, height) * .42f, 0f, 0f, 1f, 0f); return }
        val now = SystemClock.uptimeMillis(); val time = now / 1000f
        c.drawColor(Color.BLACK)
        var e = eye
        val l = loot
        if (l != null) {
            val age = (now - at) / 1000f
            if (age < 2.2f) {
                val wob = if (age < 1.2f) sin(age * 40) * 8 * age else 0f
                drawChest(c, width / 2f + wob, height * .58f, height * .2f, tier, ((age - 1.2f) / .7f).coerceIn(0f, 1f))
                postInvalidateOnAnimation(); return
            }
            val u = ((age - 2.2f) / 3.5f).coerceAtMost(1f)
            val n = (90 * (1 - (1 - u).pow(3))).toInt()
            e = if (n >= 90) l else Eye(color = (n * 137 + l.id.toInt()) % 1000, shape = n % 3, rarity = 3, pattern = if (n % 7 == 0) n else -1)
            if (u >= 1f) say(c, RARITY[l.rarity], RCOL[l.rarity])
            if (age > 9f) loot = null
        }
        // pogled skoči na novo točko in se ji gladko približa
        val step = (time / (1.1f + e.anim % 7 * .2f)).toInt()
        val rnd = java.util.Random(step * 31L + e.anim)
        gx += (rnd.nextFloat() * 2 - 1 + tiltX - gx) * .12f
        gy += ((rnd.nextFloat() - .5f) + tiltY - gy) * .12f
        val r = min(width * .13f, height * .27f)
        val pain = now - painAt < 1300
        val spin = (now - spinAt) / 1500f
        val phase = time % (2.5f + e.anim % 7 * .6f)
        var open = if (phase < .24f) abs(phase - .12f) / .12f else 1f
        if (pain) open = .2f + .1f * abs(sin(time * 20))
        for (side in intArrayOf(-1, 1)) {
            val x = width / 2f + side * width * .18f + if (pain) sin(time * 60) * 14 else 0f
            val y = height * .5f + sin(time * 1.5f) * 6
            c.save()
            if (spin < 1f) c.rotate(side * 1440 * (1 - (1 - spin).pow(3)), x, y)
            drawEye(c, e, x, y, r, gx.coerceIn(-1.3f, 1.3f) * r * .2f, gy.coerceIn(-1.3f, 1.3f) * r * .2f, open, time)
            c.restore()
        }
        postInvalidateOnAnimation()
    }
}
