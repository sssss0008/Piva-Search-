package com.example.ui

import com.example.ui.icons.PivaIcons
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.PivaAiStudioEngine
import com.example.data.remote.PivaAiStudioTab
import com.example.data.remote.PivaDocAnalysisAction
import com.example.data.remote.PivaGeneratedImageItem
import com.example.data.remote.PivaImageAspectRatio
import com.example.data.remote.PivaImageModelTier
import com.example.data.remote.PivaImageStudioMode
import com.example.data.remote.PivaImageStylePreset
import com.example.data.remote.PivaOnDeviceMp4VideoRenderer
import com.example.data.remote.PivaUploadedDocument
import com.example.data.remote.PivaVideoProductionJob
import com.example.data.remote.PivaVideoStyle
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Top Studio Tab Bar inside Piva AI (`Chat & RAG` | `Document AI` | `Image Studio` | `Video Studio`).
 */
@Composable
fun PivaAiStudioTabBar(
    activeTab: PivaAiStudioTab,
    uploadedDocCount: Int,
    generatedImageCount: Int,
    isDarkTheme: Boolean,
    onSelectTab: (PivaAiStudioTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF11151D) else Color(0xFFF1F5F9)
    val selectedBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFFFFFFF)
    val borderCol = if (isDarkTheme) Color(0xFF273142) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val accent = Color(0xFFA855F7)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceBg)
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .padding(4.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PivaAiStudioTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val icon = when (tab) {
                PivaAiStudioTab.CHAT_RAG -> Icons.Default.Forum
                PivaAiStudioTab.DOCUMENT_ANALYZER -> Icons.Default.Description
                PivaAiStudioTab.IMAGE_STUDIO -> Icons.Default.Brush
                PivaAiStudioTab.VIDEO_STUDIO -> Icons.Default.MovieCreation
            }
            val badgeCount = when (tab) {
                PivaAiStudioTab.DOCUMENT_ANALYZER -> uploadedDocCount
                PivaAiStudioTab.IMAGE_STUDIO -> generatedImageCount
                else -> 0
            }
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) selectedBg else Color.Transparent,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) accent.copy(alpha = 0.45f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("piva_ai_studio_tab_${tab.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) accent else textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (badgeCount > 0) "${tab.label} ($badgeCount)" else tab.label,
                        color = if (selected) textPrimary else textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Piva AI Document Analyzer Studio (PDF, Word DOCX, Excel XLSX, PowerPoint PPTX, CSV, TXT, Image OCR).
 * Uses zero-permission Android Document Picker & Photo Picker + real Firebase AI Logic streaming.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaDocumentAnalyzerStudioPanel(
    uploadedDocuments: List<PivaUploadedDocument>,
    isAnalyzing: Boolean,
    analysisMarkdown: String?,
    analysisError: String?,
    isDarkTheme: Boolean,
    onUploadDocumentUris: (List<Uri>) -> Unit,
    onRemoveDocument: (String) -> Unit,
    onClearAllDocuments: () -> Unit,
    onRunDocumentAnalysis: (String, PivaDocAnalysisAction?) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var customDocQuestion by remember { mutableStateOf("") }
    var copiedReport by remember { mutableStateOf(false) }

    val cardBg = if (isDarkTheme) Color(0xFF11151D) else Color(0xFFFFFFFF)
    val surfaceMuted = if (isDarkTheme) Color(0xFF181F2C) else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentBlue = Color(0xFFA78BFA)
    val accentEmerald = Color(0xFF10B981)

    val multiDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onUploadDocumentUris(uris)
        }
    }

    val photoDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadDocumentUris(listOf(uri))
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Upload & Multi-Format Ingestion Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accentBlue.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Piva AI Document Analyzer",
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "PDF • DOCX • XLSX • PPTX • CSV • TXT • Scanned OCR",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    if (uploadedDocuments.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAllDocuments,
                            modifier = Modifier.testTag("doc_ai_clear_all_btn")
                        ) {
                            Text("Clear", fontSize = 11.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            multiDocPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "application/json",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "image/*"
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("doc_ai_upload_files_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload Files", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            photoDocPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("doc_ai_upload_scan_photo_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Photo/Chart", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Uploaded Documents Shelf
                if (uploadedDocuments.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Upload 1 or more PDFs, Word/Excel/PowerPoint files, CSV spreadsheets, or scanned receipts/charts to summarize, extract tables, build quizzes, translate, or chat across documents.",
                            color = textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        uploadedDocuments.forEach { doc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = surfaceMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, accentEmerald.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accentBlue.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = doc.fileTypeLabel,
                                            color = accentBlue,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.displayName,
                                            color = textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append("${doc.pageCount} pg")
                                                if (doc.wordCount > 0) append(" • ${doc.wordCount} words")
                                                if (doc.previewBitmaps.isNotEmpty()) append(" • ${doc.previewBitmaps.size} visual OCR frames")
                                            },
                                            color = textSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveDocument(doc.id) },
                                        modifier = Modifier.testTag("doc_ai_remove_${doc.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove ${doc.displayName}",
                                            tint = textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1-Tap Structured Analysis Action Chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PivaDocAnalysisAction.entries.forEach { action ->
                            Surface(
                                onClick = {
                                    if (!isAnalyzing) onRunDocumentAnalysis(action.instruction, action)
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = accentEmerald.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, accentEmerald.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                    .testTag("doc_ai_action_${action.id}")
                            ) {
                                Text(
                                    text = action.label,
                                    color = textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Multi-Document Custom Question Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customDocQuestion,
                        onValueChange = { customDocQuestion = it },
                        placeholder = { Text("Ask any question across uploaded documents…") },
                        enabled = uploadedDocuments.isNotEmpty() && !isAnalyzing,
                        maxLines = 2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("doc_ai_question_input")
                    )
                    Button(
                        onClick = {
                            if (customDocQuestion.isNotBlank() && uploadedDocuments.isNotEmpty()) {
                                onRunDocumentAnalysis(customDocQuestion, null)
                                customDocQuestion = ""
                            }
                        },
                        enabled = uploadedDocuments.isNotEmpty() && customDocQuestion.isNotBlank() && !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(containerColor = accentEmerald),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_ai_ask_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Analyze Document", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Loading / Error / Grounded Analysis Result Card
        if (isAnalyzing) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentBlue)
                    Text(
                        text = "Piva AI reading ${uploadedDocuments.size} document(s) & extracting cited answers…",
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (!analysisError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = analysisError,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!analysisMarkdown.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accentEmerald.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Piva AI Document Intelligence Report",
                            color = accentEmerald,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(analysisMarkdown))
                                copiedReport = true
                            },
                            modifier = Modifier.testTag("doc_ai_copy_report_btn")
                        ) {
                            Icon(
                                imageVector = if (copiedReport) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy report",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (copiedReport) "Copied" else "Export MD", fontSize = 11.sp)
                        }
                    }
                    Text(
                        text = analysisMarkdown,
                        color = textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

/**
 * Piva AI Image Generator & Image Editor Studio:
 * - AI Design & Poster (Free): Gemini-directed vector artwork, logos, posters & photo overlays (no Blaze billing needed).
 * - AI Photo (Blaze Plan): Photorealistic raster synthesis & AI photo editing via Piva Vision HD/Pro/Fast.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaImageStudioPanel(
    isGenerating: Boolean,
    errorMessage: String?,
    generatedImages: List<PivaGeneratedImageItem>,
    selectedEditBitmap: Bitmap?,
    isDarkTheme: Boolean,
    onPickEditSourceUri: (Uri) -> Unit,
    onSetEditSourceBitmap: (Bitmap?) -> Unit,
    onGenerateOrEditImage: (
        prompt: String,
        studioMode: PivaImageStudioMode,
        aspectRatio: PivaImageAspectRatio,
        modelTier: PivaImageModelTier,
        stylePreset: PivaImageStylePreset?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var promptText by remember { mutableStateOf("") }
    var selectedStudioMode by remember { mutableStateOf(PivaImageStudioMode.AI_DESIGN_FREE) }
    var selectedAspect by remember { mutableStateOf(PivaImageAspectRatio.SQUARE_1_1) }
    var selectedModel by remember { mutableStateOf(PivaImageModelTier.PIVA_VISION_HD) }
    var selectedStyle by remember { mutableStateOf<PivaImageStylePreset?>(PivaImageStylePreset.NATURAL) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    val cardBg = if (isDarkTheme) Color(0xFF11151D) else Color(0xFFFFFFFF)
    val surfaceMuted = if (isDarkTheme) Color(0xFF181F2C) else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentViolet = Color(0xFFA855F7)

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickEditSourceUri(uri)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accentViolet.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Piva AI Image Studio",
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Text-to-Image • AI Photo Editor • Logo, Thumbnail & Product Studio",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("image_studio_pick_edit_photo_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (selectedEditBitmap != null) "Change Photo" else "Edit Photo", fontSize = 11.sp)
                    }
                }

                // Active Image-to-Image Edit Reference Preview
                if (selectedEditBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = surfaceMuted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                bitmap = selectedEditBitmap.asImageBitmap(),
                                contentDescription = "Source image for AI editing",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Image-to-Image Edit Mode Active",
                                    color = accentViolet,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Describe changes (remove background, relight, restyle, expand…)",
                                    color = textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = { onSetEditSourceBitmap(null) },
                                modifier = Modifier.testTag("image_studio_clear_edit_photo_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove reference image", tint = textSecondary)
                            }
                        }
                    }
                }

                // Prompt Field
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text(
                            if (selectedEditBitmap != null) {
                                "e.g. Replace background with sunlit Himalayan mountain terrace, studio lighting…"
                            } else {
                                "e.g. Minimalist geometric mountain logo for Piva Search, emerald and cobalt gradient…"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_studio_prompt_input")
                )

                // Studio Mode Switcher: AI Design & Poster (Free) vs AI Photo (Blaze Plan)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PivaImageStudioMode.entries.forEach { mode ->
                            val active = mode == selectedStudioMode
                            val modeAccent = if (mode == PivaImageStudioMode.AI_DESIGN_FREE) {
                                Color(0xFF10B981)
                            } else {
                                accentViolet
                            }
                            Surface(
                                onClick = { selectedStudioMode = mode },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) modeAccent.copy(alpha = 0.2f) else surfaceMuted,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .border(
                                        1.dp,
                                        if (active) modeAccent else textSecondary.copy(alpha = 0.25f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .testTag("image_studio_mode_${mode.id}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (active) textPrimary else textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = selectedStudioMode.subtitle,
                        color = textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                // Raster Model Tier Selector (Only for AI Photo Blaze Mode)
                if (selectedStudioMode == PivaImageStudioMode.AI_PHOTO_BLAZE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PivaImageModelTier.entries.forEach { tier ->
                            val active = tier == selectedModel
                            Surface(
                                onClick = { selectedModel = tier },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) accentViolet.copy(alpha = 0.2f) else surfaceMuted,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(
                                        1.dp,
                                        if (active) accentViolet else textSecondary.copy(alpha = 0.25f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .testTag("image_studio_model_${tier.id}")
                            ) {
                                Text(
                                    text = tier.label,
                                    color = if (active) textPrimary else textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Aspect Ratio Selector Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PivaImageAspectRatio.entries.forEach { ratio ->
                        val active = ratio == selectedAspect
                        Surface(
                            onClick = { selectedAspect = ratio },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFFA78BFA).copy(alpha = 0.2f) else surfaceMuted,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    if (active) Color(0xFFA78BFA) else textSecondary.copy(alpha = 0.25f),
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("image_studio_ratio_${ratio.id}")
                        ) {
                            Text(
                                text = ratio.label,
                                color = if (active) textPrimary else textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Style Preset Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PivaImageStylePreset.entries.forEach { preset ->
                        val active = preset == selectedStyle
                        Surface(
                            onClick = { selectedStyle = if (active) null else preset },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) Color(0xFF10B981).copy(alpha = 0.2f) else Color.Transparent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    if (active) Color(0xFF10B981) else textSecondary.copy(alpha = 0.25f),
                                    RoundedCornerShape(999.dp)
                                )
                                .testTag("image_studio_style_${preset.id}")
                        ) {
                            Text(
                                text = preset.label,
                                color = if (active) textPrimary else textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Primary Generate / Edit CTA
                Button(
                    onClick = {
                        saveFeedback = null
                        onGenerateOrEditImage(
                            promptText,
                            selectedStudioMode,
                            selectedAspect,
                            selectedModel,
                            selectedStyle
                        )
                    },
                    enabled = promptText.isNotBlank() && !isGenerating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedStudioMode == PivaImageStudioMode.AI_DESIGN_FREE) {
                            Color(0xFF10B981)
                        } else {
                            accentViolet
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("image_studio_generate_btn")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedStudioMode == PivaImageStudioMode.AI_DESIGN_FREE) {
                                "Designing with Piva Design AI…"
                            } else {
                                "Generating with ${selectedModel.label} (30–60s)…"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                selectedStudioMode == PivaImageStudioMode.AI_DESIGN_FREE && selectedEditBitmap != null ->
                                    "Apply AI Design Overlay (Free)"
                                selectedStudioMode == PivaImageStudioMode.AI_DESIGN_FREE ->
                                    "Create AI Design & Poster (Free)"
                                selectedEditBitmap != null -> "Apply AI Photo Edit (Blaze)"
                                else -> "Generate AI Photo (Blaze)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Real Error Surfacing (Strict Zero-Mock Policy)
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!saveFeedback.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF10B981).copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = saveFeedback.orEmpty(),
                    color = Color(0xFF10B981),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Latest Generated Image Showcase + Save & Re-Edit Actions
        generatedImages.firstOrNull()?.let { latest ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accentViolet.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        bitmap = latest.bitmap.asImageBitmap(),
                        contentDescription = latest.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Text(
                        text = "${latest.modelLabel} • ${latest.aspectRatioLabel}${if (latest.isEdit) " • Edited" else ""}",
                        color = accentViolet,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = latest.prompt,
                        color = textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val saved = PivaAiStudioEngine.saveBitmapToGallery(context, latest.bitmap, latest.prompt)
                                    saveFeedback = saved.fold(
                                        onSuccess = { name -> "Saved to Pictures/PivaAI/$name" },
                                        onFailure = { err -> "Save failed: ${err.localizedMessage}" }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("image_studio_save_gallery_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save PNG", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onSetEditSourceBitmap(latest.bitmap) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("image_studio_reedit_btn")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit This", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // History Strip
        if (generatedImages.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Generation History (${generatedImages.size})",
                    color = textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    generatedImages.drop(1).forEach { item ->
                        Surface(
                            onClick = { onSetEditSourceBitmap(item.bitmap) },
                            shape = RoundedCornerShape(12.dp),
                            color = surfaceMuted,
                            modifier = Modifier.size(88.dp)
                        ) {
                            Image(
                                bitmap = item.bitmap.asImageBitmap(),
                                contentDescription = item.prompt,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Piva AI Video Production Studio:
 * - Free-tier Gemini directs a 3-scene storyboard, camera motions, .SRT subtitles, and Veo/LTX-2 prompts.
 * - Encodes a real playable H.264 `.mp4` video on-device via MediaCodec + MediaMuxer with inline playback & gallery export.
 * - Optional AI Photo Keyframes via Piva Vision HD when Blaze billing is active.
 */
@Composable
fun PivaVideoStudioPanel(
    activeJob: PivaVideoProductionJob?,
    referenceBitmap: Bitmap?,
    isDarkTheme: Boolean,
    onPickReferenceImageUri: (Uri) -> Unit,
    onClearReferenceImage: () -> Unit,
    onStartVideoJob: (prompt: String, style: PivaVideoStyle, generateKeyframes: Boolean) -> Unit,
    onCancelVideoJob: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var videoPrompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(PivaVideoStyle.CINEMATIC) }
    var renderKeyframes by remember { mutableStateOf(false) }
    var copiedSrt by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var mp4SaveFeedback by remember { mutableStateOf<String?>(null) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    val refImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickReferenceImageUri(uri)
    }

    val cardBg = if (isDarkTheme) Color(0xFF11151D) else Color(0xFFFFFFFF)
    val surfaceMuted = if (isDarkTheme) Color(0xFF181F2C) else Color(0xFFF8FAFC)
    val textPrimary = if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentAmber = Color(0xFFF59E0B)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accentAmber.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Piva AI Video Studio",
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "AI Director • Real Playable MP4 Renderer • SRT Subtitles & Voiceover",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            refImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("video_studio_pick_ref_btn")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (referenceBitmap != null) "Ref Set" else "First Frame", fontSize = 11.sp)
                    }
                }

                if (referenceBitmap != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(surfaceMuted)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = referenceBitmap.asImageBitmap(),
                            contentDescription = "Video reference frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "Image-to-Video Reference Frame Attached",
                            color = accentAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearReferenceImage) {
                            Icon(Icons.Default.Close, contentDescription = "Clear reference image", tint = textSecondary)
                        }
                    }
                }

                OutlinedTextField(
                    value = videoPrompt,
                    onValueChange = { videoPrompt = it },
                    placeholder = { Text("e.g. 15-second cinematic sunrise drone journey over Kathmandu valley and Mount Everest…") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_studio_prompt_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PivaVideoStyle.entries.forEach { style ->
                        val active = style == selectedStyle
                        Surface(
                            onClick = { selectedStyle = style },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) accentAmber.copy(alpha = 0.2f) else surfaceMuted,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    if (active) accentAmber else textSecondary.copy(alpha = 0.25f),
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("video_studio_style_${style.id}")
                        ) {
                            Text(
                                text = style.label,
                                color = if (active) textPrimary else textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Photo Keyframes (Requires Blaze Plan)",
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Off = instant free-tier MP4 video using Gemini storyboard & your optional First Frame",
                            color = textSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = renderKeyframes,
                        onCheckedChange = { renderKeyframes = it },
                        modifier = Modifier.testTag("video_studio_keyframes_switch")
                    )
                }

                val isRunning = activeJob?.isRunning == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            copiedSrt = false
                            mp4SaveFeedback = null
                            onStartVideoJob(videoPrompt, selectedStyle, renderKeyframes)
                        },
                        enabled = videoPrompt.isNotBlank() && !isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = accentAmber, contentColor = Color(0xFF0F172A)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("video_studio_generate_btn")
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isRunning) "Rendering Video…" else "Generate MP4 Video", fontWeight = FontWeight.ExtraBold)
                    }
                    if (isRunning) {
                        OutlinedButton(
                            onClick = onCancelVideoJob,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("video_studio_cancel_btn")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel Job", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Async Job Status & Results Card
        activeJob?.let { job ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accentAmber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "JOB #${job.jobId}",
                            color = accentAmber,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${(job.progressFraction * 100).toInt()}%",
                            color = textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    LinearProgressIndicator(
                        progress = { job.progressFraction.coerceIn(0f, 1f) },
                        color = accentAmber,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = job.statusLabel,
                        color = textSecondary,
                        fontSize = 12.sp
                    )

                    if (!job.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = job.errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!job.keyframeNotice.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accentAmber.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = job.keyframeNotice,
                                color = textPrimary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (job.title.isNotBlank()) {
                        Text(
                            text = "${job.title} (${job.totalDurationSeconds}s • ${job.style.label})",
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    // Built-in Playable MP4 Video Player & Save to Gallery
                    val renderedPath = job.renderedMp4Path
                    if (!renderedPath.isNullOrBlank() && File(renderedPath).exists()) {
                        PivaInlineMp4VideoPlayer(
                            mp4Path = renderedPath,
                            isPortrait = job.style.aspectRatio == PivaImageAspectRatio.PORTRAIT_9_16,
                            accentColor = accentAmber,
                            onSaveToGallery = {
                                scope.launch {
                                    val res = PivaOnDeviceMp4VideoRenderer.saveMp4ToGallery(
                                        context = context,
                                        mp4File = File(renderedPath),
                                        displayTitle = job.title.ifBlank { job.prompt }
                                    )
                                    mp4SaveFeedback = res.fold(
                                        onSuccess = { fileName -> "Saved MP4 to Movies/PivaAI/$fileName" },
                                        onFailure = { err -> "Save failed: ${err.localizedMessage}" }
                                    )
                                }
                            }
                        )
                    }

                    if (!mp4SaveFeedback.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = mp4SaveFeedback.orEmpty(),
                                color = Color(0xFF10B981),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Voiceover Preview & Export SRT Row
                    if (job.scenes.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (isSpeaking) {
                                        tts.stop()
                                        isSpeaking = false
                                    } else {
                                        val script = job.scenes.joinToString(" ") { it.voiceoverNarration }
                                        tts.speak(script, TextToSpeech.QUEUE_FLUSH, null, "piva_vo_${job.jobId}")
                                        isSpeaking = true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("video_studio_tts_preview_btn")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSpeaking) "Stop Voice" else "Voiceover TTS", fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val fullExport = buildString {
                                        appendLine("# ${job.title} (${job.style.label})")
                                        appendLine()
                                        job.scenes.forEach { sc ->
                                            appendLine("## Scene ${sc.sceneNumber} (${sc.durationSeconds}s)")
                                            appendLine("- Camera: ${sc.cameraMotion}")
                                            appendLine("- Veo 3.1 / LTX-2 Prompt: ${sc.veoMotionPrompt}")
                                            appendLine("- Voiceover: ${sc.voiceoverNarration}")
                                            appendLine()
                                        }
                                        appendLine("## SRT Subtitles")
                                        appendLine(job.srtSubtitles)
                                    }
                                    clipboard.setText(AnnotatedString(fullExport))
                                    copiedSrt = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("video_studio_copy_package_btn")
                            ) {
                                Icon(
                                    imageVector = if (copiedSrt) Icons.Default.Check else Icons.Default.Subtitles,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (copiedSrt) "Copied!" else "Copy Script & SRT", fontSize = 11.sp)
                            }
                        }

                        // Scene-by-Scene Storyboard Cards
                        job.scenes.forEach { scene ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = surfaceMuted,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Scene ${scene.sceneNumber} • ${scene.durationSeconds}s • ${scene.cameraMotion}",
                                        color = accentAmber,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    scene.keyframeBitmap?.let { bmp ->
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Scene ${scene.sceneNumber} keyframe",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 220.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    Text(
                                        text = "Voiceover: \"${scene.voiceoverNarration}\"",
                                        color = textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Veo / LTX-2 Prompt: ${scene.veoMotionPrompt}",
                                        color = textSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Built-in TextureView + MediaPlayer composable for playing on-device rendered H.264 `.mp4` videos
 * smoothly inside scrollable Compose containers without SurfaceView z-order artifacts.
 */
@Composable
private fun PivaInlineMp4VideoPlayer(
    mp4Path: String,
    isPortrait: Boolean,
    accentColor: Color,
    onSaveToGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember(mp4Path) { mutableStateOf(false) }
    val playerHolder = remember(mp4Path) { mutableStateOf<MediaPlayer?>(null) }
    val surfaceHolder = remember(mp4Path) { mutableStateOf<Surface?>(null) }

    DisposableEffect(mp4Path) {
        onDispose {
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
            }
            playerHolder.value = null
            runCatching { surfaceHolder.value?.release() }
            surfaceHolder.value = null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isPortrait) {
                        Modifier
                            .heightIn(max = 360.dp)
                            .aspectRatio(9f / 16f)
                    } else {
                        Modifier.aspectRatio(16f / 9f)
                    }
                )
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF090D16))
                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            key(mp4Path) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                    runCatching {
                                        playerHolder.value?.release()
                                        surfaceHolder.value?.release()
                                        val surf = Surface(st)
                                        surfaceHolder.value = surf
                                        val mp = MediaPlayer().apply {
                                            setSurface(surf)
                                            setDataSource(mp4Path)
                                            isLooping = true
                                            setOnPreparedListener { readyMp ->
                                                readyMp.start()
                                                isPlaying = true
                                            }
                                            prepareAsync()
                                        }
                                        playerHolder.value = mp
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit

                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    runCatching {
                                        playerHolder.value?.setSurface(null)
                                        playerHolder.value?.stop()
                                        playerHolder.value?.release()
                                    }
                                    playerHolder.value = null
                                    runCatching { surfaceHolder.value?.release() }
                                    surfaceHolder.value = null
                                    isPlaying = false
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val mp = playerHolder.value ?: return@OutlinedButton
                    runCatching {
                        if (mp.isPlaying) {
                            mp.pause()
                            isPlaying = false
                        } else {
                            mp.start()
                            isPlaying = true
                        }
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("video_studio_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause Video" else "Play Video",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isPlaying) "Pause" else "Play", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    val mp = playerHolder.value ?: return@OutlinedButton
                    runCatching {
                        mp.seekTo(0)
                        mp.start()
                        isPlaying = true
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("video_studio_replay_btn")
            ) {
                Icon(Icons.Default.Replay, contentDescription = "Replay Video", modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = onSaveToGallery,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("video_studio_save_mp4_btn")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save MP4", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

