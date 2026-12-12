package com.example.btchess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

/** Категории оценки хода (как в chess.com). */
object Cls {
    const val BRILLIANT = 0
    const val GREAT = 1
    const val BOOK = 2
    const val BEST = 3
    const val EXCELLENT = 4
    const val GOOD = 5
    const val INACCURACY = 6
    const val MISTAKE = 7
    const val MISS = 8
    const val BLUNDER = 9
    const val COUNT = 10

    // названия — ключи для перевода (русский текст)
    val NAMES = arrayOf(
        "Невероятно", "Чудесно", "По теории", "Лучший", "Отлично",
        "Хорошо", "Неточность", "Ошибка", "Промах", "Грубая ошибка"
    )

    val SYMBOLS = arrayOf(
        "!!", "!", "\u2261", "\u2605", "+",
        "\u2713", "?!", "?", "\u2715", "??"
    )

    val COLORS = intArrayOf(
        0xFF26C2A3.toInt(), 0xFF5C8BB0.toInt(), 0xFFA88865.toInt(), 0xFF81B64C.toInt(),
        0xFF96BC4B.toInt(), 0xFF95AF8A.toInt(), 0xFFF7C631.toInt(), 0xFFE58F2A.toInt(),
        0xFFFF7769.toInt(), 0xFFCA3431.toInt()
    )
}

/** Небольшая книга дебютов: сыгранные по ней ходы считаются «теорией». */
object Book {

    private val lines = arrayOf(
        "e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7 Re1 b5 Bb3 d6 c3 O-O",
        "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3 d6",
        "e4 e5 Nf3 Nc6 Bc4 Nf6 d4 exd4 O-O Nxe4",
        "e4 e5 Nf3 Nc6 d4 exd4 Nxd4 Nf6 Nxc6 bxc6",
        "e4 e5 Nf3 Nc6 d4 exd4 Nxd4 Bc5 Be3 Qf6 c3 Nge7",
        "e4 e5 Nf3 Nf6 Nxe5 d6 Nf3 Nxe4 d4 d5",
        "e4 e5 Nf3 d6 d4 Nf6 Nc3 Nbd7 Bc4 Be7",
        "e4 e5 f4 exf4 Nf3 g5 h4 g4 Ne5 Nf6",
        "e4 e5 Nc3 Nf6 f4 d5 fxe5 Nxe4 Nf3 Be7",
        "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 Be3 e5",
        "e4 c5 Nf3 Nc6 d4 cxd4 Nxd4 g6 Nc3 Bg7 Be3 Nf6",
        "e4 c5 Nf3 e6 d4 cxd4 Nxd4 a6 Bd3 Nf6 O-O Qc7",
        "e4 c5 Nc3 Nc6 g3 g6 Bg2 Bg7 d3 d6",
        "e4 e6 d4 d5 Nc3 Nf6 Bg5 Be7 e5 Nfd7 Bxe7 Qxe7",
        "e4 e6 d4 d5 e5 c5 c3 Nc6 Nf3 Qb6 a3 c4",
        "e4 e6 d4 d5 Nd2 Nf6 e5 Nfd7 Bd3 c5 c3 Nc6",
        "e4 c6 d4 d5 Nc3 dxe4 Nxe4 Bf5 Ng3 Bg6 h4 h6",
        "e4 c6 d4 d5 e5 Bf5 Nf3 e6 Be2 c5 Be3 Nd7",
        "e4 d5 exd5 Qxd5 Nc3 Qa5 d4 Nf6 Nf3 c6 Bc4 Bf5",
        "e4 d5 exd5 Nf6 d4 Nxd5 Nf3 g6 Be2 Bg7",
        "e4 d6 d4 Nf6 Nc3 g6 f4 Bg7 Nf3 O-O Bd3 Na6",
        "e4 g6 d4 Bg7 Nc3 d6 f4 Nf6 Nf3 O-O Bd3 Na6",
        "e4 Nf6 e5 Nd5 d4 d6 Nf3 Bg4 Be2 e6 O-O Be7",
        "d4 d5 c4 e6 Nc3 Nf6 Bg5 Be7 e3 O-O Nf3 h6 Bh4 b6",
        "d4 d5 c4 c6 Nf3 Nf6 Nc3 dxc4 a4 Bf5 e3 e6 Bxc4 Bb4",
        "d4 d5 c4 dxc4 Nf3 Nf6 e3 e6 Bxc4 c5 O-O a6",
        "d4 d5 Nf3 Nf6 c4 e6 Nc3 Be7 Bf4 O-O e3 c5",
        "d4 d5 Bf4 Nf6 e3 c5 c3 Nc6 Nd2 e6 Ngf3 Bd6",
        "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 Nf3 O-O Be2 e5 O-O Nc6",
        "d4 Nf6 c4 e6 Nc3 Bb4 e3 O-O Bd3 d5 Nf3 c5 O-O Nc6",
        "d4 Nf6 c4 e6 Nf3 b6 g3 Ba6 b3 Bb4 Bd2 Be7",
        "d4 Nf6 c4 e6 Nf3 d5 Nc3 Be7 Bg5 h6 Bh4 O-O e3 Ne4",
        "d4 Nf6 Bg5 Ne4 Bf4 c5 f3 Qa5 c3 Nf6 d5 Qb6",
        "d4 Nf6 Nf3 g6 Bf4 Bg7 e3 O-O h3 d6 Be2 Nbd7",
        "d4 Nf6 Nf3 e6 e3 b6 Bd3 Bb7 O-O Be7 c4 O-O",
        "c4 e5 Nc3 Nf6 Nf3 Nc6 g3 d5 cxd5 Nxd5 Bg2 Nb6",
        "c4 Nf6 Nc3 e6 Nf3 d5 d4 Be7 Bg5 O-O e3 h6",
        "c4 c5 Nf3 Nf6 Nc3 Nc6 g3 g6 Bg2 Bg7 O-O O-O",
        "Nf3 d5 g3 Nf6 Bg2 e6 O-O Be7 d3 O-O Nbd2 c5",
        "Nf3 Nf6 c4 g6 Nc3 Bg7 e4 d6 d4 O-O Be2 e5",
        "Nf3 d5 d4 Nf6 c4 e6 Nc3 Be7 Bf4 O-O",
        "f4 d5 Nf3 Nf6 e3 g6 Be2 Bg7 O-O O-O d3 c5",
        "b3 e5 Bb2 Nc6 e3 d5 Bb5 Bd6 f4 Qh4+ g3 Qh3",
        "g3 d5 Bg2 e5 d3 Nf6 Nf3 Nc6 O-O Be7",
        "e4 e5 Nf3 Nc6 Bb5 Nf6 O-O Nxe4 d4 Nd6 Bxc6 dxc6 dxe5 Nf5"
    )

    private val prefixes = HashSet<String>()

    init {
        for (line in lines) {
            val tokens = line.split(" ").map { clean(it) }
            val sb = StringBuilder()
            for (t in tokens) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(t)
                prefixes.add(sb.toString())
            }
        }
    }

    private fun clean(s: String): String = s.replace("+", "").replace("#", "")

    /** Является ли ход номер [ply] (с нуля) последним в известной дебютной линии. */
    fun isBook(sans: List<String>, ply: Int): Boolean {
        if (ply < 0 || ply >= sans.size || ply >= 24) return false
        val sb = StringBuilder()
        for (i in 0..ply) {
            if (i > 0) sb.append(' ')
            sb.append(clean(sans[i]))
        }
        return prefixes.contains(sb.toString())
    }
}

class MoveReview(
    val cls: Int,
    val lossPct: Double,
    val bestMove: Move?,
    val bestSan: String?,
    val bestScore: Int,
    val playedScore: Int
)

class GameAnalysis(
    val reviews: List<MoveReview>,
    val evalsWhite: IntArray,
    val accuracyWhite: Double,
    val accuracyBlack: Double,
    val counts: Array<IntArray>
)

object Analyzer {

    /** Глубина анализа в полуходах (+ поиск покоя). */
    var depth = 4

    private val PIECE_VALUE = intArrayOf(0, 1, 3, 3, 5, 9, 0)

    /** Шанс на победу (0..100) по оценке в сотых долях пешки. */
    fun winPct(cp: Int): Double {
        val c = cp.coerceIn(-2000, 2000)
        return 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * c)) - 1.0)
    }

    /** Точность одного хода (0..100) по потере шансов в процентных пунктах. */
    fun accuracy(lossPct: Double): Double {
        val v = 103.1668 * exp(-0.04354 * lossPct) - 3.1669
        return v.coerceIn(0.0, 100.0)
    }

    private fun isSacrifice(pre: Position, m: Move): Boolean {
        val moved = abs(pre.board[m.from])
        if (moved < 2 || moved > 5) return false
        val pieceValue = PIECE_VALUE[moved]
        if (pieceValue < 3) return false
        val captured = abs(pre.board[m.to])
        val capturedValue = if (captured in 1..6) PIECE_VALUE[captured] else 0
        val moverWhite = pre.board[m.from] > 0
        val after = pre.copy()
        after.make(m)
        val attacked = after.isAttacked(m.to, !moverWhite)
        if (!attacked) return false
        val defended = after.isAttacked(m.to, moverWhite)
        val net = pieceValue - capturedValue
        return (!defended && net >= 3) || (pieceValue >= 5 && net >= 4)
    }

    /**
     * Оценка одного хода. [pre] — позиция до хода, [sans] — записи всех ходов партии,
     * [ply] — номер этого хода, [prevLossPct] — потеря шансов соперником на прошлом ходу.
     */
    fun reviewMove(
        pre: Position,
        m: Move,
        sans: List<String>,
        ply: Int,
        prevLossPct: Double
    ): MoveReview? {
        val info = Engine.rootInfo(pre, depth, m) ?: return null

        val wpBest = winPct(info.bestScore)
        val wpPlayed = winPct(info.playedScore)
        val loss = max(0.0, wpBest - wpPlayed)
        val isBest = loss < 0.5 || Engine.sameMove(m, info.best)
        val book = Book.isBook(sans, ply)

        val cls: Int
        if (book && loss <= 10.0) {
            cls = Cls.BOOK
        } else if (isBest) {
            val second = info.secondScore
            val brilliant = isSacrifice(pre, m) && wpPlayed >= 40.0 && wpBest < 97.0
            val great = second != null && info.moveCount >= 3 &&
                wpBest - winPct(second) >= 15.0 && wpBest < 90.0 && wpBest > 10.0
            cls = if (brilliant) Cls.BRILLIANT else if (great) Cls.GREAT else Cls.BEST
        } else if (loss <= 2.0) {
            cls = Cls.EXCELLENT
        } else if (loss <= 5.0) {
            cls = Cls.GOOD
        } else if (loss <= 10.0) {
            cls = Cls.INACCURACY
        } else if (prevLossPct >= 12.0 && wpBest >= 65.0) {
            cls = Cls.MISS
        } else if (loss <= 20.0) {
            cls = Cls.MISTAKE
        } else {
            cls = Cls.BLUNDER
        }

        val bestSan = if (Engine.sameMove(m, info.best)) null else pre.san(info.best)
        return MoveReview(cls, loss, info.best, bestSan, info.bestScore, info.playedScore)
    }

    fun analyzeGame(
        game: Game,
        onProgress: (Int, Int) -> Unit,
        isCancelled: () -> Boolean
    ): GameAnalysis? {
        val n = game.moves.size
        if (n == 0) return null
        val positions = ArrayList<Position>(game.history)
        positions.add(game.pos)

        val reviews = ArrayList<MoveReview>()
        val evals = IntArray(n + 1)
        val counts = arrayOf(IntArray(Cls.COUNT), IntArray(Cls.COUNT))
        var accWhite = 0.0
        var accBlack = 0.0
        var cntWhite = 0
        var cntBlack = 0
        var prevLoss = 0.0

        for (i in 0 until n) {
            if (isCancelled()) return null
            onProgress(i, n)
            val pre = positions[i]
            val r = reviewMove(pre, game.moves[i], game.sans, i, prevLoss) ?: return null
            reviews.add(r)
            prevLoss = r.lossPct

            val whiteMoved = pre.whiteToMove
            val sign = if (whiteMoved) 1 else -1
            evals[i + 1] = (sign * r.playedScore).coerceIn(-1000, 1000)

            val acc = accuracy(r.lossPct)
            if (whiteMoved) {
                accWhite += acc
                cntWhite++
                counts[0][r.cls]++
            } else {
                accBlack += acc
                cntBlack++
                counts[1][r.cls]++
            }
        }
        onProgress(n, n)
        return GameAnalysis(
            reviews,
            evals,
            if (cntWhite > 0) accWhite / cntWhite else 100.0,
            if (cntBlack > 0) accBlack / cntBlack else 100.0,
            counts
        )
    }
}
