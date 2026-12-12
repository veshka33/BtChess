package com.example.btchess

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View

/** График оценки позиции по ходам партии (белые — светлая область снизу). */
class EvalGraphView(context: Context) : View(context) {

    var evals: IntArray = IntArray(0)
        set(value) {
            field = value
            invalidate()
        }

    // номер позиции (0..количество ходов), на которой стоит маркер; -1 — нет
    var current = -1
        set(value) {
            field = value
            invalidate()
        }

    var onPick: ((Int) -> Unit)? = null

    private val bgPaint = Paint().apply { color = 0xFF403D39.toInt() }
    private val whitePaint = Paint().apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val midPaint = Paint().apply {
        color = 0xFF8A8885.toInt()
        strokeWidth = 2f
    }
    private val curPaint = Paint().apply {
        color = 0xFFF6A93B.toInt()
        strokeWidth = 4f
    }

    private fun xAt(i: Int, w: Float): Float {
        val n = evals.size - 1
        return if (n <= 0) 0f else w * i / n
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        if (evals.size >= 2) {
            val path = Path()
            path.moveTo(0f, h)
            for (i in evals.indices) {
                val wp = Analyzer.winPct(evals[i]) / 100.0
                val y = h * (1.0 - wp).toFloat()
                path.lineTo(xAt(i, w), y)
            }
            path.lineTo(w, h)
            path.close()
            canvas.drawPath(path, whitePaint)
        }
        canvas.drawLine(0f, h / 2, w, h / 2, midPaint)
        if (current >= 0 && evals.size >= 2) {
            val x = xAt(current.coerceIn(0, evals.size - 1), w)
            canvas.drawLine(x, 0f, x, h, curPaint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (evals.size < 2) return true
        if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) {
            val n = evals.size - 1
            val idx = Math.round(e.x / width * n).coerceIn(0, n)
            current = idx
            if (e.action == MotionEvent.ACTION_DOWN) {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
        }
        if (e.action == MotionEvent.ACTION_UP) {
            onPick?.invoke(current.coerceAtLeast(0))
        }
        return true
    }
}
