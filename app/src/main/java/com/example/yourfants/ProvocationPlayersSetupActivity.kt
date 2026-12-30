package com.example.yourfants

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProvocationPlayersSetupActivity : AppCompatActivity() {
    private val editDuringGame by lazy { intent.getBooleanExtra("edit_during_game", false) }

    private data class PlayerForm(
        val name: EditText,
        val gender: RadioGroup,
        val orientations: MutableList<String>,
        val permissions: MutableMap<String, List<String>>,
        var loadedGender: String?
    )

    private val orientationOptions = listOf(
        "heterosexual" to "Гетеросексуальная",
        "homosexual" to "Гомосексуальная",
        "bisexual" to "Бисексуальная"
    )
    private val permissionOptions = listOf(
        "classic_sex" to "Классический секс",
        "oral_genital" to "Минет / кунилингус",
        "vaginal_fingering" to "Вагинальный фингеринг",
        "masturbation" to "Мастурбация",
        "mutual_masturbation" to "Взаимная мастурбация",
        "anal_caress" to "Анальные ласки",
        "anilingus" to "Анилингус",
        "anal_fingering" to "Анальный фингеринг",
        "anal_sex" to "Анальный секс",
        "cross_dressing" to "Переодевания"
    )
    private val permissionLabels = listOf(
        "Делать", "Получать", "Делать и получать", "Ни делать ни получать"
    )
    private val permissionValues = listOf(
        listOf("do"), listOf("receive"), listOf("do", "receive"), emptyList()
    )
    private val permissionHelp = mapOf(
        "classic_sex" to "Вагинальное проникновение пенисом во влагалище.",
        "oral_genital" to "Оральные ласки гениталий партнёра.",
        "vaginal_fingering" to "Проникновение пальцами во влагалище партнёра.",
        "masturbation" to "Самостоятельная стимуляция собственных гениталий.",
        "mutual_masturbation" to "Ручная стимуляция гениталий партнёра.",
        "anal_caress" to "Прикосновения и ласки анальной области без проникновения.",
        "anilingus" to "Оральные ласки анальной области партнёра.",
        "anal_fingering" to "Проникновение пальцами в анальное отверстие партнёра.",
        "anal_sex" to "Проникновение пенисом в анальное отверстие партнёра.",
        "cross_dressing" to "Использование одежды и образов для ролевой игры."
    )

    private val forms = mutableListOf<PlayerForm>()
    private lateinit var profilesContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provocation_players)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        if (!editDuringGame && ProvocationGameSessionStore.isActive(this)) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Есть незавершённая партия")
                .setMessage("Можно продолжить с того же поля и карточки или начать настройку новой партии.")
                .setPositiveButton("Продолжить") { _, _ ->
                    startActivity(android.content.Intent(this, ProvocationGameActivity::class.java))
                    finish()
                }
                .setNegativeButton("Новая партия") { _, _ -> showPlayerForms() }
                .setOnCancelListener { finish() }
                .show()
        } else {
            showPlayerForms()
        }
    }

    private fun showPlayerForms() {
        profilesContainer = findViewById(R.id.profilesContainer)
        forms.clear()
        forms += createPlayerForm("M", 1)
        forms += createPlayerForm("F", 2)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<android.widget.Button>(R.id.btnSaveProfiles).apply {
            text = if (editDuringGame) "Сохранить настройки" else "Сохранить и продолжить"
            setOnClickListener { saveProfiles() }
        }
    }

    private fun createPlayerForm(defaultGender: String, number: Int): PlayerForm {
        val saved = ProvocationPlayerProfileStore.load(this, defaultGender)
        val row = LayoutInflater.from(this)
            .inflate(R.layout.item_provocation_player, profilesContainer, false)
        row.findViewById<TextView>(R.id.tvPlayerNumber).text = number.toString()
        val name = row.findViewById<EditText>(R.id.etPlayerName).apply {
            setText(saved?.name.orEmpty())
            isEnabled = !editDuringGame
        }
        val gender = row.findViewById<RadioGroup>(R.id.genderGroup)
        if (saved != null) {
            gender.check(if (defaultGender == "M") R.id.maleOption else R.id.femaleOption)
        }
        if (editDuringGame) {
            for (index in 0 until gender.childCount) gender.getChildAt(index).isEnabled = false
        }
        profilesContainer.addView(row)

        val orientations = saved?.orientation?.toMutableList() ?: mutableListOf()
        val permissions = ProvocationPlayerProfileStore.defaultPermissions().toMutableMap().apply {
            saved?.permissions?.let { putAll(it) }
        }
        val form = PlayerForm(name, gender, orientations, permissions, saved?.gender)
        gender.setOnCheckedChangeListener { _, checkedId ->
            val selectedGender = when (checkedId) {
                R.id.maleOption -> "M"
                R.id.femaleOption -> "F"
                else -> null
            }
            if (selectedGender == null || selectedGender == form.loadedGender) return@setOnCheckedChangeListener
            val selectedProfile = ProvocationPlayerProfileStore.load(this, selectedGender)
            form.orientations.clear()
            form.orientations.addAll(selectedProfile?.orientation.orEmpty())
            form.permissions.clear()
            form.permissions.putAll(ProvocationPlayerProfileStore.defaultPermissions())
            form.permissions.putAll(selectedProfile?.permissions.orEmpty())
            form.loadedGender = selectedGender
        }
        row.findViewById<ImageButton>(R.id.btnPlayerSettings).setOnClickListener {
            if (form.loadedGender == null) {
                Toast.makeText(this, "Сначала выбери пол участника.", Toast.LENGTH_SHORT).show()
            } else {
                showPlayerSettings(form)
            }
        }
        row.findViewById<ImageButton>(R.id.btnSavedPlayers).setOnClickListener {
            showSavedPlayers(form)
        }
        return form
    }

    private fun showSavedPlayers(form: PlayerForm) {
        val savedPlayers = SavedPlayersStore.list(this)
        if (savedPlayers.isEmpty()) {
            Toast.makeText(this, "Нет сохранённых игроков.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = savedPlayers.map { player ->
            "${player.name} · " + if (player.gender == "M") "М" else "Ж"
        }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Сохранённые игроки")
            .setItems(labels) { _, index ->
                val selected = savedPlayers[index]
                form.name.setText(selected.name)
                form.gender.check(
                    if (selected.gender == "M") R.id.maleOption else R.id.femaleOption
                )
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showPlayerSettings(form: PlayerForm) {
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(8))
        }
        scroll.addView(content)

        content.addView(makeText("Ориентация", 15f, true, 0xFFEDE6FF.toInt()))
        content.addView(makeText("Можно выбрать несколько вариантов.", 12f, false, 0xFF9993AA.toInt(), 3))
        val orientationChecks = orientationOptions.map { (key, label) ->
            CheckBox(this).apply {
                text = label
                textSize = 14f
                setTextColor(0xFFEDE6FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                isChecked = key in form.orientations
            }.also { content.addView(it) }.let { key to it }
        }

        content.addView(makeText("Разрешения", 16f, true, 0xFFEDE6FF.toInt(), 16))
        content.addView(makeText("Все категории изначально имеют значение «Делать и получать».", 12f, false, 0xFF9993AA.toInt(), 3))
        val spinners = mutableMapOf<String, android.widget.Spinner>()
        permissionOptions.forEach { (key, label) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(3), 0, dp(3))
            }
            row.addView(makeText(label, 12f, false, 0xFFEDE6FF.toInt()),
                LinearLayout.LayoutParams(0, -2, 1f))
            val adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_spinner_item, permissionLabels).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            val spinner = android.widget.Spinner(this).apply {
                this.adapter = adapter
                val value = form.permissions[key] ?: listOf("do", "receive")
                setSelection(permissionValues.indexOfFirst { it == value }.takeIf { it >= 0 } ?: 2)
            }
            row.addView(spinner, LinearLayout.LayoutParams(dp(170), dp(46)))
            val info = TextView(this).apply {
                text = "ⓘ"
                textSize = 18f
                gravity = android.view.Gravity.CENTER
                setTextColor(0xFFC9B5FF.toInt())
                contentDescription = "Описание: $label"
                setOnClickListener { showPermissionInfo(label, permissionHelp.getValue(key)) }
            }
            row.addView(info, LinearLayout.LayoutParams(dp(30), dp(44)))
            content.addView(row)
            spinners[key] = spinner
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Настройки игрока")
            .setView(scroll)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val selected = orientationChecks.filter { it.second.isChecked }.map { it.first }
                if (selected.isEmpty()) {
                    Toast.makeText(this, "Выбери ориентацию участника.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                form.orientations.clear()
                form.orientations.addAll(selected)
                permissionOptions.forEach { (key, _) ->
                    val index = spinners.getValue(key).selectedItemPosition
                    form.permissions[key] = permissionValues[index]
                }
                Toast.makeText(this, "Настройки игрока сохранены.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun saveProfiles() {
        val names = forms.map { it.name.text.toString().trim() }
        if (names.any { it.isBlank() }) {
            forms.firstOrNull { it.name.text.toString().isBlank() }?.name?.apply {
                error = "Укажи имя участника"
                requestFocus()
            }
            return
        }
        val genders = forms.map { form ->
            when (form.gender.checkedRadioButtonId) {
                R.id.maleOption -> "M"
                R.id.femaleOption -> "F"
                else -> ""
            }
        }
        if (genders.any { it.isBlank() }) {
            Toast.makeText(this, "Укажи пол каждого участника.", Toast.LENGTH_LONG).show()
            return
        }
        if (genders.toSet() != setOf("M", "F")) {
            Toast.makeText(this, "Для игры нужны мужчина и женщина.", Toast.LENGTH_LONG).show()
            return
        }
        val missingSettings = forms.indexOfFirst { it.orientations.isEmpty() }
        if (missingSettings >= 0) {
            Toast.makeText(this, "Открой настройки каждого игрока через ⚙ и выбери ориентацию.", Toast.LENGTH_LONG).show()
            return
        }

        val profiles = forms.mapIndexed { index, form ->
            ProvocationPlayerProfileStore.Profile(
                name = names[index],
                gender = genders[index],
                orientation = form.orientations.toList(),
                permissions = form.permissions.toMap()
            )
        }
        profiles.forEach { profile ->
            ProvocationPlayerProfileStore.save(this, profile)
            SavedPlayersStore.save(this, profile.name, profile.gender)
        }

        if (editDuringGame) {
            val session = ProvocationGameSessionStore.load(this)
            if (session != null) {
                val cards = ProvocationCardPackLoader.load(this).decks.flatMap { it.cards }
                val man = ProvocationPlayerProfileStore.load(this, "M")
                val woman = ProvocationPlayerProfileStore.load(this, "F")
                val current = if (session.currentPlayer == "M") man else woman
                val helper = if (session.currentPlayer == "M") woman else man
                val openCardAllowed = session.openCardId?.let { id ->
                    cards.firstOrNull { it.id == id }?.let { card ->
                        current != null && helper != null &&
                            ProvocationCardEligibility.isEligibleWithOrgasmMarks(card, current, helper, session.orgasmMarks)
                    } ?: false
                } ?: true
                if (!ProvocationGameSessionStore.applyEligibility(this, session, openCardAllowed)) {
                    startActivity(android.content.Intent(this, ProvocationGameResultsActivity::class.java))
                }
            }
            finish()
        } else {
            startActivity(android.content.Intent(this, ProvocationDeckSelectionActivity::class.java))
        }
    }

    private fun showPermissionInfo(title: String, description: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(description)
            .setPositiveButton("Понятно", null)
            .show()
    }

    private fun makeText(value: String, size: Float, bold: Boolean, color: Int, top: Int = 0) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            if (top > 0) setPadding(0, dp(top), 0, 0)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
