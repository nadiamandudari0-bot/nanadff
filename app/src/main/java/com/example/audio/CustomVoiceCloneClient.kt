package com.example.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object CustomVoiceCloneClient {

    const val COLAB_SERVER_SNIPPET = """
# Jalankan gratis di Google Colab (GPU T4) atau PC lokal!
# Endpoint menerima multipart POST: text, reference_audio (WAV), reference_text
# Lalu mengembalikan file audio/wav hasil kloning suara (F5-TTS / XTTS v2).

from fastapi import FastAPI, UploadFile, File, Form
from fastapi.responses import FileResponse
import tempfile, os

app = FastAPI()

@app.post("/clone")
async def clone_voice(
    text: str = Form(...),
    reference_audio: UploadFile = File(...),
    reference_text: str = Form(""),
):
    with tempfile.NamedTemporaryFile(delete=False, suffix=".wav") as ref_f:
        ref_f.write(await reference_audio.read())
        ref_path = ref_f.name
    out_path = ref_path.replace(".wav", "_out.wav")
    # Hubungkan inferensi F5-TTS atau Coqui XTTS-v2 kamu di sini:
    # tts.tts_to_file(text=text, speaker_wav=ref_path, language="id", file_path=out_path)
    return FileResponse(out_path, media_type="audio/wav", filename="cloned.wav")
"""

    suspend fun generateClonedVoice(
        serverUrl: String,
        apiKey: String,
        text: String,
        referenceAudioFile: File,
        referenceTranscript: String,
        outputFile: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = serverUrl.trim()
            if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                error("URL server AI harus diawali http:// atau https://")
            }
            if (!referenceAudioFile.exists() || referenceAudioFile.length() <= 44L) {
                error("Sampel referensi suara tidak ditemukan. Rekam dulu di mode Dubbing.")
            }
            val cleanedText = text.trim()
            if (cleanedText.isEmpty()) {
                error("Tulis naskah yang ingin diubah menjadi suara AI.")
            }

            val boundary = "----SuaraKuBoundary${System.currentTimeMillis()}"
            val url = URL(trimmedUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                connectTimeout = 20_000
                readTimeout = 120_000
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }

            try {
                DataOutputStream(connection.outputStream).use { out ->
                    writeFormField(out, boundary, "text", cleanedText)
                    if (referenceTranscript.isNotBlank()) {
                        writeFormField(out, boundary, "reference_text", referenceTranscript.trim())
                    }
                    writeFileField(out, boundary, "reference_audio", referenceAudioFile)
                    out.writeBytes("--$boundary--\r\n")
                    out.flush()
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    val errText = runCatching {
                        connection.errorStream?.bufferedReader()?.readText()?.take(180)
                    }.getOrNull().orEmpty()
                    error("Server AI merespons kode $code. ${errText.ifBlank { "Periksa URL endpoint & log server." }}")
                }

                val contentType = connection.contentType.orEmpty()
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.size <= 44) {
                    error("Server AI mengembalikan file audio kosong.")
                }
                if (contentType.contains("json", ignoreCase = true) || contentType.contains("text/html", ignoreCase = true)) {
                    error("Server AI tidak mengembalikan file audio WAV (diterima: $contentType).")
                }

                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(bytes)
                outputFile
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun writeFormField(
        out: DataOutputStream,
        boundary: String,
        name: String,
        value: String,
    ) {
        out.writeBytes("--$boundary\r\n")
        out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n")
        out.writeBytes("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
        out.write(value.toByteArray(Charsets.UTF_8))
        out.writeBytes("\r\n")
    }

    private fun writeFileField(
        out: DataOutputStream,
        boundary: String,
        name: String,
        file: File,
    ) {
        out.writeBytes("--$boundary\r\n")
        out.writeBytes("Content-Disposition: form-data; name=\"$name\"; filename=\"${file.name}\"\r\n")
        out.writeBytes("Content-Type: audio/wav\r\n\r\n")
        file.inputStream().use { input -> input.copyTo(out) }
        out.writeBytes("\r\n")
    }
}
