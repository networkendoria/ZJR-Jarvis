package com.zyven.zjr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Ink = Color(0xFF09070F)
private val Panel = Color(0xFF17121F)
private val Purple = Color(0xFF9B55FF)
private val Muted = Color(0xFFAAA2B8)

data class ChatMessage(val role: String, val text: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink, surface = Panel, primary = Purple,
                onBackground = Color.White, onSurface = Color.White
            )) {
                ZjrChat()
            }
        }
    }
}

@Composable
private fun ZjrChat() {
    val messages = remember {
        mutableStateListOf(ChatMessage("model", "ZJR çevrimiçi. Sana nasıl yardımcı olabilirim?"))
    }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
        Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.background(Purple.copy(alpha = 0.18f), CircleShape).padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Z", color = Purple, fontSize = 23.sp, fontWeight = FontWeight.Black)
                }
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text("ZJR", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("ZYVEN PERSONAL AI", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(if (loading) "DÜŞÜNÜYOR" else "HAZIR", color = Purple, fontSize = 10.sp)
            }

            Spacer(Modifier.height(22.dp))
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { message ->
                    val user = message.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (user) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.88f)
                                .background(if (user) Color(0xFF302044) else Panel, RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Text(if (user) "SEN" else "ZJR", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(5.dp))
                            Text(message.text, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }

            error?.let {
                Text(it, color = Color(0xFFFF7777), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("ZJR'a bir şey sor...") },
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 4
                )
                Button(
                    onClick = {
                        val prompt = input.trim()
                        if (prompt.isNotEmpty() && !loading) {
                            messages.add(ChatMessage("user", prompt))
                            input = ""
                            loading = true
                            error = null
                            scope.launch {
                                try {
                                    val answer = withContext(Dispatchers.IO) { askZjr(messages.toList()) }
                                    messages.add(ChatMessage("model", answer))
                                } catch (e: Exception) {
                                    error = e.message ?: "Bağlantı kurulamadı."
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    },
                    enabled = !loading && input.isNotBlank(),
                    modifier = Modifier.padding(start = 8.dp).height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple)
                ) {
                    Text("Gönder")
                }
            }
            Text(
                "Gemini bağlantısı güvenli sunucu üzerinden yapılır.",
                color = Muted, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp)
            )
        }
    }
}

private fun askZjr(history: List<ChatMessage>): String {
    val base = BuildConfig.AI_BASE_URL.trimEnd('/')
    require(!base.contains("YOUR-WORKER")) { "Önce app/build.gradle.kts içindeki AI_BASE_URL alanına Worker adresini yaz." }

    val contents = JSONArray()
    history.takeLast(20).forEach { message ->
        contents.put(JSONObject()
            .put("role", if (message.role == "model") "model" else "user")
            .put("parts", JSONArray().put(JSONObject().put("text", message.text))))
    }
    val body = JSONObject().put("messages", contents).toString()

    val connection = (URL("$base/chat").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 45000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
    }

    try {
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (connection.responseCode !in 200..299) {
            val detail = runCatching { JSONObject(response).optString("error") }.getOrNull()
            throw IllegalStateException(detail?.takeIf { it.isNotBlank() } ?: "Sunucu hatası: ${connection.responseCode}")
        }
        return JSONObject(response).optString("text").ifBlank { "Boş yanıt alındı." }
    } finally {
        connection.disconnect()
    }
}
