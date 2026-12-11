package com.example.btchess

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class BoardView(context: Context) : View(context) {

    var position = Position()
    var perspectiveWhite = true
    // 0 — нельзя ходить, 1 — белыми, 2 — чёрными, 3 — обеими сторонами
    var controls = 0
    var lastMove: Move? = null
    var hint: Move? = null
    var checkSq = -1
    var theme = 0
        set(value) {
            field = value
            invalidate()
        }
    var onCandidates: ((List<Move>) -> Unit)? = null

    private var selected = -1
    private var targets: List<Move> = emptyList()

    private val squarePaint = Paint()
    private val markPaint = Paint().apply { color = 0x88F6F669.toInt() }
    private val hintPaint = Paint().apply { color = 0x887FB5FF.toInt() }
    private val checkPaint = Paint().apply {
        color = 0xAAFF3030.toInt()
        isAntiAlias = true
    }
    private val dotPaint = Paint().apply {
        color = 0x66000000
        isAntiAlias = true
    }
    private val coordPaint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.LEFT
    }
    private val fillPaint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
    }

    private val glyphs = arrayOf(
        "", "\u265F\uFE0E", "\u265E\uFE0E", "\u265D\uFE0E",
        "\u265C\uFE0E", "\u265B\uFE0E", "\u265A\uFE0E"
    )

    fun clearSelection() {
        selected = -1
        targets = emptyList()
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, w)
    }

    private fun screenCol(c: Int): Int = if (perspectiveWhite) c else 7 - c
    private fun screenRow(r: Int): Int = if (perspectiveWhite) r else 7 - r

    override fun onDraw(canvas: Canvas) {
        val cell = width / 8f
        val last = lastMove
        val hnt = hint
        val light = LIGHT[theme % LIGHT.size]
        val dark = DARK[theme % DARK.size]

        coordPaint.textSize = cell * 0.2f

        for (r in 0..7) {
            for (c in 0..7) {
                val sq = r * 8 + c
                val dr = screenRow(r)
                val dc = screenCol(c)
                val left = dc * cell
                val top = dr * cell
                val isLight = (r + c) % 2 == 0

                squarePaint.color = if (isLight) light else dark
                canvas.drawRect(left, top, left + cell, top + cell, squarePaint)

                if (sq == selected || (last != null && (sq == last.from || sq == last.to))) {
                    canvas.drawRect(left, top, left + cell, top + cell, markPaint)
                }
                if (hnt != null && (sq == hnt.from || sq == hnt.to)) {
                    canvas.drawRect(left, top, left + cell, top + cell, hintPaint)
                }
                if (sq == checkSq) {
                    canvas.drawCircle(left + cell / 2, top + cell / 2, cell * 0.46f, checkPaint)
                }

                coordPaint.color = if (isLight) dark else light
                if (dc == 0) {
                    canvas.drawText(('8' - r).toString(), left + cell * 0.05f, top + cell * 0.22f, coordPaint)
                }
                if (dr == 7) {
                    canvas.drawText(('a' + c).toString(), left + cell * 0.82f, top + cell * 0.96f, coordPaint)
                }
            }
        }

        fillPaint.textSize = cell * 0.8f
        strokePaint.textSize = cell * 0.8f
        strokePaint.strokeWidth = cell * 0.03f
        val fm = fillPaint.fontMetrics

        for (sq in 0..63) {
            val p = position.board[sq]
            if (p == 0) continue
            val x = screenCol(sq % 8) * cell + cell / 2
            val y = screenRow(sq / 8) * cell + cell / 2 - (fm.ascent + fm.descent) / 2
            val white = p > 0
            fillPaint.color = if (white) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
            strokePaint.color = if (white) 0xFF111111.toInt() else 0xFFDDDDDD.toInt()
            canvas.drawText(glyphs[abs(p)], x, y, fillPaint)
            canvas.drawText(glyphs[abs(p)], x, y, strokePaint)
        }

        for (m in targets) {
            val cx = screenCol(m.to % 8) * cell + cell / 2
            val cy = screenRow(m.to / 8) * cell + cell / 2
            canvas.drawCircle(cx, cy, cell * 0.16f, dotPaint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) {
            val cell = width / 8f
            val dc = (e.x / cell).toInt().coerceIn(0, 7)
            val dr = (e.y / cell).toInt().coerceIn(0, 7)
            val c = if (perspectiveWhite) dc else 7 - dc
            val r = if (perspectiveWhite) dr else 7 - dr
            tap(r * 8 + c)
        }
        return true
    }

    private fun canControl(white: Boolean): Boolean {
        return if (white) (controls and 1) != 0 else (controls and 2) != 0
    }

    private fun tap(sq: Int) {
        val sideWhite = position.whiteToMove
        if (!canControl(sideWhite)) return

        val candidates = targets.filter { it.to == sq }
        if (selected >= 0 && candidates.isNotEmpty()) {
            clearSelection()
            onCandidates?.invoke(candidates)
            return
        }

        val p = position.board[sq]
        if (p != 0 && (p > 0) == sideWhite) {
            selected = sq
            targets = position.legalMoves().filter { it.from == sq }
        } else {
            selected = -1
            targets = emptyList()
        }
        invalidate()
    }

    companion object {
        val LIGHT = intArrayOf(0xFFEEEED2.toInt(), 0xFFF0D9B5.toInt(), 0xFFDEE3E6.toInt(), 0xFFEAE6F2.toInt())
        val DARK = intArrayOf(0xFF769656.toInt(), 0xFFB58863.toInt(), 0xFF8CA2AD.toInt(), 0xFF8877B7.toInt())
        val THEME_NAMES = arrayOf("Зелёная", "Коричневая", "Синяя", "Фиолетовая")
    }
}
