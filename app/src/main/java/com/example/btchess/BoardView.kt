package com.example.btchess

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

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
    private val markPaint = Paint()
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
    private val bitmapPaint = Paint().apply {
        isAntiAlias = true
        isFilterBitmap = true
    }

    private val bitmaps = arrayOfNulls<Bitmap>(13)
    private val srcRect = Rect()
    private val dstRect = RectF()

    init {
        for (p in -6..6) {
            if (p == 0) continue
            bitmaps[p + 6] = BitmapFactory.decodeResource(context.resources, pieceRes(p))
        }
    }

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
        val t = theme % LIGHT.size
        val light = LIGHT[t]
        val dark = DARK[t]
        markPaint.color = MARK[t]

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

        val pad = cell * 0.04f
        for (sq in 0..63) {
            val p = position.board[sq]
            if (p == 0) continue
            val bmp = bitmaps[p + 6] ?: continue
            val left = screenCol(sq % 8) * cell
            val top = screenRow(sq / 8) * cell
            srcRect.set(0, 0, bmp.width, bmp.height)
            dstRect.set(left + pad, top + pad, left + cell - pad, top + cell - pad)
            canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint)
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
        val LIGHT = intArrayOf(
            0xFFEEEED2.toInt(), 0xFFF0D9B5.toInt(), 0xFFDEE3E6.toInt(),
            0xFFEAE6F2.toInt(), 0xFF9B9B9B.toInt()
        )
        val DARK = intArrayOf(
            0xFF769656.toInt(), 0xFFB58863.toInt(), 0xFF8CA2AD.toInt(),
            0xFF8877B7.toInt(), 0xFF6E6E6E.toInt()
        )
        val MARK = intArrayOf(
            0x88F6F669.toInt(), 0x88F6F669.toInt(), 0x88F6F669.toInt(),
            0x88F6F669.toInt(), 0x885B8FB8.toInt()
        )
        val THEME_NAMES = arrayOf("Зелёная", "Коричневая", "Синяя", "Фиолетовая", "Серая")

        /** Ресурс картинки фигуры по коду: 1..6 белые, -1..-6 чёрные. */
        fun pieceRes(p: Int): Int {
            return when (p) {
                1 -> R.drawable.piece_wp
                2 -> R.drawable.piece_wn
                3 -> R.drawable.piece_wb
                4 -> R.drawable.piece_wr
                5 -> R.drawable.piece_wq
                6 -> R.drawable.piece_wk
                -1 -> R.drawable.piece_bp
                -2 -> R.drawable.piece_bn
                -3 -> R.drawable.piece_bb
                -4 -> R.drawable.piece_br
                -5 -> R.drawable.piece_bq
                else -> R.drawable.piece_bk
            }
        }
    }
}
