package es.dashcams.gasolineras.datos

import es.dashcams.gasolineras.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Peticiones GET sencillas. Todas las llamadas son a servicios públicos sin clave. */
object Red {
    private val agente = "GasolinerasBaratas/${BuildConfig.VERSION_NAME} (Android; dashcams.es)"

    suspend fun get(url: String, timeoutMs: Int = 20_000): String = withContext(Dispatchers.IO) {
        try {
            leer(url, timeoutMs)
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) android.util.Log.w("Gasolineras", "GET $url → $e")
            throw e
        }
    }

    private fun leer(url: String, timeoutMs: Int): String {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", agente)
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            c.disconnect()
        }
    }

    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
