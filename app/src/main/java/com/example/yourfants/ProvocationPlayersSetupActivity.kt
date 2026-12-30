package com.example.yourfants

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProvocationPlayersSetupActivity : AppCompatActivity() {
    private val editDuringGame by lazy { intent.getBooleanExtra("edit_during_game", false) }
    private data class PlayerForm(
        val gender: String,
        val name: EditText,
        val orientations: List<Pair<String, CheckBox>>,
        val permissions: List<Pair<String, Spinner>>
    )

    private val orientationOptions = listOf(
        "heterosexual" to "Гетеросексуальная",
        "homosexual" to "Гомосексуальная",
        "bisexual" to "Бисексуальная"
    )
    private val permissionOptions = listOf(
        "classic_sex" to "Классический секс",
        "oral_genital" to "Оральная стимуляция гениталий",
        "vaginal_fingering" to "Вагинальный фингеринг",
        "masturbation" to "Мастурбация",
        "mutual_masturbation" to "Взаимная мастурбация",
        "anal_caress" to "Анальные ласки",
        "anilingus" to "Анилингус",
        "anal_fingering" to "Анальный фингеринг",
        "anal_sex" to "Анальный секс",
        "cross_dressing" to "Переодевания",
        "deep_oral" to "Глубокий минет",
        "domination" to "Доминирование и подчинение",
        "same_sex_interaction" to "Однополые взаимодействия"
    )
    private val permissionLabels = listOf("Выбрать", "Не разрешаю", "Делать", "Получать", "Всё равно")
    private val permissionHelp = mapOf(
        "classic_sex" to "Вагинальное проникновение пенисом во влагалище.",
        "oral_genital" to "Оральная стимуляция гениталий партнёра.",
        "vaginal_fingering" to "Проникновение одним или несколькими пальцами во влагалище партнёра.",
        "masturbation" to "Самостоятельная стимуляция собственных гениталий.",
        "mutual_masturbation" to "Ручная стимуляция гениталий партнёра.",
        "anal_caress" to "Внешняя стимуляция анальной области, включая прикосновения пальцами, без проникновения.",
        "anilingus" to "Стимуляция анальной области партнёра ртом и языком.",
        "anal_fingering" to "Проникновение одним или несколькими пальцами в анальное отверстие партнёра.",
        "anal_sex" to "Проникновение пенисом в анальное отверстие партнёра.",
        "cross_dressing" to "Ношение одежды, обычно ассоциируемой с другим полом.",
        "deep_oral" to "Оральная стимуляция пениса с глубоким введением в рот.",
        "domination" to "Лёгкие ролевые взаимодействия с распоряжениями и их выполнением, без экстремальных действий и серьёзного физического воздействия.",
        "same_sex_interaction" to "Сексуальные действия между участниками одного пола."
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
        forms += createPlayerForm("M", "Мужчина")
        forms += createPlayerForm("F", "Женщина")
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btnSaveProfiles).setOnClickListener { saveProfiles() }
    }

    private fun createPlayerForm(gender: String, title: String): PlayerForm {
        val saved = ProvocationPlayerProfileStore.load(this, gender)
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_player_row)
        }
        profilesContainer.addView(section, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(18) })

        section.addView(makeText(title, 19f, true, 0xFFFFFFFF.toInt()))
        section.addView(makeText(
            if (gender == "M") "Участник 1 · мужчина" else "Участник 2 · женщина",
            12f, false, 0xFFB9A5E8.toInt(), 4
        ))
        val name = EditText(this).apply {
            hint = "Имя участника"
            setSingleLine(true)
            setText(saved?.name.orEmpty())
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF8F879F.toInt())
            background = getDrawable(R.drawable.bg_player_row)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        if (!editDuringGame) {
            section.addView(name, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50)
            ).apply { topMargin = dp(14) })
        }

        if (!editDuringGame) {
            section.addView(makeText("Ориентация", 15f, true, 0xFFEDE6FF.toInt(), 18))
            section.addView(makeText("Можно выбрать несколько вариантов.", 12f, false, 0xFF9993AA.toInt(), 3))
        }
        val orientationChecks = orientationOptions.map { (key, label) ->
            val check = CheckBox(this).apply {
                text = label
                textSize = 14f
                setTextColor(0xFFEDE6FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                isChecked = saved?.orientation?.contains(key) == true
            }
            if (!editDuringGame) section.addView(check)
            key to check
        }

        section.addView(makeText("Индивидуальные разрешения", 16f, true, 0xFFEDE6FF.toInt(), 20))
        section.addView(makeText("Выбери, что участник готов делать или получать.", 12f, false, 0xFF9993AA.toInt(), 3))
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, permissionLabels) {
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return super.getView(position, convertView, parent).also { view ->
                    (view as? TextView)?.apply {
                        setTextColor(0xFFEDE6FF.toInt())
                        textSize = 12f
                    }
                }
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
                return super.getDropDownView(position, convertView, parent).also { view ->
                    (view as? TextView)?.apply {
                        setTextColor(0xFFEDE6FF.toInt())
                        setBackgroundColor(0xFF29263D.toInt())
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    }
                }
            }
        }.apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val permissionSpinners = permissionOptions.map { (key, label) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            row.addView(makeText(label, 13f, false, 0xFFEDE6FF.toInt()),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val spinner = Spinner(this).apply {
                this.adapter = adapter
                selection = when (saved?.permissions?.get(key)) {
                    emptyList<String>() -> 1
                    listOf("do") -> 2
                    listOf("receive") -> 3
                    listOf("do", "receive") -> 4
                    else -> 0
                }
            }
            val help = TextView(this).apply {
                text = "ⓘ"
                textSize = 19f
                gravity = Gravity.CENTER
                setTextColor(0xFFC9B5FF.toInt())
                contentDescription = "Справка: $label"
                setOnClickListener { showPermissionInfo(label, permissionHelp.getValue(key)) }
            }
            row.addView(help, LinearLayout.LayoutParams(dp(34), dp(44)))
            row.addView(spinner, LinearLayout.LayoutParams(dp(142), dp(48)))
            section.addView(row)
            key to spinner
        }
        return PlayerForm(gender, name, orientationChecks, permissionSpinners)
    }

    private fun saveProfiles() {
        val profiles = mutableListOf<ProvocationPlayerProfileStore.Profile>()
        for (form in forms) {
            val savedProfile = if (editDuringGame) {
                ProvocationPlayerProfileStore.load(this, form.gender)
            } else null
            val name = if (editDuringGame) savedProfile?.name.orEmpty()
                else form.name.text.toString().trim()
            if (name.isBlank()) {
                form.name.error = "Укажи имя участника"
                form.name.requestFocus()
                return
            }
            val orientation = if (editDuringGame) savedProfile?.orientation.orEmpty()
                else form.orientations.filter { it.second.isChecked }.map { it.first }
            if (orientation.isEmpty()) {
                Toast.makeText(this, "Не удалось загрузить ориентацию участника «$name»", Toast.LENGTH_LONG).show()
                return
            }
            if (form.permissions.any { it.second.selectedItemPosition == 0 }) {
                Toast.makeText(this, "Выбери разрешение для каждой категории участника «$name»", Toast.LENGTH_LONG).show()
                return
            }
            val permissions = form.permissions.associate { (key, spinner) ->
                key to when (spinner.selectedItemPosition) {
                    2 -> listOf("do")
                    3 -> listOf("receive")
                    4 -> listOf("do", "receive")
                    else -> emptyList()
                }
            }
            profiles += ProvocationPlayerProfileStore.Profile(name, form.gender, orientation, permissions)
        }

        // Validate both participants before writing either profile.
        profiles.forEach { profile ->
            ProvocationPlayerProfileStore.save(this, profile)
            SavedPlayersStore.save(this, profile.name, profile.gender)
        }
        if (editDuringGame) {
            val session = ProvocationGameSessionStore.load(this)
            if (session != null) {
                val loaded = ProvocationCardPackLoader.load(this)
                val cards = loaded.decks.flatMap { it.cards }
                val man = ProvocationPlayerProfileStore.load(this, "M")
                val woman = ProvocationPlayerProfileStore.load(this, "F")
                val eligibleIds = if (man != null && woman != null) {
                    cards.filter { candidate -> ProvocationCardEligibility.isEligibleWithOrgasmMarks(candidate, man, woman, session.orgasmMarks) || ProvocationCardEligibility.isEligibleWithOrgasmMarks(candidate, woman, man, session.orgasmMarks) }.map { it.id }.toSet()
                } else emptySet()
                val current = if (session.currentPlayer == "M") man else woman
                val helper = if (session.currentPlayer == "M") woman else man
                val openCardAllowed = session.openCardId?.let { openId ->
                    cards.firstOrNull { it.id == openId }?.let { candidate ->
                        current != null && helper != null && ProvocationCardEligibility.isEligibleWithOrgasmMarks(candidate, current, helper, session.orgasmMarks)
                    } ?: false
                } ?: true
                val cardsById = cards.associateBy { it.id }
                if (!ProvocationGameSessionStore.applyEligibility(this, session, eligibleIds, openCardAllowed, cardsById)) {
                    startActivity(android.content.Intent(this, ProvocationGameResultsActivity::class.java))
                }
            }
            finish()
        } else {
            startActivity(android.content.Intent(this, ProvocationDeckSelectionActivity::class.java))
        }
    }

    private fun showPermissionInfo(title: String, description: String) {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(description)
            .setPositiveButton("Понятно", null)
            .show()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
            setColor(0xFF21183A.toInt())
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), 0x806C4AA1.toInt())
        })
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)
            ?.setTextColor(0xFFEDE6FF.toInt())
        dialog.findViewById<TextView>(android.R.id.message)
            ?.setTextColor(0xFFD0C7E5.toInt())
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(0xFFC9B5FF.toInt())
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
