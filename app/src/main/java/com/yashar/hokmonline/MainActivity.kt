
package com.yashar.hokmonline

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.random.Random

class MainActivity : Activity() {

    data class Card(val suit: String, val rank: Int) {
        fun label() = when (rank) {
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
    private val deck = mutableListOf<Card>()
    private val trick = mutableListOf<Pair<Int, Card>>()
    private val handler = Handler(Looper.getMainLooper())

    private var trump = "♥"
    private var turn = 0
    private var leadSuit = ""
    private var teamUs = 0
    private var teamThem = 0
    private var gameOver = false
    private var dealing = false
    private var message = "در حال آماده‌سازی بازی..."

    private lateinit var board: GameBoard

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.decorView.systemUiVisibility = 0
        window.statusBarColor = Color.rgb(5, 49, 35)
        window.navigationBarColor = Color.rgb(5, 49, 35)

        board = GameBoard()
        setContentView(board)
        startGame()
    }

    private fun startGame() {
        handler.removeCallbacksAndMessages(null)

        hands.forEach { it.clear() }
        trick.clear()
        deck.clear()

        teamUs = 0
        teamThem = 0
        turn = 0
        gameOver = false
        dealing = true
        leadSuit = ""
        message = "ابتدا ۵ کارت دریافت می‌کنید"

        deck.addAll(
            suits.flatMap { suit ->
                (2..14).map { rank -> Card(suit, rank) }
            }.shuffled()
        )

        repeat(5) {
            for (player in 0..3) {
                hands[player].add(deck.removeAt(0))
            }
        }

        sortHands()
        board.invalidate()

        board.post {
            chooseTrump()
        }
    }

    private fun sortHands() {
        hands.forEach { hand ->
            hand.sortWith(
                compareBy<Card> { suits.indexOf(it.suit) }
                    .thenBy { it.rank }
            )
        }
    }

    private fun chooseTrump() {
        val options = arrayOf(
            "دل  ♥",
            "خشت  ♦",
            "پیک  ♠",
            "گشنیز  ♣"
        )

        AlertDialog.Builder(this)
            .setTitle("۵ کارت اول شما")
            .setMessage("خال حکم را انتخاب کنید")
            .setItems(options) { _, which ->
                trump = suits[which]

                repeat(8) {
                    for (player in 0..3) {
                        if (deck.isNotEmpty()) {
                            hands[player].add(deck.removeAt(0))
                        }
                    }
                }

                sortHands()
                dealing = false
                turn = 0
                message = "حکم $trump انتخاب شد؛ بازی شروع شد"
                board.invalidate()
            }
            .setCancelable(false)
            .show()
    }

    private fun playCard(player: Int, card: Card) {
        if (gameOver || dealing || player != turn) return
        if (!hands[player].contains(card)) return

        if (
            trick.isNotEmpty() &&
            card.suit != leadSuit &&
            hands[player].any { it.suit == leadSuit }
        ) {
            message = "باید از خال شروع‌شده بازی کنی"
            board.invalidate()
            return
        }

        hands[player].remove(card)

        if (trick.isEmpty()) {
            leadSuit = card.suit
        }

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
            }, 1200)

            return
        }

        turn = (player + 1) % 4
        board.invalidate()
        nextTurn()
    }

    private fun nextTurn() {
        if (gameOver || dealing) return

        if (turn != 0) {
            message = "نوبت ${names[turn]} است"
            board.invalidate()

            handler.postDelayed({
                if (!gameOver && turn != 0) {
                    botPlay()
                }
            }, 850)
        } else {
            message = "نوبت شماست؛ یک کارت انتخاب کنید"
            board.invalidate()
        }
    }

    private fun botPlay() {
        if (gameOver || turn == 0) return

        val hand = hands[turn]
        if (hand.isEmpty()) return

        val legalCards = if (trick.isEmpty()) {
            hand
        } else {
            val matching = hand.filter { it.suit == leadSuit }
            if (matching.isNotEmpty()) matching else hand
        }

        val card = legalCards[Random.nextInt(legalCards.size)]
        playCard(turn, card)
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
            teamUs > teamThem -> "تبریک! تیم شما برنده شد"
            teamThem > teamUs -> "تیم ربات‌ها برنده شدند"
            else -> "بازی مساوی شد"
        }

        AlertDialog.Builder(this)
            .setTitle(result)
            .setMessage(
                "تیم شما: $teamUs دست\nتیم ربات‌ها: $teamThem دست"
            )
            .setPositiveButton("بازی دوباره") { _, _ ->
                startGame()
            }
            .setNegativeButton("خروج") { _, _ ->
                finish()
            }
            .show()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    inner class GameBoard : View(this) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val cardRects = mutableListOf<Pair<RectF, Card>>()
        private val density = resources.displayMetrics.density

        private val green = Color.rgb(9, 91, 57)
        private val darkGreen = Color.rgb(5, 49, 35)
        private val gold = Color.rgb(222, 181, 91)
        private val red = Color.rgb(196, 30, 48)
        private val black = Color.rgb(25, 30, 35)
        private val white = Color.WHITE

        private var cardWidth = 45f
        private var cardHeight = 67f

        private fun drawText(
            canvas: Canvas,
            value: String,
            x: Float,
            y: Float,
            size: Float,
            color: Int,
            center: Boolean = true,
            bold: Boolean = false
        ) {
            paint.color = color
            paint.textSize = size
            paint.textAlign =
                if (center) Paint.Align.CENTER else Paint.Align.LEFT
            paint.typeface = if (bold) {
                android.graphics.Typeface.DEFAULT_BOLD
            } else {
                android.graphics.Typeface.DEFAULT
            }
            canvas.drawText(value, x, y, paint)
        }

        private fun roundedRect(
            canvas: Canvas,
            rect: RectF,
            color: Int,
            radius: Float
        ) {
            paint.color = color
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            // تبدیل پیکسل گوشی به واحد واقعی dp
            canvas.save()
            canvas.scale(density, density)

            val w = width / density
            val h = height / density

            // کارت‌ها بر اساس عرض واقعی صفحه بزرگ می‌شوند
            cardWidth = minOf(48f, (w - 30f) / 7.3f)
            cardHeight = cardWidth * 1.48f

            canvas.drawColor(darkGreen)

            roundedRect(
                canvas,
                RectF(7f, 7f, w - 7f, h - 7f),
                gold,
                25f
            )

            roundedRect(
                canvas,
                RectF(11f, 11f, w - 11f, h - 11f),
                green,
                23f
            )

            paint.color = Color.rgb(105, 154, 105)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRoundRect(
                RectF(22f, 22f, w - 22f, h - 22f),
                20f, 20f, paint
            )
            paint.style = Paint.Style.FILL

            drawHeader(canvas, w)
            drawOpponents(canvas, w, h)
            drawCenter(canvas, w, h)
            drawScore(canvas, w, h)
            drawPlayerHand(canvas, w, h)

            canvas.restore()
        }

        private fun drawHeader(canvas: Canvas, w: Float) {
            drawText(
                canvas, "حکم آنلاین",
                w / 2, 44f, 25f, gold, bold = true
            )

            drawText(
                canvas, "خال حکم: $trump",
                w / 2, 72f, 17f, white, bold = true
            )
        }

        private fun drawOpponents(
            canvas: Canvas,
            w: Float,
            h: Float
        ) {
            drawPlayerName(
                canvas, "ربات ۱",
                w / 2, 104f, hands[1].size
            )

            drawPlayerName(
                canvas, "هم‌تیمی",
                48f, h * 0.44f, hands[2].size
            )

            drawPlayerName(
                canvas, "ربات ۲",
                w - 48f, h * 0.44f, hands[3].size
            )

            drawBack(canvas, w / 2 - 15f, 116f)
            drawBack(canvas, 20f, h * 0.44f + 12f)
            drawBack(canvas, w - 60f, h * 0.44f + 12f)
        }

        private fun drawPlayerName(
            canvas: Canvas,
            name: String,
            x: Float,
            y: Float,
            count: Int
        ) {
            drawText(canvas, name, x, y, 15f, white, bold = true)
            drawText(
                canvas, "$count کارت",
                x, y + 18f, 11f, Color.LTGRAY
            )
        }

        private fun drawBack(
            canvas: Canvas,
            x: Float,
            y: Float
        ) {
            val rect = RectF(
                x, y,
                x + 30f, y + 43f
            )

            roundedRect(canvas, rect, Color.rgb(25, 54, 135), 5f)

            paint.color = gold
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.3f

            canvas.drawRoundRect(
                RectF(x + 3f, y + 3f, x + 27f, y + 40f),
                4f, 4f, paint
            )

            paint.style = Paint.Style.FILL
            drawText(canvas, "✦", x + 15f, y + 27f, 17f, white)
        }

        private fun drawCenter(
            canvas: Canvas,
            w: Float,
            h: Float
        ) {
            val cx = w / 2f
            val cy = h * 0.43f

            paint.color = Color.rgb(75, 145, 105)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            canvas.drawCircle(cx, cy, 72f, paint)
            paint.style = Paint.Style.FILL

            trick.forEach { (player, card) ->
                val (x, y) = when (player) {
                    0 -> cx to (cy + 42f)
                    1 -> cx to (cy - 42f)
                    2 -> (cx - 48f) to cy
                    else -> (cx + 48f) to cy
                }

                drawCard(
                    canvas,
                    x - cardWidth / 2,
                    y - cardHeight / 2,
                    card,
                    false
                )
            }
        }

        private fun drawScore(
            canvas: Canvas,
            w: Float,
            h: Float
        ) {
            val y = h - (cardHeight * 2f) - 78f

            drawText(
                canvas,
                "شما و هم‌تیمی: $teamUs",
                w / 2, y, 14f, white, bold = true
            )

            drawText(
                canvas,
                "ربات‌ها: $teamThem",
                w / 2, y + 20f, 13f, gold
            )

            drawText(
                canvas,
                message,
                w / 2, y + 42f, 12f, Color.YELLOW
            )
        }

        private fun drawPlayerHand(
            canvas: Canvas,
            w: Float,
            h: Float
        ) {
            val hand = hands[0]
            cardRects.clear()

            if (hand.isEmpty()) return

            val gap = 3f
            val rowCount = 7
            val totalWidth =
                rowCount * cardWidth + (rowCount - 1) * gap

            val startX = (w - totalWidth) / 2f

            // فاصله امن از پایین صفحه و نوار دکمه‌های گوشی
            val bottom = h - 18f
            val rowGap = 7f
            val y2 = bottom - cardHeight
            val y1 = y2 - cardHeight - rowGap

            hand.forEachIndexed { index, card ->
                val row = index / rowCount
                val col = index % rowCount

                val x = startX + col * (cardWidth + gap)
                val y = if (row == 0) y1 else y2

                val rect = drawCard(canvas, x, y, card, true)
                cardRects.add(rect to card)
            }
        }

        private fun drawCard(
            canvas: Canvas,
            x: Float,
            y: Float,
            card: Card,
            addShadow: Boolean
        ): RectF {
            val rect = RectF(
                x, y,
                x + cardWidth,
                y + cardHeight
            )

            if (addShadow) {
                paint.color = Color.argb(80, 0, 0, 0)
                canvas.drawRoundRect(
                    RectF(
                        x + 2f, y + 3f,
                        x + cardWidth + 2f,
                        y + cardHeight + 3f
                    ),
                    6f, 6f, paint
                )
            }

            roundedRect(canvas, rect, white, 6f)

            paint.color = Color.rgb(220, 220, 220)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.8f

            canvas.drawRoundRect(
                RectF(
                    x + 2f, y + 2f,
                    x + cardWidth - 2f,
                    y + cardHeight - 2f
                ),
                5f, 5f, paint
            )

            paint.style = Paint.Style.FILL

            val suitColor =
                if (card.suit == "♥" || card.suit == "♦") red
                else black

            drawText(
                canvas,
                card.label(),
                x + 10f,
                y + 19f,
                16f,
                suitColor,
                bold = true
            )

            drawText(
                canvas,
                card.suit,
                x + cardWidth / 2,
                y + cardHeight * 0.68f,
                27f,
                suitColor,
                bold = true
            )

            return rect
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_UP) {
                if (turn == 0 && !gameOver && !dealing) {
                    // مختصات لمس هم به dp تبدیل می‌شوند
                    val touchX = event.x / density
                    val touchY = event.y / density

                    for ((rect, card) in cardRects) {
                        if (rect.contains(touchX, touchY)) {
                            playCard(0, card)
                            return true
                        }
                    }
                }
            }

            return true
        }
    }
}
