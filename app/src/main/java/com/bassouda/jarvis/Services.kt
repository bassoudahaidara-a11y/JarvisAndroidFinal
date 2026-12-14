package com.bassouda.jarvis

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException

/** Services gratuits sans clé (météo, devises, images) et outils de fichiers (PDF, téléchargements, galerie). */
object Services {
    const val UA = "Mozilla/5.0 (Linux; Android 15) JarvisAndroid/3.0"

    private fun checkedUrl(value: String): URL {
        val parsed = URL(value)
        require(parsed.protocol == "https" || parsed.protocol == "http") {
            "Adresse refusée : seuls les liens HTTP et HTTPS sont acceptés."
        }
        return parsed
    }

    private fun networkFailure(error: Exception): IOException = when (error) {
        is UnknownHostException -> IOException("Connexion Internet indisponible : vérifiez le Wi-Fi ou les données mobiles.", error)
        is SocketTimeoutException -> IOException("Le serveur met trop de temps à répondre. Réessayez avec une connexion plus stable.", error)
        is ConnectException -> IOException("Le serveur est inaccessible pour le moment. Réessayez plus tard.", error)
        is SSLException -> IOException("La connexion sécurisée a échoué. Vérifiez la date du téléphone et le réseau.", error)
        else -> IOException("Échec du transfert réseau : ${error.message ?: error.javaClass.simpleName}", error)
    }

    fun httpGet(u: String, timeout: Int = 15000): String {
        val c = try { checkedUrl(u).openConnection() as HttpURLConnection }
        catch (e: Exception) { throw networkFailure(e) }
        try {
            c.connectTimeout = 10000
            c.readTimeout = timeout
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", "text/html,application/json,*/*")
            val status = c.responseCode
            if (status !in 200..299) {
                val detail = (c.errorStream?.bufferedReader()?.use { it.readText() } ?: "").take(300)
                throw IOException("Le serveur a répondu HTTP $status" + if (detail.isBlank()) "." else " : $detail")
            }
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            if (e.message?.startsWith("Le serveur a répondu HTTP") == true) throw e
            throw networkFailure(e)
        } catch (e: Exception) {
            throw networkFailure(e)
        } finally {
            c.disconnect()
        }
    }

    fun downloadBytes(u: String, maxBytes: Int = 25_000_000): ByteArray {
        require(maxBytes > 0) { "Taille maximale invalide." }
        val c = try { checkedUrl(u).openConnection() as HttpURLConnection }
        catch (e: Exception) { throw networkFailure(e) }
        try {
            c.connectTimeout = 10000
            c.readTimeout = 90000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", "*/*")
            val status = c.responseCode
            if (status !in 200..299) {
                val detail = (c.errorStream?.bufferedReader()?.use { it.readText() } ?: "").take(300)
                throw IOException("Téléchargement refusé par le serveur (HTTP $status)" +
                    if (detail.isBlank()) "." else " : $detail")
            }
            val declaredSize = c.getHeaderFieldLong("Content-Length", -1L)
            if (declaredSize > maxBytes) throw IOException("Fichier trop volumineux : limite de ${maxBytes / 1_000_000} Mo.")
            val out = ByteArrayOutputStream()
            c.inputStream.use { ins ->
                val buf = ByteArray(16384)
                var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Fichier trop volumineux : limite de ${maxBytes / 1_000_000} Mo.")
                    out.write(buf, 0, n)
                }
            }
            if (out.size() == 0) throw IOException("Le serveur a envoyé un fichier vide.")
            return out.toByteArray()
        } catch (e: IOException) {
            if (e.message?.startsWith("Téléchargement refusé") == true ||
                e.message?.startsWith("Fichier trop volumineux") == true ||
                e.message?.startsWith("Le serveur a envoyé") == true) throw e
            throw networkFailure(e)
        } catch (e: Exception) {
            throw networkFailure(e)
        } finally {
            c.disconnect()
        }
    }

    fun mimeFor(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"

    // ---------- Images ----------
    fun loadBitmap(src: String, sample: Int = 1): Bitmap? =
        if (src.startsWith("http")) {
            val b = downloadBytes(src, 20_000_000)
            BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } else BitmapFactory.decodeFile(src, BitmapFactory.Options().apply { inSampleSize = sample })

    fun imageUrl(prompt: String, w: Int, h: Int): String =
        "https://image.pollinations.ai/prompt/${Uri.encode(prompt)}?width=$w&height=$h&nologo=true&seed=${(1..999999).random()}"

    fun saveImage(ctx: Context, bmp: Bitmap, name: String): Uri? {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Jarvis")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return null
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        return uri
    }

    fun saveToDownloads(ctx: Context, name: String, mime: String, bytes: ByteArray): Uri? {
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/Jarvis")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return null
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        return uri
    }

    // ---------- Météo (Open-Meteo) ----------
    private val wmo = mapOf(0 to "ciel dégagé", 1 to "plutôt dégagé", 2 to "partiellement nuageux", 3 to "couvert", 45 to "brouillard",
        48 to "brouillard givrant", 51 to "bruine légère", 53 to "bruine", 55 to "forte bruine", 61 to "pluie légère", 63 to "pluie",
        65 to "forte pluie", 71 to "neige légère", 73 to "neige", 75 to "forte neige", 80 to "averses légères", 81 to "averses",
        82 to "fortes averses", 95 to "orage", 96 to "orage avec grêle", 99 to "violent orage avec grêle")

    fun geocode(name: String): Triple<Double, Double, String>? {
        val j = JSONObject(httpGet("https://geocoding-api.open-meteo.com/v1/search?name=${Uri.encode(name)}&count=1&language=fr"))
        val r = j.optJSONArray("results")?.optJSONObject(0) ?: return null
        val country = r.optString("country")
        return Triple(r.getDouble("latitude"), r.getDouble("longitude"), r.optString("name") + (if (country.isBlank()) "" else ", $country"))
    }

    fun weather(lat: Double, lon: Double, place: String): String {
        val u = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3"
        val j = JSONObject(httpGet(u))
        val cur = j.getJSONObject("current")
        val d = j.getJSONObject("daily")
        val sb = StringBuilder()
        sb.append("Météo à $place : ${MathEngine.fmt(cur.getDouble("temperature_2m"))} degrés, ${wmo[cur.optInt("weather_code")] ?: "temps variable"}")
        sb.append(", ressenti ${MathEngine.fmt(cur.optDouble("apparent_temperature"))}, humidité ${cur.optInt("relative_humidity_2m")} pour cent")
        sb.append(", vent ${MathEngine.fmt(cur.optDouble("wind_speed_10m"))} kilomètres par heure.")
        val days = d.getJSONArray("time"); val mx = d.getJSONArray("temperature_2m_max")
        val mn = d.getJSONArray("temperature_2m_min"); val pr = d.getJSONArray("precipitation_probability_max")
        val names = listOf("Aujourd'hui", "Demain", "Après-demain")
        for (i in 0 until minOf(3, days.length())) {
            sb.append("\n${names[i]} : de ${MathEngine.fmt(mn.getDouble(i))} à ${MathEngine.fmt(mx.getDouble(i))} degrés, pluie ${pr.optInt(i)} pour cent.")
        }
        return sb.toString()
    }

    // ---------- Devises ----------
    private fun money(d: Double) = MathEngine.fmt(Math.round(d * 100) / 100.0)

    fun currency(amount: Double, from: String, to: String): String {
        val f = from.uppercase().trim(); val t = to.uppercase().trim()
        val j = JSONObject(httpGet("https://open.er-api.com/v6/latest/$f"))
        if (j.optString("result") != "success") return "Devise inconnue : $f"
        val rate = j.getJSONObject("rates").optDouble(t, Double.NaN)
        if (rate.isNaN()) return "Devise inconnue : $t"
        return "${money(amount)} $f = ${money(amount * rate)} $t"
    }

    // ---------- PDF ----------
    fun makePdf(title: String, body: String): ByteArray {
        val doc = PdfDocument()
        val pw = 595; val ph = 842; val m = 48f; val maxW = pw - 2 * m
        val normal = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; color = Color.BLACK }
        val bold = Paint(normal).apply { typeface = Typeface.DEFAULT_BOLD }
        val h1 = Paint(bold).apply { textSize = 18f }
        val h2 = Paint(bold).apply { textSize = 14f }
        val big = Paint(bold).apply { textSize = 24f }
        val foot = Paint(normal).apply { textSize = 10f; color = Color.GRAY; textAlign = Paint.Align.CENTER }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
        var y = m + 20f
        fun endPage() { page.canvas.drawText(pageNo.toString(), pw / 2f, ph - 24f, foot); doc.finishPage(page) }
        fun newPage() { endPage(); pageNo++; page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create()); y = m + 20f }
        fun line(text: String, p: Paint, lh: Float) {
            if (y + lh > ph - m) newPage()
            page.canvas.drawText(text, m, y, p); y += lh
        }
        fun para(text: String, p: Paint, lh: Float) {
            if (text.isBlank()) { y += lh / 2; return }
            var cur = ""
            for (w in text.split(" ")) {
                val t = if (cur.isEmpty()) w else "$cur $w"
                if (p.measureText(t) > maxW && cur.isNotEmpty()) { line(cur, p, lh); cur = w } else cur = t
            }
            if (cur.isNotEmpty()) line(cur, p, lh)
        }
        para(TextClean.plain(title), big, 32f); y += 10f
        for (raw in body.lines()) {
            val h = Regex("^(#{1,3})\\s+(.*)").find(raw)
            when {
                h != null && h.groupValues[1].length == 1 -> { y += 8f; para(TextClean.plain(h.groupValues[2]), h1, 24f) }
                h != null -> { y += 6f; para(TextClean.plain(h.groupValues[2]), h2, 20f) }
                else -> para(TextClean.plain(raw), normal, 17f)
            }
        }
        endPage()
        val out = ByteArrayOutputStream()
        doc.writeTo(out); doc.close()
        return out.toByteArray()
    }
}
