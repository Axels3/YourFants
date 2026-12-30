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

class ProvocationPlayersSetupActivity : AppCompatActivity() {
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
    private val permissionLabels = listOf("Не разрешаю", "Делать", "Получать", "Всё равно")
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
        profilesContainer = findViewById(R.id.profilesContainer)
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
        section.addView(name, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(50)
        ).apply { topMargin = dp(14) })

        section.addView(makeText("Ориентация", 15f, true, 0xFFEDE6FF.toInt(), 18))
        section.addView(makeText("Можно выбрать несколько вариантов.", 12f, false, 0xFF9993AA.toInt(), 3))
        val orientationChecks = orientationOptions.map { (key, label) ->
            val check = CheckBox(this).apply {
                text = label
                textSize = 14f
                setTextColor(0xFFEDE6FF.toInt())
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFFC9B5FF.toInt())
                isChecked = saved?.orientation?.contains(key) == true
            }
            section.addView(check)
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
                selection = when (saved?.permissions?.get(key).orEmpty()) {
                    listOf("do") -> 1
                    listOf("receive") -> 2
                    listOf("do", "receive") -> 3
                    else -> 0
                }
            }
            row.addView(spinner, LinearLayout.LayoutParams(dp(142), dp(48)))
            section.addView(row)
            key to spinner
        }
        return PlayerForm(gender, name, orientationChecks, permissionSpinners)
    }

    private fun saveProfiles() {
        val profiles = mutableListOf<ProvocationPlayerProfileStore.Profile>()
        for (form in forms) {
            val name = form.name.text.toString().trim()
            if (name.isBlank()) {
                form.name.error = "Укажи имя участника"
                form.name.requestFocus()
                return
            }
            val orientation = form.orientations.filter { it.second.isChecked }.map { it.first }
            if (orientation.isEmpty()) {
                Toast.makeText(this, "Выбери ориентацию для участника «$name»", Toast.LENGTH_LONG).show()
                return
            }
            val permissions = form.permissions.associate { (key, spinner) ->
                key to when (spinner.selectedItemPosition) {
                    1 -> listOf("do")
                    2 -> listOf("receive")
                    3 -> listOf("do", "receive")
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
        Toast.makeText(this, "Профили участников сохранены", Toast.LENGTH_SHORT).show()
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
