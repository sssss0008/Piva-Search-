package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.PivaOpenClawAgentEngine
import com.example.ui.icons.PivaIcons
import kotlinx.coroutines.launch

/**
 * OpenClaw Autonomous AI Agent, ClawHub Skills, NLP Intelligence Lab, Persistent Memory/Soul,
 * and Heartbeat Automations Workspace Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OpenClawAgentSheet(
    initialPrompt: String = "",
    initialAttachedUrl: String? = null,
    onOpenUrlInBrowser: (title: String, url: String) -> Unit,
    onOpenInFirecrawl: (url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val workspace by PivaOpenClawAgentEngine.state.collectAsState()

    LaunchedEffect(Unit) {
        PivaOpenClawAgentEngine.initialize(context)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Agent Chat, 1=Skills, 2=NLP Lab, 3=Memory & Soul, 4=Automations
    var promptInput by remember(initialPrompt) { mutableStateOf(initialPrompt) }
    var attachedUrl by remember(initialAttachedUrl) { mutableStateOf(initialAttachedUrl.orEmpty()) }
    var selectedSkillId by remember { mutableStateOf<String?>(null) }

    // Custom Skill draft
    var newSkillName by remember { mutableStateOf("") }
    var newSkillCmd by remember { mutableStateOf("") }
    var newSkillDirective by remember { mutableStateOf("") }

    // NLP Lab state
    var nlpInputText by remember(initialAttachedUrl) {
        mutableStateOf(initialAttachedUrl.orEmpty())
    }
    var nlpRunning by remember { mutableStateOf(false) }
    var nlpReport by remember { mutableStateOf<PivaOpenClawAgentEngine.NlpAnalysisReport?>(null) }
    var nlpTransformedOutput by remember { mutableStateOf("") }

    // Memory & Soul drafts
    var soulDraft by remember(workspace.soulPrompt) { mutableStateOf(workspace.soulPrompt) }
    var userDraft by remember(workspace.userProfileNotes) { mutableStateOf(workspace.userProfileNotes) }
    var newMemoryInput by remember { mutableStateOf("") }
    var newMemoryCategory by remember { mutableStateOf("Fact") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Auto-run if launched with a pre-filled prompt from browser/search
    LaunchedEffect(initialPrompt, initialAttachedUrl) {
        if (initialPrompt.isNotBlank() && !workspace.isRunning) {
            val toRun = initialPrompt
            promptInput = ""
            PivaOpenClawAgentEngine.executeAgentTask(
                rawPrompt = toRun,
                attachedUrl = initialAttachedUrl,
                context = context
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("openclaw_agent_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.93f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = PivaIcons.PivaAi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(8.dp).size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Piva AI Assistant & Research",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${workspace.skills.count { it.isEnabled }} Research Modes • ${workspace.memories.size} Memories • Live Crawl",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_openclaw_sheet_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Piva AI")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Piva AI") },
                    icon = { Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Modes (${workspace.skills.count { it.isEnabled }})") },
                    icon = { Icon(PivaIcons.WorkflowPulse, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("NLP Lab") },
                    icon = { Icon(PivaIcons.NlpScan, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Memory") },
                    icon = { Icon(PivaIcons.MemoryCore, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Monitors") },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            if (workspace.isRunning || nlpRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                if (workspace.activeToolStatus.isNotBlank()) {
                    Text(
                        text = workspace.activeToolStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            statusNotice?.let { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                // =============================================================
                // TAB 0: AUTONOMOUS AGENT CHAT WITH LIVE TOOL-CALL TRACE
                // =============================================================
                0 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Multi-Session Research Thread Switcher Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .testTag("openclaw_sessions_bar"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(
                                onClick = { PivaOpenClawAgentEngine.createNewSession() },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                label = { Text("New Thread", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("openclaw_new_session_button")
                            )
                            workspace.sessions.forEach { sess ->
                                val active = sess.id == workspace.activeSessionId
                                FilterChip(
                                    selected = active,
                                    onClick = { PivaOpenClawAgentEngine.switchSession(sess.id) },
                                    label = {
                                        Text(
                                            text = "${sess.title} (${sess.messages.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    trailingIcon = if (workspace.sessions.size > 1) {
                                        {
                                            IconButton(
                                                onClick = { PivaOpenClawAgentEngine.deleteSession(sess.id) }
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Close thread", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    } else null
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Quick skill selector chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            workspace.skills.filter { it.isEnabled }.forEach { skill ->
                                FilterChip(
                                    selected = selectedSkillId == skill.id,
                                    onClick = {
                                        selectedSkillId = if (selectedSkillId == skill.id) null else skill.id
                                    },
                                    label = { Text(skill.command, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            if (workspace.messages.isNotEmpty()) {
                                AssistChip(
                                    onClick = { PivaOpenClawAgentEngine.clearChatHistory() },
                                    label = { Text("Clear", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (workspace.messages.isEmpty()) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "What would you like Piva AI to research?",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Piva AI autonomously plans steps, crawls full web pages, compares sources, runs NLP & fact-checking, and writes verified structured answers.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            val starters = listOf(
                                                "/research Compare Kotlin Compose vs Flutter performance in 2026",
                                                "/shop Compare top flagship Android phones by camera & battery",
                                                "/verify Does HTTPS encrypt URL paths and query parameters?",
                                                "/graph Map key companies and models leading open-source AI"
                                            )
                                            starters.forEach { starter ->
                                                Surface(
                                                    onClick = {
                                                        promptInput = starter
                                                        scope.launch {
                                                            PivaOpenClawAgentEngine.executeAgentTask(
                                                                rawPrompt = starter,
                                                                attachedUrl = attachedUrl.takeIf { it.isNotBlank() },
                                                                context = context
                                                            )
                                                        }
                                                    },
                                                    color = MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = starter,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(workspace.messages, key = { it.id }) { msg ->
                                    OpenClawMessageCard(
                                        message = msg,
                                        onCopy = {
                                            clipboard.setText(AnnotatedString(msg.text))
                                            statusNotice = "Copied Piva AI answer."
                                        },
                                        onOpenUrl = onOpenUrlInBrowser,
                                        onOpenFirecrawl = onOpenInFirecrawl
                                    )
                                }
                            }
                        }

                        if (attachedUrl.isNotBlank()) {
                            AssistChip(
                                onClick = { attachedUrl = "" },
                                label = { Text("Context URL: ${attachedUrl.take(42)} ✕", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = promptInput,
                                onValueChange = { promptInput = it },
                                placeholder = { Text("Ask Piva AI, paste a URL, or use /research, /compare, /shop...") },
                                maxLines = 3,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("openclaw_prompt_input")
                            )
                            Button(
                                enabled = !workspace.isRunning && promptInput.isNotBlank(),
                                onClick = {
                                    val toSend = promptInput.trim()
                                    val skillArg = selectedSkillId
                                    promptInput = ""
                                    scope.launch {
                                        PivaOpenClawAgentEngine.executeAgentTask(
                                            rawPrompt = toSend,
                                            explicitSkillId = skillArg,
                                            attachedUrl = attachedUrl.takeIf { it.isNotBlank() },
                                            context = context
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                modifier = Modifier.testTag("openclaw_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Piva AI")
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 1: CLAWHUB SKILLS REGISTRY + CUSTOM SKILL BUILDER
                // =============================================================
                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(workspace.skills, key = { it.id }) { skill ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${skill.name}  ${skill.command}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Tools: ${skill.toolsEnabled.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Switch(
                                            checked = skill.isEnabled,
                                            onCheckedChange = { PivaOpenClawAgentEngine.toggleSkill(context, skill.id) }
                                        )
                                    }
                                    Text(
                                        text = skill.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            selectedSkillId = skill.id
                                            promptInput = "${skill.command} "
                                            selectedTab = 0
                                        }
                                    ) {
                                        Text("Use ${skill.command}")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Create Custom Research Skill", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = newSkillName,
                                        onValueChange = { newSkillName = it },
                                        label = { Text("Skill Name (e.g., Market Analyst)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = newSkillCmd,
                                        onValueChange = { newSkillCmd = it },
                                        label = { Text("Slash Command (e.g., /market)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = newSkillDirective,
                                        onValueChange = { newSkillDirective = it },
                                        label = { Text("System Instructions") },
                                        minLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        enabled = newSkillName.isNotBlank() && newSkillCmd.isNotBlank(),
                                        onClick = {
                                            PivaOpenClawAgentEngine.addCustomSkill(
                                                context = context,
                                                name = newSkillName,
                                                command = newSkillCmd,
                                                description = newSkillDirective.take(120),
                                                directive = newSkillDirective
                                            )
                                            statusNotice = "Created custom skill '$newSkillName'!"
                                            newSkillName = ""
                                            newSkillCmd = ""
                                            newSkillDirective = ""
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save Custom Skill")
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 2: NLP & TEXT INTELLIGENCE LAB
                // =============================================================
                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = nlpInputText,
                                onValueChange = { nlpInputText = it },
                                label = { Text("Paste Text or Any URL (Auto-Crawled)") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth().testTag("openclaw_nlp_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    enabled = !nlpRunning && nlpInputText.isNotBlank(),
                                    onClick = {
                                        nlpRunning = true
                                        scope.launch {
                                            val (rep, out) = PivaOpenClawAgentEngine.runNlpTransformation(
                                                nlpInputText,
                                                "Executive Summary + Key Entities & Insights"
                                            )
                                            nlpReport = rep
                                            nlpTransformedOutput = out
                                            nlpRunning = false
                                        }
                                    },
                                    modifier = Modifier.testTag("openclaw_nlp_analyze_button")
                                ) {
                                    Text("Analyze & Summarize")
                                }
                                FilledTonalButton(
                                    enabled = !nlpRunning && nlpInputText.isNotBlank(),
                                    onClick = {
                                        nlpRunning = true
                                        scope.launch {
                                            val (rep, out) = PivaOpenClawAgentEngine.runNlpTransformation(
                                                nlpInputText,
                                                "Extract Structured Action Items, Decisions & Risks Table"
                                            )
                                            nlpReport = rep
                                            nlpTransformedOutput = out
                                            nlpRunning = false
                                        }
                                    }
                                ) {
                                    Text("Action Items")
                                }
                                FilledTonalButton(
                                    enabled = !nlpRunning && nlpInputText.isNotBlank(),
                                    onClick = {
                                        nlpRunning = true
                                        scope.launch {
                                            val (rep, out) = PivaOpenClawAgentEngine.runNlpTransformation(
                                                nlpInputText,
                                                "Translate to Clear Simple English & Explain Key Concepts"
                                            )
                                            nlpReport = rep
                                            nlpTransformedOutput = out
                                            nlpRunning = false
                                        }
                                    }
                                ) {
                                    Text("Translate / Simplify")
                                }
                            }
                        }

                        nlpReport?.let { rep ->
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Quantitative NLP Metrics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AssistChip(onClick = {}, label = { Text("${rep.wordCount} words • ${rep.readingTimeMinutes}m read") })
                                            AssistChip(onClick = {}, label = { Text("Sentiment: ${rep.sentimentLabel}") })
                                            AssistChip(onClick = {}, label = { Text("Readability: ${rep.fleschReadingEase}/100") })
                                            rep.detectedTopics.forEach { t ->
                                                AssistChip(onClick = {}, label = { Text(t) })
                                            }
                                        }
                                        if (rep.topKeyphrases.isNotEmpty()) {
                                            Text(
                                                text = "Keyphrases: ${rep.topKeyphrases.joinToString(" • ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (rep.namedEntities.isNotEmpty()) {
                                            Text(
                                                text = "Named Entities: ${rep.namedEntities.take(10).joinToString(", ") { "${it.text} [${it.type}]" }}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (nlpTransformedOutput.isNotBlank()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PivaFormattedSummaryProse(text = nlpTransformedOutput, expanded = true)
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 3: PERSISTENT MEMORY.md & SOUL.md WORKSPACE
                // =============================================================
                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            var rulesDraft by remember(workspace.agentRulesPrompt) { mutableStateOf(workspace.agentRulesPrompt) }
                            Text("Assistant Persona & Directives", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = soulDraft,
                                onValueChange = { soulDraft = it },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Your Research Preferences", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = userDraft,
                                onValueChange = { userDraft = it },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Workflow Rules", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = rulesDraft,
                                onValueChange = { rulesDraft = it },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    PivaOpenClawAgentEngine.updateSoulAndUserProfile(context, soulDraft, userDraft, rulesDraft)
                                    statusNotice = "Saved assistant persona, preferences & workflow rules."
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Persona & Rules")
                            }
                        }

                        item {
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Saved Research Memory (${workspace.memories.size} Notes)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newMemoryInput,
                                    onValueChange = { newMemoryInput = it },
                                    placeholder = { Text("Add a persistent research preference or rule...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = newMemoryInput.isNotBlank(),
                                    onClick = {
                                        PivaOpenClawAgentEngine.addMemory(context, newMemoryCategory, newMemoryInput)
                                        newMemoryInput = ""
                                        statusNotice = "Saved to MEMORY.md."
                                    }
                                ) {
                                    Text("Add")
                                }
                            }
                        }

                        items(workspace.memories, key = { it.id }) { mem ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mem.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Text(mem.content, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { PivaOpenClawAgentEngine.removeMemory(context, mem.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove memory")
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 4: AUTOMATED HEARTBEAT / SCHEDULED RESEARCH TASKS
                // =============================================================
                4 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(workspace.heartbeatTasks, key = { it.id }) { task ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(task.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(task.scheduleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Switch(
                                                checked = task.isEnabled,
                                                onCheckedChange = { PivaOpenClawAgentEngine.toggleHeartbeatTask(context, task.id) }
                                            )
                                            if (task.id.startsWith("hb_custom_")) {
                                                IconButton(onClick = { PivaOpenClawAgentEngine.deleteHeartbeatTask(context, task.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete monitor")
                                                }
                                            }
                                            FilledTonalButton(
                                                enabled = !workspace.isRunning && task.isEnabled,
                                                onClick = {
                                                    selectedTab = 0
                                                    scope.launch {
                                                        PivaOpenClawAgentEngine.runHeartbeatTask(task.id, context)
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Run")
                                            }
                                        }
                                    }
                                    Text(task.prompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (task.lastOutputPreview.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Last run: ${task.lastOutputPreview}",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(10.dp),
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            var newMonitorName by remember { mutableStateOf("") }
                            var newMonitorSchedule by remember { mutableStateOf("Daily • On-Demand") }
                            var newMonitorPrompt by remember { mutableStateOf("") }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Create Custom Topic Monitor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = newMonitorName,
                                        onValueChange = { newMonitorName = it },
                                        label = { Text("Monitor Name (e.g., Nepal Tech & Startup Pulse)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("openclaw_new_monitor_name")
                                    )
                                    OutlinedTextField(
                                        value = newMonitorSchedule,
                                        onValueChange = { newMonitorSchedule = it },
                                        label = { Text("Schedule Label (e.g., Daily • Morning)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = newMonitorPrompt,
                                        onValueChange = { newMonitorPrompt = it },
                                        label = { Text("Automated Research Prompt") },
                                        placeholder = { Text("/research Latest renewable energy breakthroughs this week") },
                                        minLines = 2,
                                        modifier = Modifier.fillMaxWidth().testTag("openclaw_new_monitor_prompt")
                                    )
                                    Button(
                                        enabled = newMonitorName.isNotBlank() && newMonitorPrompt.isNotBlank(),
                                        onClick = {
                                            PivaOpenClawAgentEngine.addCustomHeartbeatTask(
                                                context = context,
                                                name = newMonitorName,
                                                scheduleLabel = newMonitorSchedule,
                                                prompt = newMonitorPrompt
                                            )
                                            statusNotice = "Created monitor \"$newMonitorName\"!"
                                            newMonitorName = ""
                                            newMonitorPrompt = ""
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("openclaw_create_monitor_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save Monitor")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenClawMessageCard(
    message: PivaOpenClawAgentEngine.OpenClawChatMessage,
    onCopy: () -> Unit,
    onOpenUrl: (title: String, url: String) -> Unit,
    onOpenFirecrawl: (url: String) -> Unit
) {
    var expandTools by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (message.isUser) "You" else "Piva AI • ${message.skillUsed ?: "Research"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (message.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                )
                if (!message.isUser) {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy answer", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Collapsible Live Tool-Calling Execution Trace
            if (!message.isUser && message.toolSteps.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandTools = !expandTools }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${message.toolSteps.size} Autonomous Tool Steps Executed",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(
                                imageVector = if (expandTools) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle tool trace",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        AnimatedVisibility(visible = expandTools) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                message.toolSteps.forEach { step ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (step.status == "done") Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(14.dp).padding(top = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = "${step.toolName} (${step.durationMs}ms)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = step.outputSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (message.isUser) {
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
            } else {
                PivaFormattedSummaryProse(text = message.text, expanded = true)
            }

            // Clickable Verified Sources + Firecrawl shortcut
            if (!message.isUser && message.sources.isNotEmpty()) {
                HorizontalDivider()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    message.sources.take(6).forEach { (title, url) ->
                        AssistChip(
                            onClick = { onOpenUrl(title, url) },
                            label = {
                                Text(
                                    text = title.take(28),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                    message.sources.firstOrNull()?.let { (_, firstUrl) ->
                        AssistChip(
                            onClick = { onOpenFirecrawl(firstUrl) },
                            leadingIcon = { Icon(PivaIcons.SiteRadar, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Inspect Source", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    }
}
