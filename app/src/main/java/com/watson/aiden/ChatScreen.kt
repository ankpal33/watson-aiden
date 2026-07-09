package com.watson.aiden

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.watson.aiden.data.model.Step
import com.watson.aiden.ui.theme.AppDark
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val isBot: Boolean)

// Terminal step types — no further input expected
private val TERMINAL_STEP_TYPES = setOf("not_supported", "complete", "escalate", "abandoned")

// ─────────────────────────────────────────────────────────────────────────────
// Screen
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ChatScreen(vm: ChatViewModel = viewModel()) {
    val uiState by vm.uiState.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Auto-scroll whenever messages change
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0066A4), Color.White)
                )
            )
    ) {
        // Logo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 16.dp, bottom = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_aiden),
                contentDescription = "Aiden Logo",
                modifier = Modifier.fillMaxWidth(0.2f)
            )
        }

        // Chat history
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(uiState.messages) { message ->
                MessageBubble(message)
            }

            // Loading indicator
            if (uiState.isLoading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Thinking…", color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            // Inline error
            if (uiState.error != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFEBEE), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            uiState.error!!,
                            color = Color(0xFFB71C1C),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.clearError() }) {
                            Text("✕", color = Color(0xFFB71C1C))
                        }
                    }
                }
            }
        }

        // Input area — driven by current step type
        StepInputArea(
            step = uiState.currentStep,
            isLoading = uiState.isLoading,
            onAnswer = { stepId, value, display ->
                vm.sendAnswer(stepId, value, display)
                coroutineScope.launch {
                    listState.animateScrollToItem(uiState.messages.size)
                }
            },
            onAbandon = { vm.abandonConversation() }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Step input dispatcher
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StepInputArea(
    step: Step?,
    isLoading: Boolean,
    onAnswer: (stepId: String, value: String, display: String) -> Unit,
    onAbandon: () -> Unit
) {
    if (step == null) {
        IdleInputBar(); return
    }

    // Terminal states — show contextual action instead of input
    if (step.type in TERMINAL_STEP_TYPES) {
        TerminalStepArea(step = step, onAbandon = onAbandon); return
    }

    when (step.type) {
        "collect_role"       -> ButtonsInput(step = step, isLoading = isLoading, onAnswer = onAnswer)
        "collect_app"        -> AppButtonsInput(step = step, isLoading = isLoading, onAnswer = onAnswer)
        "collect_issue_type" -> ButtonsInput(step = step, isLoading = isLoading, onAnswer = onAnswer)
        "troubleshooting_step" -> TroubleshootingInput(step = step, isLoading = isLoading, onAnswer = onAnswer)
        // collect_user_id and user_not_found both need a text field; user_not_found re-uses same step_id
        "collect_user_id",
        "user_not_found"     -> TextInput(
            step = step,
            isLoading = isLoading,
            multiline = false,
            effectiveStepId = "collect_user_id",   // always submit as collect_user_id
            onAnswer = onAnswer
        )
        "textarea"           -> TextInput(step = step, isLoading = isLoading, multiline = true, onAnswer = onAnswer)
        "confirmation"       -> ConfirmationInput(step = step, isLoading = isLoading, onAnswer = onAnswer)
        else                 -> TextInput(step = step, isLoading = isLoading, multiline = false, onAnswer = onAnswer)
    }
}

// ─── Idle bar (before first response) ────────────────────────────────────────

@Composable
fun IdleInputBar() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        TextField(
            value = TextFieldValue(""),
            onValueChange = {},
            enabled = false,
            placeholder = { Text("Waiting for Aiden…", fontSize = 14.sp, color = Color(0xFF888888)) },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.colors(
                disabledIndicatorColor = Color.Transparent,
                disabledContainerColor = Color.White
            )
        )
    }
}

// ─── Terminal step actions ────────────────────────────────────────────────────

@Composable
fun TerminalStepArea(step: Step, onAbandon: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (step.type) {
            "not_supported" -> {
                Button(
                    onClick = { /* deep-link or intent to helpdesk */ },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppDark)
                ) {
                    Text("Contact Helpdesk", color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
            "escalate" -> {
                Button(
                    onClick = { /* open ticket or helpdesk */ },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppDark)
                ) {
                    Text("Contact Support Agent", color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
            "complete" -> {
                // Resolved — show a restart option
                OutlinedButton(
                    onClick = onAbandon,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                        brush = Brush.linearGradient(listOf(AppDark, AppDark))
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppDark)
                ) {
                    Text("Start New Conversation")
                }
            }
            "abandoned" -> {
                OutlinedButton(
                    onClick = onAbandon,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                        brush = Brush.linearGradient(listOf(AppDark, AppDark))
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppDark)
                ) {
                    Text("Start New Conversation")
                }
            }
        }
    }
}

// ─── Generic option buttons ───────────────────────────────────────────────────

@Composable
fun ButtonsInput(
    step: Step,
    isLoading: Boolean,
    onAnswer: (String, String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        step.options?.forEach { option ->
            OutlinedButton(
                onClick = { onAnswer(step.id, option.value, option.label) },
                enabled = !isLoading,
                shape = RoundedCornerShape(24.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = Brush.linearGradient(listOf(AppDark, AppDark))
                ),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = AppDark,
                    containerColor = Color(0xFFE8F4FF)
                )
            ) {
                Text(option.label, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ─── App selection buttons (respects isSupporting) ───────────────────────────

@Composable
fun AppButtonsInput(
    step: Step,
    isLoading: Boolean,
    onAnswer: (String, String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        step.options?.forEach { option ->
            val supported = option.isSupporting != false   // null or true = enabled
            OutlinedButton(
                onClick = { if (supported) onAnswer(step.id, option.value, option.label) },
                enabled = !isLoading && supported,
                shape = RoundedCornerShape(24.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = supported).copy(
                    brush = if (supported)
                        Brush.linearGradient(listOf(AppDark, AppDark))
                    else
                        Brush.linearGradient(listOf(Color(0xFFBBBBBB), Color(0xFFBBBBBB)))
                ),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (supported) AppDark else Color(0xFF999999),
                    containerColor = if (supported) Color(0xFFE8F4FF) else Color(0xFFF5F5F5),
                    disabledContentColor = Color(0xFF999999),
                    disabledContainerColor = Color(0xFFF5F5F5)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(option.label, fontWeight = FontWeight.Medium)
                    if (!supported) {
                        Text(
                            "Not supported",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                    }
                }
            }
        }
    }
}

// ─── Troubleshooting step (Yes / No + progress bar) ──────────────────────────

@Composable
fun TroubleshootingInput(
    step: Step,
    isLoading: Boolean,
    onAnswer: (String, String, String) -> Unit
) {
    val progress = if (step.totalSteps != null && step.totalSteps > 0)
        ((step.stepIndex ?: 0) + 1).toFloat() / step.totalSteps.toFloat()
    else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Progress bar
        if (progress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = AppDark,
                    trackColor = Color(0xFFBBD6EF)
                )
                Text(
                    "Step ${(step.stepIndex ?: 0) + 1} of ${step.totalSteps}",
                    fontSize = 11.sp,
                    color = Color(0xFF555555)
                )
            }
        }

        // Yes / No buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onAnswer(step.id, "no", "No") },
                enabled = !isLoading,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = Brush.linearGradient(listOf(AppDark, AppDark))
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = AppDark,
                    containerColor = Color(0xFFE8F4FF)
                )
            ) {
                Text("No", fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = { onAnswer(step.id, "yes", "Yes — resolved!") },
                enabled = !isLoading,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AppDark)
            ) {
                Text("Yes, resolved!", color = Color.White, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ─── Text / Textarea ──────────────────────────────────────────────────────────

@Composable
fun TextInput(
    step: Step,
    isLoading: Boolean,
    multiline: Boolean,
    effectiveStepId: String = step.id,   // allows user_not_found to re-submit as collect_user_id
    onAnswer: (String, String, String) -> Unit
) {
    var inputText by remember(step.id) { mutableStateOf(TextFieldValue("")) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                enabled = !isLoading,
                placeholder = {
                    Text(
                        step.placeholder ?: "Type your answer…",
                        fontSize = 14.sp,
                        color = Color(0xFF888888)
                    )
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
                maxLines = if (multiline) 6 else 1,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                )
            )

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(AppDark, shape = RoundedCornerShape(50)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = {
                        val text = inputText.text.trim()
                        if (text.isNotEmpty()) {
                            onAnswer(effectiveStepId, text, text)
                            inputText = TextFieldValue("")
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(
                        text = "➤",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ─── Confirmation ─────────────────────────────────────────────────────────────

@Composable
fun ConfirmationInput(
    step: Step,
    isLoading: Boolean,
    onAnswer: (String, String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        step.options?.forEach { option ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE8F4FF),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(option.label, color = AppDark, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(option.value, color = AppDark, fontSize = 14.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onAnswer(step.id, "edit", "Edit") },
                enabled = !isLoading,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppDark)
            ) {
                Text("Edit")
            }
            Button(
                onClick = { onAnswer(step.id, "confirm", "Confirm") },
                enabled = !isLoading,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AppDark)
            ) {
                Text("Confirm", color = Color.White)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Message bubble
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MessageBubble(message: ChatMessage) {
    val shape = if (message.isBot)
        RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    else
        RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)

    Box(modifier = Modifier.fillMaxWidth()) {
        if (message.isBot) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .widthIn(max = 280.dp),
                shape = shape,
                color = AppDark,
                shadowElevation = 1.dp
            ) {
                Text(
                    text = message.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .widthIn(max = 280.dp)
                    .background(Color(0xFFE8F4FF), shape)
                    .border(2.dp, AppDark, shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    color = AppDark,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
