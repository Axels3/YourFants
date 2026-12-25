
package com.example.yourfants

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.GridLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.edit
import com.google.android.material.switchmaterial.SwitchMaterial
import android.widget.ScrollView
class GameSetupActivity : AppCompatActivity() {

    private lateinit var playerList: LinearLayout
    private lateinit var tvPlayerCount: TextView
    private lateinit var sharedPreferences: SharedPreferences

    private lateinit var boardSizeGroup: RadioGroup
    private lateinit var tvAvailableCards: TextView
    private lateinit var setsGrid: GridLayout
    private val customSetCheckBoxes = mutableListOf<CheckBox>()

    // Количество карточек в игре.
    private lateinit var etGameCardCount: EditText
    private lateinit var btnDecreaseCards: View
    private lateinit var btnIncreaseCards: View

    private var isUpdatingCardCount = false

    // Настройки допустимых пар.
    private lateinit var switchPairMM: SwitchMaterial
    private lateinit var switchPairMF: SwitchMaterial
    private lateinit var switchPairFF: SwitchMaterial

    // Режим игры.
    private lateinit var gameModeGroup: RadioGroup

    // Переключатель штрафов.
    private var switchPenalties: SwitchMaterial? = null
    private lateinit var switchEquivokiDrawing: SwitchMaterial
    private lateinit var switchEquivokiQuestions: SwitchMaterial
    private lateinit var switchEquivokiOpposites: SwitchMaterial

    private var isRestoring = false
    private val categoryId: String get() = intent.getStringExtra("category_id") ?: "party"
    private val gameId: String get() = intent.getStringExtra("game_id") ?: PackCatalogStore.GAME_ID
    private val isFamilyGame: Boolean get() = categoryId == "games" && gameId != PackCatalogStore.GAME_ID
    private fun settingKey(key: String) = "settings_${categoryId}_${gameId}_${key}"

    private fun migrateLegacySettings() {
        // Старые общие настройки принадлежат «Вечеринке» и не должны
        // подменять выбранные наборы семейных игр.
        if (isFamilyGame) return

        val keys = listOf("selected_sets", "board_size", "game_card_count",
            "allow_pair_mm", "allow_pair_mf", "allow_pair_ff", "game_mode", "penalties_enabled")
        val editor = sharedPreferences.edit()
        keys.forEach { key ->
            val scoped = settingKey(key)
            if (!sharedPreferences.contains(scoped) && sharedPreferences.contains(key)) {
                when (val value = sharedPreferences.all[key]) {
                    is String -> editor.putString(scoped, value)
                    is Int -> editor.putInt(scoped, value)
                    is Boolean -> editor.putBoolean(scoped, value)
                    is Set<*> -> editor.putStringSet(scoped, value.filterIsInstance<String>().toSet())
                }
            }
        }
        editor.apply()
    }

    private val boardSizes = listOf(
        BoardSize(R.id.size3x3, 3, 3, 9),
        BoardSize(R.id.size3x4, 3, 4, 12),
        BoardSize(R.id.size5x3, 5, 3, 15),
        BoardSize(R.id.size4x4, 4, 4, 16),
        BoardSize(R.id.size5x4, 5, 4, 20),
        BoardSize(R.id.size5x5, 5, 5, 25)
    )

    private val setIds = listOf(
        R.id.setCompany,
        R.id.setHumor,
        R.id.setBravery,
        R.id.setOpen,
        R.id.setFlirt,
        R.id.setAwkward
    )

    private data class BoardSize(
        val id: Int,
        val columns: Int,
        val rows: Int,
        val cards: Int
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_game_setup)

        if (gameId == "equivoki") {
            findViewById<TextView>(R.id.tvSetupHeader).text = "ЭКИВОКИ"
            findViewById<TextView>(R.id.tvSetupTitle).text = "Настрой Экивоки"
            findViewById<TextView>(R.id.tvSetupSubtitle).text =
                "Выбери колоды и способы объяснения."
        } else if (gameId == "fants") {
            findViewById<TextView>(R.id.tvSetupHeader).text = "ФАНТЫ"
            findViewById<TextView>(R.id.tvSetupTitle).text = "Настрой Фанты"
            findViewById<TextView>(R.id.tvSetupSubtitle).text =
                "Выбери одну или несколько категорий заданий."
            findViewById<TextView>(R.id.tvSetsTitle).text = "Категории заданий"
            findViewById<TextView>(R.id.tvSetsSubtitle).text = "Можно объединить несколько категорий в одну колоду."
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        sharedPreferences = getSharedPreferences(
            "YourFantsPrefs",
            MODE_PRIVATE
        )
        migrateLegacySettings()
        findViewById<View>(R.id.playerSetupSection).visibility = View.GONE

        playerList = findViewById(R.id.playerList)
        tvPlayerCount = findViewById(R.id.tvPlayerCount)

        boardSizeGroup = findViewById(R.id.boardSizeGroup)
        tvAvailableCards = findViewById(R.id.tvAvailableCards)
        setsGrid = findViewById(R.id.setsGrid)
        refreshCustomPackCheckBoxes(emptySet())

        etGameCardCount = findViewById(R.id.etGameCardCount)
        btnDecreaseCards = findViewById(R.id.btnDecreaseCards)
        btnIncreaseCards = findViewById(R.id.btnIncreaseCards)

        switchPairMM = findViewById(R.id.switchPairMM)
        switchPairMF = findViewById(R.id.switchPairMF)
        switchPairFF = findViewById(R.id.switchPairFF)
        switchEquivokiDrawing = findViewById(R.id.switchEquivokiDrawing)
        switchEquivokiQuestions = findViewById(R.id.switchEquivokiQuestions)
        switchEquivokiOpposites = findViewById(R.id.switchEquivokiOpposites)

        gameModeGroup = findViewById(R.id.gameModeGroup)

        // Ищем переключатель штрафов.
        val penaltiesSwitchId = resources.getIdentifier(
            "switchPenalties",
            "id",
            packageName
        )

        if (penaltiesSwitchId != 0) {
            switchPenalties = findViewById(penaltiesSwitchId)
        }

        configureFamilySettingsUi()

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            finish()
        }

        // Сначала восстанавливаем настройки.
        restoreState()

        // Подключаем управление количеством карточек.
        setupCardCountControls()

        findViewById<ImageButton>(R.id.btnAddPlayer).setOnClickListener {
            addPlayer()
            updateAvailableBoardSizes()
            saveState()
        }

        // Изменение выбранных встроенных наборов.
        setIds.forEach { id ->
            findViewById<CheckBox>(id).setOnCheckedChangeListener { _, _ ->
                updateAvailableBoardSizes()
                saveState()
            }
        }
        setupCustomSetListeners()
        updateFantsHint()
        listOf(switchEquivokiDrawing, switchEquivokiQuestions, switchEquivokiOpposites)
            .forEach { switch ->
                switch.setOnCheckedChangeListener { _, _ -> saveState() }
            }

        // Изменение размера поля.
        boardSizeGroup.setOnCheckedChangeListener { _, _ ->
            updateGameCardCountLimit(getAvailableCardCount())
            saveState()
        }

        // Изменение допустимых пар.
        val pairSwitches = listOf(
            switchPairMM,
            switchPairMF,
            switchPairFF
        )

        pairSwitches.forEach { switch ->
            switch.setOnCheckedChangeListener { _, _ ->
                updateAvailableBoardSizes()
                saveState()
            }
        }

        // Изменение режима игры.
        gameModeGroup.setOnCheckedChangeListener { _, _ ->
            updateAvailableBoardSizes()
            saveState()
        }

        // Изменение настройки штрафов.
        switchPenalties?.setOnCheckedChangeListener { _, _ ->
            saveState()
        }

        updateAvailableBoardSizes()

        findViewById<android.widget.Button>(R.id.btnStartGame).setOnClickListener {
            startGame()
        }
    }

    private fun configureFamilySettingsUi() {
        if (!isFamilyGame) return

        findViewById<View>(R.id.equivokiMethodsSection).visibility =
            if (gameId == "equivoki") View.VISIBLE else View.GONE

        // В семейных играх оставляем общие настройки наборов и поля,
        // а параметры «Вечеринки» скрываем без отдельной разметки.
        setIds.forEach { findViewById<CheckBox>(it).visibility = View.GONE }
        hideSection(gameModeGroup, 2)
        switchPenalties?.parent?.let { (it as? View)?.visibility = View.GONE }

        val pairBlock = switchPairMM.parent as? View
        if (pairBlock != null) hideSection(pairBlock, 2)
    }

    private fun hideSection(section: View, precedingSiblings: Int) {
        val parent = section.parent as? android.view.ViewGroup ?: run {
            section.visibility = View.GONE
            return
        }
        val index = parent.indexOfChild(section)
        section.visibility = View.GONE
        for (offset in 1..precedingSiblings) {
            val previousIndex = index - offset
            if (previousIndex >= 0) parent.getChildAt(previousIndex).visibility = View.GONE
        }
    }

    // Управление количеством карточек.
    private fun setupCardCountControls() {

        etGameCardCount.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {}

            override fun afterTextChanged(s: Editable?) {

                if (isUpdatingCardCount || isRestoring) return

                val enteredText = s?.toString() ?: ""

                // Разрешаем временно очистить поле для нового ввода.
                if (enteredText.isEmpty()) return

                val availableCards = getAvailableCardCount()

                val enteredValue = enteredText.toIntOrNull() ?: 1

                val correctedValue = if (availableCards <= 0) {
                    0
                } else {
                    enteredValue.coerceIn(
                        minOf(getMinimumCardCount(), availableCards),
                        availableCards
                    )
                }

                if (correctedValue.toString() != enteredText) {
                    setCardCountText(correctedValue)
                }

                saveState()
            }
        })

        // Если пользователь оставил поле пустым,
        // восстанавливаем минимальное допустимое значение.
        etGameCardCount.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                updateGameCardCountLimit(getAvailableCardCount())
            }
        }

        // Уменьшение количества.
        btnDecreaseCards.setOnClickListener {
            changeGameCardCount(-1)
        }

        // Увеличение количества.
        btnIncreaseCards.setOnClickListener {
            changeGameCardCount(1)
        }
    }

    // Изменение количества кнопками + и -.
    private fun changeGameCardCount(delta: Int) {

        val availableCards = getAvailableCardCount()

        if (availableCards <= 0) {
            setCardCountText(0)
            saveState()
            return
        }

        val currentValue = etGameCardCount.text
            .toString()
            .toIntOrNull()
            ?: 1

        val newValue = (currentValue + delta)
            .coerceIn(
                minOf(getMinimumCardCount(), availableCards),
                availableCards
            )

        setCardCountText(newValue)

        saveState()
    }

    // Устанавливает значение без повторного вызова логики TextWatcher.
    private fun setCardCountText(value: Int) {

        val text = value.toString()

        if (etGameCardCount.text.toString() == text) return

        isUpdatingCardCount = true

        etGameCardCount.setText(text)
        etGameCardCount.setSelection(text.length)

        isUpdatingCardCount = false
    }

    // Минимальное количество карточек по размеру поля.
    private fun getMinimumCardCount(): Int {
        return boardSizes.find {
            it.id == boardSizeGroup.checkedRadioButtonId
        }?.cards ?: 1
    }

    // Проверяет значение относительно доступного количества.
    private fun updateGameCardCountLimit(availableCards: Int) {

        val currentValue = etGameCardCount.text
            .toString()
            .toIntOrNull()
            ?: 1

        val correctedValue = if (availableCards <= 0) {
            0
        } else {
            currentValue.coerceIn(
                minOf(getMinimumCardCount(), availableCards),
                availableCards
            )
        }

        val previousValue = etGameCardCount.text.toString()

        setCardCountText(correctedValue)

        if (previousValue != correctedValue.toString() && !isRestoring) {
            saveState()
        }
    }

    private fun addPlayer(name: String = "", gender: String = "") {

        val playerNumber = playerList.childCount + 1

        val playerView = LayoutInflater.from(this)
            .inflate(R.layout.item_player, playerList, false)

        val tvNumber = playerView.findViewById<TextView>(R.id.tvPlayerNumber)
        val etName = playerView.findViewById<EditText>(R.id.etPlayerName)
        val btnSavedPlayers = playerView.findViewById<ImageButton>(R.id.btnSavedPlayers)
        val btnRemove = playerView.findViewById<ImageButton>(R.id.btnRemovePlayer)
        val genderGroup = playerView.findViewById<RadioGroup>(R.id.genderGroup)

        tvNumber.text = playerNumber.toString()
        etName.hint = "Игрок $playerNumber"
        etName.setText(name)

        when (gender) {
            "M" -> genderGroup.check(R.id.maleOption)
            "F" -> genderGroup.check(R.id.femaleOption)
        }

        etName.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {}

            override fun afterTextChanged(s: Editable?) {
                if (!isRestoring) {
                    updateAvailableBoardSizes()
                    saveState()
                    savePlayerToLibrary(etName, genderGroup)
                }
            }
        })

        etName.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && !isRestoring) savePlayerToLibrary(etName, genderGroup)
        }

        btnSavedPlayers.setOnClickListener { showSavedPlayers(etName, genderGroup) }

        genderGroup.setOnCheckedChangeListener { _, _ ->
            if (!isRestoring) {
                updateAvailableBoardSizes()
                saveState()
                savePlayerToLibrary(etName, genderGroup)
            }
        }

        btnRemove.setOnClickListener {
            if (playerList.childCount > 2) {
                playerList.removeView(playerView)
                updatePlayerNumbers()
                updatePlayerCount()
                updateAvailableBoardSizes()
                saveState()
            }
        }

        playerList.addView(playerView)
        updatePlayerCount()
    }


    private fun savePlayerToLibrary(nameField: EditText, genderGroup: RadioGroup) {
        val gender = when (genderGroup.checkedRadioButtonId) {
            R.id.maleOption -> "M"
            R.id.femaleOption -> "F"
            else -> ""
        }
        SavedPlayersStore.save(this, nameField.text.toString(), gender)
    }

    private fun showSavedPlayers(nameField: EditText, genderGroup: RadioGroup) {
        val current = (0 until playerList.childCount).mapNotNull { index ->
            val row = playerList.getChildAt(index)
            val name = row.findViewById<EditText>(R.id.etPlayerName).text.toString()
            val group = row.findViewById<RadioGroup>(R.id.genderGroup)
            val gender = when (group.checkedRadioButtonId) {
                R.id.maleOption -> "M"
                R.id.femaleOption -> "F"
                else -> ""
            }
            if (name.isNotBlank() && gender.isNotBlank()) SavedPlayer(name.trim(), gender) else null
        }
        val available = SavedPlayersStore.list(this).filter { saved ->
            current.none {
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
            .setView(ScrollView(this).apply {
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
                    dialog.dismiss()
                }
            }
            val delete = ImageButton(this).apply {
                setImageResource(android.R.drawable.ic_menu_delete)
                contentDescription = "Удалить игрока " + saved.name
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setColorFilter(0xFFB9A5E8.toInt())
                setOnClickListener {
                    val confirmDialog = AlertDialog.Builder(this@GameSetupActivity)
                        .setMessage("Удалить «" + saved.name + "» из сохранённого списка?")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить") { _, _ ->
                            SavedPlayersStore.delete(this@GameSetupActivity, saved)
                            dialog.dismiss()
                            showSavedPlayers(nameField, genderGroup)
                        }
                        .create()
                    confirmDialog.show()
                    styleDialog(confirmDialog)
                }
            }
            item.addView(choose)
            item.addView(delete, LinearLayout.LayoutParams(dp(44), dp(44)))
            rows.addView(item)
        }
        dialog.show()
        styleDialog(dialog)
    }

    private fun styleDialog(dialog: AlertDialog) {
        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF21183A.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0x806C4AA1.toInt())
            }
        )
        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)
            ?.setTextColor(0xFFEDE6FF.toInt())
        dialog.findViewById<TextView>(android.R.id.message)
            ?.setTextColor(0xFFD0C7E5.toInt())
        listOf(
            AlertDialog.BUTTON_POSITIVE,
            AlertDialog.BUTTON_NEGATIVE,
            AlertDialog.BUTTON_NEUTRAL
        ).forEach { dialog.getButton(it)?.setTextColor(0xFFC9B5FF.toInt()) }
    }

    private fun updatePlayerNumbers() {

        for (i in 0 until playerList.childCount) {

            val playerView = playerList.getChildAt(i)

            playerView.findViewById<TextView>(R.id.tvPlayerNumber).text =
                (i + 1).toString()

            playerView.findViewById<EditText>(R.id.etPlayerName).hint =
                "Игрок ${i + 1}"
        }
    }

    private fun updatePlayerCount() {
        tvPlayerCount.text = playerList.childCount.toString()
    }

    private fun getSelectedSets(): ArrayList<String> {
        val selectedSets = ArrayList<String>()

        if (!isFamilyGame) {
            setIds.forEach { id ->
                if (findViewById<CheckBox>(id).isChecked) {
                    selectedSets.add(id.toString())
                }
            }
        }

        customSetCheckBoxes.forEach { checkBox ->
            if (checkBox.isChecked) selectedSets.add(checkBox.tag.toString())
        }

        return selectedSets
    }

    private fun getSelectedGameMode(): String {

        return when (gameModeGroup.checkedRadioButtonId) {
            R.id.modeTruth -> AvailableCardCounter.MODE_TRUTH
            R.id.modeAction -> AvailableCardCounter.MODE_ACTION
            else -> AvailableCardCounter.MODE_BOTH
        }
    }

    private fun getPenaltiesEnabled(): Boolean {

        return switchPenalties?.isChecked
            ?: sharedPreferences.getBoolean(settingKey("penalties_enabled"), true)
    }

    private fun refreshCustomPackCheckBoxes(selectedIds: Set<String>) {
        setsGrid.rowCount = GridLayout.UNDEFINED
        customSetCheckBoxes.forEach { setsGrid.removeView(it) }
        customSetCheckBoxes.clear()

        PackCatalogStore.list(this)
            .filter {
                it.categoryId == categoryId &&
                    it.gameId == gameId &&
                    (isFamilyGame || it.origin != PackOrigin.BUILT_IN)
            }
            .forEach { pack ->
                val checkBox = CheckBox(this).apply {
                    text = pack.name
                    tag = pack.id
                    textSize = 12f
                    setTextColor(android.graphics.Color.parseColor("#E4D9FF"))
                    buttonTintList = android.content.res.ColorStateList.valueOf(
                        android.graphics.Color.parseColor("#B69AFB")
                    )
                    isChecked = selectedIds.contains(pack.id) ||
                        (isFamilyGame && gameId != "fants" && selectedIds.isEmpty() && pack.origin == PackOrigin.BUILT_IN)
                }
                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    height = (48 * resources.displayMetrics.density).toInt()
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(4, 4, 4, 4)
                }
                setsGrid.addView(checkBox, params)
                customSetCheckBoxes.add(checkBox)
            }
    }

    private fun setupCustomSetListeners() {
        customSetCheckBoxes.forEach { checkBox ->
            checkBox.setOnCheckedChangeListener { _, _ ->
                updateAvailableBoardSizes()
                updateFantsHint()
                saveState()
            }
        }
    }

    private fun updateFantsHint() {
        val hintId = resources.getIdentifier("tvFantsHint", "id", packageName)
        if (hintId == 0) return
        val hint = findViewById<TextView>(hintId)
        if (gameId != "fants") {
            hint.visibility = View.GONE
            return
        }
        val pictcherSelected = customSetCheckBoxes.any {
            it.tag?.toString() == "builtin_fants_pictcher" && it.isChecked
        }
        hint.visibility = if (pictcherSelected) View.VISIBLE else View.GONE
        hint.text = "Для игры в Пикчер рекомендуется от 5 игроков."
    }

    // Получение количества доступных карточек.
    // Получение количества карточек с учётом игроков и допустимых пар.
    private fun getAvailableCardCount(): Int {
        if (isFamilyGame) {
            return FamilyCardPackLoader.loadSelectedCards(this, getSelectedSets()).size
        }

        val names = ArrayList<String>()
        val genders = ArrayList<String>()

        for (i in 0 until playerList.childCount) {

            val playerView = playerList.getChildAt(i)

            val enteredName = playerView.findViewById<EditText>(
                R.id.etPlayerName
            ).text.toString().trim()

            names.add(
                enteredName.ifEmpty { "Игрок ${i + 1}" }
            )

            val genderGroup = playerView.findViewById<RadioGroup>(
                R.id.genderGroup
            )

            genders.add(
                when (genderGroup.checkedRadioButtonId) {
                    R.id.maleOption -> "M"
                    R.id.femaleOption -> "F"
                    else -> ""
                }
            )
        }

        return AvailableCardCounter.calculate(
            context = this,
            selectedSets = getSelectedSets(),
            gameMode = getSelectedGameMode(),
            playerNames = names,
            playerGenders = genders,
            allowPairMM = switchPairMM.isChecked,
            allowPairMF = switchPairMF.isChecked,
            allowPairFF = switchPairFF.isChecked
        ).availableGameCardCount
    }

    // Обновление доступного количества и размеров поля.
    private fun updateAvailableBoardSizes() {

        if (!::boardSizeGroup.isInitialized) return

        val availableCards = getAvailableCardCount()

        tvAvailableCards.text =
            "Доступно карточек: $availableCards"

        // Корректируем общее количество карточек в партии.
        updateGameCardCountLimit(availableCards)

        val previousSelection = boardSizeGroup.checkedRadioButtonId

        boardSizes.forEach { size ->

            val radioButton = findViewById<RadioButton>(size.id)

            radioButton.isEnabled =
                availableCards >= size.cards
        }

        val currentSize = boardSizes.find {
            it.id == previousSelection
        }

        if (currentSize == null || availableCards < currentSize.cards) {

            val largestAvailable = boardSizes
                .filter { availableCards >= it.cards }
                .maxByOrNull { it.cards }

            if (largestAvailable != null) {
                boardSizeGroup.check(largestAvailable.id)
            } else {
                boardSizeGroup.clearCheck()
            }
        }
    }

    // Сохранение настроек.
    private fun saveState() {

        if (isRestoring) return

        sharedPreferences.edit {

            putInt("player_count", playerList.childCount)

            for (i in 0 until playerList.childCount) {

                val playerView = playerList.getChildAt(i)

                val name = playerView.findViewById<EditText>(
                    R.id.etPlayerName
                ).text.toString()

                val genderGroup = playerView.findViewById<RadioGroup>(
                    R.id.genderGroup
                )

                val gender = when (genderGroup.checkedRadioButtonId) {
                    R.id.maleOption -> "M"
                    R.id.femaleOption -> "F"
                    else -> ""
                }

                putString("player_name_$i", name)
                putString("player_gender_$i", gender)
            }

            putStringSet(
                settingKey("selected_sets"),
                getSelectedSets().toSet()
            )
            putBoolean(settingKey("equivoki_drawing"), switchEquivokiDrawing.isChecked)
            putBoolean(settingKey("equivoki_questions"), switchEquivokiQuestions.isChecked)
            putBoolean(settingKey("equivoki_opposites"), switchEquivokiOpposites.isChecked)

            putInt(
                settingKey("board_size"),
                boardSizeGroup.checkedRadioButtonId
            )

            // Общее количество карточек в партии.
            putInt(
                settingKey("game_card_count"),
                etGameCardCount.text.toString().toIntOrNull() ?: 1
            )

            // Допустимые пары.
            putBoolean(settingKey("allow_pair_mm"), switchPairMM.isChecked)
            putBoolean(settingKey("allow_pair_mf"), switchPairMF.isChecked)
            putBoolean(settingKey("allow_pair_ff"), switchPairFF.isChecked)

            // Режим игры.
            putString("game_mode", getSelectedGameMode())

            // Настройка штрафов.
            putBoolean(settingKey("penalties_enabled"), getPenaltiesEnabled())
        }
    }

    // Восстановление настроек.
    private fun restoreState() {

        isRestoring = true

        val playerCount = sharedPreferences.getInt(
            "player_count",
            2
        )

        for (i in 0 until playerCount) {

            val name = sharedPreferences.getString(
                "player_name_$i",
                ""
            ) ?: ""

            val gender = sharedPreferences.getString(
                "player_gender_$i",
                ""
            ) ?: ""

            addPlayer(name, gender)
        }

        val savedSets = sharedPreferences.getStringSet(
            settingKey("selected_sets"),
            null
        )

        if (savedSets != null) {

            setIds.forEach { id ->
                findViewById<CheckBox>(id).isChecked =
                    savedSets.contains(id.toString())
            }

            customSetCheckBoxes.forEach { checkBox ->
                checkBox.isChecked = savedSets.contains(checkBox.tag.toString())
            }
        }

        switchEquivokiDrawing.isChecked =
            sharedPreferences.getBoolean(settingKey("equivoki_drawing"), true)
        switchEquivokiQuestions.isChecked =
            sharedPreferences.getBoolean(settingKey("equivoki_questions"), true)
        switchEquivokiOpposites.isChecked =
            sharedPreferences.getBoolean(settingKey("equivoki_opposites"), true)

        val savedBoardSize = sharedPreferences.getInt(
            settingKey("board_size"),
            R.id.size5x3
        )

        if (savedBoardSize in boardSizes.map { it.id }) {
            boardSizeGroup.check(savedBoardSize)
        } else {
            boardSizeGroup.check(R.id.size5x3)
        }

        // Восстановление количества карточек.
        val savedCardCount = sharedPreferences.getInt(
            settingKey("game_card_count"),
            30
        )

        etGameCardCount.setText(savedCardCount.toString())

        // Восстановление допустимых пар.
        switchPairMM.isChecked =
            sharedPreferences.getBoolean(settingKey("allow_pair_mm"), false)

        switchPairMF.isChecked =
            sharedPreferences.getBoolean(settingKey("allow_pair_mf"), true)

        switchPairFF.isChecked =
            sharedPreferences.getBoolean(settingKey("allow_pair_ff"), false)

        // Восстановление режима игры.
        when (sharedPreferences.getString(settingKey("game_mode"), "both")) {

            "truth" -> gameModeGroup.check(R.id.modeTruth)

            "action" -> gameModeGroup.check(R.id.modeAction)

            else -> gameModeGroup.check(R.id.modeBoth)
        }

        // Восстановление настройки штрафов.
        switchPenalties?.isChecked =
            sharedPreferences.getBoolean(settingKey("penalties_enabled"), true)

        updatePlayerCount()

        isRestoring = false
    }

    // Передача настроек следующему экрану.
    private fun startGame() {

        if (gameId == "fants" && getSelectedSets().isEmpty()) {
            Toast.makeText(this, "Выбери хотя бы одну категорию", Toast.LENGTH_LONG).show()
            return
        }

        if (gameId == "equivoki" &&
            !switchEquivokiDrawing.isChecked &&
            !switchEquivokiQuestions.isChecked &&
            !switchEquivokiOpposites.isChecked
        ) {
            Toast.makeText(this, "Включи хотя бы один способ объяснения", Toast.LENGTH_LONG).show()
            return
        }

        // Для «Вечеринки» пол обязателен; семейным играм он не нужен.
        if (!isFamilyGame) for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            if (row.findViewById<RadioGroup>(R.id.genderGroup).checkedRadioButtonId == -1) {
                Toast.makeText(this, "Вернись к списку игроков и укажи пол игрока №${i + 1}", Toast.LENGTH_LONG).show()
                return
            }
        }
        val availableCards = getAvailableCardCount()

        updateAvailableBoardSizes()

        if (availableCards <= 0) {

            Toast.makeText(
                this,
                "Выбери наборы с карточками",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val selectedSize = boardSizes.find {
            it.id == boardSizeGroup.checkedRadioButtonId
        }

        if (selectedSize == null) {

            Toast.makeText(
                this,
                "Недостаточно карточек для выбранного размера поля",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val gameCardCount = etGameCardCount.text
            .toString()
            .toIntOrNull()
            ?: 1

        if (gameCardCount !in selectedSize.cards..availableCards) {

            Toast.makeText(
                this,
                "Проверь количество карточек",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val players = ArrayList<String>()
        val genders = ArrayList<String>()

        for (i in 0 until playerList.childCount) {

            val playerView = playerList.getChildAt(i)

            players.add(
                playerView.findViewById<EditText>(
                    R.id.etPlayerName
                ).text.toString()
            )

            val genderGroup = playerView.findViewById<RadioGroup>(
                R.id.genderGroup
            )

            genders.add(
                when (genderGroup.checkedRadioButtonId) {
                    R.id.maleOption -> "M"
                    R.id.femaleOption -> "F"
                    else -> ""
                }
            )
        }

        val selectedSets = getSelectedSets()
        val gameMode = getSelectedGameMode()
        val penaltiesEnabled = getPenaltiesEnabled()

        val intent = Intent(this, if (isFamilyGame) FamilyGameActivity::class.java else GameActivity::class.java).apply {

            putStringArrayListExtra("players", players)
            putStringArrayListExtra("genders", genders)
            putStringArrayListExtra("selected_sets", selectedSets)
            if (gameId == "equivoki") {
                val methods = arrayListOf<String>()
                if (switchEquivokiDrawing.isChecked) methods.add("drawing")
                if (switchEquivokiQuestions.isChecked) methods.add("questions")
                if (switchEquivokiOpposites.isChecked) methods.add("opposites")
                putStringArrayListExtra("equivoki_methods", methods)
            }
            putExtra("category_id", categoryId)
            putExtra("game_id", gameId)

            // Размер отображаемого игрового поля.
            putExtra("board_columns", selectedSize.columns)
            putExtra("board_rows", selectedSize.rows)
            putExtra("board_cards", selectedSize.cards)

            // Общее количество карточек в партии.
            putExtra("game_card_count", gameCardCount)

            // Допустимые пары.
            putExtra("allow_pair_mm", switchPairMM.isChecked)
            putExtra("allow_pair_mf", switchPairMF.isChecked)
            putExtra("allow_pair_ff", switchPairFF.isChecked)

            // Режим игры.
            putExtra("game_mode", gameMode)

            // Использовать ли штрафы.
            putExtra("penalties_enabled", penaltiesEnabled)
        }

        for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            savePlayerToLibrary(
                row.findViewById(R.id.etPlayerName),
                row.findViewById(R.id.genderGroup)
            )
        }
        saveState()
        startActivity(intent)
    }

    override fun onPause() {
        for (i in 0 until playerList.childCount) {
            val row = playerList.getChildAt(i)
            savePlayerToLibrary(
                row.findViewById(R.id.etPlayerName),
                row.findViewById(R.id.genderGroup)
            )
        }
        super.onPause()
        saveState()
    }
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}


