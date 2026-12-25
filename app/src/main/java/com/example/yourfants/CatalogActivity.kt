package com.example.yourfants

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

class CatalogActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout
    private var openedPackId: String? = null
    private var selectedCategoryId: String = "party"
    private var selectedGameId: String = PackCatalogStore.GAME_ID
    private var currentScreen: String = "categories"

    private val importDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) importSelectedFile(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderCategoryList()
        if (intent.getBooleanExtra("open_import", false)) {
            importDocument.launch(arrayOf("application/json", "text/*", "*/*"))
        }
    }

    private fun createRoot(title: String): LinearLayout {
        val scroll = ScrollView(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0D0E1E.toInt(), 0xFF21183A.toInt(), 0xFF11152B.toInt())
            )
            isFillViewport = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(content)
        setContentView(scroll)

        addText(title, 23f, true)
        addButton("‹ Назад") {
            if (openedPackId != null) {
                openedPackId = null
                renderPackList()
            } else when (currentScreen) {
                "packs" -> renderGameList()
                "games" -> renderCategoryList()
                else -> finish()
            }
        }
        return content
    }

    private fun renderCategoryList() {
        currentScreen = "categories"
        selectedGameId = ""
        createRoot("Редактор игр")
        addText("Выберите игру для редактирования", 14f, false)
        addButton("Вечеринка") { selectedCategoryId = "party"; renderGameList() }
        addButton("Пары") {
            selectedCategoryId = "couples"
            AlertDialog.Builder(this)
                .setTitle("Режимы для пар")
                .setMessage("Раздел подготовлен. Список режимов и их содержимое добавим после согласования.")
                .setPositiveButton("Понятно", null)
                .show()
        }
        addButton("Игры") { selectedCategoryId = "games"; renderGameList() }
    }

    private fun renderGameList() {
        currentScreen = "games"
        selectedGameId = ""
        createRoot(if (selectedCategoryId == "party") "Вечеринка" else "Игры")
        if (selectedCategoryId == "party") {
            // «Вечеринка» — самостоятельная игра, без промежуточного выбора.
            selectedGameId = PackCatalogStore.GAME_ID
            renderPackList()
            return
        } else {
            listOf(
                "crocodile" to "Крокодил",
                "picture" to "Пикчер",
                "fants" to "Фанты",
                "elias" to "Элиас",
                "equivoki" to "Экивоки"
            ).forEach { (id, title) ->
                addButton(title) {
                    selectedGameId = id
                    renderPackList()
                }
            }
        }
    }

    private fun renderPackList() {
        currentScreen = "packs"
        openedPackId = null
        val title = when (selectedCategoryId) {
            "party" -> "Наборы «Вечеринка»"
            "games" -> when (selectedGameId) {
                "crocodile" -> "Крокодил"
                "picture" -> "Пикчер"
                "fants" -> "Фанты"
                "elias" -> "Элиас"
                "equivoki" -> "Экивоки"
                else -> "Игры"
            }
            else -> "Наборы"
        }
        createRoot(title)
        addText("Выбери набор или создай собственный.", 13f, false)

        addButton("＋ Создать набор") { showPackEditor(null) }
        addButton("⇧ Импортировать набор из JSON") {
            importDocument.launch(arrayOf("application/json", "text/*", "*/*"))
        }

        val packs = PackCatalogStore.list(this)
            .filter { it.categoryId == selectedCategoryId && it.gameId == selectedGameId }
        if (packs.isEmpty()) {
            addText("Пока нет наборов. Создай новый или импортируй его из файла.", 13f, false)
        }
        packs.forEach { pack ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(actionButton(pack.name) { renderPack(pack.id) },
                LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(8) })
            row.addView(Button(this).apply {
                text = "×"
                textSize = 23f
                isAllCaps = false
                setTextColor(0xFFFFB8C2.toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(0xFF29263D.toInt())
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), 0x80B85B78.toInt())
                }
                contentDescription = "Удалить набор " + pack.name
                setOnClickListener { confirmDeletePack(pack.id, pack.name) }
            }, LinearLayout.LayoutParams(dp(52), dp(52)))
            content.addView(row, verticalParams())
        }
    }

    private fun renderPack(packId: String) {
        val pack = PackCatalogStore.list(this).firstOrNull { it.id == packId }
        val json = PackCatalogStore.readPack(this, packId)
        if (pack == null || json == null) {
            Toast.makeText(this, "Не удалось открыть набор", Toast.LENGTH_SHORT).show()
            renderPackList()
            return
        }

        currentScreen = "pack"
        openedPackId = packId
        createRoot(pack.name)
        if (pack.description.isNotBlank()) addText(pack.description, 13f, false)

        val editable = true
        val cardsByType = if (selectedGameId == PackCatalogStore.GAME_ID) {
            listOf("action" to "Действия", "truth" to "Правда", "penalty" to "Штрафы")
        } else {
            listOf("cards" to "Карточки")
        }

        cardsByType.forEach { (type, title) ->
            val cards = readSection(json, type)
            addText("$title (${cards.length()})", 17f, true)
            for (i in 0 until cards.length()) {
                val card = cards.optJSONObject(i) ?: continue
                val cardText = card.optString("text").trim()
                if (cardText.isBlank()) continue
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(0xFF29263D.toInt())
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(1), 0x806C4AA1.toInt())
                    }
                }
                item.addView(TextView(this).apply {
                    text = cardText
                    textSize = 14f
                    setTextColor(android.graphics.Color.WHITE)
                })
                if (card.optString("description").isNotBlank()) {
                    item.addView(TextView(this).apply {
                        text = card.optString("description")
                        textSize = 12f
                        setTextColor(0xFFB9B2C9.toInt())
                    })
                }
                val forbiddenText = card.optJSONArray("forbidden")?.let { values ->
                    (0 until values.length()).joinToString("\\n") { "• " + values.optString(it) }
                }.orEmpty()
                val requiredText = card.optJSONArray("required")?.let { values ->
                    (0 until values.length()).joinToString("\\n") { "• " + values.optString(it) }
                }.orEmpty()
                if (forbiddenText.isNotBlank()) item.addView(TextView(this).apply {
                    text = "НЕЛЬЗЯ\\n$forbiddenText"
                    textSize = 12f
                    setTextColor(0xFFFFB8C2.toInt())
                    setPadding(0, dp(7), 0, 0)
                })
                if (requiredText.isNotBlank()) item.addView(TextView(this).apply {
                    text = "ОБЯЗАТЕЛЬНО\\n$requiredText"
                    textSize = 12f
                    setTextColor(0xFFA8E8D2.toInt())
                    setPadding(0, dp(7), 0, 0)
                })
                item.addView(actionButton("Редактировать") {
                    showCardEditor(packId, type, card, card.optString("id"))
                })
                item.addView(actionButton("Удалить карточку") {
                        AlertDialog.Builder(this@CatalogActivity)
                            .setMessage("Удалить эту карточку?")
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Удалить") { _, _ ->
                                val updated = PackCatalogStore.readPack(this@CatalogActivity, packId)
                                    ?: return@setPositiveButton
                                val section = readSection(updated, type)
                                removeCard(section, card.optString("id"))
                                replaceSection(updated, type, section)
                                runCatching {
                                    PackCatalogStore.saveManualPack(this@CatalogActivity, packId, updated)
                                }.onSuccess { renderPack(packId) }
                                    .onFailure {
                                        Toast.makeText(this@CatalogActivity, it.message ?: "Не удалось удалить", Toast.LENGTH_LONG).show()
                                    }
                            }.show()
                })
                content.addView(item, verticalParams())
            }
        }

        if (editable) {
            addButton("＋ Добавить карточку") {
                showCardEditor(packId, if (selectedGameId == PackCatalogStore.GAME_ID) "action" else "cards", null, null)
            }
            addButton("Изменить название и описание") { showPackEditor(packId) }
        }

        addButton("Удалить набор") { confirmDeletePack(packId, pack.name) }
    }

    private fun confirmDeletePack(packId: String, packName: String) {
        val dialog = AlertDialog.Builder(this)
            .setMessage("Удалить набор «" + packName + "»?")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                PackCatalogStore.deletePack(this, packId)
                Toast.makeText(this, "Набор удалён", Toast.LENGTH_SHORT).show()
                renderPackList()
            }.create()
        dialog.show()
        styleDialog(dialog)
    }

    private fun showPackEditor(packId: String?) {
        val existing = packId?.let { PackCatalogStore.readPack(this, it) }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFF21183A.toInt())
        }
        val name = field("Название набора", existing?.optString("name").orEmpty())
        val description = field("Описание", existing?.optString("description").orEmpty())
        form.addView(name)
        form.addView(description)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (packId == null) "Новый набор" else "Изменить набор")
            .setView(form)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val packName = name.text.toString().trim()
                if (packName.isBlank()) {
                    name.error = "Укажи название"
                    return@setOnClickListener
                }
                try {
                    if (packId == null) {
                        val id = PackCatalogStore.createManualPack(
                            this, packName, description.text.toString(),
                            selectedCategoryId, selectedGameId
                        )
                        openedPackId = id
                        renderPack(id)
                    } else {
                        existing?.put("name", packName)
                        existing?.put("description", description.text.toString().trim())
                        PackCatalogStore.saveManualPack(this, packId, existing!!)
                        renderPack(packId)
                    }
                    dialog.dismiss()
                } catch (e: Exception) {
                    Toast.makeText(this, e.message ?: "Не удалось сохранить", Toast.LENGTH_LONG).show()
                }
            }
        }
        dialog.show()
        styleDialog(dialog)
    }

    private fun showCardEditor(
        packId: String,
        type: String,
        original: JSONObject?,
        originalId: String?
    ) {
        val pack = PackCatalogStore.readPack(this, packId) ?: return
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFF21183A.toInt())
        }
        val cardTypes = if (selectedGameId == PackCatalogStore.GAME_ID) {
            listOf("action", "truth", "penalty")
        } else {
            listOf("cards")
        }
        val cardTypeLabels = if (selectedGameId == PackCatalogStore.GAME_ID) {
            listOf("Действие", "Правда", "Штраф")
        } else {
            listOf("Карточка")
        }
        val typeSpinner = Spinner(this).apply {
            adapter = object : ArrayAdapter<String>(
                this@CatalogActivity,
                android.R.layout.simple_spinner_item,
                cardTypeLabels
            ) {
                override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                    spinnerLabel(cardTypeLabels[position])

                override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View =
                    spinnerLabel(cardTypeLabels[position], dropdown = true)
            }
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF29263D.toInt())
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), 0x806C4AA1.toInt())
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setSelection(cardTypes.indexOf(type).coerceAtLeast(0))
            visibility = if (cardTypes.size == 1) View.GONE else View.VISIBLE
        }
        val text = field("Текст карточки", original?.optString("text").orEmpty(), true)
        form.addView(typeSpinner)
        form.addView(text)

        val extraFields = linkedMapOf(
            "description" to ("Описание" to field("Описание", original?.optString("description").orEmpty(), true)),
            "forbidden" to ("Запреты" to field(
                "Что запрещено (каждое условие с новой строки)", readArray(original, "forbidden"), true
            )),
            "required" to ("Предписания" to field(
                "Что обязательно делать (каждое условие с новой строки)", readArray(original, "required"), true
            )),
            "note" to ("Примечание" to field("Примечание", original?.optString("note").orEmpty(), true))
        )
        val addedFields = linkedSetOf<String>()

        // Старые заполненные параметры сразу отображаются. Пустые JSON-поля
        // не считаются добавленными; пробелы по краям не учитываются.
        extraFields.forEach { (key, entry) ->
            if (entry.second.text.toString().trim().isNotEmpty()) {
                addedFields.add(key)
                form.addView(entry.second)
            }
        }

        val addParameterButton = actionButton("＋ Добавить параметр") {}
        if (addedFields.size == extraFields.size) {
            addParameterButton.visibility = View.GONE
        }
        form.addView(addParameterButton)

        // Повторное нажатие «+» не предлагает уже выбранные параметры.
        // Если пользователь очистил поле, оно остаётся в форме этой сессии,
        // но после сохранения пустое значение не будет отображаться при новом открытии.
        addParameterButton.setOnClickListener {
            val available = extraFields.keys.filterNot { addedFields.contains(it) }
            if (available.isEmpty()) {
                Toast.makeText(this, "Все дополнительные параметры уже добавлены", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val labels = available.map { extraFields.getValue(it).first }.toTypedArray()
            val picker = AlertDialog.Builder(this)
                .setTitle("Дополнительные параметры")
                .setItems(labels) { _, which ->
                    val key = available[which]
                    if (addedFields.add(key)) {
                        val input = extraFields.getValue(key).second
                        val buttonIndex = form.indexOfChild(addParameterButton)
                        form.addView(input, buttonIndex)
                        if (addedFields.size == extraFields.size) {
                            addParameterButton.visibility = View.GONE
                        }
                    }
                }
                .setNegativeButton("Отмена", null)
                .create()
            picker.show()
            styleDialog(picker)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (original == null) "Новая карточка" else "Редактировать карточку")
            .setView(ScrollView(this).apply {
                setBackgroundColor(0xFF21183A.toInt())
                addView(form)
            })
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val cardText = text.text.toString().trim()
                if (cardText.isBlank()) {
                    text.error = "Текст карточки обязателен"
                    return@setOnClickListener
                }
                val newType = cardTypes[typeSpinner.selectedItemPosition]
                val duplicate = cardTypes.any { sectionId ->
                    val cards = readSection(pack, sectionId)
                    (0 until cards.length()).any { index ->
                        val item = cards.optJSONObject(index) ?: return@any false
                        item.optString("id") != originalId &&
                            normalize(item.optString("text")) == normalize(cardText)
                    }
                }
                if (duplicate) {
                    text.error = "Такая карточка уже есть в этом разделе"
                    return@setOnClickListener
                }

                val card = JSONObject().apply {
                    put("id", originalId ?: java.util.UUID.randomUUID().toString())
                    put("text", cardText)
                    put("description", extraFields.getValue("description").second.text.toString().trim())
                    put("forbidden", lines(extraFields.getValue("forbidden").second.text.toString()))
                    put("required", lines(extraFields.getValue("required").second.text.toString()))
                    put("note", extraFields.getValue("note").second.text.toString().trim())
                }

                val oldType = type
                if (original != null) {
                    val oldSection = readSection(pack, oldType)
                    removeCard(oldSection, originalId)
                    if (oldType != newType) replaceSection(pack, oldType, oldSection)
                }
                val section = readSection(pack, newType)
                section.put(card)
                replaceSection(pack, newType, section)

                try {
                    PackCatalogStore.saveManualPack(this, packId, pack)
                    dialog.dismiss()
                    renderPack(packId)
                } catch (e: Exception) {
                    Toast.makeText(this, e.message ?: "Не удалось сохранить карточку", Toast.LENGTH_LONG).show()
                }
            }
        }
        dialog.show()
        styleDialog(dialog)
    }

    private fun spinnerLabel(value: String, dropdown: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(0xFFEDE6FF.toInt())
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            if (dropdown) setBackgroundColor(0xFF29263D.toInt())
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

    private fun importSelectedFile(uri: Uri) {
        try {
            val source = contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
                ?: error("Не удалось прочитать файл")
            val id = PackCatalogStore.importPack(this, source, selectedCategoryId, selectedGameId)
            Toast.makeText(this, "Набор импортирован", Toast.LENGTH_SHORT).show()
            renderPack(id)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Ошибка импорта: ${e.message ?: "неверный JSON"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun readSection(pack: JSONObject, id: String): JSONArray {
        pack.optJSONArray(id)?.let { return it }
        pack.optJSONObject(id)?.optJSONArray("cards")?.let { return it }
        val sections = pack.optJSONObject("sections")
        sections?.optJSONArray(id)?.let { return it }
        sections?.optJSONObject(id)?.optJSONArray("cards")?.let { return it }
        pack.optJSONArray("sections")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val sectionId = item.optString("id").ifBlank { item.optString("type") }
                if (sectionId == id) return item.optJSONArray("cards") ?: JSONArray()
            }
        }
        return JSONArray()
    }

    private fun replaceSection(pack: JSONObject, id: String, cards: JSONArray) {
        pack.put(id, cards)
        pack.optJSONObject("sections")?.remove(id)
    }

    private fun removeCard(array: JSONArray, id: String?) {
        if (id == null) return
        val kept = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optString("id") != id) kept.put(item)
        }
        for (i in array.length() - 1 downTo 0) array.remove(i)
        for (i in 0 until kept.length()) array.put(kept.get(i))
    }

    private fun readArray(json: JSONObject?, key: String): String {
        val array = json?.optJSONArray(key) ?: return ""
        return (0 until array.length()).joinToString("\n") { array.optString(it) }
    }

    private fun lines(value: String): JSONArray =
        JSONArray(value.lines().map { it.trim() }.filter { it.isNotBlank() })

    private fun normalize(value: String): String =
        SavedPlayersStore.normalize(value)

    private fun field(hintText: String, value: String, multiline: Boolean = false) =
        EditText(this).apply {
            hint = hintText
            setText(value)
            textSize = 14f
            setTextColor(0xFFEDE6FF.toInt())
            setHintTextColor(0xFFAAA0C2.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF29263D.toInt())
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), 0x806C4AA1.toInt())
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            if (multiline) {
                minLines = 2
                maxLines = 5
                gravity = Gravity.TOP
            }
        }

    private fun actionButton(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 13f
            setTextColor(0xFFE4D9FF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF29263D.toInt())
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), 0x806C4AA1.toInt())
            }
            setOnClickListener { action() }
        }

    private fun addText(value: String, size: Float, bold: Boolean) {
        content.addView(TextView(this).apply {
            text = value
            textSize = size
            setTextColor(android.graphics.Color.WHITE)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(8))
        })
    }

    private fun addButton(value: String, action: () -> Unit) {
        content.addView(Button(this).apply {
            text = value
            isAllCaps = false
            textSize = 14f
            setTextColor(0xFFE4D9FF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF29263D.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x806C4AA1.toInt())
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            minHeight = dp(48)
            setOnClickListener { action() }
        }, verticalParams())
    }

    private fun verticalParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(8) }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
