package com.example.pabachatroom

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.pabachatroom.databinding.ActivityMainBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var chatAdapter: ChatAdapter
    private var currentMessages: List<ChatMessage> = emptyList()
    private var savedUsername: String = ""
    private var savedUserId: String = ""

    private val colorOptions: List<Pair<String, String>> = listOf(
        "Biru" to "#DBEAFE",
        "Hijau" to "#DCFCE7",
        "Kuning" to "#FEF9C3",
        "Pink" to "#FCE7F3",
        "Ungu" to "#F3E8FF",
        "Oranye" to "#FFEDD5"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.spinnerColor.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            colorOptions.map { it.first }
        )

        val prefs: SharedPreferences = getSharedPreferences("ChatPrefs", Context.MODE_PRIVATE)

        savedUsername = prefs.getString("username", "") ?: ""
        savedUserId = prefs.getString("userId", "") ?: ""
        val savedColorIndex: Int = prefs.getInt("colorIndex", 0)
        binding.spinnerColor.setSelection(savedColorIndex)

        chatAdapter = ChatAdapter(messages = emptyList(), currentUser = savedUsername)
        binding.rvChat.apply {
            layoutManager = LinearLayoutManager(this@MainActivity).apply {
                stackFromEnd = true
            }
            adapter = chatAdapter
        }

        updateSessionUI(isLoggedIn = savedUsername.isNotEmpty())

        binding.btnAuth.setOnClickListener {
            if (savedUsername.isEmpty()) {
                val inputName: String = binding.etSender.text.toString().trim()
                if (inputName.isEmpty()) {
                    Toast.makeText(this, "Nama tidak boleh kosong", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                loginWithUniqueCheck(inputName, prefs)
            } else {
                logoutUser(prefs)
            }
        }

        lifecycleScope.launch {
            while (isActive) {
                loadMessages()
                delay(3000)
            }
        }

        binding.btnSend.setOnClickListener {
            val text: String = binding.etMessage.text.toString().trim()
            val selectedColorHex: String = colorOptions[binding.spinnerColor.selectedItemPosition].second
            if (savedUsername.isNotEmpty() && text.isNotEmpty()) {
                binding.etMessage.text.clear()
                sendNewMessage(sender = savedUsername, message = text, colorHex = selectedColorHex)
            }
        }
    }

    private fun loginWithUniqueCheck(inputName: String, prefs: SharedPreferences) {
        binding.btnAuth.isEnabled = false
        binding.btnAuth.text = "Cek..."

        lifecycleScope.launch {
            try {
                val isTaken: Boolean = ChatClient.service.getActiveUsers()
                    .any { it.username.equals(inputName, ignoreCase = true) }

                if (isTaken) {
                    Toast.makeText(this@MainActivity, "Nickname sudah dipakai!", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val user: ActiveUser = ChatClient.service.registerUser(ActiveUser(username = inputName))
                savedUsername = user.username
                savedUserId = user.id.orEmpty()

                prefs.edit {
                    putString("username", savedUsername)
                    putString("userId", savedUserId)
                    putInt("colorIndex", binding.spinnerColor.selectedItemPosition)
                }

                chatAdapter.updateData(newMessages = currentMessages, user = savedUsername)
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Gagal: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.btnAuth.isEnabled = true
                updateSessionUI(isLoggedIn = savedUsername.isNotEmpty())
            }
        }
    }

    private fun logoutUser(prefs: SharedPreferences) {
        binding.btnAuth.isEnabled = false

        lifecycleScope.launch {
            try {
                if (savedUserId.isNotEmpty()) {
                    ChatClient.service.removeUser(savedUserId)
                }
            } catch (e: Exception) {
                // ignore
            } finally {
                savedUsername = ""
                savedUserId = ""
                prefs.edit().remove("username").remove("userId").apply()
                binding.etSender.text.clear()
                binding.btnAuth.isEnabled = true
                updateSessionUI(isLoggedIn = false)
                chatAdapter.updateData(newMessages = currentMessages, user = "")
            }
        }
    }

    private fun updateSessionUI(isLoggedIn: Boolean) {
        if (isLoggedIn) {
            binding.etSender.setText(savedUsername)
            binding.etSender.isEnabled = false
            binding.spinnerColor.isEnabled = false
            binding.btnAuth.text = "Logout"
            binding.etMessage.isEnabled = true
            binding.btnSend.isEnabled = true
        } else {
            binding.etSender.isEnabled = true
            binding.spinnerColor.isEnabled = true
            binding.btnAuth.text = "Mulai"
            binding.etMessage.isEnabled = false
            binding.btnSend.isEnabled = false
        }
    }

    private suspend fun loadMessages() {
        try {
            val messages: List<ChatMessage> = ChatClient.service.getMessages()
            if (messages != currentMessages) {
                val isNewMessageAdded: Boolean = messages.size > currentMessages.size
                currentMessages = messages
                chatAdapter.updateData(newMessages = currentMessages, user = savedUsername)
                if (isNewMessageAdded && currentMessages.isNotEmpty()) {
                    binding.rvChat.scrollToPosition(currentMessages.size - 1)
                }
            }
        } catch (e: Exception) {
        }
    }

    private fun sendNewMessage(sender: String, message: String, colorHex: String) {
        lifecycleScope.launch {
            try {
                val newChat = ChatMessage(
                    sender = sender,
                    message = message,
                    color = colorHex
                )
                ChatClient.service.sendMessage(chatMessage = newChat)
                loadMessages()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Gagal mengirim pesan", Toast.LENGTH_SHORT).show()
            }
        }
    }
}