package com.movesmooth.core.ios

import com.movesmooth.core.port.HttpClient
import com.movesmooth.core.port.HttpResponse
import com.movesmooth.core.port.RouteException
import com.movesmooth.core.port.RouteProblem
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.cinterop.BetaInteropApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue

/** The iPhone's own networking, behind the same interface as Android's. */
@OptIn(BetaInteropApi::class)
class NsUrlHttp : HttpClient {

    override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse =
        suspendCancellableCoroutine { waiting ->
            val request = NSMutableURLRequest(uRL = NSURL(string = url)).apply {
                setHTTPMethod("POST")
                setTimeoutInterval(TIMEOUT_SECONDS)
                setValue("application/json", forHTTPHeaderField = "Content-Type")
                headers.forEach { (name, value) -> setValue(value, forHTTPHeaderField = name) }
                setHTTPBody(NSString.create(string = body).dataUsingEncoding(NSUTF8StringEncoding))
            }
            val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data, response, error ->
                val http = response as? NSHTTPURLResponse
                if (error != null || http == null) {
                    waiting.resumeWithException(RouteException(RouteProblem.OFFLINE, null))
                } else {
                    val text = data?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding) }?.toString()
                    waiting.resume(HttpResponse(http.statusCode.toInt(), text.orEmpty()))
                }
            }
            waiting.invokeOnCancellation { task.cancel() }
            task.resume()
        }

    private companion object {
        const val TIMEOUT_SECONDS = 12.0
    }
}
