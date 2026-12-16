package com.jeromelegaspi.jlsai

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeromelegaspi.jlsai.ui.theme.JlsAiTheme
import com.jeromelegaspi.jlsai.ui.theme.JlsIndigo
import com.jeromelegaspi.jlsai.ui.theme.JlsPurple
import com.jeromelegaspi.jlsai.ui.theme.JlsTeal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

enum class JlsModel(
    val displayName: String,
    val modelId: String,
    val subtitle: String
) {
    JLS_FLASH("JLS Flash", "gemini-2.5-flash", "Fast responses • Unlimited credits"),
    JLS_PRO("JLS Pro", "gemini-2.5-pro", "Deep reasoning & code • Unlimited credits"),
    JLS_STUDIO("JLS Studio", "gemini-2.5-flash", "Visual & creative mode • Unlimited credits")
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val modelUsed: JlsModel = JlsModel.JLS_PRO,
    val hasImageAttachment: Boolean = false,
    val generatedArtSeed: Int? = null
)

data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val model: JlsModel = JlsModel.JLS_PRO,
    val messages: List<ChatMessage> = emptyList()
)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }

        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }
            JlsAiTheme(darkTheme = isDarkTheme) {
                JlsAiApp(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme },
                    onSpeak = { text ->
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JLS_TTS")
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JlsAiApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val prefs = remember { context.getSharedPreferences("jls_ai_prefs", Context.MODE_PRIVATE) }
    var apiKey by remember {
        mutableStateOf(
            prefs.getString("gemini_api_key", null)
                ?.takeIf { it.isNotBlank() }
                ?: BuildConfig.GEMINI_API_KEY
        )
    }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    // Unlimited app-level credits — never deducted or capped
    val hasUnlimitedCredits by remember { mutableStateOf(true) }

    var selectedModel by remember { mutableStateOf(JlsModel.JLS_PRO) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var showCreatorDialog by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(false) }

    val sessions = remember {
        mutableStateListOf(
            ChatSession(
                title = "About JLS AI & Creator",
                model = JlsModel.JLS_PRO,
                messages = listOf(
                    ChatMessage(
                        isUser = false,
                        text = "Welcome to **JLS AI** — created by **Jerome Legaspi Semion**.

" +
                            "JLS stands for **Jerome Legaspi Semion**. This mobile assistant includes **Unlimited Credits** inside the app with zero message or credit locks.

" +
                            "Tap the Key icon in the top bar anytime to connect your Gemini API key for live AI responses.",
                        modelUsed = JlsModel.JLS_PRO
                    )
                )
            )
        )
    }
    var activeSessionId by remember { mutableStateOf(sessions.first().id) }
    val activeSession = sessions.find { it.id == activeSessionId } ?: sessions.first()
    val listState = rememberLazyListState()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, it)
                    ImageDecoder.decodeBitmap(source)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, it)
                }
                attachedBitmap = bitmap
            } catch (_: Exception) {
                Toast.makeText(context, "Unable to load image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                promptText = if (promptText.isBlank()) spoken else "$promptText $spoken"
            }
        }
    }

    fun startNewChat() {
        val newSession = ChatSession(
            title = "New JLS Chat",
            model = selectedModel,
            messages = emptyList()
        )
        sessions.add(0, newSession)
        activeSessionId = newSession.id
        attachedBitmap = null
        scope.launch { drawerState.close() }
    }

    fun sendPrompt(rawPrompt: String) {
        val cleanPrompt = rawPrompt.trim()
        val bitmapToSend = attachedBitmap
        val hasImg = bitmapToSend != null
        if (!hasUnlimitedCredits || (cleanPrompt.isEmpty() && !hasImg) || isGenerating) return

        val finalUserText = if (cleanPrompt.isNotEmpty()) cleanPrompt else "Analyze this attached image."
        val currentModel = selectedModel
        val historySnapshot = activeSession.messages.toList()

        val idx = sessions.indexOfFirst { it.id == activeSessionId }
        if (idx != -1) {
            val current = sessions[idx]
            val updatedTitle = if (current.messages.isEmpty()) {
                finalUserText.take(32)
            } else {
                current.title
            }
            val userMsg = ChatMessage(
                isUser = true,
                text = finalUserText,
                modelUsed = currentModel,
                hasImageAttachment = hasImg
            )
            sessions[idx] = current.copy(
                title = updatedTitle,
                model = currentModel,
                messages = current.messages + userMsg
            )
        }

        promptText = ""
        attachedBitmap = null
        isGenerating = true

        scope.launch {
            val currentSize = sessions.find { it.id == activeSessionId }?.messages?.size ?: 1
            listState.animateScrollToItem((currentSize - 1).coerceAtLeast(0))

            val replyText = if (apiKey.isNotBlank()) {
                try {
                    callGeminiRestApi(
                        apiKey = apiKey.trim(),
                        model = currentModel,
                        history = historySnapshot,
                        userPrompt = finalUserText,
                        bitmap = bitmapToSend
                    )
                } catch (e: Exception) {
                    "Live Gemini API error: ${e.localizedMessage ?: "Check network or API key."}

" +
                        buildFallbackResponse(finalUserText, currentModel, hasImg)
                }
            } else {
                buildFallbackResponse(finalUserText, currentModel, hasImg) +
                    "

Tip: Tap the Key icon in the top bar to enter a Gemini API key for live responses."
            }

            val artSeed = if (
                currentModel == JlsModel.JLS_STUDIO ||
                finalUserText.contains("image", ignoreCase = true) ||
                finalUserText.contains("draw", ignoreCase = true) ||
                finalUserText.contains("art", ignoreCase = true) ||
                finalUserText.contains("logo", ignoreCase = true)
            ) finalUserText.hashCode() else null

            val botMsg = ChatMessage(
                isUser = false,
                text = replyText,
                modelUsed = currentModel,
                generatedArtSeed = artSeed
            )

            val targetIdx = sessions.indexOfFirst { it.id == activeSessionId }
            if (targetIdx != -1) {
                val cur = sessions[targetIdx]
                sessions[targetIdx] = cur.copy(messages = cur.messages + botMsg)
            }
            isGenerating = false
            val totalItems = sessions.find { it.id == activeSessionId }?.messages?.size ?: 0
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
            }
        }
    }

    if (showApiKeyDialog) {
        var draftKey by remember(apiKey) { mutableStateOf(apiKey) }
        var showKey by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            icon = {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = JlsIndigo)
            },
            title = {
                Text("Gemini API Key", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your Google AI Studio Gemini API key for live responses. App credits in JLS AI are set to Unlimited (∞).",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it },
                        singleLine = true,
                        label = { Text("API Key") },
                        visualTransformation = if (showKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = "Toggle visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = draftKey.trim()
                        apiKey = trimmed
                        prefs.edit().putString("gemini_api_key", trimmed).apply()
                        showApiKeyDialog = false
                        Toast.makeText(context, "Saved Gemini API key", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreatorDialog) {
        AlertDialog(
            onDismissRequest = { showCreatorDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = JlsIndigo
                )
            },
            title = {
                Text("JLS AI Assistant", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "JLS stands for Jerome Legaspi Semion, creator of the JLS AI app.",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Plan Status: Unlimited Credits (∞) enabled in-app.",
                        fontWeight = FontWeight.SemiBold,
                        color = JlsTeal
                    )
                    Text(
                        text = "Designed with a ChatGPT & Gemini inspired mobile experience featuring live Gemini API support, model switching, image attachment, voice-to-text input, text-to-speech playback, and chat history.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCreatorDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(listOf(JlsIndigo, JlsPurple))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "JLS",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("JLS AI", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(
                                    "by Jerome Legaspi Semion",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onToggleTheme) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle Theme"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = JlsTeal.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                tint = JlsTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Unlimited Credits (∞)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = JlsTeal
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { startNewChat() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New chat")
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "RECENT CHATS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            val isSelected = session.id == activeSession.id
                            NavigationDrawerItem(
                                label = {
                                    Text(
                                        text = session.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                selected = isSelected,
                                onClick = {
                                    activeSessionId = session.id
                                    selectedModel = session.model
                                    scope.launch { drawerState.close() }
                                },
                                icon = {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null)
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    ListItem(
                        headlineContent = {
                            Text(
                                "Jerome Legaspi Semion",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        },
                        supportingContent = {
                            Text("Creator of JLS AI • Unlimited Credits", fontSize = 11.sp)
                        },
                        leadingContent = {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = JlsTeal)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch { drawerState.close() }
                                showCreatorDialog = true
                            }
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                        }
                    },
                    title = {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { modelMenuExpanded = true }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "JLS AI",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = selectedModel.displayName,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = JlsIndigo
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Select Model"
                                )
                            }

                            DropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false }
                            ) {
                                JlsModel.entries.forEach { model ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(model.displayName, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    model.subtitle,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        trailingIcon = {
                                            if (model == selectedModel) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = JlsIndigo)
                                            }
                                        },
                                        onClick = {
                                            selectedModel = model
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = JlsTeal.copy(alpha = 0.14f),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { showCreatorDialog = true }
                        ) {
                            Text(
                                text = "∞ Credits",
                                color = JlsTeal,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = { showApiKeyDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = "Gemini API Key",
                                tint = if (apiKey.isNotBlank()) JlsTeal else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { startNewChat() }) {
                            Icon(Icons.Rounded.EditSquare, contentDescription = "New Chat")
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    attachedBitmap?.let { bmp ->
                        Row(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Attached Image",
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Image attached",
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp
                            )
                            IconButton(onClick = { attachedBitmap = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove image")
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "Attach Image",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            BasicTextField(
                                value = promptText,
                                onValueChange = { promptText = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                textStyle = LocalTextStyle.current.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(JlsIndigo),
                                maxLines = 5,
                                decorationBox = { inner ->
                                    if (promptText.isEmpty()) {
                                        Text(
                                            text = "Message JLS AI (Unlimited Credits)...",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 15.sp
                                        )
                                    }
                                    inner()
                                }
                            )

                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JLS AI...")
                                    }
                                    try {
                                        voiceLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Voice input not available on this device",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Voice Input",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val canSend = (promptText.isNotBlank() || attachedBitmap != null) && !isGenerating
                            FilledIconButton(
                                onClick = { sendPrompt(promptText) },
                                enabled = canSend,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = JlsIndigo,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send"
                                )
                            }
                        }
                    }

                    Text(
                        text = "JLS — Jerome Legaspi Semion • Unlimited Credits (∞)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 4.dp)
                    )
                }
            }
        ) { innerPadding ->
            if (activeSession.messages.isEmpty()) {
                WelcomeHeroView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp),
                    onSelectSuggestion = { suggestion -> sendPrompt(suggestion) }
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(activeSession.messages, key = { it.id }) { msg ->
                        MessageBubble(
                            message = msg,
                            onCopy = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("JLS AI", msg.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            onSpeak = { onSpeak(msg.text) }
                        )
                    }
                    if (isGenerating) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = JlsIndigo
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${selectedModel.displayName} is thinking...",
                                    fontSize = 13.sp,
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

private suspend fun callGeminiRestApi(
    apiKey: String,
    model: JlsModel,
    history: List<ChatMessage>,
    userPrompt: String,
    bitmap: Bitmap?
): String = withContext(Dispatchers.IO) {
    val endpoint =
        "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent?key=$apiKey"
    val url = URL(endpoint)
    val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        connectTimeout = 20000
        readTimeout = 45000
        doOutput = true
    }

    val contentsArray = JSONArray()
    history.takeLast(10).forEach { msg ->
        val role = if (msg.isUser) "user" else "model"
        val partObj = JSONObject().put("text", msg.text)
        val contentObj = JSONObject()
            .put("role", role)
            .put("parts", JSONArray().put(partObj))
        contentsArray.put(contentObj)
    }

    val currentParts = JSONArray()
    if (bitmap != null) {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        val base64Image = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        val inlineData = JSONObject()
            .put("mimeType", "image/jpeg")
            .put("data", base64Image)
        currentParts.put(JSONObject().put("inlineData", inlineData))
    }
    currentParts.put(JSONObject().put("text", userPrompt))

    contentsArray.put(
        JSONObject()
            .put("role", "user")
            .put("parts", currentParts)
    )

    val systemInstruction = JSONObject().put(
        "parts",
        JSONArray().put(
            JSONObject().put(
                "text",
                "You are JLS AI, created by Jerome Legaspi Semion (JLS stands for Jerome Legaspi Semion). " +
                    "Be helpful, clear, and well-structured."
            )
        )
    )

    val payload = JSONObject()
        .put("systemInstruction", systemInstruction)
        .put("contents", contentsArray)

    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
        writer.write(payload.toString())
        writer.flush()
    }

    val code = conn.responseCode
    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
    val responseBody = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    conn.disconnect()

    if (code !in 200..299) {
        val errJson = JSONObject(responseBody)
        val message = errJson.optJSONObject("error")?.optString("message") ?: "HTTP $code"
        throw IllegalStateException(message)
    }

    val json = JSONObject(responseBody)
    val candidates = json.optJSONArray("candidates") ?: JSONArray()
    if (candidates.length() == 0) {
        return@withContext "No response returned by Gemini."
    }
    val parts = candidates.getJSONObject(0)
        .optJSONObject("content")
        ?.optJSONArray("parts") ?: JSONArray()

    val sb = StringBuilder()
    for (i in 0 until parts.length()) {
        val t = parts.getJSONObject(i).optString("text", "")
        if (t.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("
")
            sb.append(t)
        }
    }
    if (sb.isEmpty()) "Response received without text content." else sb.toString()
}

@Composable
private fun WelcomeHeroView(
    modifier: Modifier = Modifier,
    onSelectSuggestion: (String) -> Unit
) {
    val suggestions = listOf(
        "Who created JLS AI and what does JLS stand for?",
        "Write a clean Kotlin function for a countdown timer",
        "Create a 7-day study and productivity plan",
        "Generate a modern visual concept for JLS Studio"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(JlsIndigo, JlsPurple, JlsTeal))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "JLS",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Hello, I'm JLS AI",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Created by Jerome Legaspi Semion • Unlimited Credits (∞)",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = JlsTeal
        )

        Spacer(modifier = Modifier.height(24.dp))

        suggestions.forEach { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectSuggestion(item) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = JlsIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = item,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    onCopy: () -> Unit,
    onSpeak: () -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = JlsIndigo,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (message.hasImageAttachment) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Attached Image",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Text(
                        text = message.text,
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(JlsIndigo, JlsPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "J",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message.modelUsed.displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message.text,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            message.generatedArtSeed?.let { seed ->
                Spacer(modifier = Modifier.height(10.dp))
                GeneratedCanvasPreview(seed = seed)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCopy() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSpeak() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = "Read aloud",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Listen", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GeneratedCanvasPreview(seed: Int) {
    val palette = listOf(JlsIndigo, JlsPurple, JlsTeal, Color(0xFFEC4899), Color(0xFFF59E0B))
    val c1 = palette[kotlin.math.abs(seed) % palette.size]
    val c2 = palette[kotlin.math.abs(seed / 7) % palette.size]

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.85f), c2.copy(alpha = 0.85f))))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = h * 0.42f,
                center = Offset(w * 0.25f, h * 0.5f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = h * 0.55f,
                center = Offset(w * 0.78f, h * 0.35f)
            )
        }
        Surface(
            color = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = "JLS Studio Visual Preview",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun buildFallbackResponse(prompt: String, model: JlsModel, hadImage: Boolean): String {
    val creatorNote = if (
        prompt.contains("jls", ignoreCase = true) ||
        prompt.contains("jerome", ignoreCase = true) ||
        prompt.contains("creator", ignoreCase = true)
    ) {
        "JLS stands for Jerome Legaspi Semion, who created the JLS AI app.

"
    } else ""

    val imageNote = if (hadImage) {
        "Image attached for visual context.

"
    } else ""

    return creatorNote + imageNote + when (model) {
        JlsModel.JLS_FLASH ->
            "JLS Flash ready for "$prompt" — break your request into clear steps or ask follow-up questions."
        JlsModel.JLS_PRO ->
            "JLS Pro structured outline for "$prompt":
1. Define goal and constraints
2. Implement step-by-step
3. Verify edge cases"
        JlsModel.JLS_STUDIO ->
            "JLS Studio visual direction for "$prompt": balanced focal subject, layered depth gradients, and clean contrast."
    }
}
