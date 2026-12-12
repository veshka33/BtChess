package com.example.btchess

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** Простой шахматный движок: negamax + альфа-бета + поиск покоя (взятия). */
object Engine {

    private val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 0)
    const val MATE = 100000
    private const val INF = 1000000

    /** Глубина поиска покоя (в полуходах). */
    var quiesceDepth = 3

    /** Оценка с точки зрения белых (в сотых долях пешки). */
    fun evaluate(p: Position): Int {
        var score = 0
        for (sq in 0..63) {
            val v = p.board[sq]
            if (v == 0) continue
            val a = abs(v)
            val s = if (v > 0) 1 else -1
            val r = sq / 8
            val c = sq % 8
            score += s * VALUE[a]
            val center = abs(2 * r - 7) + abs(2 * c - 7)
            when (a) {
                1 -> {
                    val advance = if (v > 0) 6 - r else r - 1
                    score += s * advance * 6
                    score += s * (14 - center)
                }
                2, 3 -> score += s * (14 - center) * 3
            }
        }
        return score
    }

    fun sameMove(a: Move, b: Move): Boolean {
        return a.from == b.from && a.to == b.to && a.promo == b.promo
    }

    private fun order(p: Position, moves: List<Move>): List<Move> {
        return moves.sortedByDescending { m ->
            val victim = abs(p.board[m.to])
            val attacker = abs(p.board[m.from])
            var s = 0
            if (victim != 0) s += 10 * VALUE[victim] - VALUE[attacker]
            if (m.promo != 0) s += VALUE[m.promo]
            s
        }
    }

    private fun quiesce(p: Position, alpha: Int, beta: Int, qd: Int): Int {
        val e = evaluate(p)
        val stand = if (p.whiteToMove) e else -e
        if (qd <= 0) return stand
        if (stand >= beta) return beta
        var a = max(alpha, stand)
        for (m in order(p, p.legalCaptures())) {
            if (m.promo != 0 && m.promo != 5) continue
            val c = p.copy()
            c.make(m)
            val score = -quiesce(c, -beta, -a, qd - 1)
            if (score >= beta) return beta
            if (score > a) a = score
        }
        return a
    }

    private fun negamax(p: Position, depth: Int, alpha: Int, beta: Int): Int {
        if (depth <= 0) {
            return quiesce(p, alpha, beta, quiesceDepth)
        }
        val moves = p.legalMoves()
        if (moves.isEmpty()) {
            return if (p.inCheck(p.whiteToMove)) -MATE - depth else 0
        }
        var a = alpha
        for (m in order(p, moves)) {
            if (m.promo != 0 && m.promo != 5) continue
            val c = p.copy()
            c.make(m)
            val score = -negamax(c, depth - 1, -beta, -a)
            if (score >= beta) return beta
            if (score > a) a = score
        }
        return a
    }

    /** Лучший ход для игры против компьютера. */
    fun search(p: Position, depth: Int, noise: Int = 0): Move? {
        val moves = order(p, p.legalMoves())
        var best: Move? = null
        var bestScore = Int.MIN_VALUE
        var alpha = -INF
        for (m in moves) {
            if (m.promo != 0 && m.promo != 5) continue
            val c = p.copy()
            c.make(m)
            val raw = if (noise > 0) {
                -negamax(c, depth - 1, -INF, INF)
            } else {
                -negamax(c, depth - 1, -INF, -alpha)
            }
            val score = raw + (if (noise > 0) Random.nextInt(noise + 1) else 0)
            if (score > bestScore) {
                bestScore = score
                best = m
            }
            if (noise == 0 && score > alpha) {
                alpha = score
            }
        }
        return best
    }

    /** Результат разбора позиции для анализа партии. Все оценки — с точки зрения ходящего. */
    class RootInfo(
        val best: Move,
        val bestScore: Int,
        val secondScore: Int?,
        val playedScore: Int,
        val moveCount: Int
    )

    fun scoreMove(p: Position, m: Move, depth: Int): Int {
        val c = p.copy()
        c.make(m)
        return -negamax(c, depth - 1, -INF, INF)
    }

    /**
     * Находит лучший ход, вторую по качеству оценку и точную оценку сыгранного хода.
     */
    fun rootInfo(p: Position, depth: Int, played: Move): RootInfo? {
        val all = p.legalMoves()
        if (all.isEmpty()) return null
        val moves = order(p, all)

        var best: Move? = null
        var bestScore = -INF
        var secondScore = -INF
        var playedScore = 0
        var playedExact = false

        for (m in moves) {
            val isPlayed = sameMove(m, played)
            if (m.promo != 0 && m.promo != 5 && !isPlayed) continue
            val c = p.copy()
            c.make(m)
            val score = -negamax(c, depth - 1, -INF, -secondScore)
            val exact = score > secondScore
            if (isPlayed) {
                playedScore = score
                playedExact = exact
            }
            if (score > bestScore) {
                secondScore = bestScore
                bestScore = score
                best = m
            } else if (score > secondScore) {
                secondScore = score
            }
        }
        if (!playedExact) {
            playedScore = scoreMove(p, played, depth)
        }
        val b = best ?: return null
        return RootInfo(
            b,
            bestScore,
            if (secondScore == -INF) null else secondScore,
            playedScore,
            all.size
        )
    }
}
