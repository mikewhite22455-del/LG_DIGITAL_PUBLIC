package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.core.ensureAppCheckToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val REPORT_LIMIT = 2500
private const val REPORT_ENDPOINT =
    "https://us-central1-gen-lang-client-0651956804.cloudfunctions.net/aiContentReports"
private val aiReportClient = OkHttpClient.Builder()
    .callTimeout(12, TimeUnit.SECONDS)
    .followRedirects(false)
    .followSslRedirects(false)
    .retryOnConnectionFailure(false)
    .build()

private suspend fun sendAiReport(surface: String, id: String, excerpt: String) {
    val token = ensureAppCheckToken().token ?: error("App verification unavailable")
    val body = JSONObject().put("surface", surface).put("reportId", id).put("excerpt", excerpt)
        .toString().toRequestBody("application/json".toMediaType())
    val request = Request.Builder().url(REPORT_ENDPOINT)
        .header("X-Firebase-AppCheck", token)
        .post(body)
        .build()
    withContext(Dispatchers.IO) {
        aiReportClient.newCall(request).execute().use { response ->
            check(response.code == 204) { "Report not acknowledged" }
        }
    }
}

@Composable
internal fun AiResponseReportButton(surface: String, messageId: String, modelReply: String) {
    var open by remember(surface, messageId) { mutableStateOf(false) }
    var excerpt by remember(surface, messageId) { mutableStateOf("") }
    var sending by remember(surface, messageId) { mutableStateOf(false) }
    var sent by remember(surface, messageId) { mutableStateOf(false) }
    var failed by remember(surface, messageId) { mutableStateOf(false) }
    val reportId = remember(surface, messageId) { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()

    TextButton(
        onClick = { excerpt = modelReply.take(REPORT_LIMIT); failed = false; open = true },
        enabled = !sent,
        modifier = Modifier.testTag("ai_report_$surface")
    ) {
        Text(if (sent) "Report sent" else "Report response")
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { if (!sending) open = false },
            title = { Text("Report AI response") },
            text = {
                Column {
                    Text("Send only this excerpt to LG Digital for moderation. Remove any personal information or credentials before sending.")
                    OutlinedTextField(
                        value = excerpt,
                        onValueChange = { excerpt = it.take(REPORT_LIMIT); failed = false },
                        enabled = !sending,
                        label = { Text("Response excerpt") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (failed) Text("Could not confirm delivery. Check your connection and try again.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        sending = true
                        scope.launch {
                            try {
                                sendAiReport(surface, reportId, excerpt.trim())
                                sent = true
                                open = false
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                failed = true
                            } finally {
                                sending = false
                            }
                        }
                    },
                    enabled = !sending && excerpt.isNotBlank()
                ) { Text(if (sending) "Sending…" else "Send report") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }, enabled = !sending) { Text("Cancel") }
            }
        )
    }
}
