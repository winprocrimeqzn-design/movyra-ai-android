package com.movyra.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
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
import java.net.HttpURLConnection
import java.net.URL

private val Ink = Color(0xFF090B12)
private val Panel = Color(0xFF151A26)
private val Blue = Color(0xFF397BFF)
private data class ChatLine(val text: String, val mine: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MovyraScreen() }
    }
}

@Composable
private fun MovyraScreen() {
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf(ChatLine("Oi! Eu sou a MOVYRA. Me diga como deve ser seu vídeo. Você não precisa enviar clipes.", false)) }
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Blue)) {
        Column(Modifier.fillMaxSize().background(Ink).padding(18.dp)) {
            Text("MOVYRA AI", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("SEU ESTÚDIO DE VÍDEO", color = Color(0xFF9AA7C0), fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(22.dp))
            Text("O que vamos criar?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text("Descreva a ideia. A MOVYRA organiza o projeto por você.", color = Color(0xFF9AA7C0), fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(messages) { msg ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start) {
                        Box(Modifier.widthIn(max = 310.dp).background(if (msg.mine) Blue else Panel, RoundedCornerShape(16.dp)).padding(14.dp)) {
                            Text(msg.text, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
            if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue) }
            Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Blue), decorationBox = { inner -> if (prompt.isEmpty()) Text("Descreva seu vídeo...", color = Color.Gray); inner() })
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val text = prompt.trim()
                    if (text.isNotEmpty() && !busy) {
                        messages.add(ChatLine(text, true)); prompt = ""; busy = true
                        scope.launch {
                            val answer = withContext(Dispatchers.IO) { sendPrompt(text) }
                            messages.add(ChatLine(answer, false)); busy = false
                        }
                    }
                }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Blue), shape = RoundedCornerShape(12.dp)) { Text("Enviar") }
            }
            Spacer(Modifier.height(8.dp))
            Text("Sem envio de clipes • Recursos de geração dependem da conexão dos provedores", color = Color(0xFF7F8AA2), fontSize = 10.sp)
        }
    }
}

private fun sendPrompt(message: String): String {
    return try {
        val conn = (URL("https://movyra-ai-web-production.up.railway.app/api/chat").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val escaped = message.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        conn.outputStream.use { it.write("{\"message\":\"$escaped\"}".toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val regex = Regex("\\\"(reply|message|error)\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"")
        regex.find(body)?.groupValues?.get(2)?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: "Recebi sua ideia, mas o servidor retornou: $body"
    } catch (e: Exception) { "Não consegui conectar ao servidor agora. Confira sua internet e tente novamente." }
}
