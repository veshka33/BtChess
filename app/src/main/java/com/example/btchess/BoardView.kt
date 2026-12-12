package com.example.btchess

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs

class BoardView(context: Context) : View(context) {

    var position = Position()
    var perspectiveWhite = true

    // 0 — нельзя ходить, 1 — белыми, 2 — чёрными, 3 — обеими сторонами
    var controls = 0
    var lastMove: Move? = null
    var hint: Move? = null
    var checkSq = -1

    // значок оценки хода на клетке (как в chess.com)
    var badgeSq = -1
    var badgeClass = -1

    var theme = 0
        set(value) {
            field = value
            invalidate()
        }
    var onCandidates: ((List<Move>) -> Unit)? = null

    private var selected = -1
    private var targets: List<Move> = emptyList()

    // ---------- перетаскивание ----------
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragFrom = -1
    private var dragging = false
    private var dragX = 0f
    private var dragY = 0f
    private var lastMoveFromDrag = false

    // ---------- анимация хода ----------
    private var slides: List<IntArray> = emptyList()
    private var slideT = 1f
    private var animator: ValueAnimator? = null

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
    private val badgePaint = Paint().apply { isAntiAlias = true }
    private val badgeTextPaint = Paint().apply {
        isAntiAlias = true
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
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

    /** Был ли последний ход сделан перетаскиванием (тогда анимацию не нужно). */
    fun consumeDragFlag(): Boolean {
        val v = lastMoveFromDrag
        lastMoveFromDrag = false
        return v
    }

    /** Плавно двигает фигуру, только что сделавшую ход [m]. Вызывать после установки position. */
    fun slide(m: Move) {
        val moved = position.board[m.to]
        val list = ArrayList<IntArray>()
        list.add(intArrayOf(m.from, m.to))
        if (abs(moved) == 6 && abs(m.to - m.from) == 2) {
            if (m.to > m.from) {
                list.add(intArrayOf(m.from + 3, m.from + 1))
            } else {
                list.add(intArrayOf(m.from - 4, m.from - 1))
            }
        }
        animator?.cancel()
        slides = list
        slideT = 0f
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 220
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener {
            slideT = it.animatedValue as Float
            invalidate()
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                slides = emptyList()
                invalidate()
            }
        })
        animator = a
        a.start()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, w)
    }

    private fun screenCol(c: Int): Int = if (perspectiveWhite) c else 7 - c
    private fun screenRow(r: Int): Int = if (perspectiveWhite) r else 7 - r

    private fun drawPiece(canvas: Canvas, bmp: Bitmap, left: Float, top: Float, size: Float) {
        srcRect.set(0, 0, bmp.width, bmp.height)
        dstRect.set(left, top, left + size, top + size)
        canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint)
    }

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

        // метки возможных ходов под фигурами
        for (m in targets) {
            val cx = screenCol(m.to % 8) * cell + cell / 2
            val cy = screenRow(m.to / 8) * cell + cell / 2
            canvas.drawCircle(cx, cy, cell * 0.16f, dotPaint)
        }

        // неподвижные фигуры
        val pad = cell * 0.04f
        val size = cell - 2 * pad
        for (sq in 0..63) {
            val p = position.board[sq]
            if (p == 0) continue
            if (dragging && sq == dragFrom) continue
            var sliding = false
            for (s in slides) {
                if (s[1] == sq) sliding = true
            }
            if (sliding) continue
            val bmp = bitmaps[p + 6] ?: continue
            drawPiece(canvas, bmp, screenCol(sq % 8) * cell + pad, screenRow(sq / 8) * cell + pad, size)
        }

        // фигуры, которые сейчас едут
        for (s in slides) {
            val p = position.board[s[1]]
            if (p == 0) continue
            val bmp = bitmaps[p + 6] ?: continue
            val fx = screenCol(s[0] % 8) * cell
            val fy = screenRow(s[0] / 8) * cell
            val tx = screenCol(s[1] % 8) * cell
            val ty = screenRow(s[1] / 8) * cell
            drawPiece(canvas, bmp, fx + (tx - fx) * slideT + pad, fy + (ty - fy) * slideT + pad, size)
        }

        // значок оценки хода
        if (badgeSq >= 0 && badgeClass in 0 until Cls.COUNT) {
            val r = badgeSq / 8
            val c = badgeSq % 8
            val radius = cell * 0.2f
            val cx = screenCol(c) * cell + cell - radius * 0.9f
            val cy = screenRow(r) * cell + radius * 0.9f
            badgePaint.color = Cls.COLORS[badgeClass]
            canvas.drawCircle(cx, cy, radius, badgePaint)
            val symbol = Cls.SYMBOLS[badgeClass]
            badgeTextPaint.textSize = if (symbol.length > 1) radius * 1.0f else radius * 1.3f
            val fm = badgeTextPaint.fontMetrics
            canvas.drawText(symbol, cx, cy - (fm.ascent + fm.descent) / 2, badgeTextPaint)
        }

        // перетаскиваемая фигура под пальцем
        if (dragging && dragFrom >= 0) {
            val p = position.board[dragFrom]
            val bmp = if (p != 0) bitmaps[p + 6] else null
            if (bmp != null) {
                val big = cell * 1.2f
                drawPiece(canvas, bmp, dragX - big / 2, dragY - big / 2 - cell * 0.25f, big)
            }
        }
    }

    // =====================================================================
    // Касания: нажатие на клетку и перетаскивание
    // =====================================================================

    private fun squareAt(x: Float, y: Float): Int {
        val cell = width / 8f
        val dc = (x / cell).toInt().coerceIn(0, 7)
        val dr = (y / cell).toInt().coerceIn(0, 7)
        val c = if (perspectiveWhite) dc else 7 - dc
        val r = if (perspectiveWhite) dr else 7 - dr
        return r * 8 + c
    }

    private fun canControl(white: Boolean): Boolean {
        return if (white) (controls and 1) != 0 else (controls and 2) != 0
    }

    private fun select(sq: Int) {
        selected = sq
        targets = position.legalMoves().filter { it.from == sq }
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                lastMoveFromDrag = false
                dragging = false
                dragFrom = -1
                downX = e.x
                downY = e.y
                if (canControl(position.whiteToMove)) {
                    val sq = squareAt(e.x, e.y)
                    val p = position.board[sq]
                    if (p != 0 && (p > 0) == position.whiteToMove) {
                        select(sq)
                        dragFrom = sq
                        dragX = e.x
                        dragY = e.y
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragFrom >= 0) {
                    val dx = e.x - downX
                    val dy = e.y - downY
                    if (!dragging && dx * dx + dy * dy > touchSlop * touchSlop) {
                        dragging = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (dragging) {
                        dragX = e.x
                        dragY = e.y
                        invalidate()
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                val sq = squareAt(e.x, e.y)
                if (dragging) {
                    val from = dragFrom
                    dragging = false
                    dragFrom = -1
                    val candidates = if (selected == from) targets.filter { it.to == sq } else emptyList()
                    if (candidates.isNotEmpty()) {
                        clearSelection()
                        lastMoveFromDrag = true
                        onCandidates?.invoke(candidates)
                    } else {
                        invalidate()
                    }
                } else {
                    dragFrom = -1
                    handleTap(sq)
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                dragFrom = -1
                invalidate()
            }
        }
        return true
    }

    private fun handleTap(sq: Int) {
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
            select(sq)
        } else {
            selected = -1
            targets = emptyList()
            invalidate()
        }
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

        // ключи для перевода (русский текст)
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
