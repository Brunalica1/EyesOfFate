package com.eof

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*
import kotlin.random.Random

val RARITY = listOf("Common","Uncommon","Rare","Epic","Legendary","Mythic","Ultra Rare","Pattern")
val RCOL = intArrayOf(0xFFAAAAAA.toInt(),0xFF55DD66.toInt(),0xFF3399FF.toInt(),0xFFAA55FF.toInt(),
    0xFFFFAA00.toInt(),0xFFFF3355.toInt(),0xFF00FFEE.toInt(),0xFFFFFFFF.toInt())

data class Eye(val id: Long = 0, val rarity: Int = 0, val color: Int = 210, val shape: Int = 2,
               val pattern: Int = -1, val anim: Int = 0, val price: Long = 0) {
    fun title() = "${RARITY[rarity]}: barva #${color+1}, ${listOf("mačja","kvadratna","okrogla")[shape]}" +
        (if (pattern >= 0) ", vzorec #${pattern+1}" else "") + ", animacija #${anim+1}"
}

/** 500 barv: zlati kot za odtenek, 5 stopenj nasičenosti in 4 svetlosti. */
fun hue(i: Int, shift: Float = 0f) = Color.HSVToColor(floatArrayOf(
    (i * 137.508f + shift) % 360, 0.55f + (i % 5) * 0.11f, 0.7f + (i % 4) * 0.1f))

class EyeView(c: Context) : View(c) {
    var eye = Eye()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var chestAt = 0L
    private var loot: Eye? = null

    fun openChest(e: Eye) { loot = e; chestAt = SystemClock.uptimeMillis() }

    override fun onDraw(c: Canvas) {
        val now = SystemClock.uptimeMillis()
        c.drawColor(Color.BLACK)
        val l = loot
        if (l == null) pair(c, eye, now / 1000f)
        else {
            val t = (now - chestAt) / 1000f
            if (t < 3f) chest(c, l, t) else {
                pair(c, l, now / 1000f)
                p.style = Paint.Style.FILL; p.color = RCOL[l.rarity]; p.textAlign = Paint.Align.CENTER
                p.textSize = width * .09f
                c.drawText(RARITY[l.rarity], width / 2f, height * .24f, p)
                if (t > 7f) loot = null
            }
        }
        postInvalidateOnAnimation()
    }

    // 500 animacij = različne kombinacije poti pogleda, hitrosti, mežikanja in utripanja zenice
    private fun pair(c: Canvas, e: Eye, time: Float) {
        val a = e.anim
        val t = time * (0.5f + (a % 10) * 0.15f)
        val dx = sin(t * (1 + a % 5 * .3f))
        val dy = cos(t * (0.7f + a / 5 % 5 * .35f)) * (a / 25 % 4) / 3f
        val jump = if (a / 100 % 5 > 2) (dx * 2).roundToInt() / 2f else dx
        val phase = time % (2.5f + a % 7 * .6f)
        val open = if (phase < .22f) abs(phase - .11f) / .11f else 1f
        val pulse = 1f + sin(t * 3) * (a / 100 % 5) * .04f
        val r = width * .21f
        for (side in intArrayOf(-1, 1)) one(c, e, width / 2f + side * width * .25f, height / 2f, r,
            jump * r * .28f, dy * r * .28f, open, pulse, time)
    }

    private fun one(c: Canvas, e: Eye, x: Float, y: Float, r: Float, dx: Float, dy: Float,
                    open: Float, pulse: Float, time: Float) {
        c.save(); c.translate(x, y); c.scale(1f, max(.04f, open))
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(0f, 0f, r, intArrayOf(Color.WHITE, Color.WHITE, hue(e.color, 180f)),
            floatArrayOf(0f, .65f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, r, p)
        c.translate(dx, dy)
        val ir = r * .62f
        p.shader = RadialGradient(0f, 0f, ir, intArrayOf(hue(e.color, 40f), hue(e.color), Color.BLACK),
            floatArrayOf(.2f, .8f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, ir, p); p.shader = null
        val s = ir * .5f * pulse
        val path = Path()
        when (e.shape) {
            0 -> { path.moveTo(0f, -s * 1.7f); path.quadTo(s * .8f, 0f, 0f, s * 1.7f); path.quadTo(-s * .8f, 0f, 0f, -s * 1.7f) }
            1 -> path.addRoundRect(-s, -s, s, s, s * .35f, s * .35f, Path.Direction.CW)
            else -> path.addCircle(0f, 0f, s, Path.Direction.CW)
        }
        p.color = Color.BLACK; c.drawPath(path, p)
        if (e.pattern >= 0) pattern(c, e.pattern, path, ir, time)
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        c.drawCircle(-ir * .35f, -ir * .4f, ir * .13f, p)
        c.restore()
    }

    // Marmorni vrtinci po tvoji sliki: bela podlaga, rdeče in modre spirale, pike.
    // 500 vzorcev = 2..11 krakov x 10 zavojev x 5 barvnih parov.
    private fun pattern(c: Canvas, n: Int, clip: Path, ir: Float, time: Float) {
        c.save(); c.clipPath(clip); c.drawColor(0xFFEEF0F5.toInt())
        val arms = 2 + n % 10
        val twist = 2f + n / 10 % 10 * .7f
        val base = n / 100 * 72f
        c.rotate(time * (if (n % 2 == 0) 35f else -35f))
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = ir * .09f
        for (i in 0 until arms) {
            p.color = Color.HSVToColor(floatArrayOf((base + if (i % 2 == 0) 0f else 220f) % 360, .95f, 1f))
            val q = Path()
            for (k in 0..24) {
                val f = k / 24f
                val ang = i * 2 * PI.toFloat() / arms + f * twist
                val px = cos(ang) * f * ir; val py = sin(ang) * f * ir
                if (k == 0) q.moveTo(px, py) else q.lineTo(px, py)
            }
            c.drawPath(q, p)
        }
        p.style = Paint.Style.FILL
        val rnd = Random(n)
        repeat(30) {
            p.color = if (it % 2 == 0) Color.RED else Color.BLUE
            c.drawCircle((rnd.nextFloat() - .5f) * ir * 1.8f, (rnd.nextFloat() - .5f) * ir * 1.8f, ir * (.01f + rnd.nextFloat() * .03f), p)
        }
        c.restore()
    }

    // Vrtenje ceste v slogu SC2; vsak loot dobi eno od 500 različic
    private fun chest(c: Canvas, e: Eye, t: Float) {
        val v = (e.id % 500).toInt()
        val s = width * .18f
        val spin = t * t * (80 + v % 25 * 12) * (if (v % 2 == 0) 1 else -1)
        c.save(); c.translate(width / 2f, height / 2f)
        p.style = Paint.Style.FILL; p.color = RCOL[e.rarity]
        for (i in 0 until 8 + v / 25) {
            val a = i * 6.283f / (8 + v / 25) + t * 2
            val d = s * (1 + t * (.5f + v % 5 * .1f))
            c.drawCircle(cos(a) * d, sin(a) * d, s * .06f * t, p)
        }
        c.rotate(spin); c.scale(1 + t * .25f, 1 + t * .25f)
        p.color = 0xFF332211.toInt(); c.drawRoundRect(-s, -s * .7f, s, s * .7f, 30f, 30f, p)
        p.color = RCOL[e.rarity]; c.drawRect(-s, -s * .15f, s, s * .05f, p); c.drawCircle(0f, 0f, s * .22f, p)
        c.restore()
        if (t > 2.7f) c.drawColor(Color.argb(((t - 2.7f) / .3f * 255).toInt().coerceIn(0, 255), 255, 255, 255))
    }
}
