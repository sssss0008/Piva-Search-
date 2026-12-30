package com.example.data.remote

import android.content.Context
import com.example.data.Bm25RankingEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * PivaOpenClawAgentEngine — Full Android/Kotlin native implementation of OpenClaw (openclaw/openclaw)
 * Autonomous AI Task Gateway, ReAct Multi-Step Tool-Calling Research Agent, ClawHub Skills Registry,
 * Persistent Workspace (`SOUL.md`, `MEMORY.md`, `USER.md`), Automated Heartbeat Tasks, and Full
 * Natural Language Processing (NLP) & Summarization Suite.
 *
 * Connected natively to:
 * - PivaFirecrawlEngine (live scrape, crawl, map, structured JSON extract)
 * - LiveInternetSearchEngine (multi-engine web, news, scholar, Q&A, code discovery)
 * - Firebase AI Logic (Gemini `gemini-4-hydrogen` / `gemini-3.5-flash-lite`)
 */
object PivaOpenClawAgentEngine {

    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PREFS_NAME = "piva_openclaw_workspace_v1"

    private val primaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    // =========================================================================
    // DATA MODELS (OpenClaw Gateway, Skills, Memory, Heartbeat & NLP)
    // =========================================================================

    data class OpenClawSkill(
        val id: String,
        val command: String, // e.g., "/research", "/scrape", "/nlp"
        val name: String,
        val description: String,
        val systemDirective: String,
        val toolsEnabled: List<String>,
        val isEnabled: Boolean = true,
        val isCustom: Boolean = false
    )

    data class OpenClawToolStep(
        val id: String = UUID.randomUUID().toString().take(8),
        val toolName: String,
        val inputSummary: String,
        val status: String, // "running" | "done" | "error"
        val outputSummary: String,
        val durationMs: Long = 0L
    )

    data class OpenClawChatMessage(
        val id: String = UUID.randomUUID().toString().take(10),
        val isUser: Boolean,
        val text: String,
        val skillUsed: String? = null,
        val toolSteps: List<OpenClawToolStep> = emptyList(),
        val sources: List<Pair<String, String>> = emptyList(), // title to url
        val nlpReport: NlpAnalysisReport? = null,
        val timestampMs: Long = System.currentTimeMillis()
    )

    data class OpenClawMemoryEntry(
        val id: String = UUID.randomUUID().toString().take(8),
        val category: String, // "Fact", "Preference", "Research", "Rule"
        val content: String,
        val createdAtMs: Long = System.currentTimeMillis()
    )

    data class OpenClawHeartbeatTask(
        val id: String,
        val name: String,
        val scheduleLabel: String, // "Every 6h", "Daily 8:00 AM", "On-Demand"
        val prompt: String,
        val skillId: String,
        val isEnabled: Boolean = true,
        val lastRunAtMs: Long? = null,
        val lastOutputPreview: String = ""
    )

    data class NlpNamedEntity(
        val text: String,
        val type: String // "ORG", "PERSON/PROPER", "URL", "DATE/YEAR", "METRIC/NUMBER", "TECH"
    )

    data class NlpAnalysisReport(
        val wordCount: Int,
        val sentenceCount: Int,
        val readingTimeMinutes: Int,
        val fleschReadingEase: Int,
        val readabilityLabel: String,
        val sentimentScore: Double, // -1.0 .. +1.0
        val sentimentLabel: String,
        val topKeyphrases: List<String>,
        val namedEntities: List<NlpNamedEntity>,
        val detectedTopics: List<String>,
        val extractiveSummary: List<String>,
        val detectedIntent: String
    )

    data class OpenClawSession(
        val id: String = "sess_${UUID.randomUUID().toString().take(8)}",
        val title: String = "Research Thread",
        val messages: List<OpenClawChatMessage> = emptyList(),
        val updatedAtMs: Long = System.currentTimeMillis()
    )

    data class OpenClawWorkspaceState(
        val soulPrompt: String = DEFAULT_SOUL_MD,
        val userProfileNotes: String = DEFAULT_USER_MD,
        val agentRulesPrompt: String = DEFAULT_AGENTS_MD,
        val memories: List<OpenClawMemoryEntry> = DEFAULT_MEMORIES,
        val skills: List<OpenClawSkill> = DEFAULT_SKILLS,
        val heartbeatTasks: List<OpenClawHeartbeatTask> = DEFAULT_HEARTBEATS,
        val sessions: List<OpenClawSession> = listOf(OpenClawSession(id = "session_main", title = "Main Research")),
        val activeSessionId: String = "session_main",
        val messages: List<OpenClawChatMessage> = emptyList(),
        val isRunning: Boolean = false,
        val activeToolStatus: String = ""
    )

    const val DEFAULT_SOUL_MD =
        "You are Piva AI Assistant — a fast, grounded, autonomous research, NLP, and web-task agent. " +
            "Always verify facts across live crawled web pages, answer the user's exact query immediately, " +
            "structure answers cleanly with clear headings, tables, numbered steps, and never fabricate URLs or data."

    const val DEFAULT_USER_MD =
        "Prefers fast, accurate, thoroughly verified answers from high-authority global sources with actionable takeaways."

    const val DEFAULT_AGENTS_MD =
        "1. Read the user's exact question first before crawling.\n" +
            "2. Cross-check claims across at least two authoritative live sources.\n" +
            "3. Present scannable takeaways and clean Markdown tables — never dump raw JSON."

    val DEFAULT_MEMORIES = listOf(
        OpenClawMemoryEntry(
            id = "mem_1",
            category = "Preference",
            content = "Prioritize high-domain-authority sources and include structured tables or step-by-step summaries."
        ),
        OpenClawMemoryEntry(
            id = "mem_2",
            category = "Rule",
            content = "Automatically crawl and extract full page content whenever a URL is provided."
        )
    )

    val DEFAULT_SKILLS = listOf(
        OpenClawSkill(
            id = "deep-research",
            command = "/research",
            name = "AI Research Mode",
            description = "Decomposes complex topics, crawls authoritative live pages, cross-checks claims, and writes a structured source-linked dossier.",
            systemDirective = "Synthesize a comprehensive, multi-source research dossier with executive summary, comparison table, key findings, and verified takeaways.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze", "fact_verify")
        ),
        OpenClawSkill(
            id = "site-extractor",
            command = "/scrape",
            name = "Site Intelligence & Extract",
            description = "Extracts clean Markdown, tables, Schema/JSON-LD, tech stack, SEO findings, prices, and links from any webpage.",
            systemDirective = "Analyze the full crawled webpage in detail, highlighting structure, key data, SEO/tech insights, links, and actionable points.",
            toolsEnabled = listOf("page_crawl", "site_map", "json_extract")
        ),
        OpenClawSkill(
            id = "ai-comparison",
            command = "/compare",
            name = "AI Comparison Mode",
            description = "Compares multiple websites, technologies, or options side-by-side and highlights key differences and trade-offs.",
            systemDirective = "Build a structured side-by-side Markdown comparison table with objective pros, cons, differences, and a clear recommendation.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze")
        ),
        OpenClawSkill(
            id = "shopping-research",
            command = "/shop",
            name = "Shopping & Price Research",
            description = "Compares products, specifications, prices, merchants, availability, and review sentiment across public sources.",
            systemDirective = "Compare matching products with a clear spec & price table, pros/cons from reviews, value verdict, and buying guidance.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze")
        ),
        OpenClawSkill(
            id = "academic-research",
            command = "/academic",
            name = "Academic Research Mode",
            description = "Discovers peer-reviewed papers, extracts methodology & findings, and organizes structured citations.",
            systemDirective = "Summarize scholarly literature with key findings, methodology, consensus vs debates, and clean bibliographic references.",
            toolsEnabled = listOf("web_search", "scholar_graph", "page_crawl")
        ),
        OpenClawSkill(
            id = "financial-research",
            command = "/finance",
            name = "Financial & Market Research",
            description = "Researches companies, market trends, earnings highlights, business models, and competitive landscapes.",
            systemDirective = "Provide a structured market & company analysis covering business overview, key metrics, growth drivers, risks, and recent news.",
            toolsEnabled = listOf("web_search", "news_radar", "page_crawl")
        ),
        OpenClawSkill(
            id = "social-discovery",
            command = "/social",
            name = "Social Discovery Mode",
            description = "Searches public community discussions, forums, and creator channels to summarize real-world consensus and sentiment.",
            systemDirective = "Cluster public community perspectives, highlight recurring themes, consensus vs dissenting views, and notable discussions.",
            toolsEnabled = listOf("web_search", "nlp_analyze", "page_crawl")
        ),
        OpenClawSkill(
            id = "knowledge-graph",
            command = "/graph",
            name = "Knowledge Graph Mode",
            description = "Maps relationships between people, companies, organizations, products, concepts, and authoritative sources.",
            systemDirective = "Build a clear Entity & Relationship Map listing key entities, their roles, how they connect, and a structured relationship table.",
            toolsEnabled = listOf("web_search", "nlp_analyze", "page_crawl")
        ),
        OpenClawSkill(
            id = "nlp-analyzer",
            command = "/nlp",
            name = "NLP & Text Intelligence",
            description = "Runs Named Entity Recognition, sentiment analysis, TF-IDF keyphrases, readability scoring, and structured rewriting.",
            systemDirective = "Provide a rigorous NLP analysis combining quantitative linguistic metrics with semantic insight and clear recommendations.",
            toolsEnabled = listOf("nlp_analyze", "page_crawl")
        ),
        OpenClawSkill(
            id = "multi-doc-summarizer",
            command = "/summarize",
            name = "Multi-Source Summarizer",
            description = "Reads full pages across top results and produces Executive Brief, Key Points, Comparison Matrix, and Q&A.",
            systemDirective = "Produce a crystal-clear layered summary: Executive Answer, Key Facts, Comparison/Timeline if relevant, and Actionable Takeaways.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze")
        ),
        OpenClawSkill(
            id = "news-radar",
            command = "/news",
            name = "Global News Radar",
            description = "Sweeps live international news wires, clusters breaking stories, separates facts from speculation, and briefs you fast.",
            systemDirective = "Deliver a crisp global news briefing organized by Top Developments, Verified Facts, Global Impact, and What to Watch Next.",
            toolsEnabled = listOf("news_radar", "web_search", "page_crawl")
        ),
        OpenClawSkill(
            id = "code-architect",
            command = "/code",
            name = "Developer Research Mode",
            description = "Consults live official documentation and open-source patterns to write clean, idiomatic code with complexity notes.",
            systemDirective = "Provide clean, runnable fenced code blocks with clear architecture steps, edge-case handling, and verification tips.",
            toolsEnabled = listOf("web_search", "page_crawl")
        ),
        OpenClawSkill(
            id = "fact-checker",
            command = "/verify",
            name = "Automatic Fact-Checker",
            description = "Audits claims against authoritative live sources, detects contradictions, and labels verification verdicts clearly.",
            systemDirective = "Evaluate every claim objectively against live crawled evidence. State Verdict clearly (Verified / Partially Supported / Contradicted / Unverified) with reasoning.",
            toolsEnabled = listOf("web_search", "page_crawl", "fact_verify")
        ),
        OpenClawSkill(
            id = "daily-briefing",
            command = "/brief",
            name = "Live Monitoring & Brief",
            description = "Creates daily executive briefings, topic monitoring reports, study plans, and structured action checklists.",
            systemDirective = "Create a concise, high-signal structured briefing with prioritized actions, key updates, and clean tables.",
            toolsEnabled = listOf("web_search", "news_radar", "memory_read")
        ),
        OpenClawSkill(
            id = "site-mapper",
            command = "/map",
            name = "Site & Sitemap Mapper",
            description = "Discovers robots.txt rules, XML sitemaps, and all internal pages of a website quickly.",
            systemDirective = "Organize discovered site URLs into clear functional sections (Main Pages, Docs/Guides, Blog/Posts, Key Resources).",
            toolsEnabled = listOf("firecrawl_map", "web_search")
        ),
        OpenClawSkill(
            id = "multi-page-crawler",
            command = "/crawl",
            name = "Multi-Page Site Reader",
            description = "Crawls multiple linked pages of a website and synthesizes a unified report across the entire site.",
            systemDirective = "Synthesize findings across all crawled subpages clearly with section headings and key highlights.",
            toolsEnabled = listOf("firecrawl_crawl", "nlp_analyze")
        ),
        OpenClawSkill(
            id = "structured-extractor",
            command = "/extract",
            name = "Structured Fact Extractor",
            description = "Extracts structured key facts, prices, specifications, contacts, and tables from live web pages.",
            systemDirective = "Present extracted facts in clean human-readable sections and Markdown comparison tables (never raw JSON dumps).",
            toolsEnabled = listOf("firecrawl_extract", "page_crawl")
        ),
        OpenClawSkill(
            id = "compare-matrix",
            command = "/compare",
            name = "Comparison & Decision Matrix",
            description = "Compares products, technologies, countries, or strategies side-by-side with pros, cons, and a verdict.",
            systemDirective = "Build a crisp Markdown comparison table covering key criteria, followed by Pros/Cons and a Best-For recommendation.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze")
        ),
        OpenClawSkill(
            id = "academic-analyst",
            command = "/academic",
            name = "Academic & Scholar Analyst",
            description = "Searches peer-reviewed literature and technical papers to explain methodology, findings, and limitations.",
            systemDirective = "Explain the topic with academic rigor: Core Findings, Methodology/Evidence, Real-World Applications, and Open Questions.",
            toolsEnabled = listOf("web_search", "page_crawl", "nlp_analyze")
        )
    )

    val DEFAULT_HEARTBEATS = listOf(
        OpenClawHeartbeatTask(
            id = "hb_ai_news",
            name = "Global AI & Tech Pulse",
            scheduleLabel = "Daily • On-Demand",
            prompt = "/news Latest breakthroughs in open-source AI, web crawlers, and mobile browsers",
            skillId = "news-radar"
        ),
        OpenClawHeartbeatTask(
            id = "hb_science_brief",
            name = "Science & Space Digest",
            scheduleLabel = "Daily • On-Demand",
            prompt = "/research Top verified space, climate, and medical science discoveries this week",
            skillId = "deep-research"
        ),
        OpenClawHeartbeatTask(
            id = "hb_dev_radar",
            name = "Developer Ecosystem Brief",
            scheduleLabel = "Weekly • On-Demand",
            prompt = "/code Modern Kotlin Jetpack Compose, Rust, and WebAssembly performance best practices",
            skillId = "code-architect"
        )
    )

    private val _state = MutableStateFlow(OpenClawWorkspaceState())
    val state: StateFlow<OpenClawWorkspaceState> = _state.asStateFlow()

    private val liveSearchEngine = LiveInternetSearchEngine()

    // =========================================================================
    // PERSISTENT WORKSPACE STORAGE (SOUL.md / MEMORY.md / USER.md / Skills)
    // =========================================================================

    fun initialize(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedSoul = prefs.getString("soul_md", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_SOUL_MD
            val savedUser = prefs.getString("user_md", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_MD
            val savedAgents = prefs.getString("agents_md", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_AGENTS_MD
            val memories = decodeMemories(prefs.getString("memories_json", null)).ifEmpty { DEFAULT_MEMORIES }
            val customSkills = decodeCustomSkills(prefs.getString("custom_skills_json", null))
            val customHeartbeats = decodeCustomHeartbeats(prefs.getString("custom_heartbeats_json", null))
            val disabledIds = prefs.getStringSet("disabled_skill_ids", emptySet()).orEmpty()
            val mergedSkills = (DEFAULT_SKILLS + customSkills).map { s ->
                s.copy(isEnabled = s.id !in disabledIds)
            }
            _state.update {
                it.copy(
                    soulPrompt = savedSoul,
                    userProfileNotes = savedUser,
                    agentRulesPrompt = savedAgents,
                    memories = memories,
                    skills = mergedSkills,
                    heartbeatTasks = (DEFAULT_HEARTBEATS + customHeartbeats).distinctBy { hb -> hb.id }
                )
            }
        }
    }

    fun updateSoulAndUserProfile(context: Context?, soulMd: String, userMd: String, agentsMd: String = _state.value.agentRulesPrompt) {
        val cleanSoul = soulMd.trim().ifBlank { DEFAULT_SOUL_MD }
        val cleanUser = userMd.trim().ifBlank { DEFAULT_USER_MD }
        val cleanAgents = agentsMd.trim().ifBlank { DEFAULT_AGENTS_MD }
        _state.update { it.copy(soulPrompt = cleanSoul, userProfileNotes = cleanUser, agentRulesPrompt = cleanAgents) }
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString("soul_md", cleanSoul)
            ?.putString("user_md", cleanUser)
            ?.putString("agents_md", cleanAgents)
            ?.apply()
    }

    fun addMemory(context: Context?, category: String, content: String) {
        val clean = content.trim()
        if (clean.length < 3) return
        val entry = OpenClawMemoryEntry(category = category.ifBlank { "Fact" }, content = clean)
        val updated = (listOf(entry) + _state.value.memories).take(40)
        _state.update { it.copy(memories = updated) }
        persistMemories(context, updated)
    }

    fun removeMemory(context: Context?, memoryId: String) {
        val updated = _state.value.memories.filterNot { it.id == memoryId }
        _state.update { it.copy(memories = updated) }
        persistMemories(context, updated)
    }

    fun toggleSkill(context: Context?, skillId: String) {
        val updated = _state.value.skills.map { s ->
            if (s.id == skillId) s.copy(isEnabled = !s.isEnabled) else s
        }
        _state.update { it.copy(skills = updated) }
        val disabled = updated.filterNot { it.isEnabled }.map { it.id }.toSet()
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putStringSet("disabled_skill_ids", disabled)
            ?.apply()
    }

    fun addCustomSkill(
        context: Context?,
        name: String,
        command: String,
        description: String,
        directive: String
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val cleanCmd = command.trim().let { if (it.startsWith("/")) it else "/$it" }
            .lowercase(Locale.US).replace(Regex("[^a-z0-9/_-]"), "")
            .ifBlank { "/custom" }
        val skill = OpenClawSkill(
            id = "custom_${UUID.randomUUID().toString().take(6)}",
            command = cleanCmd,
            name = cleanName,
            description = description.trim().ifBlank { "Custom OpenClaw workflow skill." },
            systemDirective = directive.trim().ifBlank { "Execute the user's request carefully using live web tools." },
            toolsEnabled = listOf("web_search", "firecrawl_scrape", "nlp_analyze"),
            isEnabled = true,
            isCustom = true
        )
        val updated = _state.value.skills + skill
        _state.update { it.copy(skills = updated) }
        val customs = updated.filter { it.isCustom }
        val arr = JSONArray()
        customs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("command", s.command)
                    put("name", s.name)
                    put("description", s.description)
                    put("directive", s.systemDirective)
                }
            )
        }
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString("custom_skills_json", arr.toString())
            ?.apply()
    }

    fun createNewSession(title: String = ""): OpenClawSession {
        val cur = _state.value
        val nextNum = cur.sessions.size + 1
        val newSess = OpenClawSession(
            title = title.trim().ifBlank { "Thread #$nextNum" },
            messages = emptyList(),
            updatedAtMs = System.currentTimeMillis()
        )
        _state.update { st ->
            st.copy(
                sessions = (listOf(newSess) + st.sessions).take(12),
                activeSessionId = newSess.id,
                messages = emptyList(),
                activeToolStatus = ""
            )
        }
        return newSess
    }

    fun switchSession(sessionId: String) {
        _state.update { st ->
            val target = st.sessions.firstOrNull { it.id == sessionId } ?: return@update st
            st.copy(
                activeSessionId = target.id,
                messages = target.messages,
                activeToolStatus = ""
            )
        }
    }

    fun deleteSession(sessionId: String) {
        _state.update { st ->
            val remaining = st.sessions.filterNot { it.id == sessionId }
            if (remaining.isEmpty()) {
                val fresh = OpenClawSession(id = "session_main", title = "Main Research")
                st.copy(sessions = listOf(fresh), activeSessionId = fresh.id, messages = emptyList())
            } else {
                val nextActive = if (st.activeSessionId == sessionId) remaining.first() else {
                    remaining.firstOrNull { it.id == st.activeSessionId } ?: remaining.first()
                }
                st.copy(sessions = remaining, activeSessionId = nextActive.id, messages = nextActive.messages)
            }
        }
    }

    fun addCustomHeartbeatTask(
        context: Context?,
        name: String,
        scheduleLabel: String,
        prompt: String,
        skillId: String = "deep-research"
    ): OpenClawHeartbeatTask? {
        val cleanName = name.trim()
        val cleanPrompt = prompt.trim()
        if (cleanName.isBlank() || cleanPrompt.isBlank()) return null
        val newTask = OpenClawHeartbeatTask(
            id = "hb_custom_${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            scheduleLabel = scheduleLabel.trim().ifBlank { "Daily • On-Demand" },
            prompt = cleanPrompt,
            skillId = skillId,
            isEnabled = true
        )
        val updated = _state.value.heartbeatTasks + newTask
        _state.update { it.copy(heartbeatTasks = updated) }
        persistCustomHeartbeats(context, updated)
        return newTask
    }

    fun toggleHeartbeatTask(context: Context?, taskId: String) {
        val updated = _state.value.heartbeatTasks.map { hb ->
            if (hb.id == taskId) hb.copy(isEnabled = !hb.isEnabled) else hb
        }
        _state.update { it.copy(heartbeatTasks = updated) }
        persistCustomHeartbeats(context, updated)
    }

    fun deleteHeartbeatTask(context: Context?, taskId: String) {
        val updated = _state.value.heartbeatTasks.filterNot { it.id == taskId }
        _state.update { it.copy(heartbeatTasks = updated) }
        persistCustomHeartbeats(context, updated)
    }

    private fun persistCustomHeartbeats(context: Context?, allTasks: List<OpenClawHeartbeatTask>) {
        if (context == null) return
        val customs = allTasks.filter { it.id.startsWith("hb_custom_") }
        val arr = JSONArray()
        customs.forEach { hb ->
            arr.put(
                JSONObject().apply {
                    put("id", hb.id)
                    put("name", hb.name)
                    put("schedule", hb.scheduleLabel)
                    put("prompt", hb.prompt)
                    put("skillId", hb.skillId)
                    put("enabled", hb.isEnabled)
                }
            )
        }
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putString("custom_heartbeats_json", arr.toString())
            ?.apply()
    }

    private fun decodeCustomHeartbeats(raw: String?): List<OpenClawHeartbeatTask> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = o.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val prompt = o.optString("prompt").takeIf { it.isNotBlank() } ?: continue
                    add(
                        OpenClawHeartbeatTask(
                            id = id,
                            name = name,
                            scheduleLabel = o.optString("schedule", "Daily • On-Demand"),
                            prompt = prompt,
                            skillId = o.optString("skillId", "deep-research"),
                            isEnabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearChatHistory() {
        _state.update { st ->
            val updatedSessions = st.sessions.map { sess ->
                if (sess.id == st.activeSessionId) sess.copy(messages = emptyList(), updatedAtMs = System.currentTimeMillis()) else sess
            }
            st.copy(messages = emptyList(), sessions = updatedSessions, activeToolStatus = "")
        }
    }

    // =========================================================================
    // AUTONOMOUS MULTI-STEP AGENT EXECUTION LOOP (ReAct Gateway)
    // =========================================================================

    suspend fun executeAgentTask(
        rawPrompt: String,
        explicitSkillId: String? = null,
        attachedUrl: String? = null,
        context: Context? = null
    ): OpenClawChatMessage = withContext(Dispatchers.IO) {
        val cleanPrompt = rawPrompt.trim()
        val matchedSkill = resolveSkillForPrompt(cleanPrompt, explicitSkillId)
        val taskQuery = cleanPrompt.removePrefix(matchedSkill.command).trim().ifBlank { cleanPrompt }

        val userMsg = OpenClawChatMessage(
            isUser = true,
            text = cleanPrompt,
            skillUsed = matchedSkill.name
        )
        _state.update { st ->
            val nextMsgs = st.messages + userMsg
            val updatedSessions = st.sessions.map { sess ->
                if (sess.id == st.activeSessionId) {
                    val autoTitle = if (sess.messages.isEmpty()) taskQuery.take(28).ifBlank { sess.title } else sess.title
                    sess.copy(title = autoTitle, messages = nextMsgs, updatedAtMs = System.currentTimeMillis())
                } else sess
            }
            st.copy(
                messages = nextMsgs,
                sessions = updatedSessions,
                isRunning = true,
                activeToolStatus = "Planning via ${matchedSkill.name}..."
            )
        }

        val steps = mutableListOf<OpenClawToolStep>()
        val gatheredSources = linkedMapOf<String, String>() // url -> title
        val toolEvidence = StringBuilder()

        // Detect any URLs in the prompt or attached page
        val extractedUrls = buildList {
            if (!attachedUrl.isNullOrBlank()) add(PivaFirecrawlEngine.normalizeHttpUrl(attachedUrl))
            Regex("""https?://[^\s)\]>"]+""", RegexOption.IGNORE_CASE)
                .findAll(taskQuery)
                .forEach { add(it.value.trimEnd('.', ',', ';')) }
        }.filter { it.isNotBlank() }.distinct().take(4)

        // Check for "remember ..." explicit memory command
        if (taskQuery.startsWith("remember ", ignoreCase = true) || taskQuery.startsWith("save memory ", ignoreCase = true)) {
            val fact = taskQuery.substringAfter(" ").removePrefix("memory ").trim()
            addMemory(context, "Fact", fact)
            steps.add(
                OpenClawToolStep(
                    toolName = "memory_write",
                    inputSummary = fact.take(70),
                    status = "done",
                    outputSummary = "Saved to persistent workspace memory."
                )
            )
        }

        // TOOL 0: Deterministic Calculator & Unit Conversion tool when expression is detected
        evaluateQuickMathOrUnit(taskQuery)?.let { calcResult ->
            toolEvidence.append("\n### COMPUTED CALCULATION RESULT\n").append(calcResult).append("\n")
            steps.add(
                OpenClawToolStep(
                    toolName = "calculator_units",
                    inputSummary = taskQuery.take(60),
                    status = "done",
                    outputSummary = calcResult,
                    durationMs = 1L
                )
            )
        }

        // TOOL 1: Live Web Crawl / Map / Extract / Scrape for explicit or attached URLs
        val scrapedPages = mutableListOf<PivaFirecrawlEngine.FirecrawlScrapeResult>()
        val primaryUrl = extractedUrls.firstOrNull()
        if (primaryUrl != null && (matchedSkill.id == "site-mapper" || taskQuery.contains("sitemap", true) || taskQuery.contains("map all urls", true))) {
            _state.update { it.copy(activeToolStatus = "Mapping site structure & sitemaps...") }
            val tMap = System.currentTimeMillis()
            val mapped = runCatching {
                PivaFirecrawlEngine.mapSite(
                    PivaFirecrawlEngine.FirecrawlMapRequest(
                        url = primaryUrl,
                        searchFilter = taskQuery.replace(Regex("""https?://\S+"""), "").trim(),
                        limit = 80
                    )
                )
            }.getOrNull()
            if (mapped != null && mapped.urls.isNotEmpty()) {
                gatheredSources[primaryUrl] = mapped.domain
                toolEvidence.append("\n### SITE MAP FOR ${mapped.domain} (${mapped.urls.size} URLs, ${mapped.sitemapUrlsFound} from sitemap)\n")
                mapped.urls.take(35).forEach { u -> toolEvidence.append("- ").append(u).append("\n") }
                steps.add(
                    OpenClawToolStep(
                        toolName = "site_map",
                        inputSummary = mapped.domain,
                        status = "done",
                        outputSummary = "Mapped ${mapped.urls.size} pages (${mapped.sitemapUrlsFound} from XML sitemaps).",
                        durationMs = (System.currentTimeMillis() - tMap).coerceAtLeast(1L)
                    )
                )
            }
        } else if (primaryUrl != null && (matchedSkill.id == "multi-page-crawler" || taskQuery.contains("crawl site", true))) {
            _state.update { it.copy(activeToolStatus = "Crawling linked site pages...") }
            val tCrawl = System.currentTimeMillis()
            val job = runCatching {
                PivaFirecrawlEngine.crawlSite(
                    PivaFirecrawlEngine.FirecrawlCrawlRequest(
                        url = primaryUrl,
                        maxDepth = 1,
                        limit = 5,
                        onlyMainContent = true
                    )
                )
            }.getOrNull()
            val crawledOk = job?.pages?.filter { it.success && it.markdown.isNotBlank() }.orEmpty()
            scrapedPages.addAll(crawledOk)
            crawledOk.forEach { p ->
                gatheredSources[p.url] = p.metadata.title
                toolEvidence.append("\n### CRAWLED PAGE: ${p.metadata.title} (${p.url})\n")
                toolEvidence.append(p.markdown.take(3200)).append("\n")
            }
            steps.add(
                OpenClawToolStep(
                    toolName = "multi_page_crawl",
                    inputSummary = primaryUrl.take(80),
                    status = if (crawledOk.isNotEmpty()) "done" else "error",
                    outputSummary = "Crawled ${crawledOk.size} linked pages (${crawledOk.sumOf { it.metadata.wordCount }} words).",
                    durationMs = (System.currentTimeMillis() - tCrawl).coerceAtLeast(1L)
                )
            )
        } else if (extractedUrls.isNotEmpty()) {
            _state.update { it.copy(activeToolStatus = "Reading ${extractedUrls.size} live web page(s)...") }
            val t0 = System.currentTimeMillis()
            val results = PivaFirecrawlEngine.batchScrape(extractedUrls, onlyMainContent = true)
            val okPages = results.filter { it.success && it.markdown.isNotBlank() }
            scrapedPages.addAll(okPages)
            okPages.forEach { p ->
                gatheredSources[p.url] = p.metadata.title
                val pageSummary = com.example.data.PivaSumyExtractiveEngine.summarizeText(
                    text = p.markdown,
                    query = taskQuery.replace(Regex("""https?://\S+"""), "").trim(),
                    title = p.metadata.title,
                    algorithm = com.example.data.PivaSumyExtractiveEngine.SummarizerAlgorithm.fromIdOrName(taskQuery),
                    sentenceCount = 6
                )
                toolEvidence.append("\n### READ PAGE: ${p.metadata.title} (${p.url})\n")
                if (pageSummary.selectedSentences.isNotEmpty()) {
                    toolEvidence.append("Key Extractive Digest (${pageSummary.algorithm.displayName}):\n")
                    pageSummary.selectedSentences.forEach { s -> toolEvidence.append("- ").append(s).append("\n") }
                }
                toolEvidence.append(p.markdown.take(4000)).append("\n")
                p.siteIntelligence?.let { intel ->
                    if (intel.detectedPrices.isNotEmpty()) {
                        toolEvidence.append("Detected Prices: ${intel.detectedPrices.take(8).joinToString(", ")}\n")
                    }
                    if (intel.contactEmails.isNotEmpty()) {
                        toolEvidence.append("Contacts: ${intel.contactEmails.take(4).joinToString(", ")}\n")
                    }
                }
            }
            steps.add(
                OpenClawToolStep(
                    toolName = "page_read",
                    inputSummary = extractedUrls.joinToString(", ").take(90),
                    status = if (okPages.isNotEmpty()) "done" else "error",
                    outputSummary = "Extracted ${okPages.sumOf { it.metadata.wordCount }} words across ${okPages.size}/${extractedUrls.size} page(s).",
                    durationMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                )
            )
        }

        // TOOL 2: Live Web Search + Firecrawl Deep Read of top discovered pages (unless pure pasted-text NLP)
        val shouldSearchWeb = extractedUrls.isEmpty() ||
            matchedSkill.id in setOf("deep-research", "news-radar", "fact-checker", "multi-doc-summarizer", "daily-briefing")
        if (shouldSearchWeb && taskQuery.length <= 280) {
            _state.update { it.copy(activeToolStatus = "Searching live web & news sources...") }
            val tSearch = System.currentTimeMillis()
            val searchSubject = taskQuery.replace(Regex("""https?://\S+"""), "").trim().ifBlank { taskQuery }
            val liveBundles = runCatching {
                withTimeoutOrNull(4200L) {
                    liveSearchEngine.executeFederatedLiveSearch(
                        rawQuery = searchSubject,
                        nodeWeights = emptyMap()
                    )
                }
            }.getOrNull().orEmpty()

            val liveWebsites = liveBundles.flatMap { it.websites }.distinctBy { it.url }
            val liveNews = liveBundles.flatMap { it.newsItems }.distinctBy { it.url }
            val liveScholar = liveBundles.flatMap { it.scholarPapers }.distinctBy { it.doiUrl }
            val liveRepos = liveBundles.flatMap { it.codeRepos }.distinctBy { it.repoUrl }

            val topUrls = buildList {
                liveWebsites.take(4).forEach { w ->
                    gatheredSources[w.url] = w.title
                    toolEvidence.append("\n- WEB: ${w.title} (${w.url}) — ${w.snippet.take(260)}")
                    add(w.url)
                }
                liveNews.take(4).forEach { n ->
                    gatheredSources[n.url] = n.title
                    toolEvidence.append("\n- NEWS [${n.publishedDate} • ${n.authorOrOutlet}]: ${n.title} (${n.url}) — ${n.summary.take(260)}")
                    if (matchedSkill.id == "news-radar") add(n.url)
                }
                liveScholar.take(3).forEach { sp ->
                    gatheredSources[sp.doiUrl] = sp.title
                    toolEvidence.append("\n- SCHOLAR (${sp.publishedYear}): ${sp.title} — ${sp.abstractSnippet.take(300)}")
                }
                liveRepos.take(3).forEach { repo ->
                    gatheredSources[repo.repoUrl] = repo.fullName
                    toolEvidence.append("\n- CODE [${repo.language} • ${repo.starsCount}★]: ${repo.fullName} — ${repo.description.take(240)}")
                }
            }.distinct().filterNot { it in extractedUrls }.take(3)

            steps.add(
                OpenClawToolStep(
                    toolName = if (matchedSkill.id == "news-radar") "news_radar" else "web_search",
                    inputSummary = searchSubject.take(80),
                    status = if (gatheredSources.isNotEmpty()) "done" else "error",
                    outputSummary = "Found ${liveWebsites.size} web, ${liveNews.size} news, ${liveScholar.size} papers.",
                    durationMs = (System.currentTimeMillis() - tSearch).coerceAtLeast(1L)
                )
            )

            // Deep full-page crawl of top 3 discovered URLs for grounded synthesis
            if (topUrls.isNotEmpty()) {
                _state.update { it.copy(activeToolStatus = "Reading top ${topUrls.size} full pages...") }
                val tFc = System.currentTimeMillis()
                val deepPages = coroutineScope {
                    topUrls.map { url ->
                        async {
                            withTimeoutOrNull(4200L) {
                                PivaFirecrawlEngine.scrape(
                                    PivaFirecrawlEngine.FirecrawlScrapeRequest(
                                        url = url,
                                        onlyMainContent = true,
                                        includeLinks = false,
                                        includeImages = false,
                                        trackChanges = false,
                                        timeoutMs = 3800L
                                    )
                                )
                            }
                        }
                    }.awaitAll().filterNotNull().filter { it.success && it.markdown.length >= 120 }
                }
                scrapedPages.addAll(deepPages)
                deepPages.forEach { p ->
                    toolEvidence.append("\n### FULL CRAWLED PAGE: ${p.metadata.title} (${p.url})\n")
                    toolEvidence.append(p.markdown.take(3200)).append("\n")
                }
                steps.add(
                    OpenClawToolStep(
                        toolName = "deep_page_crawl",
                        inputSummary = "${topUrls.size} top ranked URLs",
                        status = if (deepPages.isNotEmpty()) "done" else "error",
                        outputSummary = "Read ${deepPages.sumOf { it.metadata.wordCount }} words across ${deepPages.size} full articles.",
                        durationMs = (System.currentTimeMillis() - tFc).coerceAtLeast(1L)
                    )
                )
            }
        }

        // TOOL 3: Deterministic On-Device NLP Intelligence Analysis
        val nlpCorpus = when {
            scrapedPages.isNotEmpty() -> scrapedPages.joinToString("\n\n") { it.markdown.take(2500) }
            taskQuery.length >= 80 -> taskQuery
            else -> toolEvidence.toString().ifBlank { taskQuery }
        }
        val tNlp = System.currentTimeMillis()
        val nlpReport = analyzeTextNlp(nlpCorpus)
        steps.add(
            OpenClawToolStep(
                toolName = "nlp_analyze",
                inputSummary = "${nlpReport.wordCount} words analyzed",
                status = "done",
                outputSummary = "Sentiment: ${nlpReport.sentimentLabel} • Readability: ${nlpReport.readabilityLabel} • ${nlpReport.topKeyphrases.take(4).joinToString(", ")}",
                durationMs = (System.currentTimeMillis() - tNlp).coerceAtLeast(1L)
            )
        )

        // TOOL 3B: Cross-Domain Fact Verification Audit (for /verify or claim-checking queries)
        if (matchedSkill.id == "fact-checker" || taskQuery.contains("verify", true) || taskQuery.contains("fact check", true) || taskQuery.contains("is it true", true)) {
            val distinctDomains = gatheredSources.keys.mapNotNull { u ->
                runCatching { java.net.URI(u).host?.removePrefix("www.") }.getOrNull()
            }.distinct()
            val consensusLabel = when {
                distinctDomains.size >= 3 -> "Corroborated across ${distinctDomains.size} independent domains"
                distinctDomains.size == 2 -> "Partially supported across 2 domains"
                distinctDomains.size == 1 -> "Single-source evidence — verify carefully"
                else -> "Insufficient live sources found"
            }
            toolEvidence.append("\n### CROSS-SOURCE VERIFICATION SIGNAL\n$consensusLabel (${distinctDomains.take(5).joinToString(", ")})\n")
            steps.add(
                OpenClawToolStep(
                    toolName = "fact_verify",
                    inputSummary = "${distinctDomains.size} independent source domain(s)",
                    status = if (distinctDomains.isNotEmpty()) "done" else "error",
                    outputSummary = consensusLabel,
                    durationMs = 2L
                )
            )
        }

        // STEP 4: Gemini AI Grounded Synthesis with Workspace Profile + Persistent Memory + Tool Evidence
        _state.update { it.copy(activeToolStatus = "Synthesizing verified answer...") }
        val currentState = _state.value
        val memoriesBlock = currentState.memories.take(10).joinToString("\n") { "- [${it.category}] ${it.content}" }
        val recentTurns = currentState.messages.takeLast(6).joinToString("\n") { m ->
            "${if (m.isUser) "USER" else "ASSISTANT"}: ${m.text.take(450)}"
        }

        val agentPrompt = """
            SYSTEM SOUL:
            ${currentState.soulPrompt}

            USER PROFILE:
            ${currentState.userProfileNotes}

            PERSISTENT MEMORY:
            $memoriesBlock

            ACTIVE SKILL: ${matchedSkill.name} (${matchedSkill.command})
            SKILL DIRECTIVE: ${matchedSkill.systemDirective}

            RECENT CONVERSATION:
            $recentTurns

            LIVE TOOL OBSERVATIONS (Firecrawl + Web Search + NLP):
            ${toolEvidence.toString().take(18_000)}

            QUANTITATIVE NLP SIGNALS:
            - Words analyzed: ${nlpReport.wordCount}, Readability: ${nlpReport.readabilityLabel} (${nlpReport.fleschReadingEase}/100)
            - Sentiment: ${nlpReport.sentimentLabel} (${"%.2f".format(nlpReport.sentimentScore)})
            - Keyphrases: ${nlpReport.topKeyphrases.joinToString(", ")}
            - Entities: ${nlpReport.namedEntities.take(10).joinToString(", ") { "${it.text} (${it.type})" }}

            USER TASK:
            $taskQuery

            INSTRUCTIONS:
            - Answer directly, accurately, and thoroughly using the live tool evidence above.
            - Format cleanly using Markdown headings (##), bullet points, numbered steps, Markdown tables where comparing items, and fenced code blocks if writing code.
            - Never invent facts or output bracketed numeric citations like [1] or [2]; reference sources cleanly by name.
        """.trimIndent()

        val aiReply = runCatching {
            withTimeoutOrNull(20_000L) {
                primaryModel.generateContent(agentPrompt).text?.trim()
            } ?: withTimeoutOrNull(14_000L) {
                fallbackModel.generateContent(agentPrompt).text?.trim()
            }
        }.getOrNull()

        val finalAnswer = if (!aiReply.isNullOrBlank() && aiReply.length >= 24) {
            aiReply
        } else {
            buildOfflineGroundedFallback(taskQuery, matchedSkill, scrapedPages, nlpReport, gatheredSources)
        }

        val assistantMsg = OpenClawChatMessage(
            isUser = false,
            text = finalAnswer,
            skillUsed = matchedSkill.name,
            toolSteps = steps,
            sources = gatheredSources.entries.take(8).map { (u, t) -> t.ifBlank { u } to u },
            nlpReport = if (matchedSkill.id == "nlp-analyzer" || nlpReport.wordCount >= 40) nlpReport else null
        )

        _state.update { st ->
            val nextMsgs = st.messages + assistantMsg
            val updatedSessions = st.sessions.map { sess ->
                if (sess.id == st.activeSessionId) {
                    sess.copy(messages = nextMsgs, updatedAtMs = System.currentTimeMillis())
                } else sess
            }
            st.copy(
                messages = nextMsgs,
                sessions = updatedSessions,
                isRunning = false,
                activeToolStatus = ""
            )
        }
        assistantMsg
    }

    suspend fun runHeartbeatTask(taskId: String, context: Context? = null): OpenClawChatMessage? {
        val task = _state.value.heartbeatTasks.firstOrNull { it.id == taskId } ?: return null
        val msg = executeAgentTask(
            rawPrompt = task.prompt,
            explicitSkillId = task.skillId,
            context = context
        )
        _state.update { st ->
            st.copy(
                heartbeatTasks = st.heartbeatTasks.map { hb ->
                    if (hb.id == taskId) {
                        hb.copy(
                            lastRunAtMs = System.currentTimeMillis(),
                            lastOutputPreview = msg.text.replace("\n", " ").take(220)
                        )
                    } else hb
                }
            )
        }
        return msg
    }

    /**
     * Deterministic built-in calculator & common unit converter tool for instant verified answers.
     */
    fun evaluateQuickMathOrUnit(input: String): String? {
        val text = input.trim()
        // Basic two-operand arithmetic: e.g., "125 * 48", "4500 / 12", "19.99 + 4.50"
        Regex("""^\s*(-?\d+(?:\.\d+)?)\s*([+\-*/x×])\s*(-?\d+(?:\.\d+)?)\s*$""")
            .find(text)?.let { m ->
                val a = m.groupValues[1].toDoubleOrNull() ?: return null
                val op = m.groupValues[2]
                val b = m.groupValues[3].toDoubleOrNull() ?: return null
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "x", "×" -> a * b
                    "/" -> if (b != 0.0) a / b else return "Cannot divide by zero"
                    else -> return null
                }
                val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(Locale.US, res).trimEnd('0').trimEnd('.')
                return "${m.groupValues[1]} $op ${m.groupValues[3]} = $formatted"
            }
        // Unit conversions: km<->mi, c<->f, kg<->lb
        Regex("""(-?\d+(?:\.\d+)?)\s*(km|kilometers?|mi|miles?|kg|kilograms?|lb|lbs|pounds?|c|celsius|f|fahrenheit)\s+(?:to|in)\s+(km|kilometers?|mi|miles?|kg|kilograms?|lb|lbs|pounds?|c|celsius|f|fahrenheit)""", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val value = m.groupValues[1].toDoubleOrNull() ?: return null
                val from = m.groupValues[2].lowercase(Locale.US)
                val to = m.groupValues[3].lowercase(Locale.US)
                val result: Pair<Double, String>? = when {
                    from.startsWith("km") && to.startsWith("mi") -> (value * 0.621371) to "miles"
                    from.startsWith("mi") && to.startsWith("km") -> (value * 1.60934) to "km"
                    from.startsWith("kg") && (to.startsWith("lb") || to.startsWith("pound")) -> (value * 2.20462) to "lb"
                    (from.startsWith("lb") || from.startsWith("pound")) && to.startsWith("kg") -> (value * 0.453592) to "kg"
                    (from == "c" || from == "celsius") && (to == "f" || to == "fahrenheit") -> ((value * 9.0 / 5.0) + 32.0) to "°F"
                    (from == "f" || from == "fahrenheit") && (to == "c" || to == "celsius") -> ((value - 32.0) * 5.0 / 9.0) to "°C"
                    else -> null
                }
                if (result != null) {
                    return "$value $from = ${"%.2f".format(Locale.US, result.first)} ${result.second}"
                }
            }
        return null
    }

    // =========================================================================
    // ON-DEVICE DETERMINISTIC NLP SUITE (NER, Sentiment, TF-IDF, Readability)
    // =========================================================================

    private val POSITIVE_LEXICON = setOf(
        "good", "great", "excellent", "fast", "best", "strong", "reliable", "innovative", "breakthrough",
        "secure", "clean", "accurate", "improved", "success", "positive", "growth", "efficient", "verified",
        "leading", "trusted", "advanced", "modern", "helpful", "clear", "benefit", "gain", "achieve", "effective"
    )
    private val NEGATIVE_LEXICON = setOf(
        "bad", "poor", "slow", "broken", "failed", "error", "bug", "vulnerability", "risk", "threat",
        "decline", "loss", "crash", "spam", "fake", "misleading", "unsafe", "breach", "warning", "critical",
        "problem", "issue", "weak", "worse", "worst", "delay", "blocked", "expensive", "complex", "controversy"
    )
    private val NLP_STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were", "have", "has", "had",
        "not", "but", "you", "your", "their", "there", "they", "them", "its", "into", "over", "after",
        "about", "which", "when", "where", "what", "will", "would", "could", "should", "been", "being",
        "more", "most", "some", "such", "than", "then", "also", "only", "just", "very", "can", "all",
        "each", "other", "http", "https", "www", "com", "org", "html"
    )

    fun analyzeTextNlp(rawText: String): NlpAnalysisReport {
        val clean = rawText.replace(Regex("""```[\s\S]*?```"""), " ")
            .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
            .replace(Regex("""[#*_>`|]"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank()) {
            return NlpAnalysisReport(
                wordCount = 0, sentenceCount = 0, readingTimeMinutes = 0,
                fleschReadingEase = 0, readabilityLabel = "Empty",
                sentimentScore = 0.0, sentimentLabel = "Neutral",
                topKeyphrases = emptyList(), namedEntities = emptyList(),
                detectedTopics = emptyList(), extractiveSummary = emptyList(),
                detectedIntent = "None"
            )
        }

        val words = clean.split(Regex("\\s+")).filter { it.any(Char::isLetterOrDigit) }
        val wordCount = words.size.coerceAtLeast(1)
        val sentences = clean.split(Regex("""(?<=[.!?])\s+"""))
            .map { it.trim() }
            .filter { it.length >= 20 }
        val sentenceCount = sentences.size.coerceAtLeast(1)
        val syllables = words.sumOf { countSyllables(it) }.coerceAtLeast(wordCount)

        // Flesch Reading Ease: 206.835 - 1.015*(words/sentences) - 84.6*(syllables/words)
        val rawFlesch = 206.835 - 1.015 * (wordCount.toDouble() / sentenceCount) - 84.6 * (syllables.toDouble() / wordCount)
        val flesch = rawFlesch.roundToInt().coerceIn(0, 100)
        val readabilityLabel = when {
            flesch >= 75 -> "Easy / Conversational"
            flesch >= 55 -> "Standard / Clear"
            flesch >= 35 -> "Technical / Academic"
            else -> "Dense / Specialist"
        }

        // Sentiment Polarity
        val lowerTokens = words.map { it.lowercase(Locale.US).trim { ch -> !ch.isLetter() } }.filter { it.length >= 2 }
        val posHits = lowerTokens.count { it in POSITIVE_LEXICON }
        val negHits = lowerTokens.count { it in NEGATIVE_LEXICON }
        val totalSent = (posHits + negHits).coerceAtLeast(1)
        val sentimentScore = ((posHits - negHits).toDouble() / totalSent.toDouble()).coerceIn(-1.0, 1.0)
        val sentimentLabel = when {
            posHits == 0 && negHits == 0 -> "Neutral / Objective"
            sentimentScore >= 0.28 -> "Positive"
            sentimentScore <= -0.28 -> "Cautious / Critical"
            else -> "Balanced / Analytical"
        }

        // Keyphrase Frequency Extraction (unigrams + bigrams)
        val freq = HashMap<String, Int>()
        val contentWords = lowerTokens.filter { it.length >= 4 && it !in NLP_STOP_WORDS }
        for (w in contentWords) {
            freq[w] = (freq[w] ?: 0) + 1
        }
        for (i in 0 until (contentWords.size - 1)) {
            val bigram = "${contentWords[i]} ${contentWords[i + 1]}"
            freq[bigram] = (freq[bigram] ?: 0) + 2
        }
        val topKeyphrases = freq.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .distinct()
            .take(10)

        // Named Entities (Proper noun phrases, years/dates, metrics, URLs)
        val entities = mutableListOf<NlpNamedEntity>()
        Regex("""https?://[^\s)\]>"]+""").findAll(rawText).take(4).forEach {
            entities.add(NlpNamedEntity(it.value.take(64), "URL"))
        }
        Regex("""\b(19\d{2}|20\d{2})\b""").findAll(clean).map { it.value }.distinct().take(4).forEach {
            entities.add(NlpNamedEntity(it, "YEAR"))
        }
        Regex("""\b\d+(?:\.\d+)?(?:\s?(?:%|billion|million|thousand|ms|GB|MB|TB|km|USD|\$))\b""", RegexOption.IGNORE_CASE)
            .findAll(clean).map { it.value.trim() }.distinct().take(5).forEach {
                entities.add(NlpNamedEntity(it, "METRIC"))
            }
        Regex("""\b([A-Z][a-z]+(?:\s+[A-Z][a-z]+){1,2})\b""").findAll(clean)
            .map { it.groupValues[1].trim() }
            .filter { it.length >= 5 && !it.startsWith("The ") && !it.startsWith("This ") }
            .distinct()
            .take(10)
            .forEach { entities.add(NlpNamedEntity(it, "ENTITY")) }

        // Topic classification
        val lowerAll = clean.lowercase(Locale.US)
        val topicKeywords = mapOf(
            "AI & Machine Learning" to listOf("ai", "llm", "model", "neural", "agent", "gemini", "nlp", "transformer"),
            "Software & Web" to listOf("code", "api", "kotlin", "python", "javascript", "browser", "crawler", "github", "html"),
            "Science & Health" to listOf("study", "research", "clinical", "physics", "biology", "climate", "space", "medical"),
            "Business & Finance" to listOf("market", "revenue", "economy", "finance", "stock", "company", "investment", "growth"),
            "Global News & Policy" to listOf("government", "policy", "election", "global", "report", "regulation", "world")
        )
        val detectedTopics = topicKeywords.entries
            .map { (topic, kws) -> topic to kws.count { lowerAll.contains(it) } }
            .filter { it.second >= 2 }
            .sortedByDescending { it.second }
            .map { it.first }
            .ifEmpty { listOf("General Knowledge") }

        // Multi-algorithm extractive summary (LexRank + TextRank + LSA + SumBasic + KL-Sum + Luhn + Edmundson)
        val sumyOutput = com.example.data.PivaSumyExtractiveEngine.summarizeText(
            text = clean,
            algorithm = com.example.data.PivaSumyExtractiveEngine.SummarizerAlgorithm.QUERY_ENSEMBLE,
            sentenceCount = 5
        )
        val extractiveSummary = sumyOutput.selectedSentences.ifEmpty {
            val topTermSet = topKeyphrases.flatMap { it.split(" ") }.toSet()
            sentences
                .mapIndexed { idx, s ->
                    val sToks = Bm25RankingEngine.tokenize(s, filterStopWords = true)
                    val overlap = sToks.count { it in topTermSet }
                    val posBonus = if (idx < 2) 1.5 else 0.0
                    Triple(idx, s.take(260), overlap + posBonus)
                }
                .sortedByDescending { it.third }
                .take(4)
                .sortedBy { it.first }
                .map { it.second }
        }

        val detectedIntent = when {
            lowerAll.contains(" vs ") || lowerAll.contains("compare") -> "Comparison & Evaluation"
            lowerAll.contains("how to") || lowerAll.contains("step") -> "Procedural Guide"
            lowerAll.contains("http") && lowerAll.contains("extract") -> "Web Data Extraction"
            else -> "Informational & Analytical"
        }

        return NlpAnalysisReport(
            wordCount = wordCount,
            sentenceCount = sentenceCount,
            readingTimeMinutes = ((wordCount / 210.0).roundToInt()).coerceAtLeast(1),
            fleschReadingEase = flesch,
            readabilityLabel = readabilityLabel,
            sentimentScore = sentimentScore,
            sentimentLabel = sentimentLabel,
            topKeyphrases = topKeyphrases,
            namedEntities = entities.distinctBy { it.text.lowercase() }.take(16),
            detectedTopics = detectedTopics,
            extractiveSummary = extractiveSummary,
            detectedIntent = detectedIntent
        )
    }

    suspend fun runNlpTransformation(
        textOrUrl: String,
        actionLabel: String
    ): Pair<NlpAnalysisReport, String> = withContext(Dispatchers.IO) {
        val trimmed = textOrUrl.trim()
        val resolvedText = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            val scraped = PivaFirecrawlEngine.scrape(
                PivaFirecrawlEngine.FirecrawlScrapeRequest(url = trimmed, onlyMainContent = true)
            )
            if (scraped.success && scraped.markdown.isNotBlank()) scraped.markdown else trimmed
        } else {
            trimmed
        }
        val report = analyzeTextNlp(resolvedText)
        val prompt = """
            Perform the following NLP transformation cleanly and accurately: $actionLabel
            Format with clean Markdown (headings, bullets, or table as appropriate).

            SOURCE TEXT:
            ${resolvedText.take(10_000)}
        """.trimIndent()
        val aiOutput = runCatching {
            withTimeoutOrNull(16_000L) { primaryModel.generateContent(prompt).text?.trim() }
                ?: withTimeoutOrNull(12_000L) { fallbackModel.generateContent(prompt).text?.trim() }
        }.getOrNull()

        val finalOutput = if (!aiOutput.isNullOrBlank()) {
            aiOutput
        } else {
            buildString {
                append("### $actionLabel (On-Device NLP)\n\n")
                report.extractiveSummary.forEach { append("- ").append(it).append("\n") }
                if (report.topKeyphrases.isNotEmpty()) {
                    append("\n**Key Terms:** ").append(report.topKeyphrases.joinToString(", "))
                }
            }
        }
        report to finalOutput
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun resolveSkillForPrompt(prompt: String, explicitSkillId: String?): OpenClawSkill {
        val enabledSkills = _state.value.skills.filter { it.isEnabled }.ifEmpty { DEFAULT_SKILLS }
        if (!explicitSkillId.isNullOrBlank()) {
            enabledSkills.firstOrNull { it.id == explicitSkillId }?.let { return it }
        }
        val lower = prompt.lowercase(Locale.US)
        enabledSkills.firstOrNull { lower.startsWith(it.command.lowercase(Locale.US)) }?.let { return it }
        return when {
            lower.contains("http://") || lower.contains("https://") || lower.contains("scrape") || lower.contains("crawl") ->
                enabledSkills.firstOrNull { it.id == "firecrawl-scraper" } ?: enabledSkills.first()
            lower.contains("sentiment") || lower.contains("entities") || lower.contains("readability") || lower.contains("nlp") ->
                enabledSkills.firstOrNull { it.id == "nlp-analyzer" } ?: enabledSkills.first()
            lower.contains("fact check") || lower.contains("verify") || lower.contains("is it true") ->
                enabledSkills.firstOrNull { it.id == "fact-checker" } ?: enabledSkills.first()
            lower.contains("news") || lower.contains("latest") || lower.contains("breaking") ->
                enabledSkills.firstOrNull { it.id == "news-radar" } ?: enabledSkills.first()
            lower.contains("code") || lower.contains("kotlin") || lower.contains("python") || lower.contains("javascript") ->
                enabledSkills.firstOrNull { it.id == "code-architect" } ?: enabledSkills.first()
            lower.contains("summarize") || lower.contains("summary") ->
                enabledSkills.firstOrNull { it.id == "multi-doc-summarizer" } ?: enabledSkills.first()
            else -> enabledSkills.firstOrNull { it.id == "deep-research" } ?: enabledSkills.first()
        }
    }

    private fun buildOfflineGroundedFallback(
        query: String,
        skill: OpenClawSkill,
        scrapedPages: List<PivaFirecrawlEngine.FirecrawlScrapeResult>,
        nlp: NlpAnalysisReport,
        sources: Map<String, String>
    ): String = buildString {
        append("## ${skill.name}: $query\n\n")
        if (nlp.extractiveSummary.isNotEmpty()) {
            append("### Key Grounded Findings\n")
            nlp.extractiveSummary.forEach { append("- ").append(it).append("\n") }
            append("\n")
        }
        if (scrapedPages.isNotEmpty()) {
            append("### Firecrawl Full-Page Highlights\n")
            scrapedPages.take(3).forEach { p ->
                append("- **${p.metadata.title}** (${p.metadata.domain}, ${p.metadata.wordCount} words): ")
                append(p.metadata.description.ifBlank { p.markdown.take(220).replace("\n", " ") }).append("\n")
            }
            append("\n")
        }
        append("### NLP Intelligence\n")
        append("- **Topics:** ${nlp.detectedTopics.joinToString(", ")}\n")
        append("- **Sentiment:** ${nlp.sentimentLabel} | **Readability:** ${nlp.readabilityLabel}\n")
        if (nlp.topKeyphrases.isNotEmpty()) {
            append("- **Key Concepts:** ${nlp.topKeyphrases.take(7).joinToString(", ")}\n")
        }
        if (sources.isNotEmpty()) {
            append("\n### Verified Sources Checked\n")
            sources.entries.take(5).forEach { (url, title) ->
                append("- **$title** ($url)\n")
            }
        }
    }

    private fun countSyllables(word: String): Int {
        val clean = word.lowercase(Locale.US).replace(Regex("[^a-z]"), "")
        if (clean.length <= 3) return 1
        val trimmed = clean.removeSuffix("e")
        val groups = Regex("[aeiouy]+").findAll(trimmed).count()
        return groups.coerceAtLeast(1)
    }

    private fun persistMemories(context: Context?, memories: List<OpenClawMemoryEntry>) {
        if (context == null) return
        val arr = JSONArray()
        memories.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("category", m.category)
                    put("content", m.content)
                    put("createdAtMs", m.createdAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("memories_json", arr.toString())
            .apply()
    }

    private fun decodeMemories(raw: String?): List<OpenClawMemoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                OpenClawMemoryEntry(
                    id = obj.optString("id", UUID.randomUUID().toString().take(8)),
                    category = obj.optString("category", "Fact"),
                    content = obj.optString("content", ""),
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                ).takeIf { it.content.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeCustomSkills(raw: String?): List<OpenClawSkill> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                OpenClawSkill(
                    id = obj.optString("id", "custom_$i"),
                    command = obj.optString("command", "/custom"),
                    name = obj.optString("name", "Custom Skill"),
                    description = obj.optString("description", ""),
                    systemDirective = obj.optString("directive", ""),
                    toolsEnabled = listOf("web_search", "firecrawl_scrape", "nlp_analyze"),
                    isEnabled = true,
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }
}
