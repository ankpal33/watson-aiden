package com.watson.aiden.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Option(
    val label: String,
    val value: String,
    val isSupporting: Boolean? = null   // null = no restriction; false = disabled / not supported
)

@Serializable
data class Step(
    val id: String,
    val type: String,
    val question: String? = null,
    val message: String? = null,
    val options: List<Option>? = null,
    val placeholder: String? = null,
    val required: Boolean = false,
    val validation: String? = null,
    val stepIndex: Int? = null,
    val totalSteps: Int? = null
)

@Serializable
data class ConversationResponse(
    val id: String,
    val sessionId: String? = null,
    val status: String? = null,
    val step: Step? = null
)
