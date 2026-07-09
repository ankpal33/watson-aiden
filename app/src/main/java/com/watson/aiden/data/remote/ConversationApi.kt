package com.watson.aiden.data.remote

import com.watson.aiden.data.model.ConversationResponse
import com.watson.aiden.data.model.NextStepRequest
import com.watson.aiden.data.model.StartConversationRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ConversationApi {

    @POST("conversation/start")
    suspend fun startConversation(
        @Body request: StartConversationRequest = StartConversationRequest()
    ): ConversationResponse

    @POST("conversation/next")
    suspend fun nextStep(
        @Body request: NextStepRequest
    ): ConversationResponse

    @GET("conversation/{id}")
    suspend fun getConversation(
        @Path("id") id: String
    ): ConversationResponse
}
