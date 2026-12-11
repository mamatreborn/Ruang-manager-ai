package com.example.data.network

import com.example.data.local.AiAccountEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.NotebookEntryEntity
import com.example.data.model.ServiceProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiReplyResult(
    val content: String,
    val isPlaceholder: Boolean,
    val latencyMs: Long
)

interface AiRepository {
    suspend fun generateAgentReply(
        member: GroupMemberEntity,
        account: AiAccountEntity?,
        userPrompt: String,
        sharedContextNotes: List<NotebookEntryEntity>,
        sharedSkills: List<String>,
        priorStepContext: String? = null
    ): AiReplyResult
}

class WorkspaceAiRepository : AiRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    override suspend fun generateAgentReply(
        member: GroupMemberEntity,
        account: AiAccountEntity?,
        userPrompt: String,
        sharedContextNotes: List<NotebookEntryEntity>,
        sharedSkills: List<String>,
        priorStepContext: String?
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()

        // If user configured a real OpenAI-Compatible API account with URL & API key, call it directly
        if (account != null &&
            account.provider == ServiceProvider.OPENAI_API &&
            account.apiKeyOrToken.isNotBlank() &&
            account.endpointOrUrl.isNotBlank()
        ) {
            val liveResult = executeOpenAiCompatible(
                account = account,
                member = member,
                userPrompt = userPrompt,
                sharedContextNotes = sharedContextNotes,
                sharedSkills = sharedSkills,
                priorStepContext = priorStepContext
            )
            if (liveResult != null) {
                return@withContext AiReplyResult(
                    content = liveResult,
                    isPlaceholder = false,
                    latencyMs = System.currentTimeMillis() - started
                )
            }
        }

        // Placeholder / sample response when Firebase AI Logic is declined and no OpenAI API key is configured
        delay(450)
        val contextSummary = if (sharedContextNotes.isNotEmpty()) {
            "\n\n**Konteks Notebook Terlampir (${sharedContextNotes.size}):** " +
                sharedContextNotes.joinToString(", ") { it.title }
        } else ""

        val skillsLine = if (sharedSkills.isNotEmpty()) {
            "\n**Skill Aktif:** ${sharedSkills.joinToString(" • ")}"
        } else ""

        val relayNotice = if (!priorStepContext.isNullOrBlank()) {
            "\n\n> Meneruskan hasil agen sebelumnya (${priorStepContext.take(110).replace("\n", " ")}...)"
        } else ""

        val providerTag = account?.provider?.displayName ?: "Agen Default"
        val sampleText = buildString {
            append("[Respons Sampel — Memerlukan Firebase AI Logic atau API Key OpenAI]\n")
            append("**${member.roleTitle}** (`${member.handle}`) melalui **$providerTag**:\n\n")
            append("Menanggapi permintaan: _\"${userPrompt.take(160)}\"_\n\n")
            append("- **Langkah Analisis (${member.roleTitle}):** Menyusun hasil sesuai peran ${member.roleTitle}.")
            if (member.systemPrompt.isNotBlank()) {
                append("\n- **Instruksi Peran:** ${member.systemPrompt.take(120)}")
            }
            append(skillsLine)
            append(contextSummary)
            append(relayNotice)
        }

        AiReplyResult(
            content = sampleText,
            isPlaceholder = true,
            latencyMs = System.currentTimeMillis() - started
        )
    }

    private fun executeOpenAiCompatible(
        account: AiAccountEntity,
        member: GroupMemberEntity,
        userPrompt: String,
        sharedContextNotes: List<NotebookEntryEntity>,
        sharedSkills: List<String>,
        priorStepContext: String?
    ): String? {
        return runCatching {
            val baseUrl = account.endpointOrUrl.trimEnd('/')
            val url = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"
            val model = account.modelName.ifBlank { "gpt-4o-mini" }

            val systemBuilder = StringBuilder()
            systemBuilder.append("Anda adalah ${member.roleTitle} (${member.handle}) dalam grup Multi-Agent DL Ruang Manager. ")
            if (member.systemPrompt.isNotBlank()) systemBuilder.append(member.systemPrompt).append(" ")
            if (sharedSkills.isNotEmpty()) systemBuilder.append("Skill: ${sharedSkills.joinToString(", ")}. ")
            if (sharedContextNotes.isNotEmpty()) {
                systemBuilder.append("\nKonteks Global Notebook:\n")
                sharedContextNotes.forEach { note ->
                    systemBuilder.append("### ${note.title}\n${note.contentMarkdown.take(600)}\n")
                }
            }

            val fullUserPrompt = buildString {
                append(userPrompt)
                if (!priorStepContext.isNullOrBlank()) {
                    append("\n\n--- Hasil Agen Sebelumnya ---\n")
                    append(priorStepContext)
                }
            }

            val bodyJson = JSONObject().apply {
                put("model", model)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemBuilder.toString()))
                    put(JSONObject().put("role", "user").put("content", fullUserPrompt))
                })
                put("temperature", 0.7)
            }

            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer ${account.apiKeyOrToken}")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return "Gagal memanggil API (${response.code}): ${raw.take(240)}"
                }
                val parsed = JSONObject(raw)
                parsed.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            }
        }.getOrElse { err ->
            "Kesalahan koneksi OpenAI-kompatibel: ${err.localizedMessage ?: "Unknown error"}"
        }
    }
}
