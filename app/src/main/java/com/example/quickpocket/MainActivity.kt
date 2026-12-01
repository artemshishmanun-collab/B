package com.example.quickpocket

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private var count = 0
    private lateinit var counter: TextView
    private val tips = listOf(
        "Начни с маленького шага — он тоже считается.",
        "Любая большая идея начинается с любопытства.",
        "Сделай сегодня одну вещь, за которую завтра скажешь себе спасибо.",
        "Не обязательно идеально. Достаточно начать.",
        "Пауза — тоже часть хорошего темпа."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 20, 35)
        window.navigationBarColor = Color.rgb(16, 20, 35)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
            setBackgroundColor(Color.rgb(16, 20, 35))
        }

        val title = TextView(this).apply {
            text = "QuickPocket"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Маленькая полезная штука на каждый день"
            textSize = 15f
            setTextColor(Color.rgb(180, 190, 215))
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 34)
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(22, 24, 22, 24)
            setBackgroundColor(Color.rgb(32, 40, 65))
        }
        val tip = TextView(this).apply {
            text = tips.random()
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        }
        val tipButton = Button(this).apply {
            text = "Новая мысль"
            setOnClickListener { tip.text = tips.filter { it != tip.text }.randomOrNull() ?: tips.random() }
        }
        counter = TextView(this).apply {
            text = "Нажатий: 0"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 30, 0, 12)
        }
        val countButton = Button(this).apply {
            text = "+ Добавить"
            setOnClickListener {
                count++
                counter.text = "Нажатий: $count"
                Toast.makeText(this@MainActivity, "Счётчик обновлён", Toast.LENGTH_SHORT).show()
            }
        }
        val resetButton = Button(this).apply {
            text = "Сбросить счётчик"
            setOnClickListener {
                count = 0
                counter.text = "Нажатий: 0"
            }
        }

        card.addView(tip)
        card.addView(tipButton)
        root.addView(title)
        root.addView(subtitle)
        root.addView(card)
        root.addView(counter)
        root.addView(countButton)
        root.addView(resetButton)
        setContentView(root)
    }
}
