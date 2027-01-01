package com.eof

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*

val RARITY = listOf("Common","Uncommon","Rare","Epic","Legendary","Mythic","Ultra","Pattern")
val RCOL = listOf("#AAAAAA","#55DD66","#3399FF","#AA55FF","#FFAA00","#FF3355","#00FFEE","#FFFFFF").map { Color.parseColor(it) }

data class Eye(val id: Long = 0, val rarity: Int = 0, val color: Int = 137, val shape: Int = 1,
    val pattern: Int = -1, val anim: Int = 0, val price: Long = 0, val ends: Long = 0, val top: Boolean = false)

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
    c.save(); c.translate(x, y); c.scale(1f, max(.06f, open))
    val marbleOuter = e.pattern >= 0 && e.pattern % 2 == 0
    if (marbleOuter) marble(c, outer, e.pattern, r, t)
    else { p.color = if (e.rarity == 0 && e.color % 3 == 0) Color.WHITE else hue(e.color); c.drawPath(outer, p) }
    c.translate(dx, dy)
    if (e.pattern >= 0 && !marbleOuter) marble(c, pupil, e.pattern, r * .6f, t)
    else {
        p.color = if (e.rarity < 2 || marbleOuter) Color.BLACK else hue(e.color, 150f)
        if (e.shape == 0) { p.pathEffect = CornerPathEffect(r * .15f); if (p.color == Color.BLACK) p.color = hue(e.color, 180f) }
        c.drawPath(pupil, p)
    }
    c.restore()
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

class EyeView(c: Context, private val icon: Eye? = null) : View(c) {
    var eye = icon ?: Eye()
    private var loot: Eye? = null
    private var at = 0L
    private val p = Paint()
    fun openChest(e: Eye) { loot = e; at = SystemClock.uptimeMillis() }

    override fun onDraw(c: Canvas) {
        if (icon != null) { drawEye(c, icon, width / 2f, height / 2f, min(width, height) * .42f, 0f, 0f, 1f, 0f); return }
        val now = SystemClock.uptimeMillis(); val time = now / 1000f
        val age = (now - at) / 1000f
        val l = loot
        val w = width.toFloat(); val mid = height * .45f
        if (l != null && age < 2.6f) {
            val s = w * .18f
            c.save(); c.translate(w / 2, mid); p.color = RCOL[l.rarity]
            for (i in 0 until 12) { val a = i * .5236f + age * 3; val d = s * (1.3f + age * .4f)
                c.drawRect(cos(a) * d - 12, sin(a) * d - 12, cos(a) * d + 12, sin(a) * d + 12, p) }
            c.rotate(age * age * (120 + l.id % 300)); p.color = 0xFF6B4420.toInt(); c.drawRect(-s, -s * .7f, s, s * .7f, p)
            p.color = RCOL[l.rarity]; c.drawRect(-s, -s * .15f, s, s * .1f, p); c.drawRect(-s * .18f, -s * .25f, s * .18f, s * .25f, p)
            c.restore()
        } else {
            val e = if (l != null) l else eye
            val a = e.anim; val t = time * (.6f + a % 10 * .12f)
            val r = w * .19f
            val phase = time % (2.5f + a % 7 * .6f)
            val open = if (phase < .24f) abs(phase - .12f) / .12f else 1f
            val dx = sin(t * (1 + a % 5 * .3f)) * r * .22f
            val dy = cos(t * (.7f + a / 5 % 5 * .3f)) * r * .15f * (a / 25 % 4) / 3f
            for (side in intArrayOf(-1, 1)) drawEye(c, e, w / 2 + side * w * .24f, mid + sin(time * 1.5f) * 8, r, dx, dy, open, time)
            if (l != null && age > 6f) loot = null
        }
        postInvalidateOnAnimation()
    }
}
