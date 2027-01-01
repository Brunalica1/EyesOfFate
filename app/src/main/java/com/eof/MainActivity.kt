package com.eof

import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.MotionEvent
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Okvir s pikslastimi vogali. */
class PixelBox(private val fill: Int, private val edge: Int) : Drawable() {
    private val p = Paint()
    override fun draw(c: Canvas) {
        val b = RectF(bounds); val s = 8f
        fun cross(i: Float, color: Int) { p.color = color
            c.drawRect(b.left + i + s, b.top + i, b.right - i - s, b.bottom - i, p)
            c.drawRect(b.left + i, b.top + i + s, b.right - i, b.bottom - i - s, p) }
        cross(0f, edge); cross(s, fill)
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

class MainActivity : Activity(), SensorEventListener {
    private val themes = listOf(0xFF7B4DFF, 0xFFFF3355, 0xFF00BBDD, 0xFF00C060, 0xFFFF8800, 0xFFFF44CC, 0xFFDDDDDD).map { it.toInt() }
    private val themeNames = listOf("Vijolična", "Rdeča", "Turkizna", "Zelena", "Oranžna", "Roza", "Bela")
    private val accent get() = themes[prefs.getInt("ui", 0)]
    private val idleNames = listOf("Skrij vse", "Pusti denar", "Vedno vidno")
    private val lang get() = prefs.getInt("lang", 0)
    private fun t(s: String) = tr(s, lang)
    private var money = 0.0
    private var secs = 0
    private val tick = object : Runnable {
        override fun run() {
            if (code.isNotEmpty()) {
                money += 1500.0 / 3600; coins.text = "◆ ${money.toLong()}"
                if (++secs % 180 == 0) refresh()
            }
            root.postDelayed(this, 1000)
        }
    }
    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        @Suppress("DEPRECATION")
        if (has) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (has && android.os.Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = 1 }
    }
    private val hide = Runnable { fade(false) }
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }

    private fun fade(show: Boolean) {
        val mode = prefs.getInt("idle", 0)
        if (!show && (mode == 2 || code.isEmpty() || currentFocus is EditText)) return
        val a = if (show) 1f else 0f
        bar.animate().alpha(a).setDuration(400)
        scroll.animate().alpha(a).setDuration(400)
        coins.animate().alpha(if (show || mode == 1) 1f else 0f).setDuration(400)
    }
    private fun wake() { root.removeCallbacks(hide); fade(true); root.postDelayed(hide, 6000) }
    override fun dispatchTouchEvent(m: MotionEvent): Boolean {
        val hidden = bar.alpha < .5f
        wake()
        // prvi dotik samo prebudi vmesnik, razen na očeh
        return if (hidden && scroll.visibility == View.VISIBLE) true else super.dispatchTouchEvent(m)
    }
    override fun onSensorChanged(s: SensorEvent) {
        val (x, y, z) = s.values
        @Suppress("DEPRECATION") val flip = if (windowManager.defaultDisplay.rotation == 3) -1 else 1
        view.tiltX = flip * y / 5
        view.tiltY = (flip * x - 6) / 6
        if (x * x + y * y + z * z > 400) view.shake()
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onPause() { super.onPause(); sensors.unregisterListener(this); root.removeCallbacks(hide); root.removeCallbacks(tick) }

    private lateinit var view: EyeView
    private lateinit var root: FrameLayout
    private lateinit var body: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var bar: LinearLayout
    private lateinit var coins: TextView
    private val prefs by lazy { getSharedPreferences("glimzo", MODE_PRIVATE) }
    private val font by lazy { Typeface.createFromAsset(assets, "font.ttf") }
    private var code = ""
    private var hash = ""
    private var rec = ""
    private var equipped = 0L
    private var items = listOf<Eye>()
    private var rar = -1
    private var col = -1
    private var max = 0L
    private val colors = listOf("Rdeča","Rumena","Zelena","Turkizna","Modra","Vijolična")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        code = prefs.getString("code", "")!!
        view = EyeView(this)
        coins = label("", 12).apply { setPadding(40, 90, 40, 0) }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(220, 40, 220, 60) }
        scroll = ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(body); visibility = View.GONE }
        bar = LinearLayout(this).apply { setPadding(8, 0, 8, 24) }
        listOf("Ceste" to ::chests, "Oči" to ::library, "Avkcija" to ::auction, "Opcije" to ::settings).forEach { (n, f) ->
            bar.addView(button(n) { f() }, LinearLayout.LayoutParams(0, 150, 1f).apply { setMargins(6, 0, 6, 0) })
        }
        root = FrameLayout(this)
        root.addView(view); root.addView(coins)
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); root.addView(scroll)
        setContentView(root)
    }

    override fun onResume() { super.onResume(); root.postDelayed({ if (code.isNotEmpty()) refresh() }, 8000); wake(); root.removeCallbacks(tick); root.postDelayed(tick, 1000)
        sensors.registerListener(this, sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME)
        if (code.isEmpty()) login() else refresh() }
    @Deprecated("") override fun onBackPressed() { if (scroll.visibility == View.VISIBLE && code.isNotEmpty()) close() else finish() }

    private fun label(s: String, size: Int, color: Int = Color.WHITE) = TextView(this).apply {
        text = t(s); typeface = font; textSize = size.toFloat(); setTextColor(color); setLineSpacing(10f, 1f) }

    private fun button(s: String, edge: Int = accent, f: () -> Unit) = label(s, 9).apply {
        gravity = Gravity.CENTER; background = PixelBox(0xFF17172B.toInt(), edge); setPadding(20, 36, 20, 36)
        setOnClickListener { animate().scaleX(.92f).scaleY(.92f).setDuration(70).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(90).start(); f() }.start() }
    }

    private fun add(v: View, h: Int = -2) {
        body.addView(v, LinearLayout.LayoutParams(-1, h).apply { setMargins(0, 10, 0, 10) })
        v.alpha = 0f; v.translationX = 300f
        v.animate().alpha(1f).translationX(0f).setStartDelay(minOf(body.childCount, 10) * 35L).setDuration(220).start()
    }

    private fun screen(title: String, closable: Boolean = true) {
        body.removeAllViews(); scroll.scrollTo(0, 0); scroll.visibility = View.VISIBLE
        add(label(title, 18, accent))
        if (closable) add(button("< Nazaj", 0xFF555577.toInt()) { close() })
    }
    private fun close() { scroll.visibility = View.GONE }

    private fun field(hint: String, type: Int = InputType.TYPE_CLASS_TEXT) = EditText(this).apply {
        this.hint = t(hint); imeOptions = 0x10000000; inputType = type; typeface = font; textSize = 10f; setTextColor(Color.WHITE)
        setHintTextColor(0xFF8888AA.toInt()); background = PixelBox(0xFF101020.toInt(), 0xFF555577.toInt()); setPadding(32, 40, 32, 40)
    }

    private fun login(mode: Int = 1) {
        screen("GLIMZO", false)
        add(EyeView(this, Eye(color = 1, rarity = 2)), 260)
        val name = field("Uporabniško ime")
        val rc = field("Koda za pozabljeno geslo")
        val pass = field(if (mode == 2) "Novo geslo" else "Geslo", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        add(langButton()); add(name); if (mode == 2) add(rc); add(pass)
        val year = field("Birth year", InputType.TYPE_CLASS_NUMBER)
        val agree = CheckBox(this).apply { text = "I am 16+ and accept the Terms"; typeface = font; textSize = 8f; setTextColor(Color.WHITE) }
        if (mode == 0) { add(year); add(agree); add(button("Terms & Privacy") { terms { login(0) } }) }
        add(button(listOf("Registracija", "Prijava", "Spremeni geslo")[mode]) {
            val born = year.text.toString().toIntOrNull() ?: 0
            val now = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            // strogo: letošnji rojstni dan morda še ni bil
            if (mode == 0 && (born < 1900 || now - born < 17 || !agree.isChecked)) { toast("16+ and Terms required"); return@button }
            rpc("auth", "p_mode" to mode, "p_name" to name.text.toString(), "p_pass" to pass.text.toString(), "p_rec" to rc.text.toString()) {
                val o = JSONObject(it)
                if (o.has("error")) toast(o.getString("error")) else {
                    code = o.getString("code"); hash = ""; prefs.edit().putString("code", code).apply(); close(); refresh() }
            }
        })
        if (mode != 1) add(button("Imam račun") { login(1) })
        if (mode != 0) add(button("Nov račun") { login(0) })
        if (mode != 2) add(button("Pozabljeno geslo") { login(2) })
    }

    private fun toast(s: String) = Toast.makeText(this, t(s), Toast.LENGTH_LONG).show()

    private fun rpc(fn: String, vararg args: Pair<String, Any>, done: (String) -> Unit) {
        val json = JSONObject()
        if (fn != "auth") json.put("p_code", code)
        args.forEach { json.put(it.first, it.second) }
        thread {
            try {
                val c = URL("${BuildConfig.URL}/rest/v1/rpc/$fn").openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
                c.setRequestProperty("apikey", BuildConfig.KEY); c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(json.toString().toByteArray()) }
                val ok = c.responseCode < 300
                val text = (if (ok) c.inputStream else c.errorStream).bufferedReader().readText()
                runOnUiThread {
                    if (ok) done(text) else {
                        val m = JSONObject(text).optString("message", text); toast(m)
                        if (m == "Prijavi se znova") { code = ""; login() }
                    }
                }
            } catch (e: Exception) { runOnUiThread { toast("Ni povezave") } }
        }
    }

    private fun eye(x: JSONArray): Eye {
        var n = x.getLong(1)
        fun take(m: Int): Int { val v = (n % m).toInt(); n /= m; return v }
        val r = take(8); val c = take(1000); val s = take(3); val p = take(501) - 1
        return Eye(x.getLong(0), r, c, s, p, n.toInt(), x.getLong(2), x.getLong(3), x.getInt(4) == 1, if (x.isNull(5)) "" else x.getString(5))
    }
    private fun list(a: JSONArray) = (0 until a.length()).map { eye(a.getJSONArray(it)) }

    private fun refresh(then: () -> Unit = {}) = rpc("state", "p_h" to hash) {
        val o = JSONObject(it)
        money = o.getLong("c").toDouble(); coins.text = "◆ ${money.toLong()}"; rec = o.getString("r"); hash = o.getString("h"); equipped = o.optLong("e")
        if (!o.isNull("i")) items = list(o.getJSONArray("i"))
        items.find { e -> e.id == equipped }?.let { e -> view.eye = e }
        then()
    }

    private fun card(e: Eye, f: () -> Unit) {
        val row = LinearLayout(this).apply { background = PixelBox(0xFF12121F.toInt(), RCOL[e.rarity]); setPadding(24, 24, 24, 24)
            gravity = Gravity.CENTER_VERTICAL; setOnClickListener { f() } }
        row.addView(EyeView(this, e), LinearLayout.LayoutParams(150, 150))
        val left = e.ends - System.currentTimeMillis() / 1000
        val info = "${RARITY[e.rarity]} #${e.color + 1}" + (if (e.id == equipped) "\n" + t("OPREMLJENO") else "") +
            (if (e.ends > 0) "\n◆ ${e.price}\n${maxOf(0, left / 3600)}h ${maxOf(0, left / 60 % 60)}min" else "") +
            (if (e.ends > 0 && e.who.isNotEmpty()) "\n${t("Vodi")}: ${e.who}" else "")
        row.addView(label(info, 9).apply { setPadding(28, 0, 0, 0) })
        add(row)
    }

    private fun chests() {
        screen("CESTE")
        add(button("Buy coins", 0xFF00C060.toInt()) { shop() })
        val row = LinearLayout(this)
        listOf("Common\n◆ 1000", "Solid\n◆ 25000", "Epic\n◆ 100000").forEachIndexed { i, n ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val open = { rpc("open_chest", "p_tier" to i) { close(); view.openChest(eye(JSONArray(it)), i); refresh() } }
            col.addView(object : View(this) {
                override fun onDraw(c: Canvas) = drawChest(c, width / 2f, height * .52f, height * .36f, i, 0f)
            }.apply { setOnClickListener { open() } }, LinearLayout.LayoutParams(-1, 220))
            col.addView(button(n, RCOL[i * 2 + 1]) { open() })
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(12, 0, 12, 0) })
        }
        add(row)
        add(label("Common: 75% C, 20% U, 4.5% R, 0.4% E\nSolid: 45% R, 35% E, 15% L, 4% M, 0.9% U\nEpic: 40% E, 30% L, 20% M, 9% U\nPattern: 0.1% / 0.1% / 1%", 8, 0xFF8888AA.toInt()))
    }

    private fun shop() {
        screen("SHOP")
        val ok = CheckBox(this).apply { text = "I am 18+ or have a parent's permission. I want the coins now and give up the 14-day withdrawal right. I do not live in Belgium or the Netherlands."
            typeface = font; textSize = 7f; setTextColor(Color.WHITE) }
        add(ok)
        listOf("25 000 = 1 USD" to BuildConfig.LINK1, "100 000 = 3 USD" to BuildConfig.LINK3, "2 000 000 = 10 USD" to BuildConfig.LINK10).forEach { (name, link) ->
            add(button(name) {
                if (!ok.isChecked) toast("Please confirm first")
                else if (link.isEmpty()) toast("Shop is not set up yet")
                else rpc("pay_ref") { id ->
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("$link?client_reference_id=${id.trim().trim('"')}")))
                }
            })
        }
    }

    private fun library() {
        screen("${t("ZBIRKA")} ${items.size}")
        items.take(100).forEach { e -> card(e) { detail(e) } }
        if (items.isEmpty()) add(label("Odpri prvo cesto", 10))
    }

    private fun detail(e: Eye) {
        screen(RARITY[e.rarity])
        add(EyeView(this, e), 400)
        if (e.ends > 0) { card(e) {}; return }
        add(button("Opremi") { rpc("equip", "p_item" to e.id) { refresh { close() } } })
        val price = field("Začetna cena", InputType.TYPE_CLASS_NUMBER)
        val time = label("${t("Trajanje")}: 1 h", 10)
        var hours = 1
        val slider = SeekBar(this).apply { this.max = 24
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, v: Int, u: Boolean) { hours = v + 1; time.text = "${t("Trajanje")}: $hours h" }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            }) }
        add(price); add(time); add(slider)
        add(button("Daj na avkcijo", 0xFFFFAA00.toInt()) {
            rpc("sell", "p_item" to e.id, "p_price" to (price.text.toString().toLongOrNull() ?: 0L), "p_hours" to hours) { refresh { library() } }
        })
    }

    private fun auction() {
        screen("AVKCIJA")
        add(button("${t("Redkost")}: ${if (rar < 0) t("vse") else RARITY[rar]}") { rar = if (rar == 7) -1 else rar + 1; auction() })
        add(button("${t("Barva")}: ${t(if (col < 0) "vse" else colors[col])}") { col = if (col == 5) -1 else col + 1; auction() })
        val price = field("Najvišja cena", InputType.TYPE_CLASS_NUMBER).apply { if (max > 0) setText("$max") }
        add(price)
        add(button("IŠČI", 0xFFFFAA00.toInt()) {
            max = price.text.toString().toLongOrNull() ?: 0L
            rpc("market", "p_rar" to rar, "p_col" to col, "p_max" to max) {
                val found = list(JSONArray(it))
                screen("${t("PONUDBE")} ${found.size}"); add(button("Filtri") { auction() })
                found.forEach { e -> card(e) { offer(e) } }
            }
        })
    }

    private fun offer(e: Eye) {
        screen("PONUDBA"); add(EyeView(this, e), 400); card(e) {}
        val amount = field("Tvoja ponudba", InputType.TYPE_CLASS_NUMBER)
        add(amount)
        if (e.top) add(button("Vzemi ponudbo nazaj", 0xFFFF3355.toInt()) {
            rpc("retract", "p_item" to e.id) { toast("Umaknjeno"); refresh { auction() } } })
        add(button("LICITIRAJ", 0xFFFFAA00.toInt()) {
            rpc("bid", "p_item" to e.id, "p_amount" to (amount.text.toString().toLongOrNull() ?: 0L)) { toast("Vodiš!"); refresh { auction() } }
        })
    }

    private fun langButton() = button("Language: ${LANGS[lang]}") { prefs.edit().putInt("lang", (lang + 1) % LANGS.size).apply(); recreate() }

    private fun terms(back: () -> Unit) {
        screen("TERMS", false); add(button("< Nazaj") { back() })
        add(label(assets.open("terms.txt").bufferedReader().readText(), 8))
    }

    private fun settings() {
        screen("OPCIJE")
        add(langButton())
        add(button("${t("Barva")}: ${t(themeNames[prefs.getInt("ui", 0)])}") { prefs.edit().putInt("ui", (prefs.getInt("ui", 0) + 1) % themes.size).apply(); recreate() })
        add(button("${t("Mirovanje")}: ${t(idleNames[prefs.getInt("idle", 0)])}") { prefs.edit().putInt("idle", (prefs.getInt("idle", 0) + 1) % 3).apply(); settings() })
        add(label("${t("Koda za pozabljeno geslo")}:\n\n$rec", 10))
        add(button("Kopiraj kodo") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("koda", rec)); toast("Kopirano") })
        add(button("Odjava", 0xFFFF3355.toInt()) { code = ""; hash = ""; items = listOf(); prefs.edit().remove("code").apply(); coins.text = ""; view.eye = Eye(); login() })
        add(button("Terms & Privacy") { terms { settings() } })
        add(button("Delete account", 0xFFFF3355.toInt()) {
            screen("DELETE?")
            add(button("Yes, delete forever", 0xFFFF3355.toInt()) {
                rpc("delete_account") { code = ""; hash = ""; items = listOf(); prefs.edit().remove("code").apply(); coins.text = ""; view.eye = Eye(); login() } })
            add(button("< Nazaj") { settings() })
        })
        add(label("Pisava: Press Start 2P (OFL)", 7, 0xFF8888AA.toInt()))
    }
}
