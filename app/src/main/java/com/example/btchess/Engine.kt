package com.example.btchess

import kotlin.math.abs
import kotlin.random.Random

/** Простой шахматный движок: negamax с альфа-бета отсечением. */
object Engine {

    private val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 0)
    private const val MATE = 100000
    private const val INF = 1000000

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

    private fun negamax(p: Position, depth: Int, alpha: Int, beta: Int): Int {
        if (depth == 0) {
            val e = evaluate(p)
            return if (p.whiteToMove) e else -e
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
}
