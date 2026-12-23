package com.movesmooth.app.data

import com.movesmooth.core.port.HttpClient
import com.movesmooth.core.port.HttpResponse
import com.movesmooth.core.port.RouteException
import com.movesmooth.core.port.RouteProblem
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UrlConnectionHttp : HttpClient {
    override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                connection.outputStream.use { it.write(body.encodeToByteArray()) }
                val code = connection.responseCode
                val stream = if (code < 400) connection.inputStream else connection.errorStream
                HttpResponse(code, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } catch (e: IOException) {
                throw RouteException(RouteProblem.OFFLINE, null)
            } finally {
                connection.disconnect()
            }
        }

    private companion object {
        const val TIMEOUT_MS = 12_000
    }
}
