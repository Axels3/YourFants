package com.example.yourfants

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class PlayerSetupActivity : AppCompatActivity() {
    private lateinit var playerList: LinearLayout
    private lateinit var tvPlayerCount: TextView
    private val prefs by lazy { getSharedPreferences("YourFantsPrefs", MODE_PRIVATE) }
    private var restoring = false
    private val isFamilyGameMode: Boolean
        get() = intent.getStringExtra("category_id") == "games" &&
            intent.getStringExtra("game_id").orEmpty() in setOf("crocodile", "elias", "equivoki", "fants")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_player_setup)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        playerList = findViewById(R.id.playerList)
        tvPlayerCount = findViewById(R.id.tvPlayerCount)
        if (isFamilyGameMode) {
            findViewById<TextView>(R.id.tvPlayerSubtitle).text =
                if (intent.getStringExtra("game_id") == "fants") {
                    "Добавь участников партии. Количество игроков не ограничено."
                } else {
                    "Добавь участников, которые будут изображать задания."
                }
            findViewById<TextView>(R.id.tvGenderHint).visibility = View.GONE
        }

        val minPlayers = if (intent.getStringExtra("game_id") == "fants") 1 else 2
        val count = prefs.getInt("player_count", 2).coerceAtLeast(minPlayers)
        restoring = true
        for (i in 0 until count) {
            addPlayer(
                prefs.getString("player_name_$i", "") ?: "",
                prefs.getString("player_gender_$i", "") ?: ""
            )
        }
        restoring = false
        updatePlayerNumbers()
        savePlayers()

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnAddPlayer).setOnClickListener { addPlayer() }
        findViewById<android.widget.Button>(R.id.btnContinue).setOnClickListener { continueToGameSetup() }
    }

    private fun addPlayer(name: String = "", gender: String = "") {
        val number = playerList.childCount + 1
        val row = LayoutInflater.from(this).inflate(R.layout.item_player, playerList, false)
        val numberView = row.findViewById<TextView>(R.id.tvPlayerNumber)
        val nameField = row.findViewById<EditText>(R.id.etPlayerName)
        val savedButton = row.findViewById<ImageButton>(R.id.btnSavedPlayers)
        val removeButton = row.findViewById<ImageButton>(R.id.btnRemovePlayer)
        val genderGroup = row.findViewById<RadioGroup>(R.id.genderGroup)

        numberView.text = number.toString()
        nameField.hint = "Игрок $number"
        nameField.setText(name)
        when (gender) {
            "M" -> genderGroup.check(R.id.maleOption)
            "F" -> genderGroup.check(R.id.femaleOption)
        }
        if (isFamilyGameMode) genderGroup.visibility = View.GONE

        nameField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!restoring) {
                    savePlayers()
                    savePlayerToLibrary(nameField, genderGroup)
                }
            }
        })
        genderGroup.setOnCheckedChangeListener { _, _ ->
            if (!restoring) {
                savePlayers()
                savePlayerToLibrary(nameField, genderGroup)
            }
        }
        nameField.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && !restoring) savePlayerToLibrary(nameField, genderGroup)
        }
        savedButton.setOnClickListener { showSavedPlayers(nameField, genderGroup) }
        removeButton.setOnClickListener {
            val minPlayers = if (intent.getStringExtra("game_id") == "fants") 1 else 2
            if (playerList.childCount > minPlayers) {
                playerList.removeView(row)
                updatePlayerNumbers()
                savePlayers()
            } else {
                Toast.makeText(this, "Нельзя удалить последнего игрока", Toast.LENGTH_SHORT).show()
            }
        }

        playerList.addView(row)
        updatePlayerNumbers()
    }

    private fun updatePlayerNumbers() {
        for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            row.findViewById<TextView>(R.id.tvPlayerNumber).text = (i + 1).toString()
            row.findViewById<EditText>(R.id.etPlayerName).hint = "Игрок ${i + 1}"
        }
        tvPlayerCount.text = playerList.childCount.toString()
    }

    private fun savePlayers() {
        if (restoring) return
        prefs.edit {
            putInt("player_count", playerList.childCount)
            for (i in 0 until playerList.childCount) {
                val row = playerList.getChildAt(i)
                putString("player_name_$i", row.findViewById<EditText>(R.id.etPlayerName).text.toString())
                val gender = when (row.findViewById<RadioGroup>(R.id.genderGroup).checkedRadioButtonId) {
                    R.id.maleOption -> "M"
                    R.id.femaleOption -> "F"
                    else -> ""
                }
                putString("player_gender_$i", gender)
            }
        }
    }

    private fun savePlayerToLibrary(name: EditText, group: RadioGroup) {
        val gender = when (group.checkedRadioButtonId) {
            R.id.maleOption -> "M"
            R.id.femaleOption -> "F"
            else -> ""
        }
        SavedPlayersStore.save(this, name.text.toString(), gender)
    }

    private fun showSavedPlayers(nameField: EditText, genderGroup: RadioGroup) {
        val selected = (0 until playerList.childCount).mapNotNull { i ->
            val row = playerList.getChildAt(i)
            val name = row.findViewById<EditText>(R.id.etPlayerName).text.toString().trim()
            val gender = when (row.findViewById<RadioGroup>(R.id.genderGroup).checkedRadioButtonId) {
                R.id.maleOption -> "M"
                R.id.femaleOption -> "F"
                else -> ""
            }
            if (name.isNotBlank() && gender.isNotBlank()) SavedPlayer(name, gender) else null
        }
        val available = SavedPlayersStore.list(this).filter { saved ->
            selected.none {
                it.gender == saved.gender &&
                    SavedPlayersStore.normalize(it.name) == SavedPlayersStore.normalize(saved.name)
            }
        }
        if (available.isEmpty()) {
            Toast.makeText(this, "Нет других сохранённых игроков", Toast.LENGTH_SHORT).show()
            return
        }

        val rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Сохранённые игроки")
            .setView(android.widget.ScrollView(this).apply {
                setBackgroundColor(0xFF21183A.toInt())
                addView(rows)
            })
            .setNegativeButton("Закрыть", null)
            .create()

        available.forEach { saved ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            val choose = TextView(this).apply {
                text = saved.name + " · " + if (saved.gender == "M") "М" else "Ж"
                textSize = 15f
                setTextColor(android.graphics.Color.WHITE)
                setPadding(dp(8), dp(12), dp(8), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    nameField.setText(saved.name)
                    genderGroup.check(if (saved.gender == "M") R.id.maleOption else R.id.femaleOption)
                    savePlayerToLibrary(nameField, genderGroup)
                    savePlayers()
                    dialog.dismiss()
                }
            }
            val delete = ImageButton(this).apply {
                setImageResource(android.R.drawable.ic_menu_delete)
                contentDescription = "Удалить игрока ${saved.name}"
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setColorFilter(0xFFB9A5E8.toInt())
                setOnClickListener {
                    val confirm = AlertDialog.Builder(this@PlayerSetupActivity)
                        .setMessage("Удалить «${saved.name}» из сохранённого списка?")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить") { _, _ ->
                            SavedPlayersStore.delete(this@PlayerSetupActivity, saved)
                            dialog.dismiss()
                            showSavedPlayers(nameField, genderGroup)
                        }.create()
                    confirm.show()
                    styleDialog(confirm)
                }
            }
            item.addView(choose)
            item.addView(delete, LinearLayout.LayoutParams(dp(44), dp(44)))
            rows.addView(item)
        }
        dialog.show()
        styleDialog(dialog)
    }

    private fun continueToGameSetup() {
        savePlayers()
        val gameId = intent.getStringExtra("game_id") ?: PackCatalogStore.GAME_ID
        for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            val gender = row.findViewById<RadioGroup>(R.id.genderGroup)
            if (!isFamilyGameMode && gender.checkedRadioButtonId == -1) {
                Toast.makeText(this, "Укажи пол игрока №${i + 1}", Toast.LENGTH_LONG).show()
                return
            }
            if (gender.checkedRadioButtonId != -1) {
                savePlayerToLibrary(row.findViewById(R.id.etPlayerName), gender)
            }
        }
        startActivity(android.content.Intent(this, GameSetupActivity::class.java).apply {
            putExtra("category_id", intent.getStringExtra("category_id") ?: "party")
            putExtra("game_id", gameId)
        })
    }

    private fun styleDialog(dialog: AlertDialog) {
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
            setColor(0xFF21183A.toInt())
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), 0x806C4AA1.toInt())
        })
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.setTextColor(0xFFEDE6FF.toInt())
        dialog.findViewById<TextView>(android.R.id.message)?.setTextColor(0xFFD0C7E5.toInt())
        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)
            .forEach { dialog.getButton(it)?.setTextColor(0xFFC9B5FF.toInt()) }
    }

    override fun onPause() {
        savePlayers()
        for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            savePlayerToLibrary(row.findViewById(R.id.etPlayerName), row.findViewById(R.id.genderGroup))
        }
        super.onPause()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
