package com.example.pabachatroom

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

data class ChatMessage(
    val id: String? = null,
    val sender: String,
    val message: String,
    val color: String = "#DBEAFE"
)

data class ActiveUser(
    val id: String? = null,
    val username: String
)

object ChatClient {
    private const val BASE_URL = "https://6b101298c997849d0c515965.mockapi.io/apikelas/v1/"

    val service: ChatApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ChatApiService::class.java)
    }
}

interface ChatApiService {
    @GET("messages")
    suspend fun getMessages(): List<ChatMessage>

    @POST("messages")
    suspend fun sendMessage(@Body chatMessage: ChatMessage): ChatMessage

    @GET("users")
    suspend fun getActiveUsers(): List<ActiveUser>

    @POST("users")
    suspend fun registerUser(@Body user: ActiveUser): ActiveUser

    @DELETE("users/{id}")
    suspend fun removeUser(@Path("id") userId: String)
}