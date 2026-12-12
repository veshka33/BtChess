package com.example.btchess

import kotlin.math.abs

class Move(
    val from: Int,
    val to: Int,
    val promo: Int = 0
)

/**
 * Коды фигур: 1=пешка, 2=конь, 3=слон, 4=ладья, 5=ферзь, 6=король.
 * Белые положительные, чёрные отрицательные.
 * Индекс клетки = строка * 8 + столбец, строка 0 — верх доски (8-я горизонталь).
 */
class Position {

    val board = IntArray(64)
    var whiteToMove = true
    var wK = true
    var wQ = true
    var bK = true
    var bQ = true
    var ep = -1
    var halfmove = 0

    init {
        reset()
    }

    fun reset() {
        val back = intArrayOf(4, 2, 3, 5, 6, 3, 2, 4)
        for (c in 0..7) {
            board[c] = -back[c]
            board[8 + c] = -1
            for (r in 2..5) {
                board[r * 8 + c] = 0
            }
            board[48 + c] = 1
            board[56 + c] = back[c]
        }
        whiteToMove = true
        wK = true
        wQ = true
        bK = true
        bQ = true
        ep = -1
        halfmove = 0
    }

    fun copy(): Position {
        val p = Position()
        for (i in 0..63) {
            p.board[i] = board[i]
        }
        p.whiteToMove = whiteToMove
        p.wK = wK
        p.wQ = wQ
        p.bK = bK
        p.bQ = bQ
        p.ep = ep
        p.halfmove = halfmove
        return p
    }

    /** Ключ позиции для проверки троекратного повторения. */
    fun key(): String {
        val sb = StringBuilder(80)
        for (v in board) {
            sb.append((70 + v).toChar())
        }
        sb.append(if (whiteToMove) 'w' else 'b')
        sb.append(if (wK) '1' else '0')
        sb.append(if (wQ) '1' else '0')
        sb.append(if (bK) '1' else '0')
        sb.append(if (bQ) '1' else '0')
        return sb.toString()
    }

    fun kingSquare(white: Boolean): Int {
        val king = if (white) 6 else -6
        for (i in 0..63) {
            if (board[i] == king) {
                return i
            }
        }
        return -1
    }

    fun isAttacked(sq: Int, byWhite: Boolean): Boolean {
        val r = sq / 8
        val c = sq % 8
        val s = if (byWhite) 1 else -1

        // пешки
        val pr = if (byWhite) r + 1 else r - 1
        for (dc in intArrayOf(-1, 1)) {
            val pc = c + dc
            if (pr in 0..7 && pc in 0..7 && board[pr * 8 + pc] == s) {
                return true
            }
        }

        // кони
        for (d in KNIGHT) {
            val nr = r + d[0]
            val nc = c + d[1]
            if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == s * 2) {
                return true
            }
        }

        // король
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0..7 && nc in 0..7 && board[nr * 8 + nc] == s * 6) {
                    return true
                }
            }
        }

        // слоны, ладьи, ферзи
        for (i in 0..7) {
            val d = DIRS[i]
            var nr = r + d[0]
            var nc = c + d[1]
            while (nr in 0..7 && nc in 0..7) {
                val t = board[nr * 8 + nc]
                if (t != 0) {
                    if (t * s > 0) {
                        val a = abs(t)
                        if (a == 5) return true
                        if (i < 4 && a == 4) return true
                        if (i >= 4 && a == 3) return true
                    }
                    break
                }
                nr += d[0]
                nc += d[1]
            }
        }
        return false
    }

    fun inCheck(white: Boolean): Boolean {
        val k = kingSquare(white)
        return k >= 0 && isAttacked(k, !white)
    }

    private fun addPawnMove(list: MutableList<Move>, from: Int, to: Int, lastRow: Int) {
        if (to / 8 == lastRow) {
            for (promo in intArrayOf(5, 4, 3, 2)) {
                list.add(Move(from, to, promo))
            }
        } else {
            list.add(Move(from, to, 0))
        }
    }

    private fun pseudoMoves(white: Boolean): List<Move> {
        val moves = ArrayList<Move>()
        val s = if (white) 1 else -1

        for (sq in 0..63) {
            val p = board[sq]
            if (p * s <= 0) continue
            val r = sq / 8
            val c = sq % 8
            val a = abs(p)

            when (a) {
                1 -> {
                    val dir = -s
                    val startRow = if (white) 6 else 1
                    val lastRow = if (white) 0 else 7
                    val nr = r + dir
                    if (nr in 0..7) {
                        if (board[nr * 8 + c] == 0) {
                            addPawnMove(moves, sq, nr * 8 + c, lastRow)
                            val r2 = r + 2 * dir
                            if (r == startRow && board[r2 * 8 + c] == 0) {
                                moves.add(Move(sq, r2 * 8 + c))
                            }
                        }
                        for (dc in intArrayOf(-1, 1)) {
                            val nc = c + dc
                            if (nc in 0..7) {
                                val to = nr * 8 + nc
                                val t = board[to]
                                if (t * s < 0 || to == ep) {
                                    addPawnMove(moves, sq, to, lastRow)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    for (d in KNIGHT) {
                        val nr = r + d[0]
                        val nc = c + d[1]
                        if (nr in 0..7 && nc in 0..7) {
                            val t = board[nr * 8 + nc]
                            if (t * s <= 0) {
                                moves.add(Move(sq, nr * 8 + nc))
                            }
                        }
                    }
                }

                3, 4, 5 -> {
                    val first = if (a == 3) 4 else 0
                    val last = if (a == 4) 3 else 7
                    for (i in first..last) {
                        val d = DIRS[i]
                        var nr = r + d[0]
                        var nc = c + d[1]
                        while (nr in 0..7 && nc in 0..7) {
                            val t = board[nr * 8 + nc]
                            if (t * s > 0) break
                            moves.add(Move(sq, nr * 8 + nc))
                            if (t != 0) break
                            nr += d[0]
                            nc += d[1]
                        }
                    }
                }

                6 -> {
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            if (dr == 0 && dc == 0) continue
                            val nr = r + dr
                            val nc = c + dc
                            if (nr in 0..7 && nc in 0..7) {
                                val t = board[nr * 8 + nc]
                                if (t * s <= 0) {
                                    moves.add(Move(sq, nr * 8 + nc))
                                }
                            }
                        }
                    }
                    if (white && sq == 60) {
                        if (wK && board[61] == 0 && board[62] == 0 && board[63] == 4 &&
                            !isAttacked(60, false) && !isAttacked(61, false) && !isAttacked(62, false)
                        ) {
                            moves.add(Move(60, 62))
                        }
                        if (wQ && board[59] == 0 && board[58] == 0 && board[57] == 0 && board[56] == 4 &&
                            !isAttacked(60, false) && !isAttacked(59, false) && !isAttacked(58, false)
                        ) {
                            moves.add(Move(60, 58))
                        }
                    }
                    if (!white && sq == 4) {
                        if (bK && board[5] == 0 && board[6] == 0 && board[7] == -4 &&
                            !isAttacked(4, true) && !isAttacked(5, true) && !isAttacked(6, true)
                        ) {
                            moves.add(Move(4, 6))
                        }
                        if (bQ && board[3] == 0 && board[2] == 0 && board[1] == 0 && board[0] == -4 &&
                            !isAttacked(4, true) && !isAttacked(3, true) && !isAttacked(2, true)
                        ) {
                            moves.add(Move(4, 2))
                        }
                    }
                }
            }
        }
        return moves
    }

    /** Только взятия (и превращения в ферзя) — для поиска покоя в движке. */
    fun legalCaptures(): List<Move> {
        val white = whiteToMove
        val result = ArrayList<Move>()
        for (m in pseudoMoves(white)) {
            val isCapture = board[m.to] != 0 ||
                (abs(board[m.from]) == 1 && m.to == ep) ||
                m.promo == 5
            if (!isCapture) continue
            val p = copy()
            p.make(m)
            if (!p.inCheck(white)) {
                result.add(m)
            }
        }
        return result
    }

    fun legalMoves(): List<Move> {
        val white = whiteToMove
        val result = ArrayList<Move>()
        for (m in pseudoMoves(white)) {
            val p = copy()
            p.make(m)
            if (!p.inCheck(white)) {
                result.add(m)
            }
        }
        return result
    }

    fun make(m: Move) {
        val piece = board[m.from]
        val a = abs(piece)
        val white = piece > 0
        val wasCapture = board[m.to] != 0 || (a == 1 && m.to == ep)

        board[m.to] = if (m.promo != 0) {
            if (white) m.promo else -m.promo
        } else {
            piece
        }
        board[m.from] = 0

        // взятие на проходе
        if (a == 1 && m.to == ep) {
            board[m.to + (if (white) 8 else -8)] = 0
        }

        // рокировка: двигаем ладью
        if (a == 6 && abs(m.to - m.from) == 2) {
            if (m.to > m.from) {
                board[m.from + 1] = board[m.from + 3]
                board[m.from + 3] = 0
            } else {
                board[m.from - 1] = board[m.from - 4]
                board[m.from - 4] = 0
            }
        }

        ep = if (a == 1 && abs(m.to - m.from) == 16) (m.from + m.to) / 2 else -1

        if (a == 1 || wasCapture) {
            halfmove = 0
        } else {
            halfmove++
        }

        if (a == 6) {
            if (white) {
                wK = false
                wQ = false
            } else {
                bK = false
                bQ = false
            }
        }
        if (m.from == 63 || m.to == 63) wK = false
        if (m.from == 56 || m.to == 56) wQ = false
        if (m.from == 7 || m.to == 7) bK = false
        if (m.from == 0 || m.to == 0) bQ = false

        whiteToMove = !whiteToMove
    }

    /** Запись хода в алгебраической нотации. Вызывать ДО make(). */
    fun san(m: Move): String {
        val p = board[m.from]
        val a = abs(p)
        var s: String

        if (a == 6 && abs(m.to - m.from) == 2) {
            s = if (m.to > m.from) "O-O" else "O-O-O"
        } else {
            val capture = board[m.to] != 0 || (a == 1 && m.to == ep)
            val sb = StringBuilder()
            if (a == 1) {
                if (capture) {
                    sb.append('a' + m.from % 8)
                    sb.append('x')
                }
            } else {
                sb.append("?PNBRQK"[a])
                var ambiguous = false
                var sameFile = false
                var sameRank = false
                for (o in legalMoves()) {
                    if (o.to == m.to && o.from != m.from && board[o.from] == p) {
                        ambiguous = true
                        if (o.from % 8 == m.from % 8) sameFile = true
                        if (o.from / 8 == m.from / 8) sameRank = true
                    }
                }
                if (ambiguous) {
                    if (!sameFile) {
                        sb.append('a' + m.from % 8)
                    } else if (!sameRank) {
                        sb.append('8' - m.from / 8)
                    } else {
                        sb.append('a' + m.from % 8)
                        sb.append('8' - m.from / 8)
                    }
                }
                if (capture) sb.append('x')
            }
            sb.append('a' + m.to % 8)
            sb.append('8' - m.to / 8)
            if (m.promo != 0) {
                sb.append('=')
                sb.append("?PNBRQ"[m.promo])
            }
            s = sb.toString()
        }

        val c = copy()
        c.make(m)
        if (c.inCheck(c.whiteToMove)) {
            s += if (c.legalMoves().isEmpty()) "#" else "+"
        }
        return s
    }

    fun insufficientMaterial(): Boolean {
        var minors = 0
        var knights = 0
        var bishopColors = 0
        for (sq in 0..63) {
            val a = abs(board[sq])
            when (a) {
                1, 4, 5 -> return false
                2 -> {
                    knights++
                    minors++
                }
                3 -> {
                    minors++
                    bishopColors = bishopColors or (1 shl ((sq / 8 + sq % 8) % 2))
                }
            }
        }
        if (minors <= 1) return true
        if (knights == 0 && bishopColors != 3) return true
        return false
    }

    companion object {
        val KNIGHT = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1),
            intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2),
            intArrayOf(2, -1), intArrayOf(2, 1)
        )

        // первые 4 — прямые (ладья), последние 4 — диагонали (слон)
        val DIRS = arrayOf(
            intArrayOf(-1, 0), intArrayOf(1, 0),
            intArrayOf(0, -1), intArrayOf(0, 1),
            intArrayOf(-1, -1), intArrayOf(-1, 1),
            intArrayOf(1, -1), intArrayOf(1, 1)
        )
    }
}
