
package com.yashar.hokmonline

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.random.Random

class MainActivity : Activity() {

    data class Card(val suit: String, val rank: Int) {
        fun label(): String = when (rank) {
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            14 -> "A"
            else -> rank.toString()
        }
    }

    private val suits = listOf("♥", "♦", "♠", "♣")
    private val names = listOf("شما", "ربات ۱", "هم‌تیمی", "ربات ۲")
    private val hands = Array(4) { mutableListOf<Card>() }
    private val trick = mutableListOf<Pair<Int, Card>>()
    private val handler = Handler(Looper.getMainLooper())

    private var trump = "♥"
    private var turn = 0
    private var leadSuit = ""
    private var teamUs = 0
    private var teamThem = 0
    private var gameOver = false
    private var message = "خال حکم را انتخاب کنید"

    private lateinit var board: GameBoard

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        board = GameBoard()
        setContentView(board)
        startGame()
    }

    private fun startGame() {
        hands.forEach { it.clear() }
        trick.clear()
        teamUs = 0
        teamThem = 0
        turn = 0
        gameOver = false

        val deck = suits.flatMap { s ->
            (2..14).map { r -> Card(s, r) }
        }.shuffled()

        deck.forEachIndexed { index, card ->
            hands[index % 4].add(card)
        }

        hands.forEach {
            it.sortWith(compareBy<Card> { suits.indexOf(it.suit) }.thenBy { it.rank })
        }

        chooseTrump()
    }

    private fun chooseTrump() {
        val options = arrayOf("دل ♥", "خشت ♦", "پیک ♠", "گشنیز ♣")
        AlertDialog.Builder(this)
            .setTitle("انتخاب خال حکم")
            .setItems(options) { _, which ->
                trump = suits[which]
                message = "حکم $trump است"
                board.invalidate()
            }
            .setCancelable(false)
            .show()
    }

    private fun playCard(player: Int, card: Card) {
        if (gameOver || player != turn) return
        if (!hands[player].contains(card)) return

        if (trick.isNotEmpty() && card.suit != leadSuit &&
            hands[player].any { it.suit == leadSuit }) {
            message = "باید از خال شروع‌شده بازی کنی"
            board.invalidate()
            return
        }

        hands[player].remove(card)
        if (trick.isEmpty()) leadSuit = card.suit
        trick.add(player to card)
        message = "${names[player]} کارت بازی کرد"

        if (trick.size == 4) {
            val winner = findWinner()
            if (winner == 0 || winner == 2) {
                teamUs++
            } else {
                teamThem++
            }

            message = "${names[winner]} برنده این دست شد"
            board.invalidate()

            handler.postDelayed({
                trick.clear()

                if (hands.all { it.isEmpty() }) {
                    finishGame()
                } else {
                    turn = winner
                    nextTurn()
                }
                board.invalidate()
            }, 1100)

            return
        }

        turn = (player + 1) % 4
        board.invalidate()
        nextTurn()
    }

    private fun nextTurn() {
        if (gameOver) return

        if (turn != 0) {
            handler.postDelayed({
                if (!gameOver && turn != 0) botPlay()
            }, 750)
        } else {
            message = "نوبت شماست؛ یک کارت انتخاب کن"
            board.invalidate()
        }
    }

    private fun botPlay() {
        val hand = hands[turn]
        if (hand.isEmpty()) return

        val legal = if (trick.isEmpty()) {
            hand
        } else {
            val matching = hand.filter { it.suit == leadSuit }
            if (matching.isNotEmpty()) matching else hand
        }

        playCard(turn, legal[Random.nextInt(legal.size)])
    }

    private fun findWinner(): Int {
        val trumpCards = trick.filter { it.second.suit == trump }
        val candidates = if (trumpCards.isNotEmpty()) {
            trumpCards
        } else {
            trick.filter { it.second.suit == leadSuit }
        }
        return candidates.maxBy { it.second.rank }.first
    }

    private fun finishGame() {
        gameOver = true
        val result = when {
            teamUs > teamThem -> "تیم شما برنده شد!"
            teamThem > teamUs -> "تیم ربات‌ها برنده شدند!"
            else -> "بازی مساوی شد!"
        }

        AlertDialog.Builder(this)
            .setTitle(result)
            .setMessage("تیم شما: $teamUs\nتیم ربات‌ها: $teamThem")
            .setPositiveButton("بازی دوباره") { _, _ -> startGame() }
            .setNegativeButton("خروج", null)
            .show()
    }

    inner class GameBoard : View(this) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cardRects = mutableListOf<Pair<RectF, Card>>()
        private val cardWidth = 68f
        private val cardHeight = 98f

        private fun text(
            canvas: Canvas, value: String, x: Float, y: Float,
            size: Float, color: Int, center: Boolean = true
        ) {
            paint.color = color
            paint.textSize = size
            paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
            canvas.drawText(value, x, y, paint)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()

            canvas.drawColor(Color.rgb(12, 35, 29))

            paint.color = Color.rgb(17, 112, 75)
            canvas.drawRoundRect(
                RectF(12f, 90f, w - 12f, h - 120f),
                55f, 55f, paint
            )

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.rgb(80, 175, 125)
            canvas.drawRoundRect(
                RectF(25f, 103f, w - 25f, h - 133f),
                45f, 45f, paint
            )
            paint.style = Paint.Style.FILL

            text(canvas, "حکم آنلاین", w / 2, 45f, 28f, Color.WHITE)
            text(canvas, "حکم: $trump", w / 2, 76f, 18f, Color.YELLOW)

            text(canvas, "ربات ۱", w / 2, 125f, 17f, Color.WHITE)
            text(canvas, "${hands[1].size} کارت", w / 2, 147f, 13f, Color.LTGRAY)
            drawBack(canvas, w / 2 - 20f, 155f)

            text(canvas, "ربات ۲", w - 48f, h / 2, 17f, Color.WHITE)
            text(canvas, "${hands[3].size} کارت", w - 48f, h / 2 + 22f, 13f, Color.LTGRAY)
            drawBack(canvas, w - 65f, h / 2 + 35f)

            text(canvas, "هم‌تیمی", 48f, h / 2, 17f, Color.WHITE)
            text(canvas, "${hands[2].size} کارت", 48f, h / 2 + 22f, 13f, Color.LTGRAY)
            drawBack(canvas, 28f, h / 2 + 35f)

            text(
                canvas, "تیم شما: $teamUs     تیم ربات‌ها: $teamThem",
                w / 2, h - 108f, 16f, Color.WHITE
            )

            drawTrick(canvas, w, h)

            text(canvas, message, w / 2, h - 83f, 14f, Color.YELLOW)

            cardRects.clear()
            drawPlayerCards(canvas, w, h)
        }

        private fun drawBack(canvas: Canvas, x: Float, y: Float) {
            paint.color = Color.rgb(30, 65, 155)
            canvas.drawRoundRect(
                RectF(x, y, x + 40f, y + 58f), 6f, 6f, paint
            )
            paint.color = Color.WHITE
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRoundRect(
                RectF(x + 4f, y + 4f, x + 36f, y + 54f), 4f, 4f, paint
            )
            paint.style = Paint.Style.FILL
            text(canvas, "✦", x + 20f, y + 35f, 20f, Color.WHITE)
        }

        private fun drawCard(canvas: Canvas, x: Float, y: Float, card: Card): RectF {
            val rect = RectF(x, y, x + cardWidth, y + cardHeight)
            paint.color = Color.WHITE
            canvas.drawRoundRect(rect, 8f, 8f, paint)

            val color = if (card.suit == "♥" || card.suit == "♦") {
                Color.rgb(205, 25, 45)
            } else {
                Color.rgb(25, 25, 30)
            }

            text(canvas, card.label(), x + 13f, y + 23f, 17f, color)
            text(canvas, card.suit, x + cardWidth / 2, y + 64f, 32f, color)
            text(canvas, card.suit, x + cardWidth - 13f, y + cardHeight - 8f, 16f, color)
            return rect
        }

        private fun drawPlayerCards(canvas: Canvas, w: Float, h: Float) {
            val hand = hands[0]
            if (hand.isEmpty()) return

            val available = w - 12f
            val step = minOf(available / hand.size, 43f)
            val total = step * (hand.size - 1) + cardWidth
            val start = (w - total) / 2f
            val y = h - cardHeight - 12f

            hand.forEachIndexed { index, card ->
                val x = start + index * step
                val rect = drawCard(canvas, x, y, card)
                cardRects.add(rect to card)
            }
        }

        private fun drawTrick(canvas: Canvas, w: Float, h: Float) {
            val cx = w / 2
            val cy = h / 2

            trick.forEach { (player, card) ->
                val (x, y) = when (player) {
                    0 -> cx to (cy + 18f)
                    1 -> cx to (cy - 105f)
                    2 -> (cx - 82f) to (cy - 42f)
                    else -> (cx + 82f) to (cy - 42f)
                }
                drawCard(canvas, x - cardWidth / 2, y - cardHeight / 2, card)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_UP && turn == 0 && !gameOver) {
                for ((rect, card) in cardRects) {
                    if (rect.contains(event.x, event.y)) {
                        playCard(0, card)
                        return true
                    }
                }
            }
            return true
        }
    }
}
