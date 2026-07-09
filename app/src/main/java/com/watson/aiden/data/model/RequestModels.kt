package com.watson.aiden.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceInfoRequest(
    val platform: String = "android",
    val locale: String,
    @SerialName("app_version") val appVersion: String
)

@Serializable
data class StartConversationRequest(
    @SerialName("device_info") val deviceInfo: DeviceInfoRequest? = null
)

@Serializable
data class NextStepRequest(
    @SerialName("session_id") val sessionId: String,
    @SerialName("step_id") val stepId: String,
    val value: String
)
