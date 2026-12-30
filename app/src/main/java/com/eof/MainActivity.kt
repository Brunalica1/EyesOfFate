package com.eof

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var view: EyeView
    private lateinit var coins: TextView
    private val prefs by lazy { getSharedPreferences("eof", MODE_PRIVATE) }
    private val code get() = prefs.getString("code", "")!!
    private var items = listOf<Eye>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        view = EyeView(this)
        coins = TextView(this).apply { textSize = 20f; setPadding(40, 80, 40, 0); setTextColor(-1) }
        val bar = LinearLayout(this).apply { visibility = LinearLayout.GONE }
        fun button(to: LinearLayout, name: String, f: () -> Unit) = to.addView(
            Button(this).apply { text = name; isAllCaps = false; setOnClickListener { f() } },
            LinearLayout.LayoutParams(0, -2, 1f))
        button(bar, "Ceste") { chests() }
        button(bar, "Oči") { inventory() }
        button(bar, "Market") { search() }
        button(bar, "Nastavitve") { settings() }
        val root = FrameLayout(this)
        root.addView(view); root.addView(coins)
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        view.setOnClickListener {
            bar.visibility = if (bar.visibility == LinearLayout.GONE) LinearLayout.VISIBLE else LinearLayout.GONE
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (code.isEmpty()) rpc("register") { prefs.edit().putString("code", JSONObject(it).getString("code")).apply(); refresh() }
        else refresh()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun rpc(fn: String, vararg args: Pair<String, Any?>, done: (String) -> Unit) {
        val body = JSONObject()
        if (fn != "register") body.put("p_code", code)
        args.forEach { body.put(it.first, it.second ?: JSONObject.NULL) }
        thread {
            try {
                val c = URL("${BuildConfig.URL}/rest/v1/rpc/$fn").openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
                c.setRequestProperty("apikey", BuildConfig.KEY)
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val ok = c.responseCode < 300
                val text = (if (ok) c.inputStream else c.errorStream).bufferedReader().readText()
                runOnUiThread { if (ok) done(text) else toast(JSONObject(text).optString("message", text)) }
            } catch (e: Exception) { runOnUiThread { toast("Ni povezave: ${e.message}") } }
        }
    }

    private fun eye(o: JSONObject) = Eye(o.getLong("id"), o.getInt("rarity"), o.getInt("color"),
        o.getInt("shape"), o.getInt("pattern"), o.getInt("anim"), o.optLong("price", 0))

    private fun list(a: JSONArray) = (0 until a.length()).map { eye(a.getJSONObject(it)) }

    private fun refresh() = rpc("state") {
        val o = JSONObject(it)
        coins.text = "${o.getLong("coins")} kovancev"
        items = list(o.getJSONArray("items"))
        items.find { e -> e.id == o.optLong("equipped") }?.let { e -> view.eye = e }
    }

    private fun menu(title: String, names: List<String>, pick: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(names.toTypedArray()) { _, i -> pick(i) }.setNegativeButton("Zapri", null).show()
    }

    private fun chests() = menu("Ceste", listOf("Common: 1.000 (vzorec 0,1 %)",
        "Solidna: 25.000 (vzorec 0,1 %)", "Epic: 100.000 (vzorec 1 %)")) { tier ->
        rpc("open_chest", "p_tier" to tier) { view.openChest(eye(JSONObject(it))); refresh() }
    }

    private fun inventory() = menu("Tvoje oči", items.map {
        it.title() + if (it.price > 0) " (na prodaji: ${it.price})" else "" }) { i ->
        val e = items[i]
        menu(e.title(), listOf("Opremi", "Daj na market", "Umakni z marketa")) { a ->
            when (a) {
                0 -> rpc("equip", "p_item" to e.id) { refresh() }
                1 -> ask("Cena v kovancih") { s -> s.toLongOrNull()?.let { rpc("sell", "p_item" to e.id, "p_price" to it) { refresh() } } }
                else -> rpc("sell", "p_item" to e.id, "p_price" to null) { refresh() }
            }
        }
    }

    private fun search() = ask("Išči: redkost ali številka barve/vzorca (prazno = vse)") { q ->
        rpc("market", "p_q" to q) {
            val found = list(JSONArray(it))
            if (found.isEmpty()) toast("Ni zadetkov. Poskusi drugo iskanje.")
            else menu("Market", found.map { e -> "${e.price}: ${e.title()}" }) { i ->
                menu("Kupim za ${found[i].price}?", listOf("Kupi")) { _ ->
                    rpc("buy", "p_item" to found[i].id, "p_price" to found[i].price) { toast("Kupljeno"); refresh() }
                }
            }
        }
    }

    private fun ask(title: String, done: (String) -> Unit) {
        val input = EditText(this)
        AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("Potrdi") { _, _ -> done(input.text.toString().trim()) }.show()
    }

    private fun settings() = menu("Nastavitve", listOf("Pokaži in kopiraj mojo kodo", "Prijava z drugo kodo")) {
        if (it == 0) {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("koda", code))
            AlertDialog.Builder(this).setTitle("Tvoja koda").setMessage("$code\n\nNe deli je z nikomer.").show()
        } else ask("Vpiši kodo") { new ->
            val old = code
            prefs.edit().putString("code", new.uppercase()).commit()
            // Če koda ne obstaja, ostane prejšnja
            rpc("exists_code") { r -> if (r == "true") refresh() else { prefs.edit().putString("code", old).apply(); toast("Ta koda ne obstaja") } }
        }
    }
}
