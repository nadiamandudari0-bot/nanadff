package com.example.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object CustomVoiceCloneClient {

    const val COLAB_SERVER_SNIPPET = """
!pip -q install f5-tts fastapi uvicorn python-multipart huggingface_hub openai-whisper soundfile
!wget -q https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64 -O cloudflared && chmod +x cloudflared

import os, re, subprocess, tempfile, threading, time, traceback
import uvicorn
from fastapi import FastAPI, UploadFile, File, Form, BackgroundTasks
from fastapi.responses import FileResponse, JSONResponse
from huggingface_hub import hf_hub_download, list_repo_files
from f5_tts.api import F5TTS

REPO = "Eempostor/F5-TTS-INDO-FINETUNE-V2"
files = list_repo_files(REPO)
ckpt_name = next((f for f in files if f.endswith((".safetensors", ".pt"))), None)
vocab_name = next((f for f in files if f.endswith("vocab.txt")), None)
print("Mengunduh model:", ckpt_name, "| vocab:", vocab_name)
ckpt_path = hf_hub_download(repo_id=REPO, filename=ckpt_name)
vocab_path = hf_hub_download(repo_id=REPO, filename=vocab_name) if vocab_name else ""

try:
    model = F5TTS(model="F5TTS_v1_Base", ckpt_file=ckpt_path, vocab_file=vocab_path)
except Exception as e:
    print("Fallback ke F5TTS_Base karena:", e)
    model = F5TTS(model="F5TTS_Base", ckpt_file=ckpt_path, vocab_file=vocab_path)

asr = None
try:
    import whisper
    asr = whisper.load_model("small")
    print("Whisper auto-transkrip aktif!")
except Exception as e:
    print("Whisper dilewati:", e)

app = FastAPI()

def safe_remove(*paths):
    for p in paths:
        try:
            if p and os.path.exists(p):
                os.remove(p)
        except Exception:
            pass

@app.get("/health")
def health():
    return {"status": "ok", "model": REPO, "whisper": asr is not None}

@app.post("/clone")
async def clone_voice(
    background_tasks: BackgroundTasks,
    text: str = Form(...),
    reference_audio: UploadFile = File(...),
    reference_text: str = Form(""),
    speed: float = Form(1.0),
):
    raw_path = clean_ref = plain_ref = out_path = None
    try:
        ext = os.path.splitext(reference_audio.filename or "ref.wav")[1] or ".wav"
        with tempfile.NamedTemporaryFile(delete=False, suffix=ext) as raw_f:
            raw_f.write(await reference_audio.read())
            raw_path = raw_f.name

        # Konversi ke WAV mono 24kHz bersih (maks 10 detik) dengan fallback aman
        clean_ref = raw_path + "_clean.wav"
        subprocess.run([
            "ffmpeg", "-y", "-i", raw_path, "-t", "10",
            "-ac", "1", "-ar", "24000",
            "-af", "silenceremove=1:0:-40dB",
            clean_ref
        ], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

        if os.path.exists(clean_ref) and os.path.getsize(clean_ref) > 4000:
            use_ref = clean_ref
        else:
            plain_ref = raw_path + "_plain.wav"
            subprocess.run([
                "ffmpeg", "-y", "-i", raw_path, "-t", "10",
                "-ac", "1", "-ar", "24000", plain_ref
            ], check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            use_ref = plain_ref if os.path.exists(plain_ref) and os.path.getsize(plain_ref) > 1000 else raw_path

        # Jika transkrip kosong, coba baca otomatis pakai Whisper
        ref_txt = reference_text.strip()
        if not ref_txt and asr is not None:
            try:
                ref_txt = asr.transcribe(use_ref, language="id").get("text", "").strip()
            except Exception as e:
                print("Transkrip otomatis gagal:", e)

        clean_gen = text.strip()
        if clean_gen and clean_gen[-1] not in ".!?":
            clean_gen += "."

        out_path = raw_path + "_out.wav"
        safe_speed = max(0.75, min(1.25, float(speed)))
        try:
            model.infer(
                ref_file=use_ref,
                ref_text=ref_txt,
                gen_text=clean_gen,
                file_wave=out_path,
                nfe_step=32,
                cfg_strength=2.0,
                speed=safe_speed,
                remove_silence=True,
            )
        except TypeError:
            model.infer(
                ref_file=use_ref,
                ref_text=ref_txt,
                gen_text=clean_gen,
                file_wave=out_path,
                nfe_step=32,
                cfg_strength=2.0,
            )

        if not os.path.exists(out_path) or os.path.getsize(out_path) <= 44:
            return JSONResponse({"error": "Audio hasil kosong. Coba referensi 5-8 detik yang jernih."}, status_code=500)

        background_tasks.add_task(safe_remove, raw_path, clean_ref, plain_ref, out_path)
        return FileResponse(out_path, media_type="audio/wav", filename="cloned.wav")
    except Exception as e:
        traceback.print_exc()
        safe_remove(raw_path, clean_ref, plain_ref, out_path)
        return JSONResponse({"error": str(e)}, status_code=500)

threading.Thread(
    target=lambda: uvicorn.run(app, host="127.0.0.1", port=8000, log_level="warning"),
    daemon=True,
).start()
time.sleep(2)

proc = subprocess.Popen(
    ["./cloudflared", "tunnel", "--url", "http://127.0.0.1:8000"],
    stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True
)
for line in proc.stdout:
    m = re.search(r"https://[a-zA-Z0-9-]+\.trycloudflare\.com", line)
    if m:
        print("\n✅ TEMPEL LINK INI KE SUARAKU:\n" + m.group(0) + "/clone")
        break
proc.wait()
"""

    suspend fun generateClonedVoice(
        serverUrl: String,
        apiKey: String,
        text: String,
        referenceAudioFile: File,
        referenceTranscript: String,
        speed: Float = 1.0f,
        outputFile: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = serverUrl.trim()
            if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                error("URL server AI harus diawali http:// atau https://")
            }
            if (!referenceAudioFile.exists() || referenceAudioFile.length() <= 100L) {
                error("Sampel referensi suara tidak ditemukan. Rekam atau upload dulu file suara.")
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
                readTimeout = 150_000
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }

            try {
                DataOutputStream(connection.outputStream).use { out ->
                    writeFormField(out, boundary, "text", cleanedText)
                    writeFormField(out, boundary, "speed", String.format(Locale.US, "%.2f", speed.coerceIn(0.7f, 1.3f)))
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
                    error("Server AI merespons kode $code. ${errText.ifBlank { "Periksa URL endpoint & log Colab." }}")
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

    private fun detectMimeType(file: File): String {
        return when (file.extension.lowercase(Locale.ROOT)) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "webm" -> "audio/webm"
            else -> "audio/wav"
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
        val mime = detectMimeType(file)
        out.writeBytes("--$boundary\r\n")
        out.writeBytes("Content-Disposition: form-data; name=\"$name\"; filename=\"${file.name}\"\r\n")
        out.writeBytes("Content-Type: $mime\r\n\r\n")
        file.inputStream().use { input -> input.copyTo(out) }
        out.writeBytes("\r\n")
    }
}
