package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ResearchCollectionItem(
    val id: String = "rci_${UUID.randomUUID().toString().take(8)}",
    val title: String,
    val url: String,
    val domain: String,
    val summaryNote: String,
    val queryContext: String,
    val savedAtMs: Long = System.currentTimeMillis()
)

data class ResearchCollection(
    val id: String = "col_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val description: String = "",
    val items: List<ResearchCollectionItem> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Local-First One-Tap Research Collections Store with Shareable Markdown & Multi-Page PDF Guide Export.
 * Stores collections strictly on-device in SharedPreferences JSON (zero login required, zero storage permissions).
 */
object PivaResearchCollectionsStore {

    private const val PREFS_NAME = "piva_research_collections_v1"
    private const val KEY_JSON = "collections_json"

    @Volatile
    private var appContext: Context? = null

    private val _collections = MutableStateFlow<List<ResearchCollection>>(defaultCollections())
    val collections: StateFlow<List<ResearchCollection>> = _collections.asStateFlow()

    private fun defaultCollections(): List<ResearchCollection> = listOf(
        ResearchCollection(
            id = "col_general_research",
            name = "Quick Research",
            description = "Saved answers, citations & verified web sources"
        )
    )

    fun initialize(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { deserialize(raw) }.getOrNull()
            if (!parsed.isNullOrEmpty()) {
                _collections.value = parsed
            }
        }
    }

    fun createCollection(name: String, description: String = ""): ResearchCollection {
        val cleanName = name.trim().ifBlank { "Untitled Research" }.take(40)
        val created = ResearchCollection(
            name = cleanName,
            description = description.trim().take(120)
        )
        _collections.value = listOf(created) + _collections.value
        persist()
        return created
    }

    fun deleteCollection(collectionId: String) {
        val remaining = _collections.value.filterNot { it.id == collectionId }
        _collections.value = remaining.ifEmpty { defaultCollections() }
        persist()
    }

    fun saveItemToCollection(
        collectionId: String? = null,
        title: String,
        url: String,
        domain: String,
        summaryNote: String,
        queryContext: String
    ): ResearchCollection {
        val current = _collections.value.ifEmpty { defaultCollections() }
        val targetId = collectionId ?: current.first().id
        val newItem = ResearchCollectionItem(
            title = title.trim().ifBlank { domain },
            url = url.trim(),
            domain = domain.trim().lowercase(Locale.US).removePrefix("www."),
            summaryNote = summaryNote.trim().take(600),
            queryContext = queryContext.trim().take(120)
        )
        var updatedTarget: ResearchCollection? = null
        val updatedList = current.map { col ->
            if (col.id == targetId) {
                val deduped = col.items.filterNot { it.url.equals(newItem.url, ignoreCase = true) && it.title == newItem.title }
                val next = col.copy(items = listOf(newItem) + deduped, updatedAtMs = System.currentTimeMillis())
                updatedTarget = next
                next
            } else {
                col
            }
        }
        _collections.value = updatedList
        persist()
        return updatedTarget ?: updatedList.first()
    }

    fun removeItemFromCollection(collectionId: String, itemId: String) {
        _collections.value = _collections.value.map { col ->
            if (col.id == collectionId) {
                col.copy(items = col.items.filterNot { it.id == itemId }, updatedAtMs = System.currentTimeMillis())
            } else {
                col
            }
        }
        persist()
    }

    fun exportCollectionAsMarkdown(collection: ResearchCollection): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(collection.updatedAtMs))
        return buildString {
            appendLine("# ${collection.name}")
            if (collection.description.isNotBlank()) {
                appendLine("> ${collection.description}")
            }
            appendLine()
            appendLine("*Exported from Piva Search • $dateStr • ${collection.items.size} verified sources*")
            appendLine()
            appendLine("---")
            appendLine()
            if (collection.items.isEmpty()) {
                appendLine("_No items saved yet._")
            } else {
                collection.items.forEachIndexed { idx, item ->
                    appendLine("## ${idx + 1}. ${item.title}")
                    if (item.url.isNotBlank()) {
                        appendLine("- **Source:** [${item.domain.ifBlank { item.url }}](${item.url})")
                    }
                    if (item.queryContext.isNotBlank()) {
                        appendLine("- **Research Query:** `${item.queryContext}`")
                    }
                    if (item.summaryNote.isNotBlank()) {
                        appendLine()
                        appendLine(item.summaryNote)
                    }
                    appendLine()
                }
            }
        }
    }

    /**
     * Generates a clean multi-page A4 PDF guide in the app's cache directory (zero storage permissions needed)
     * ready to view or share via FileProvider / Android Share Sheet.
     */
    fun exportCollectionAsPdfFile(context: Context, collection: ResearchCollection): Result<File> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val maxTextWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 64, 175)
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 52f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - 48f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 52f
            }
        }

        fun drawWrapped(text: String, paint: Paint, lineHeight: Float) {
            val words = text.replace("\n", " ").split(Regex("\\s+")).filter { it.isNotBlank() }
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxTextWidth && line.isNotEmpty()) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), margin, y, paint)
                    y += lineHeight
                    line = StringBuilder(word)
                } else {
                    line = StringBuilder(candidate)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), margin, y, paint)
                y += lineHeight
            }
        }

        drawWrapped("Piva Research Guide — ${collection.name}", titlePaint, 24f)
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(collection.updatedAtMs))
        drawWrapped("Generated $dateStr • ${collection.items.size} saved sources & notes", metaPaint, 16f)
        if (collection.description.isNotBlank()) {
            drawWrapped(collection.description, metaPaint, 16f)
        }
        y += 10f

        collection.items.forEachIndexed { idx, item ->
            ensureSpace(56f)
            drawWrapped("${idx + 1}. ${item.title}", headingPaint, 18f)
            if (item.url.isNotBlank()) {
                drawWrapped("Source: ${item.url}", metaPaint, 14f)
            }
            if (item.queryContext.isNotBlank()) {
                drawWrapped("Query: ${item.queryContext}", metaPaint, 14f)
            }
            if (item.summaryNote.isNotBlank()) {
                drawWrapped(item.summaryNote, bodyPaint, 15f)
            }
            y += 10f
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "research_guides").apply { mkdirs() }
        val safeName = collection.name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").take(32).ifBlank { "guide" }
        val outFile = File(dir, "piva_${safeName}_${System.currentTimeMillis() % 10000}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun persist() {
        val ctx = appContext ?: return
        runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_JSON, serialize(_collections.value))
                .apply()
        }
    }

    private fun serialize(list: List<ResearchCollection>): String {
        val arr = JSONArray()
        list.forEach { col ->
            val obj = JSONObject().apply {
                put("id", col.id)
                put("name", col.name)
                put("description", col.description)
                put("updatedAtMs", col.updatedAtMs)
                val itemsArr = JSONArray()
                col.items.forEach { item ->
                    itemsArr.put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("title", item.title)
                            put("url", item.url)
                            put("domain", item.domain)
                            put("summaryNote", item.summaryNote)
                            put("queryContext", item.queryContext)
                            put("savedAtMs", item.savedAtMs)
                        }
                    )
                }
                put("items", itemsArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun deserialize(raw: String): List<ResearchCollection> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (j in 0 until itemsArr.length()) {
                        val io = itemsArr.optJSONObject(j) ?: continue
                        add(
                            ResearchCollectionItem(
                                id = io.optString("id"),
                                title = io.optString("title"),
                                url = io.optString("url"),
                                domain = io.optString("domain"),
                                summaryNote = io.optString("summaryNote"),
                                queryContext = io.optString("queryContext"),
                                savedAtMs = io.optLong("savedAtMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
                add(
                    ResearchCollection(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        description = obj.optString("description"),
                        items = items,
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }
    }
}
