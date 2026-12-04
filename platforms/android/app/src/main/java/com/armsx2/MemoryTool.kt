// SPDX-License-Identifier: GPL-3.0-or-later
// ARMSX2 fork addition (see PANNEAU-ECRAN-BAS.md): a read-only memory tool on the second screen, to
// find where a game keeps a value (to begin with, the position of the car in Gran Turismo 3).
package com.armsx2

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.armsx2.runtime.MainActivityRuntime
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.pow

/** The native scanner, cpp/memscan.cpp. Read only: nothing in it writes to the game's memory. */
object MemScan {
    const val CHANGED = 0
    const val UNCHANGED = 1
    const val INCREASED = 2
    const val DECREASED = 3
    const val EQUAL = 4

    /** Starts over with every word of the EE RAM that holds a float. Count, or -1 with no game. */
    @JvmStatic external fun first(): Int

    /** Keeps the candidates passing [mode] since the last scan. Count; -1 no game; -2 no scan yet. */
    @JvmStatic external fun next(mode: Int, target: Float, tolerance: Float): Int

    /** The first [max] candidates' byte addresses, lowest first. */
    @JvmStatic external fun list(max: Int): IntArray

    /** The float at each address now; NaN where there is nothing to read. */
    @JvmStatic external fun read(addresses: IntArray): FloatArray

    /** Drops the scan and its 33 MB. */
    @JvmStatic external fun reset()
}

/**
 * The tool, over the whole panel: the candidates on the left, the addresses being followed on the
 * right, the scan buttons along the bottom. Every target is big, for one thumb.
 *
 * The followed addresses and their names are saved in files/memoire/<serial>.json ("Enregistrer"),
 * and "Exporter" sends that file's text out through the share sheet.
 */
class MemoryToolView(
    context: Context,
    private val accent: Int,
    private val ink: Int,
    private val inkDim: Int,
    private val tile: Int,
    /** GT3 map fork: true while the name sheet is open, the only time the panel may take the keys. */
    private val onTyping: (Boolean) -> Unit = {},
) : FrameLayout(context) {

    private class Watch(var name: String, val address: Int)

    private val density = resources.displayMetrics.density
    private val status = label(15f, inkDim)
    private val watchTitle = label(15f, inkDim)
    private val candidateList = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val watchList = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val scanButtons = ArrayList<TextView>()
    private val keypadValue = label(34f, ink).apply { gravity = Gravity.CENTER }
    private val nameTitle = label(16f, inkDim)
    private val nameField = EditText(context)

    private val candidateRows = ArrayList<TextView>()
    private val watchRows = ArrayList<TextView>()
    private var busy = false
    private var naming: Watch? = null
    private var typed = ""

    /** The values shown, read again a few times a second while the tool is on screen. */
    private val tick = object : Runnable {
        override fun run() {
            if (!isShown) return
            refreshValues()
            postDelayed(this, REFRESH_MS)
        }
    }

    private val keypad: View
    private val nameSheet: View

    init {
        visibility = GONE
        // Takes every touch, so nothing on the panel under it is pressed.
        isClickable = true
        setBackgroundColor(GROUND)
        val pad = dp(10)
        val gap = dp(6)

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label(20f, ink).apply { text = "Outil mémoire" })
            addView(
                label(14f, inkDim).apply { text = "   lecture seule" },
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
            addView(button("Fermer") { close() }, LinearLayout.LayoutParams(dp(140), MATCH))
        }

        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(status, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = gap })
            addView(ScrollView(context).apply { addView(candidateList) }, LinearLayout.LayoutParams(MATCH, 0, 1f))
        }
        val right = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(watchTitle, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = gap })
            addView(ScrollView(context).apply { addView(watchList) }, LinearLayout.LayoutParams(MATCH, 0, 1f))
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(button("Enregistrer") { save(share = false) }, weighted(gap))
                    addView(button("Exporter") { save(share = true) }, weighted(0))
                },
                LinearLayout.LayoutParams(MATCH, dp(56)).apply { topMargin = gap },
            )
        }
        val lists = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(left, LinearLayout.LayoutParams(0, MATCH, 1.15f).apply { rightMargin = pad })
            addView(right, LinearLayout.LayoutParams(0, MATCH, 1f))
        }

        val scans = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            listOf<Pair<String, () -> Unit>>(
                "Nouveau scan" to { scan { MemScan.first() } },
                "A changé" to { scan { MemScan.next(MemScan.CHANGED, 0f, 0f) } },
                "N'a pas changé" to { scan { MemScan.next(MemScan.UNCHANGED, 0f, 0f) } },
                "A augmenté" to { scan { MemScan.next(MemScan.INCREASED, 0f, 0f) } },
                "A diminué" to { scan { MemScan.next(MemScan.DECREASED, 0f, 0f) } },
                "Égal à…" to { openKeypad() },
            ).forEachIndexed { i, (caption, action) ->
                val b = button(caption, action)
                scanButtons += b
                addView(b, weighted(if (i < 5) gap else 0))
            }
        }

        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad, pad, pad)
                addView(header, LinearLayout.LayoutParams(MATCH, dp(48)))
                addView(lists, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { setMargins(0, gap, 0, gap) })
                addView(scans, LinearLayout.LayoutParams(MATCH, dp(68)))
            },
            FrameLayout.LayoutParams(MATCH, MATCH),
        )
        keypad = buildKeypad()
        nameSheet = buildNameSheet()
        addView(keypad, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(nameSheet, FrameLayout.LayoutParams(MATCH, MATCH))
        status.text = START
        showWatches()
    }

    /** Shows the tool. For another game than last time: that game's saved addresses, and no scan. */
    fun open() {
        val now = MainActivityRuntime.currentGame.value?.serial?.takeIf { it.isNotBlank() }
        if (now != serial) {
            serial = now
            runCatching { MemScan.reset() }
            candidates = IntArray(0)
            statusText = START
            load()
        }
        // This view may be new, the panel rebuilt since (see the companion): show what is kept.
        status.text = statusText
        showCandidates(candidates)
        showWatches()
        visibility = VISIBLE
        removeCallbacks(tick)
        post(tick)
    }

    fun close() {
        closeName()
        keypad.visibility = GONE
        visibility = GONE
    }

    // ---- Scans ------------------------------------------------------------------------------------

    /** Runs a scan on a low-priority thread of its own: the game never waits for it. */
    private fun scan(job: () -> Int) {
        if (busy) return
        if (!inGame()) {
            status.text = NO_GAME
            return
        }
        busy = true
        scanButtons.forEach { it.alpha = 0.4f }
        status.text = "Scan en cours…"
        thread(name = "MemScan") {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            val start = SystemClock.elapsedRealtime()
            val n = runCatching { job() }
                .onFailure { android.util.Log.w("MemScan", "scan failed", it) }
                .getOrDefault(-1)
            val ms = SystemClock.elapsedRealtime() - start
            val shown = if (n > 0) runCatching { MemScan.list(SHOWN) }.getOrNull() ?: IntArray(0) else IntArray(0)
            // Not post(): a view taken down meanwhile never runs it, and the result would be lost.
            main.post {
                busy = false
                scanButtons.forEach { it.alpha = 1f }
                statusText = when {
                    n == -1 -> NO_GAME
                    n == -2 -> START
                    n == 0 -> "Plus aucun candidat : recommencez avec « Nouveau scan »"
                    n > SHOWN -> String.format(Locale.FRANCE, "%,d candidats (%d ms) · les %d premiers :", n, ms, SHOWN)
                    n == 1 -> "1 candidat ($ms ms)"
                    else -> "$n candidats ($ms ms)"
                }
                status.text = statusText
                if (n >= 0) showCandidates(shown)
            }
        }
    }

    private fun inGame() =
        MainActivityRuntime.eState.value.let { it == EmuState.RUNNING || it == EmuState.PAUSED }

    private fun openKeypad() {
        if (busy) return
        typed = ""
        keypadValue.text = "…"
        keypad.visibility = VISIBLE
    }

    private fun key(k: String) {
        when (k) {
            "Annuler" -> {
                keypad.visibility = GONE
                return
            }
            "OK" -> {
                val v = typed.toFloatOrNull() ?: return
                keypad.visibility = GONE
                // The value as typed, rounded: 12.5 keeps 12.45 to 12.55, and 12 keeps 11.5 to 12.5.
                val tolerance = 0.5f * 10f.pow(-typed.substringAfter('.', "").length)
                scan { MemScan.next(MemScan.EQUAL, v, tolerance) }
                return
            }
            "⌫" -> typed = typed.dropLast(1)
            "−" -> typed = if (typed.startsWith("-")) typed.drop(1) else "-$typed"
            "." -> if ('.' !in typed) {
                if (typed.isEmpty() || typed == "-") typed += "0"
                typed += "."
            }
            else -> if (typed.length < 12) typed += k
        }
        keypadValue.text = typed.ifEmpty { "…" }
    }

    // ---- Lists ------------------------------------------------------------------------------------

    private fun showCandidates(list: IntArray) {
        candidates = list
        candidateList.removeAllViews()
        candidateRows.clear()
        list.forEach { a ->
            val r = row { toggleWatch(a) }
            candidateRows += r
            candidateList.addView(r, rowParams(52))
        }
        refreshValues()
    }

    private fun showWatches() {
        watchList.removeAllViews()
        watchRows.clear()
        watches.forEach { w ->
            val r = row { openName(w) }.apply {
                textSize = 15f
                maxLines = 2
            }
            watchRows += r
            watchList.addView(r, rowParams(64))
        }
        watchTitle.text = if (watches.isEmpty()) "Suivies : touchez un candidat pour le suivre"
        else "Suivies (${watches.size}) : touchez pour nommer"
        refreshValues()
    }

    private fun refreshValues() {
        if (candidates.isEmpty() && watches.isEmpty()) return
        val addresses = candidates + IntArray(watches.size) { watches[it].address }
        val values = runCatching { MemScan.read(addresses) }.getOrNull() ?: return
        candidates.forEachIndexed { i, a ->
            val star = if (watches.any { it.address == a }) "★" else "☆"
            candidateRows.getOrNull(i)?.show("$star ${hex(a)} ${num(values[i]).padStart(12)}")
        }
        watches.forEachIndexed { i, w ->
            watchRows.getOrNull(i)?.show("${w.name}\n${hex(w.address)} ${num(values[candidates.size + i]).padStart(12)}")
        }
    }

    /** Only on a change: setting the same text again still lays the row out again. */
    private fun TextView.show(s: String) {
        if (text.toString() != s) text = s
    }

    private fun toggleWatch(address: Int) {
        val w = watches.firstOrNull { it.address == address }
        if (w != null) watches.remove(w) else watches += Watch("adresse_${watches.size + 1}", address)
        showWatches()
    }

    // ---- Names --------------------------------------------------------------------------------------

    private fun openName(w: Watch) {
        naming = w
        nameTitle.text = "Nom de l'adresse ${hex(w.address)}"
        nameField.setText(w.name)
        nameSheet.visibility = VISIBLE
        onTyping(true)
    }

    private fun closeName() {
        val wasOpen = nameSheet.visibility == VISIBLE
        nameSheet.visibility = GONE
        naming = null
        nameField.clearFocus()
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(nameField.windowToken, 0)
        // The controller goes back to the game.
        if (wasOpen) onTyping(false)
    }

    private fun rename(name: String) {
        val clean = name.trim().replace(Regex("\\s+"), "_")
        if (clean.isEmpty()) return
        naming?.name = clean
        closeName()
        showWatches()
    }

    private fun removeWatch() {
        naming?.let { watches.remove(it) }
        closeName()
        showWatches()
    }

    // ---- File ---------------------------------------------------------------------------------------

    private fun file(serial: String) =
        File(context.getExternalFilesDir(null), "memoire/${serial.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")

    /** The addresses saved for this game, if any. */
    private fun load() {
        watches.clear()
        serial?.let { s ->
            runCatching {
                val saved = JSONObject(file(s).readText()).getJSONArray("addresses")
                for (i in 0 until saved.length()) {
                    val o = saved.getJSONObject(i)
                    watches += Watch(o.getString("name"), o.getString("address").removePrefix("0x").toLong(16).toInt())
                }
            }
        }
        showWatches()
    }

    private fun save(share: Boolean) {
        val game = MainActivityRuntime.currentGame.value
        val s = serial
        if (game == null || s == null) {
            watchTitle.text = NO_GAME
            return
        }
        val values = runCatching { MemScan.read(IntArray(watches.size) { watches[it].address }) }.getOrNull()
        val saved = JSONArray()
        watches.forEachIndexed { i, w ->
            saved.put(
                JSONObject().apply {
                    put("name", w.name)
                    put("address", hex(w.address))
                    values?.getOrNull(i)?.takeIf { it.isFinite() }?.let { put("value", it.toString().toDouble()) }
                },
            )
        }
        thread(name = "MemScanSave") {
            // The CRC tells apart releases sharing a serial, whose addresses can differ.
            val crc = runCatching { kotlinx.coroutines.runBlocking { DiscIdentity.resolve(game.uri, s) } }.getOrNull()
            val json = JSONObject().apply {
                put("game", game.title)
                put("serial", s)
                crc?.let { put("crc", it) }
                put("memory", "EE RAM, 32 MB")
                put("type", "float32")
                put("addresses", saved)
            }.toString(2)
            val out = file(s)
            val ok = runCatching {
                out.parentFile?.mkdirs()
                out.writeText(json)
            }.isSuccess
            post {
                watchTitle.text = if (ok) "Enregistré : memoire/${out.name}" else "Échec de l'enregistrement"
                // From the game's activity, so the share sheet opens on the top screen: on this one it
                // would open behind the panel, which is always drawn over any app.
                if (ok && share) com.armsx2.remoteplay.shareText(MainActivityRuntime.instance ?: context, json)
            }
        }
    }

    // ---- Views ----------------------------------------------------------------------------------------

    private fun buildKeypad(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = GONE
        isClickable = true
        setBackgroundColor(GROUND)
        val pad = dp(12)
        val m = dp(4)
        setPadding(pad, pad, pad, pad)
        addView(label(16f, inkDim).apply { text = "Égal à… : tapez la valeur (12.5 garde de 12.45 à 12.55)" })
        addView(keypadValue, LinearLayout.LayoutParams(MATCH, dp(56)))
        listOf(
            listOf("7", "8", "9", "⌫"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "."),
            listOf("Annuler", "0", "OK"),
        ).forEach { keys ->
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    keys.forEach { k ->
                        addView(
                            button(k) { key(k) }.apply { textSize = 24f },
                            LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(m, m, m, m) },
                        )
                    }
                },
                LinearLayout.LayoutParams(MATCH, 0, 1f),
            )
        }
    }

    private fun buildNameSheet(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = GONE
        isClickable = true
        setBackgroundColor(GROUND)
        val pad = dp(14)
        val m = dp(4)
        setPadding(pad, pad, pad, pad)
        addView(nameTitle)
        nameField.apply {
            textSize = 22f
            setTextColor(ink)
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            // Not the full-screen keyboard: the field stays in sight above it.
            imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                EditorInfo.IME_FLAG_NO_FULLSCREEN
            background = GradientDrawable().apply {
                cornerRadius = density * 12f
                setColor(tile)
                setStroke(dp(2), accent)
            }
            setPadding(dp(14), 0, dp(14), 0)
            setOnEditorActionListener { _, _, _ ->
                rename(text.toString())
                true
            }
        }
        addView(nameField, LinearLayout.LayoutParams(MATCH, dp(64)))
        addView(
            label(14f, inkDim).apply { text = "Ou touchez un nom tout fait :" },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = m },
        )
        fun buttons(items: List<Pair<String, () -> Unit>>) = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            items.forEach { (caption, action) ->
                addView(button(caption, action), LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(m, m, m, m) })
            }
        }
        addView(buttons(NAMES.map { n -> n to { rename(n) } }), LinearLayout.LayoutParams(MATCH, dp(76)))
        addView(
            buttons(
                listOf(
                    "Retirer" to { removeWatch() },
                    "Annuler" to { closeName() },
                    "OK" to { rename(nameField.text.toString()) },
                ),
            ),
            LinearLayout.LayoutParams(MATCH, dp(76)),
        )
    }

    private fun dp(v: Int) = (v * density).toInt()

    private fun rowParams(height: Int) =
        LinearLayout.LayoutParams(MATCH, dp(height)).apply { bottomMargin = dp(4) }

    private fun weighted(rightMargin: Int) =
        LinearLayout.LayoutParams(0, MATCH, 1f).apply { this.rightMargin = rightMargin }

    private fun label(size: Float, color: Int) = TextView(context).apply {
        textSize = size
        setTextColor(color)
    }

    private fun button(caption: String, onClick: () -> Unit) = TextView(context).apply {
        text = caption
        gravity = Gravity.CENTER
        textSize = 16f
        maxLines = 2
        setTextColor(accent)
        background = GradientDrawable().apply {
            cornerRadius = density * 12f
            setColor(tile)
            setStroke(dp(1), (accent and 0x00FFFFFF) or 0x55000000)
        }
        setOnClickListener { runCatching { onClick() } }
    }

    private fun row(onClick: () -> Unit) = TextView(context).apply {
        typeface = Typeface.MONOSPACE
        textSize = 17f
        setTextColor(ink)
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), 0, dp(10), 0)
        background = GradientDrawable().apply {
            cornerRadius = density * 10f
            setColor(tile)
        }
        setOnClickListener { runCatching { onClick() } }
    }

    private companion object {
        /** Under this many, every candidate is listed. */
        const val SHOWN = 50
        /** Opaque, so the panel under the tool does not show through its text. */
        val GROUND = 0xFF0B0E13.toInt()
        const val REFRESH_MS = 250L
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val START = "Touchez « Nouveau scan » pour commencer"
        const val NO_GAME = "Lancez d'abord un jeu"
        val NAMES = listOf("voiture_x", "voiture_y", "voiture_z", "vitesse")

        // The tool's state lives as long as the scan in memscan.cpp, i.e. the app's process. The
        // panel, and this view with it, is rebuilt each time the app comes back to the foreground
        // (after the share sheet, the Home button, sleep): a search must not start over then.
        private var serial: String? = null
        private var candidates = IntArray(0)
        private val watches = ArrayList<Watch>()
        private var statusText: CharSequence = START
        private val main = android.os.Handler(android.os.Looper.getMainLooper())

        fun hex(address: Int) = String.format(Locale.US, "0x%08X", address)

        fun num(v: Float): String = when {
            v.isNaN() -> "—"
            v != 0f && (abs(v) >= 1e7f || abs(v) < 1e-3f) -> String.format(Locale.US, "%.3e", v)
            else -> String.format(Locale.US, "%.3f", v)
        }
    }
}
