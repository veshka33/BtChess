package com.example.btchess

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Партия: текущая позиция, история ходов, оценки ходов, проверка конца игры, PGN. */
class Game {

    var pos = Position()
    val history = ArrayList<Position>()
    val moves = ArrayList<Move>()
    val sans = ArrayList<String>()

    // оценки ходов (индекс = номер хода); -1 — оценки нет
    val marks = ArrayList<Int>()
    val bestSans = ArrayList<String?>()
    val losses = ArrayList<Double>()

    // полный анализ партии (null, пока не посчитан)
    var analysis: GameAnalysis? = null

    fun play(m: Move) {
        history.add(pos.copy())
        sans.add(pos.san(m))
        moves.add(m)
        marks.add(-1)
        bestSans.add(null)
        losses.add(Double.NaN)
        analysis = null
        pos.make(m)
    }

    fun undoTo(size: Int) {
        while (moves.size > size && history.isNotEmpty()) {
            pos = history.removeAt(history.size - 1)
            moves.removeAt(moves.size - 1)
            sans.removeAt(sans.size - 1)
            marks.removeAt(marks.size - 1)
            bestSans.removeAt(bestSans.size - 1)
            losses.removeAt(losses.size - 1)
        }
        analysis = null
    }

    fun setReview(ply: Int, r: MoveReview) {
        if (ply < 0 || ply >= moves.size) return
        marks[ply] = r.cls
        bestSans[ply] = r.bestSan
        losses[ply] = r.lossPct
    }

    fun applyAnalysis(a: GameAnalysis) {
        for (i in a.reviews.indices) {
            setReview(i, a.reviews[i])
        }
        analysis = a
    }

    /** Возвращает (победитель: 1 белые, -1 чёрные, 0 ничья; причина) или null. */
    fun checkEnd(): Pair<Int, String>? {
        val legal = pos.legalMoves()
        if (legal.isEmpty()) {
            return if (pos.inCheck(pos.whiteToMove)) {
                Pair(if (pos.whiteToMove) -1 else 1, "Мат")
            } else {
                Pair(0, "Пат")
            }
        }
        if (pos.insufficientMaterial()) {
            return Pair(0, "Недостаточно материала")
        }
        if (pos.halfmove >= 100) {
            return Pair(0, "Правило 50 ходов")
        }
        val k = pos.key()
        var n = 1
        for (h in history) {
            if (h.key() == k) n++
        }
        if (n >= 3) {
            return Pair(0, "Троекратное повторение")
        }
        return null
    }

    fun pgn(white: String, black: String, result: String): String {
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append("[Event \"Bluetooth Chess\"]\n")
        sb.append("[Date \"").append(date).append("\"]\n")
        sb.append("[White \"").append(white).append("\"]\n")
        sb.append("[Black \"").append(black).append("\"]\n")
        sb.append("[Result \"").append(result).append("\"]\n\n")
        for (i in sans.indices) {
            if (i % 2 == 0) {
                sb.append(i / 2 + 1).append(". ")
            }
            sb.append(sans[i]).append(' ')
        }
        sb.append(result)
        return sb.toString()
    }
}
