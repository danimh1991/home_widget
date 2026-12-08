package com.danieta.homewidgets.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) { if (continuation.isActive) continuation.resumeWithException(e) }
        override fun onResponse(call: Call, response: Response) { continuation.resume(response) }
    })
}

class ApiException(val status: Int, message: String) : IOException(message)

fun Response.requireSuccess(): Response {
    if (!isSuccessful) {
        val text = body.string().take(500)
        close()
        throw ApiException(code, text.ifBlank { "HTTP $code" })
    }
    return this
}

