
package com.yashar.hokmonline

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    data class Card(val suit: String, val rank: Int) {
        fun show(): String {
            val name = when (rank) {
                11 -> "J"
                12 -> "Q"
                13 -> "K"
                14 -> "A"
                else -> rank.toString()
            }
            return "$name$suit"
        }
    }

    private val suits = listOf("♥", "♦", "♠", "♣")
    private val players = listOf("شما", "ربات ۱", "هم‌تیمی", "ربات ۲")

    private val hands = Array(4) { mutableListOf<Card>() }
    private val trick = mutableListOf<Pair<Int, Card>>()

    private var trump = ""
    private var turn = 0
    private var leadSuit = ""
    private var teamOne = 0
    private var teamTwo = 0
    private var finished = false

    private lateinit var root: LinearLayout
    private lateinit var info: TextView
    private lateinit var table: TextView
    private lateinit var cardsView: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showStart()
    }

    private fun showStart() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(20, 30, 20, 20)
        }

        val title = TextView(this).apply {
            text = "حکم آنلاین"
            textSize = 30f
            gravity = Gravity.CENTER
        }

        val start = Button(this).apply {
            text = "شروع بازی با ۳ ربات"
            textSize = 18f
            setOnClickListener { newGame() }
        }

        root.addView(title)
        root.addView(start)
        setContentView(root)
    }

    private fun newGame() {
        for (hand in hands) hand.clear()
        trick.clear()
        teamOne = 0
        teamTwo = 0
        finished = false
        trump = ""

        val deck = suits.flatMap { suit ->
            (2..14).map { rank -> Card(suit, rank) }
        }.shuffled()

        for (i in 0 until 20) {
            hands[i % 4].add(deck[i])
        }

        hands.forEach { hand ->
            hand.sortWith(compareBy<Card> { suits.indexOf(it.suit) }.thenBy { it.rank })
        }

        turn = 0
        chooseTrump()
    }

    private fun chooseTrump() {
        val options = arrayOf("دل ♥", "خشت ♦", "پیک ♠", "گشنیز ♣")

        AlertDialog.Builder(this)
            .setTitle("شما حاکم هستید؛ خال حکم را انتخاب کنید")
            .setItems(options) { _, which ->
                trump = suits[which]

                val deck = suits.flatMap { suit ->
                    (2..14).map { rank -> Card(suit, rank) }
                }.shuffled()

                // کارت‌های اولیه را نگه می‌داریم و بقیه را پخش می‌کنیم.
                val alreadyDealt = hands.sumOf { it.size }
                val remaining = deck.filter { card ->
                    hands.none { it.contains(card) }
                }

                remaining.forEachIndexed { index, card ->
                    hands[index % 4].add(card)
                }

                hands.forEach { hand ->
                    hand.sortWith(compareBy<Card> { suits.indexOf(it.suit) }.thenBy { it.rank })
                }

                turn = 0
                updateScreen()
            }
            .setCancelable(false)
            .show()
    }

    private fun updateScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 20, 12, 12)
        }

        val title = TextView(this).apply {
            text = "حکم آنلاین"
            textSize = 27f
            gravity = Gravity.CENTER
        }

        info = TextView(this).apply {
            textSize = 17f
            gravity = Gravity.CENTER
            setPadding(5, 15, 5, 15)
        }

        table = TextView(this).apply {
            textSize = 19f
            gravity = Gravity.CENTER
            setPadding(5, 20, 5, 20)
        }

        cardsView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        root.addView(title)
        root.addView(info)
        root.addView(table)
        root.addView(cardsView)

        setContentView(root)
        refresh()
    }

    private fun refresh() {
        if (finished) return

        info.text = "حکم: $trump\nتیم شما: $teamOne دست | تیم حریف: $teamTwo دست\nنوبت: ${players[turn]}"

        table.text = if (trick.isEmpty()) {
            "میز بازی\nهنوز کارتی بازی نشده"
        } else {
            "میز بازی\n" + trick.joinToString("\n") {
                "${players[it.first]} : ${it.second.show()}"
            }
        }

        cardsView.removeAllViews()

        if (turn == 0) {
            val instruction = TextView(this).apply {
                text = "کارت خودت را انتخاب کن:"
                textSize = 18f
                gravity = Gravity.CENTER
            }
            cardsView.addView(instruction)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            hands[0].forEach { card ->
                val button = Button(this).apply {
                    text = card.show()
                    textSize = 14f
                    setPadding(2, 4, 2, 4)
                    setOnClickListener { playCard(0, card) }
                }
                row.addView(button, LinearLayout.LayoutParams(0, 65, 1f))
            }

            cardsView.addView(row)
        }
    }

    private fun playCard(player: Int, card: Card) {
        if (finished || player != turn) return
        if (!hands[player].contains(card)) return

        if (trick.isNotEmpty() &&
            card.suit != leadSuit &&
            hands[player].any { it.suit == leadSuit }
        ) {
            return
        }

        hands[player].remove(card)

        if (trick.isEmpty()) leadSuit = card.suit
        trick.add(player to card)

        if (trick.size == 4) {
            val winner = findWinner()
            if (winner == 0 || winner == 2) teamOne++ else teamTwo++

            trick.clear()
            turn = winner

            if (hands.all { it.isEmpty() }) {
                finished = true
                showResult()
                return
            }
        } else {
            turn = (player + 1) % 4
        }

        refresh()

        if (turn != 0) {
            cardsView.postDelayed({
                botTurn()
            }, 600)
        }
    }

    private fun botTurn() {
        if (finished || turn == 0) return

        val hand = hands[turn]
        val legalCards = if (trick.isEmpty()) {
            hand
        } else {
            val matching = hand.filter { it.suit == leadSuit }
            if (matching.isNotEmpty()) matching else hand
        }

        val card = legalCards.random()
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

    private fun showResult() {
        val message = if (teamOne > teamTwo) {
            "تیم شما برنده شد!"
        } else if (teamTwo > teamOne) {
            "تیم ربات‌ها برنده شد!"
        } else {
            "بازی مساوی شد!"
        }

        AlertDialog.Builder(this)
            .setTitle(message)
            .setMessage("نتیجه:\nتیم شما: $teamOne\nتیم حریف: $teamTwo")
            .setPositiveButton("بازی دوباره") { _, _ -> newGame() }
            .setNegativeButton("خروج") { _, _ -> showStart() }
            .setCancelable(false)
            .show()
    }
}
