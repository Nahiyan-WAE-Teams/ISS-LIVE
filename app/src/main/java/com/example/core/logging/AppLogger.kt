package com.example.core.logging

import android.util.Log

interface AppLogger {
    fun d(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}

class AndroidAppLogger : AppLogger {
    override fun d(tag: String, message: String) {
        Log.d("ISSLive/$tag", sanitize(message))
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        Log.w("ISSLive/$tag", sanitize(message), throwable)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        Log.e("ISSLive/$tag", sanitize(message), throwable)
    }

    private fun sanitize(input: String): String {
        return input
            .replace(Regex("(Authorization|Cookie|Token|Key)=[^&\\s]+", RegexOption.IGNORE_CASE), "$1=[REDACTED]")
            .replace(Regex("Bearer\\s+\\S+", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
    }
}
