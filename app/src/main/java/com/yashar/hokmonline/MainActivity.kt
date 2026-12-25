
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
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.random.Random

class MainActivity : Activity() {

    data class Card(val suit: String, val rank: Int) {
        fun value(): String = when (rank) {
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
    private val revealed = mutableListOf<Pair<Int, Card>>()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var board: GameBoard

    private var phase = "drawing"
    private var dealerIndex = 0
    private var trump = "♥"
    private var turn = 0
    private var leadSuit = ""
    private var teamUs = 0
    private var teamThem = 0
    private var message = "در حال تعیین حاکم..."
    private var gameOver = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.rgb(5, 49, 35)
        window.navigationBarColor = Color.rgb(5, 49, 35)

        enterFullScreen()

        board = GameBoard()
        setContentView(board)

        startHakemDraw()
    }

    private fun enterFullScreen() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterFullScreen()
    }

    private fun newDeck(): MutableList<Card> {
        return suits.flatMap { suit ->
            (2..14).map { rank -> Card(suit, rank) }
        }.shuffled().toMutableList()
    }

    // مرحله اول: پخش کارت رو‌باز برای تعیین حاکم
    private fun startHakemDraw() {
        handler.removeCallbacksAndMessages(null)

        hands.forEach { it.clear() }
        trick.clear()
        revealed.clear()

        teamUs = 0
        teamThem = 0
        gameOver = false
        phase = "drawing"
        dealerIndex = 0
        message = "کارت‌ها برای تعیین حاکم پخش می‌شوند"

        deck.clear()
        deck.addAll(newDeck())

        board.invalidate()
        dealFaceUpCard()
    }

    private fun dealFaceUpCard() {
        if (phase != "drawing") return

        if (deck.isEmpty()) {
            deck.addAll(newDeck())
        }

        val card = deck.removeAt(0)
        val player = dealerIndex

        revealed.add(player to card)
        message = "${names[player]} کارت ${card.value()} ${card.suit} آورد"

        board.invalidate()

        if (card.rank == 14) {
            dealerIndex = player
            phase = "hakemFound"
            message = "آس آمد! ${names[player]} حاکم شد"

            board.invalidate()

            handler.postDelayed({
                prepareMainDeal()
            }, 1800)

            return
        }

        dealerIndex = (dealerIndex + 1) % 4

        handler.postDelayed({
            dealFaceUpCard()
        }, 650)
    }

    // کارت‌های قرعه‌کشی وارد دست اصلی نمی‌شوند
    private fun prepareMainDeal() {
        hands.forEach { it.clear() }
        trick.clear()
        revealed.clear()

        deck.clear()
        deck.addAll(newDeck())

        repeat(5) {
            for (player in 0..3) {
                hands[player].add(deck.removeAt(0))
            }
        }

        sortHands()

        phase = "chooseTrump"
        message = if (dealerIndex == 0) {
            "شما حاکم هستید؛ خال حکم را انتخاب کنین"
        } else {
            "${names[dealerIndex]} حاکم شد"
        }

        board.invalidate()

        if (dealerIndex != 0) {
            handler.postDelayed({
                chooseBotTrump()
            }, 1500)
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

    private fun chooseBotTrump() {
        if (phase != "chooseTrump" || dealerIndex == 0) return

        val counts = suits.map { suit ->
            suit to hands[dealerIndex].count { it.suit == suit }
        }

        trump = counts.maxBy { it.second }.first
        finishTrumpSelection()
    }

    private fun showTrumpDialog() {
        if (phase != "chooseTrump" || dealerIndex != 0) return

        val options = arrayOf(
            "دل  ♥",
            "خشت  ♦",
            "پیک  ♠",
            "گشنیز  ♣"
        )

        AlertDialog.Builder(this)
            .setTitle("حکم رو انتخاب کنین")
            .setItems(options) { _, which ->
                if (phase == "chooseTrump") {
                    trump = suits[which]
                    finishTrumpSelection()
                }
            }
            .setCancelable(false)
            .show()
    }

    private fun finishTrumpSelection() {
        if (phase != "chooseTrump") return

        // پخش هشت کارت باقی‌مانده
        repeat(8) {
            for (player in 0..3) {
                if (deck.isNotEmpty()) {
                    hands[player].add(deck.removeAt(0))
                }
            }
        }

        sortHands()

        phase = "playing"
        turn = dealerIndex
        leadSuit = ""
        message = "حکم $trump است؛ بازی شروع شد"

        board.invalidate()
        nextTurn()
    }

    private fun playCard(player: Int, card: Card) {
        if (phase != "playing" || gameOver) return
        if (player != turn || !hands[player].contains(card)) return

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

        if (trick.isEmpty()) leadSuit = card.suit

        trick.add(player to card)
        message = "${names[player]} کارت بازی کرد"

        if (trick.size == 4) {
            val winner = findWinner()

            if (winner == 0 || winner == 2) teamUs++
            else teamThem++

            message = "${names[winner]} برنده این دور شد"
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
            }, 1300)

            return
        }

        turn = (player + 1) % 4
        board.invalidate()
        nextTurn()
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

    private fun nextTurn() {
        if (phase != "playing" || gameOver) return

        if (turn == 0) {
            message = "نوبت شماست؛ یک کارت انتخاب کنین"
            board.invalidate()
        } else {
            message = "نوبت ${names[turn]} است"
            board.invalidate()

            handler.postDelayed({
                if (phase == "playing" && turn != 0 && !gameOver) {
                    botPlay()
                }
            }, 850)
        }
    }

    private fun botPlay() {
        if (phase != "playing" || turn == 0) return

        val hand = hands[turn]
        if (hand.isEmpty()) return

        val legal = if (trick.isEmpty()) {
            hand
        } else {
            val sameSuit = hand.filter { it.suit == leadSuit }
            if (sameSuit.isNotEmpty()) sameSuit else hand
        }

        playCard(turn, legal[Random.nextInt(legal.size)])
    }

    private fun finishGame() {
        gameOver = true
        phase = "finished"

        val result = when {
            teamUs > teamThem -> "تیم شما برنده شد!"
            teamThem > teamUs -> "تیم ربات‌ها برنده شدند"
            else -> "بازی مساوی شد"
        }

        AlertDialog.Builder(this)
            .setTitle(result)
            .setMessage("تیم شما: $teamUs\nتیم ربات‌ها: $teamThem")
            .setPositiveButton("بازی دوباره") { _, _ ->
                startHakemDraw()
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
        private val density = resources.displayMetrics.density
        private val cardRects = mutableListOf<Pair<RectF, Card>>()
        private var buttonRect = RectF()

        private val green = Color.rgb(9, 91, 57)
        private val darkGreen = Color.rgb(5, 49, 35)
        private val gold = Color.rgb(222, 181, 91)
        private val red = Color.rgb(190, 25, 45)
        private val black = Color.rgb(25, 30, 35)
        private val white = Color.WHITE

        private var cw = 44f
        private var ch = 65f

        private fun text(
            canvas: Canvas,
            value: String,
            x: Float,
            y: Float,
            size: Float,
            color: Int,
            bold: Boolean = false
        ) {
            paint.color = color
            paint.textSize = size
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = if (bold) {
                android.graphics.Typeface.DEFAULT_BOLD
            } else {
                android.graphics.Typeface.DEFAULT
            }
            canvas.drawText(value, x, y, paint)
        }

        private fun box(
            canvas: Canvas,
            rect: RectF,
            color: Int,
            radius: Float = 8f
        ) {
            paint.color = color
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            canvas.save()
            canvas.scale(density, density)

            val w = width / density
            val h = height / density

            cw = minOf(46f, (w - 24f) / 7.3f)
            ch = cw * 1.48f

            canvas.drawColor(darkGreen)

            box(canvas, RectF(6f, 6f, w - 6f, h - 6f), gold, 22f)
            box(canvas, RectF(10f, 10f, w - 10f, h - 10f), green, 20f)

            paint.color = Color.rgb(105, 154, 105)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            canvas.drawRoundRect(
                RectF(20f, 20f, w - 20f, h - 20f),
                18f, 18f, paint
            )
            paint.style = Paint.Style.FILL

            drawHeader(canvas, w)
            drawPlayers(canvas, w, h)
            drawRevealed(canvas, w, h)
            drawTrick(canvas, w, h)
            drawScore(canvas, w, h)
            drawMyCards(canvas, w, h)
            drawActionButton(canvas, w, h)

            canvas.restore()
        }

        private fun drawHeader(canvas: Canvas, w: Float) {
            text(canvas, "حکم آنلاین", w / 2, 43f, 23f, gold, true)

            val subtitle = when (phase) {
                "drawing" -> "تعیین حاکم با کارت آس"
                "hakemFound" -> message
                "chooseTrump" -> "حکم رو انتخاب کنین"
                "playing" -> "خال حکم: $trump"
                else -> message
            }

            text(canvas, subtitle, w / 2, 69f, 14f, white, true)
        }

        private fun drawPlayers(canvas: Canvas, w: Float, h: Float) {
            text(canvas, "ربات ۱", w / 2, 99f, 14f, white, true)
            text(canvas, "شما", w / 2, h - ch * 2 - 88f, 14f, white, true)

            text(canvas, "هم‌تیمی", 48f, h * 0.43f, 13f, white, true)
            text(canvas, "ربات ۲", w - 48f, h * 0.43f, 13f, white, true)

            if (phase == "playing" || phase == "chooseTrump") {
                text(canvas, "${hands[1].size} کارت", w / 2, 116f, 11f, Color.LTGRAY)
                text(canvas, "${hands[2].size}", 48f, h * 0.43f + 17f, 11f, Color.LTGRAY)
                text(canvas, "${hands[3].size}", w - 48f, h * 0.43f + 17f, 11f, Color.LTGRAY)
                drawBack(canvas, w / 2 - 15f, 124f)
                drawBack(canvas, 20f, h * 0.43f + 24f)
                drawBack(canvas, w - 50f, h * 0.43f + 24f)
            }
        }

        private fun drawBack(canvas: Canvas, x: Float, y: Float) {
            val r = RectF(x, y, x + 30f, y + 43f)
            box(canvas, r, Color.rgb(25, 54, 135), 5f)

            paint.color = gold
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawRoundRect(
                RectF(x + 3f, y + 3f, x + 27f, y + 40f),
                4f, 4f, paint
            )
            paint.style = Paint.Style.FILL
            text(canvas, "✦", x + 15f, y + 27f, 17f, white)
        }

        private fun drawRevealed(canvas: Canvas, w: Float, h: Float) {
            if (phase != "drawing" && phase != "hakemFound") return

            val positions = listOf(
                w / 2 to (h * 0.60f),
                w / 2 to 140f,
                80f to (h * 0.43f),
                (w - 80f) to (h * 0.43f)
            )

            revealed.forEachIndexed { index, pair ->
                val (player, card) = pair
                val (x, y) = positions[player]

                val offset = (index / 4) * 13f
                drawCard(canvas, x - 15f + offset, y + offset, card)
            }

            text(
                canvas,
                "کارت‌های رو شده: ${revealed.size}",
                w / 2, h * 0.76f, 13f, gold, true
            )
        }

        private fun drawTrick(canvas: Canvas, w: Float, h: Float) {
            if (trick.isEmpty()) return

            val cx = w / 2
            val cy = h * 0.43f

            trick.forEach { (player, card) ->
                val (x, y) = when (player) {
                    0 -> cx to (cy + 43f)
                    1 -> cx to (cy - 43f)
                    2 -> (cx - 48f) to cy
                    else -> (cx + 48f) to cy
                }

                drawCard(canvas, x - 15f, y - 22f, card)
            }
        }

        private fun drawScore(canvas: Canvas, w: Float, h: Float) {
            val y = h - ch * 2 - 66f

            text(canvas, "تیم شما: $teamUs     تیم ربات‌ها: $teamThem",
                w / 2, y, 12f, white, true)

            text(canvas, message, w / 2, y + 19f, 11f, Color.YELLOW)
        }

        private fun drawMyCards(canvas: Canvas, w: Float, h: Float) {
            cardRects.clear()

            if (phase != "chooseTrump" && phase != "playing") return

            val hand = hands[0]
            val gap = 2f
            val perRow = 7
            val totalWidth = perRow * cw + (perRow - 1) * gap
            val startX = (w - totalWidth) / 2f

            // محدوده کارت‌ها بالاتر از لبه پایین صفحه
            val bottom = h - 12f
            val y2 = bottom - ch
            val y1 = y2 - ch - 6f

            hand.forEachIndexed { index, card ->
                val row = index / perRow
                val col = index % perRow
                val x = startX + col * (cw + gap)
                val y = if (row == 0) y1 else y2

                val rect = drawCard(canvas, x, y, card)
                cardRects.add(rect to card)
            }
        }

        private fun drawCard(
            canvas: Canvas,
            x: Float,
            y: Float,
            card: Card
        ): RectF {
            val rect = RectF(x, y, x + cw, y + ch)

            box(canvas, rect, white, 5f)

            paint.color = Color.LTGRAY
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.7f
            canvas.drawRoundRect(
                RectF(x + 1.5f, y + 1.5f, x + cw - 1.5f, y + ch - 1.5f),
                4f, 4f, paint
            )
            paint.style = Paint.Style.FILL

            val color = if (card.suit == "♥" || card.suit == "♦") red else black

            text(canvas, card.value(), x + cw / 2, y + 17f, 14f, color, true)
            text(canvas, card.suit, x + cw / 2, y + ch * 0.72f, 23f, color, true)

            return rect
        }

        private fun drawActionButton(canvas: Canvas, w: Float, h: Float) {
            if (phase != "chooseTrump" || dealerIndex != 0) {
                buttonRect = RectF()
                return
            }

            val width = minOf(220f, w - 50f)
            val left = (w - width) / 2f
            val top = h - ch * 2 - 49f

            buttonRect = RectF(left, top, left + width, top + 32f)

            box(canvas, buttonRect, gold, 12f)
            text(
                canvas,
                "انتخاب خال حکم",
                w / 2,
                top + 22f,
                15f,
                darkGreen,
                true
            )
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action != MotionEvent.ACTION_UP) return true

            val x = event.x / density
            val y = event.y / density

            if (phase == "chooseTrump" && dealerIndex == 0) {
                if (buttonRect.contains(x, y)) {
                    showTrumpDialog()
                    return true
                }
            }

            if (phase == "playing" && turn == 0) {
                for ((rect, card) in cardRects) {
                    if (rect.contains(x, y)) {
                        playCard(0, card)
                        return true
                    }
                }
            }

            return true
        }
    }
}
