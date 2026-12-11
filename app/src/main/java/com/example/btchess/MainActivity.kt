package com.example.btchess

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

@SuppressLint("MissingPermission")
class MainActivity : Activity() {

    private enum class Mode { MENU, HOST, JOIN, COMPUTER, LOCAL }

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("btchess", Context.MODE_PRIVATE) }

    // ---------- состояние партии ----------
    private var mode = Mode.MENU
    private var inGame = false
    private var game = Game()
    private var iAmWhite = true
    private var bottomWhite = true
    private var over = false
    private var resultMsg = ""
    private var resultCode = "*"
    private var thinking = false
    private var gameId = 0
    private var engineLevel = 2

    // ---------- Bluetooth ----------
    private var link: BtLink? = null
    private var connected = false
    private var settingsOk = true
    private var netStatus = ""
    private var pendingAction: (() -> Unit)? = null

    // ---------- часы ----------
    private var timed = false
    private var baseMs = 0L
    private var incMs = 0L
    private var whiteMs = 0L
    private var blackMs = 0L
    private var lastTick = 0L

    // ---------- звук ----------
    private var tone: ToneGenerator? = null

    // ---------- элементы экрана партии ----------
    private lateinit var boardView: BoardView
    private lateinit var topName: TextView
    private lateinit var topClock: TextView
    private lateinit var botName: TextView
    private lateinit var botClock: TextView
    private lateinit var movesText: TextView
    private lateinit var movesScroll: ScrollView
    private lateinit var statusText: TextView
    private lateinit var btn1: ActionBtn
    private lateinit var btn2: ActionBtn
    private lateinit var btn3: ActionBtn
    private lateinit var btnX: ActionBtn
    private lateinit var btnFlip: ActionBtn
    private lateinit var btnMenu: ActionBtn

    private class ActionBtn(
        val view: LinearLayout,
        val icon: TextView,
        val label: TextView
    )

    private val timeNames = arrayOf("Без часов", "1 мин", "3 мин", "3 + 2", "5 мин", "10 мин", "10 + 5", "15 + 10", "30 мин")
    private val timeBase = intArrayOf(0, 60, 180, 180, 300, 600, 600, 900, 1800)
    private val timeInc = intArrayOf(0, 0, 0, 2, 0, 0, 5, 10, 0)

    private val glyphs = arrayOf(
        "", "\u265F\uFE0E", "\u265E\uFE0E", "\u265D\uFE0E",
        "\u265C\uFE0E", "\u265B\uFE0E", "\u265A\uFE0E"
    )

    private val tick = object : Runnable {
        override fun run() {
            if (inGame && !over && timed && settingsOk && game.moves.size >= 2 &&
                !((mode == Mode.HOST || mode == Mode.JOIN) && !connected)
            ) {
                val now = SystemClock.elapsedRealtime()
                val dt = now - lastTick
                lastTick = now
                val side = game.pos.whiteToMove
                if (side) whiteMs -= dt else blackMs -= dt
                val left = if (side) whiteMs else blackMs
                if (left <= 0) {
                    if (side) whiteMs = 0 else blackMs = 0
                    onTimeout(side)
                }
            } else {
                lastTick = SystemClock.elapsedRealtime()
            }
            if (inGame) updateClocks()
            handler.postDelayed(this, 100)
        }
    }

    // =====================================================================
    // Жизненный цикл, разрешения, утилиты
    // =====================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showMenu()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        link?.close()
        tone?.release()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (inGame) {
            showMenu()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun adapter(): BluetoothAdapter? {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        return manager.adapter
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun withPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingAction = action
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
        } else {
            action()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            pendingAction?.invoke()
        } else {
            toast("Нужно разрешение на Bluetooth")
        }
        pendingAction = null
    }

    private fun sound(kind: Int) {
        if (!prefs.getBoolean("sound", true)) return
        try {
            if (tone == null) {
                tone = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            }
            when (kind) {
                0 -> tone?.startTone(ToneGenerator.TONE_DTMF_1, 40)
                1 -> tone?.startTone(ToneGenerator.TONE_DTMF_6, 90)
                2 -> tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                else -> tone?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
            }
        } catch (e: RuntimeException) {
            // звук не критичен
        }
    }

    // =====================================================================
    // Главное меню
    // =====================================================================

    private fun rounded(color: Int, radiusDp: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = dp(radiusDp).toFloat()
        return d
    }

    private fun ripple(bg: Drawable): Drawable {
        return RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null)
    }

    private fun makeButton(text: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.setTextColor(0xFFFFFFFF.toInt())
        b.background = ripple(rounded(0xFF3A3A3A.toInt(), 10))
        b.setOnClickListener { onClick() }
        return b
    }

    private fun sectionLabel(text: String): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 12f
        t.letterSpacing = 0.12f
        t.setTextColor(0xFF8FB89A.toInt())
        t.setTypeface(null, Typeface.BOLD)
        t.setPadding(dp(4), dp(18), 0, dp(8))
        return t
    }

    private fun menuCard(
        icon: String,
        title: String,
        subtitle: String,
        color: Int,
        onClick: () -> Unit
    ): LinearLayout {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = ripple(rounded(color, 16))
        card.isClickable = true
        card.setOnClickListener { onClick() }

        val iconView = TextView(this)
        iconView.text = icon
        iconView.textSize = 30f
        iconView.setTextColor(0xFFFFFFFF.toInt())
        iconView.gravity = Gravity.CENTER
        card.addView(iconView, LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT))

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(8), 0, 0, 0)

        val titleView = TextView(this)
        titleView.text = title
        titleView.textSize = 18f
        titleView.setTextColor(0xFFFFFFFF.toInt())
        titleView.setTypeface(null, Typeface.BOLD)
        column.addView(titleView)

        val subtitleView = TextView(this)
        subtitleView.text = subtitle
        subtitleView.textSize = 13f
        subtitleView.setTextColor(0xCCFFFFFF.toInt())
        column.addView(subtitleView)

        card.addView(column, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, dp(10))
        card.layoutParams = lp
        return card
    }

    private fun smallChip(text: String, onClick: () -> Unit): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = 13f
        t.gravity = Gravity.CENTER
        t.setTextColor(0xFFDDDDDD.toInt())
        t.setPadding(dp(8), dp(12), dp(8), dp(12))
        t.background = ripple(rounded(0xFF2C2C2C.toInt(), 12))
        t.isClickable = true
        t.setOnClickListener { onClick() }
        return t
    }

    private fun showMenu() {
        inGame = false
        mode = Mode.MENU
        gameId++
        thinking = false
        handler.removeCallbacks(tick)
        link?.close()
        link = null

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(36), dp(20), dp(24))

        // ---------- шапка ----------
        val logo = TextView(this)
        logo.text = "\u265E\uFE0E"
        logo.textSize = 56f
        logo.gravity = Gravity.CENTER
        logo.setTextColor(0xFFFFFFFF.toInt())
        logo.background = rounded(0xFF3F7A4D.toInt(), 28)
        val logoParams = LinearLayout.LayoutParams(dp(104), dp(104))
        logoParams.gravity = Gravity.CENTER_HORIZONTAL
        root.addView(logo, logoParams)

        val title = TextView(this)
        title.text = "Шахматы BT"
        title.textSize = 34f
        title.setTextColor(0xFFFFFFFF.toInt())
        title.setTypeface(null, Typeface.BOLD)
        title.gravity = Gravity.CENTER
        title.setPadding(0, dp(14), 0, 0)
        root.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Играй по Bluetooth — без интернета"
        subtitle.textSize = 14f
        subtitle.setTextColor(0xFFA8B8AD.toInt())
        subtitle.gravity = Gravity.CENTER
        subtitle.setPadding(0, dp(4), 0, dp(4))
        root.addView(subtitle)

        // ---------- Bluetooth ----------
        root.addView(sectionLabel("ИГРА ПО BLUETOOTH"))
        root.addView(
            menuCard("\u2654", "Создать игру", "Вы играете белыми", 0xFF4C8C4A.toInt()) { hostGame() }
        )
        root.addView(
            menuCard("\u265A", "Подключиться", "Выбрать телефон соперника", 0xFF3D6EA8.toInt()) { joinGame() }
        )

        val btHint = TextView(this)
        btHint.text = "Сначала спарьте телефоны в настройках Bluetooth"
        btHint.textSize = 12f
        btHint.setTextColor(0xFF7F8C84.toInt())
        btHint.setPadding(dp(4), 0, 0, 0)
        root.addView(btHint)

        // ---------- другие режимы ----------
        root.addView(sectionLabel("ДРУГИЕ РЕЖИМЫ"))
        root.addView(
            menuCard("\u265E", "Игра с компьютером", "Три уровня сложности", 0xFF7A5AA6.toInt()) { startComputer() }
        )
        root.addView(
            menuCard("\u2658", "Вдвоём на одном телефоне", "По очереди на одном экране", 0xFFB5702E.toInt()) { startLocal() }
        )

        // ---------- настройки ----------
        root.addView(sectionLabel("НАСТРОЙКИ"))
        val theme = prefs.getInt("theme", 0) % BoardView.THEME_NAMES.size
        val soundOn = prefs.getBoolean("sound", true)

        val chips = LinearLayout(this)
        chips.orientation = LinearLayout.HORIZONTAL

        val chipThemeView = smallChip("Тема\n" + BoardView.THEME_NAMES[theme]) {
            prefs.edit().putInt("theme", (theme + 1) % BoardView.THEME_NAMES.size).apply()
            showMenu()
        }
        val chipSoundView = smallChip("Звук\n" + (if (soundOn) "вкл" else "выкл")) {
            prefs.edit().putBoolean("sound", !soundOn).apply()
            showMenu()
        }
        val chipBtView = smallChip("Bluetooth\nнастройки") {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }

        for (chip in arrayOf(chipThemeView, chipSoundView, chipBtView)) {
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(dp(3), 0, dp(3), 0)
            chips.addView(chip, lp)
        }
        root.addView(chips)

        val scroll = ScrollView(this)
        scroll.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF1B2A22.toInt(), 0xFF121212.toInt())
        )
        scroll.isFillViewport = true
        scroll.addView(root)
        setContentView(scroll)
    }

    private fun chooseTime(next: (Int, Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("Контроль времени")
            .setItems(timeNames) { _, i -> next(timeBase[i], timeInc[i]) }
            .show()
    }

    private fun hostGame() {
        withPermission {
            val a = adapter()
            if (a == null || !a.isEnabled) {
                toast("Включите Bluetooth")
            } else {
                chooseTime { base, inc ->
                    startGame(Mode.HOST, true, base, inc, "Ждём соперника…")
                    link?.host(a)
                }
            }
        }
    }

    private fun joinGame() {
        withPermission {
            val a = adapter()
            if (a == null || !a.isEnabled) {
                toast("Включите Bluetooth")
            } else {
                val devices = a.bondedDevices.toList()
                if (devices.isEmpty()) {
                    toast("Сначала спарьте телефоны в настройках Bluetooth")
                } else {
                    val names = devices.map { (it.name ?: "?") + "\n" + it.address }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("Выберите телефон соперника")
                        .setItems(names) { _, i ->
                            startGame(Mode.JOIN, false, 0, 0, "Подключаемся…")
                            link?.connect(a, devices[i])
                        }
                        .show()
                }
            }
        }
    }

    private fun startComputer() {
        chooseTime { base, inc ->
            AlertDialog.Builder(this)
                .setTitle("Уровень компьютера")
                .setItems(arrayOf("Лёгкий", "Средний", "Сложный")) { _, lvl ->
                    engineLevel = lvl + 1
                    AlertDialog.Builder(this)
                        .setTitle("Ваш цвет")
                        .setItems(arrayOf("Белые", "Чёрные", "Случайно")) { _, c ->
                            val white = when (c) {
                                0 -> true
                                1 -> false
                                else -> Random.nextBoolean()
                            }
                            startGame(Mode.COMPUTER, white, base, inc, "")
                            maybeEngineMove()
                        }
                        .show()
                }
                .show()
        }
    }

    private fun startLocal() {
        chooseTime { base, inc ->
            startGame(Mode.LOCAL, true, base, inc, "")
        }
    }

    // =====================================================================
    // Экран партии
    // =====================================================================

    private fun tv(size: Float, color: Int): TextView {
        val t = TextView(this)
        t.textSize = size
        t.setTextColor(color)
        return t
    }

    private fun infoRow(name: TextView, clock: TextView): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(12), dp(6), dp(12), dp(6))
        row.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(
            clock,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        return row
    }

    private fun makeAction(icon: String, label: String, onClick: () -> Unit): ActionBtn {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER
        box.setPadding(dp(2), dp(8), dp(2), dp(8))
        box.background = ripple(rounded(0x00000000, 12))
        box.isClickable = true
        box.setOnClickListener { onClick() }

        val iconView = TextView(this)
        iconView.text = icon
        iconView.textSize = 22f
        iconView.setTextColor(0xFFFFFFFF.toInt())
        iconView.gravity = Gravity.CENTER

        val labelView = TextView(this)
        labelView.text = label
        labelView.textSize = 11f
        labelView.setTextColor(0xFFB0B0B0.toInt())
        labelView.gravity = Gravity.CENTER
        labelView.maxLines = 1

        box.addView(iconView)
        box.addView(labelView)
        return ActionBtn(box, iconView, labelView)
    }

    private fun setAction(a: ActionBtn, icon: String, label: String) {
        a.icon.text = icon
        a.label.text = label
    }

    private fun styledClock(): TextView {
        val t = tv(20f, 0xFFFFFFFF.toInt())
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        t.setPadding(dp(12), dp(4), dp(12), dp(4))
        t.background = rounded(0xFF2C2C2C.toInt(), 8)
        return t
    }

    private fun buildGameUi() {
        val white = 0xFFFFFFFF.toInt()

        boardView = BoardView(this)
        boardView.onCandidates = { list -> onCandidates(list) }

        topName = tv(16f, white)
        topName.setTypeface(null, Typeface.BOLD)
        botName = tv(16f, white)
        botName.setTypeface(null, Typeface.BOLD)
        topClock = styledClock()
        botClock = styledClock()

        statusText = tv(18f, white)
        statusText.setTypeface(null, Typeface.BOLD)
        statusText.gravity = Gravity.CENTER
        statusText.setPadding(dp(8), dp(10), dp(8), dp(10))

        movesText = tv(15f, 0xFFD0D0D0.toInt())
        movesText.setPadding(dp(14), dp(10), dp(14), dp(10))
        movesText.setLineSpacing(0f, 1.2f)
        movesScroll = ScrollView(this)
        movesScroll.background = rounded(0xFF262626.toInt(), 14)
        movesScroll.addView(movesText)

        btn1 = makeAction("\u2691", "Сдаться") {
            if (over) requestRematch() else confirmResign()
        }
        btn2 = makeAction("\u00BD", "Ничья") {
            if (over) sharePgn() else offerDraw()
        }
        btn3 = makeAction("\u21B6", "Отмена") { requestTakeback() }
        btnX = makeAction("\u2726", "Подсказка") {
            if (mode == Mode.COMPUTER) showHint() else openChat()
        }
        btnFlip = makeAction("\u21C5", "Повернуть") {
            bottomWhite = !bottomWhite
            refresh()
        }
        btnMenu = makeAction("\u2630", "Меню") { showMenu() }

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setBackgroundColor(0xFF151515.toInt())
        bar.setPadding(dp(6), dp(4), dp(6), dp(4))
        for (a in arrayOf(btn1, btn2, btn3, btnX, btnFlip, btnMenu)) {
            bar.addView(a.view, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(0xFF1E1E1E.toInt())
        root.addView(infoRow(topName, topClock))
        root.addView(boardView)
        root.addView(infoRow(botName, botClock))
        root.addView(statusText)

        val movesParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        movesParams.setMargins(dp(12), 0, dp(12), dp(10))
        root.addView(movesScroll, movesParams)

        root.addView(bar)
        setContentView(root)
    }

    private fun setClocks(baseSec: Int, incSec: Int) {
        timed = baseSec > 0
        baseMs = baseSec * 1000L
        incMs = incSec * 1000L
        whiteMs = baseMs
        blackMs = baseMs
        lastTick = SystemClock.elapsedRealtime()
    }

    private fun startGame(m: Mode, white: Boolean, baseSec: Int, incSec: Int, text: String) {
        link?.close()
        link = null

        mode = m
        iAmWhite = white
        bottomWhite = if (m == Mode.LOCAL) true else white
        inGame = true
        over = false
        thinking = false
        resultCode = "*"
        resultMsg = ""
        connected = false
        settingsOk = m != Mode.JOIN
        netStatus = text
        gameId++
        game = Game()
        setClocks(baseSec, incSec)

        buildGameUi()

        if (m == Mode.HOST || m == Mode.JOIN) {
            link = BtLink(
                { line -> runOnUiThread { handleMessage(line) } },
                { state -> runOnUiThread { handleState(state) } }
            )
        }

        handler.removeCallbacks(tick)
        handler.post(tick)
        refresh()
    }

    private fun restartGame(swap: Boolean) {
        if (swap && mode != Mode.LOCAL) {
            iAmWhite = !iAmWhite
        }
        bottomWhite = if (mode == Mode.LOCAL) true else iAmWhite
        game = Game()
        over = false
        thinking = false
        resultCode = "*"
        resultMsg = ""
        gameId++
        whiteMs = baseMs
        blackMs = baseMs
        lastTick = SystemClock.elapsedRealtime()
        refresh()
        maybeEngineMove()
    }

    // =====================================================================
    // Отображение
    // =====================================================================

    private fun label(white: Boolean): String {
        return when {
            mode == Mode.LOCAL -> if (white) "Белые" else "Чёрные"
            white == iAmWhite -> "Вы"
            mode == Mode.COMPUTER -> "Компьютер"
            else -> "Соперник"
        }
    }

    private fun capturedText(byWhite: Boolean): String {
        val initial = intArrayOf(0, 8, 2, 2, 2, 1, 0)
        val values = intArrayOf(0, 1, 3, 3, 5, 9, 0)
        val countW = IntArray(7)
        val countB = IntArray(7)
        for (p in game.pos.board) {
            if (p > 0) countW[p]++ else if (p < 0) countB[-p]++
        }
        var valueByWhite = 0
        var valueByBlack = 0
        val sb = StringBuilder()
        for (t in intArrayOf(5, 4, 3, 2, 1)) {
            val missingBlack = max(0, initial[t] - countB[t])
            val missingWhite = max(0, initial[t] - countW[t])
            valueByWhite += missingBlack * values[t]
            valueByBlack += missingWhite * values[t]
            val n = if (byWhite) missingBlack else missingWhite
            repeat(n) { sb.append(glyphs[t]) }
        }
        val diff = valueByWhite - valueByBlack
        val lead = if (byWhite) diff else -diff
        if (lead > 0) {
            sb.append(" +").append(lead)
        }
        return sb.toString()
    }

    private fun fmt(ms: Long): String {
        val t = max(0L, ms)
        val total = t / 1000
        val m = total / 60
        val s = total % 60
        return if (t < 20000) {
            String.format(Locale.US, "%d:%02d.%d", m, s, (t % 1000) / 100)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    private fun clockText(white: Boolean): String {
        if (!timed) return ""
        return fmt(if (white) whiteMs else blackMs)
    }

    private fun updateClocks() {
        val turn = game.pos.whiteToMove
        val active = 0xFFFFFFFF.toInt()
        val passive = 0xFF888888.toInt()
        topClock.visibility = if (timed) View.VISIBLE else View.GONE
        botClock.visibility = if (timed) View.VISIBLE else View.GONE
        topClock.text = clockText(!bottomWhite)
        botClock.text = clockText(bottomWhite)
        topClock.setTextColor(if (!over && turn == !bottomWhite) active else passive)
        botClock.setTextColor(if (!over && turn == bottomWhite) active else passive)
    }

    private fun controls(): Int {
        if (!inGame || over || thinking) return 0
        return when (mode) {
            Mode.LOCAL -> 3
            Mode.COMPUTER -> if (iAmWhite) 1 else 2
            Mode.HOST, Mode.JOIN -> if (connected && settingsOk) (if (iAmWhite) 1 else 2) else 0
            else -> 0
        }
    }

    private fun statusLine(): String {
        if (over) return resultMsg
        if ((mode == Mode.HOST || mode == Mode.JOIN) && !(connected && settingsOk)) return netStatus
        if (thinking) return "Компьютер думает…"
        val pos = game.pos
        val check = pos.inCheck(pos.whiteToMove)
        val turn = when {
            mode == Mode.LOCAL -> if (pos.whiteToMove) "Ход белых" else "Ход чёрных"
            pos.whiteToMove == iAmWhite -> "Ваш ход"
            else -> "Ход соперника"
        }
        return if (check) "Шах! $turn" else turn
    }

    private fun refresh() {
        if (!inGame) return
        val pos = game.pos

        boardView.position = pos
        boardView.theme = prefs.getInt("theme", 0)
        boardView.perspectiveWhite = bottomWhite
        boardView.lastMove = game.moves.lastOrNull()
        boardView.hint = null
        boardView.checkSq = if (pos.inCheck(pos.whiteToMove)) pos.kingSquare(pos.whiteToMove) else -1
        boardView.controls = controls()
        boardView.clearSelection()

        topName.text = label(!bottomWhite) + "  " + capturedText(!bottomWhite)
        botName.text = label(bottomWhite) + "  " + capturedText(bottomWhite)
        updateClocks()

        val sb = StringBuilder()
        for (i in game.sans.indices) {
            if (i % 2 == 0) {
                sb.append("  ").append(i / 2 + 1).append(". ")
            }
            sb.append(game.sans[i]).append(' ')
        }
        movesText.text = if (sb.isEmpty()) "Ходов пока нет" else sb.toString()
        movesScroll.post { movesScroll.fullScroll(View.FOCUS_DOWN) }

        statusText.text = statusLine()
        statusText.setTextColor(if (over) 0xFFF6C85F.toInt() else 0xFFFFFFFF.toInt())

        setAction(btn1, if (over) "\u21BB" else "\u2691", if (over) "Реванш" else "Сдаться")
        setAction(btn2, if (over) "\u2197" else "\u00BD", if (over) "PGN" else "Ничья")
        val canUndo = !over && game.moves.isNotEmpty()
        btn3.view.isEnabled = canUndo
        btn3.view.alpha = if (canUndo) 1f else 0.35f
        when (mode) {
            Mode.HOST, Mode.JOIN -> {
                btnX.view.visibility = View.VISIBLE
                setAction(btnX, "\u2709\uFE0E", "Чат")
            }
            Mode.COMPUTER -> {
                btnX.view.visibility = View.VISIBLE
                setAction(btnX, "\u2726", "Подсказка")
            }
            else -> btnX.view.visibility = View.INVISIBLE
        }
    }

    // =====================================================================
    // Ходы
    // =====================================================================

    private fun onCandidates(list: List<Move>) {
        if (list.size == 1) {
            onLocalMove(list[0])
            return
        }
        val codes = intArrayOf(5, 4, 3, 2)
        val names = arrayOf("Ферзь", "Ладья", "Слон", "Конь")
        AlertDialog.Builder(this)
            .setTitle("Превращение пешки")
            .setItems(names) { _, i ->
                val chosen = list.firstOrNull { it.promo == codes[i] }
                if (chosen != null) onLocalMove(chosen)
            }
            .show()
    }

    private fun onLocalMove(m: Move) {
        val moverWhite = game.pos.whiteToMove
        applyMove(m)
        if (mode == Mode.HOST || mode == Mode.JOIN) {
            val rem = if (moverWhite) whiteMs else blackMs
            link?.send("M " + m.from + " " + m.to + " " + m.promo + " " + rem)
        }
    }

    private fun applyMove(m: Move) {
        val pos = game.pos
        val moverWhite = pos.whiteToMove
        val capture = pos.board[m.to] != 0 || (abs(pos.board[m.from]) == 1 && m.to == pos.ep)

        game.play(m)

        if (timed && game.moves.size > 2) {
            if (moverWhite) whiteMs += incMs else blackMs += incMs
        }
        lastTick = SystemClock.elapsedRealtime()

        val check = game.pos.inCheck(game.pos.whiteToMove)
        sound(if (check) 2 else if (capture) 1 else 0)
        afterMove()
    }

    private fun afterMove() {
        val r = game.checkEnd()
        if (r != null) {
            endGame(r.first, r.second)
        } else {
            refresh()
            maybeEngineMove()
        }
    }

    private fun maybeEngineMove() {
        if (mode != Mode.COMPUTER || over || thinking || !inGame) return
        if (game.pos.whiteToMove == iAmWhite) return
        thinking = true
        val id = gameId
        val snapshot = game.pos.copy()
        val level = engineLevel
        refresh()
        thread {
            val depth = if (level >= 3) 3 else if (level == 2) 2 else 1
            val noise = if (level >= 3) 0 else if (level == 2) 25 else 90
            val mv = Engine.search(snapshot, depth, noise)
            runOnUiThread {
                if (id == gameId && inGame) {
                    thinking = false
                    if (mv != null) applyMove(mv)
                }
            }
        }
    }

    private fun showHint() {
        if (over || thinking || !inGame) return
        if (game.pos.whiteToMove != iAmWhite) return
        val snapshot = game.pos.copy()
        val id = gameId
        toast("Думаю…")
        thread {
            val mv = Engine.search(snapshot, 2, 0)
            runOnUiThread {
                if (id == gameId && inGame && mv != null) {
                    boardView.hint = mv
                    boardView.invalidate()
                }
            }
        }
    }

    // =====================================================================
    // Конец партии
    // =====================================================================

    private fun onTimeout(whiteSide: Boolean) {
        if (mode == Mode.HOST || mode == Mode.JOIN) {
            if (whiteSide == iAmWhite) {
                link?.send("FLAG")
                endGame(if (whiteSide) -1 else 1, "Время вышло")
            }
            // если время вышло у соперника — ждём его сообщение FLAG
        } else {
            endGame(if (whiteSide) -1 else 1, "Время вышло")
        }
    }

    private fun endGame(winner: Int, reason: String) {
        if (over) return
        over = true
        thinking = false
        gameId++
        resultCode = when (winner) {
            1 -> "1-0"
            -1 -> "0-1"
            else -> "1/2-1/2"
        }
        resultMsg = when {
            winner == 0 -> "$reason. Ничья"
            mode == Mode.LOCAL -> "$reason. Победили " + (if (winner == 1) "белые" else "чёрные")
            (winner == 1) == iAmWhite -> "$reason. Вы выиграли!"
            else -> "$reason. Вы проиграли"
        }
        sound(3)
        refresh()
        showResultDialog()
    }

    private fun showResultDialog() {
        AlertDialog.Builder(this)
            .setTitle("Партия окончена")
            .setMessage(resultMsg)
            .setPositiveButton("Реванш") { _, _ -> requestRematch() }
            .setNegativeButton("PGN") { _, _ -> sharePgn() }
            .setNeutralButton("Закрыть", null)
            .show()
    }

    private fun sharePgn() {
        val text = game.pgn(label(true), label(false), resultCode)
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(i, "Поделиться партией"))
    }

    private fun requestRematch() {
        if (mode == Mode.HOST || mode == Mode.JOIN) {
            if (connected) {
                link?.send("R_REQ")
                toast("Запрос на реванш отправлен")
            } else {
                toast("Нет связи с соперником")
            }
        } else {
            restartGame(true)
        }
    }

    // =====================================================================
    // Сдача, ничья, отмена хода, чат
    // =====================================================================

    private fun confirmResign() {
        if (over) return
        AlertDialog.Builder(this)
            .setTitle("Сдаться?")
            .setPositiveButton("Да") { _, _ ->
                if (mode == Mode.HOST || mode == Mode.JOIN) {
                    link?.send("RES")
                }
                val loserWhite = if (mode == Mode.LOCAL) game.pos.whiteToMove else iAmWhite
                endGame(if (loserWhite) -1 else 1, "Сдача")
            }
            .setNegativeButton("Нет", null)
            .show()
    }

    private fun offerDraw() {
        if (over) return
        when (mode) {
            Mode.HOST, Mode.JOIN -> {
                if (connected) {
                    link?.send("D_OFFER")
                    toast("Предложение ничьей отправлено")
                }
            }
            Mode.COMPUTER -> {
                val e = Engine.evaluate(game.pos)
                val engineScore = if (iAmWhite) -e else e
                if (engineScore < 150 && game.moves.size >= 10) {
                    endGame(0, "Ничья по согласию")
                } else {
                    toast("Компьютер отказался от ничьей")
                }
            }
            else -> {
                AlertDialog.Builder(this)
                    .setTitle("Оба игрока согласны на ничью?")
                    .setPositiveButton("Да") { _, _ -> endGame(0, "Ничья по согласию") }
                    .setNegativeButton("Нет", null)
                    .show()
            }
        }
    }

    private fun requestTakeback() {
        if (over || game.moves.isEmpty()) return
        val size = game.moves.size
        val n = if (mode == Mode.LOCAL) 1 else if (game.pos.whiteToMove == iAmWhite) 2 else 1
        val target = max(0, size - n)
        if (mode == Mode.HOST || mode == Mode.JOIN) {
            if (connected) {
                link?.send("U_REQ $target")
                toast("Запрос на отмену хода отправлен")
            }
        } else {
            doUndoTo(target)
        }
    }

    private fun doUndoTo(target: Int) {
        gameId++
        thinking = false
        game.undoTo(target)
        refresh()
        maybeEngineMove()
    }

    private fun openChat() {
        if (!connected) return
        val et = EditText(this)
        AlertDialog.Builder(this)
            .setTitle("Сообщение сопернику")
            .setView(et)
            .setPositiveButton("Отправить") { _, _ ->
                val text = et.text.toString().replace("\n", " ").trim()
                if (text.isNotEmpty()) {
                    link?.send("C $text")
                    toast("Вы: $text")
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // =====================================================================
    // Сообщения Bluetooth
    // =====================================================================

    private fun handleState(state: String) {
        if (!inGame) return
        when (state) {
            "connected" -> {
                connected = true
                netStatus = "Подключено"
                if (mode == Mode.HOST) {
                    link?.send("S " + (baseMs / 1000) + " " + (incMs / 1000))
                }
                lastTick = SystemClock.elapsedRealtime()
            }
            "disconnected" -> {
                connected = false
                netStatus = "Связь потеряна"
            }
            else -> netStatus = state
        }
        refresh()
    }

    private fun handleMessage(line: String) {
        if (!inGame) return
        val parts = line.split(" ")
        when (parts[0]) {
            "S" -> {
                val base = parts.getOrNull(1)?.toIntOrNull() ?: 0
                val inc = parts.getOrNull(2)?.toIntOrNull() ?: 0
                setClocks(base, inc)
                settingsOk = true
                refresh()
            }

            "M" -> {
                if (over || game.pos.whiteToMove == iAmWhite) return
                val from = parts.getOrNull(1)?.toIntOrNull() ?: return
                val to = parts.getOrNull(2)?.toIntOrNull() ?: return
                val promo = parts.getOrNull(3)?.toIntOrNull() ?: 0
                val rem = parts.getOrNull(4)?.toLongOrNull()
                val moverWhite = game.pos.whiteToMove
                val mv = game.pos.legalMoves().firstOrNull {
                    it.from == from && it.to == to && it.promo == promo
                }
                if (mv != null) {
                    if (rem != null && timed) {
                        if (moverWhite) whiteMs = rem else blackMs = rem
                    }
                    applyMove(mv)
                    if (rem != null && timed) {
                        if (moverWhite) whiteMs = rem else blackMs = rem
                        updateClocks()
                    }
                }
            }

            "RES" -> {
                if (!over) endGame(if (iAmWhite) 1 else -1, "Соперник сдался")
            }

            "FLAG" -> {
                if (!over) endGame(if (iAmWhite) 1 else -1, "Время вышло")
            }

            "D_OFFER" -> {
                if (over) return
                AlertDialog.Builder(this)
                    .setTitle("Соперник предлагает ничью")
                    .setPositiveButton("Принять") { _, _ ->
                        link?.send("D_ACC")
                        endGame(0, "Ничья по согласию")
                    }
                    .setNegativeButton("Отклонить") { _, _ -> link?.send("D_DEC") }
                    .show()
            }

            "D_ACC" -> {
                if (!over) endGame(0, "Ничья по согласию")
            }

            "D_DEC" -> toast("Соперник отклонил ничью")

            "U_REQ" -> {
                if (over) return
                val target = parts.getOrNull(1)?.toIntOrNull() ?: return
                AlertDialog.Builder(this)
                    .setTitle("Соперник просит отменить ход")
                    .setPositiveButton("Разрешить") { _, _ ->
                        link?.send("U_ACC $target")
                        doUndoTo(target)
                    }
                    .setNegativeButton("Отказать") { _, _ -> link?.send("U_DEC") }
                    .show()
            }

            "U_ACC" -> {
                val target = parts.getOrNull(1)?.toIntOrNull() ?: return
                doUndoTo(target)
            }

            "U_DEC" -> toast("Соперник отказал в отмене хода")

            "R_REQ" -> {
                AlertDialog.Builder(this)
                    .setTitle("Соперник предлагает реванш")
                    .setPositiveButton("Играть") { _, _ ->
                        link?.send("R_ACC")
                        restartGame(true)
                    }
                    .setNegativeButton("Нет") { _, _ -> link?.send("R_DEC") }
                    .show()
            }

            "R_ACC" -> restartGame(true)

            "R_DEC" -> toast("Соперник отказался от реванша")

            "C" -> {
                val text = line.removePrefix("C ")
                toast("Соперник: $text")
            }
        }
    }
}
