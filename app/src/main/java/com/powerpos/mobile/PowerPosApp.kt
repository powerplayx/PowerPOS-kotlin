package com.powerpos.mobile

import android.app.Application
import android.os.Process
import com.powerpos.mobile.data.PosRepository
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date

class PowerPosApp : Application() {
    lateinit var repository: PosRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = PosRepository(this)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                File(filesDir, CRASH_FILE).writeText(
                    "PowerPOS crash report\n" +
                        "Time: ${Date()}\n" +
                        "Thread: ${thread.name}\n\n" +
                        StringWriter().also { writer -> throwable.printStackTrace(PrintWriter(writer)) }.toString(),
                )
            }
            if (previous != null) previous.uncaughtException(thread, throwable)
            else Process.killProcess(Process.myPid())
        }
    }

    fun readLastCrash(): String? = runCatching {
        File(filesDir, CRASH_FILE).takeIf { it.exists() }?.readText()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun clearLastCrash() {
        runCatching { File(filesDir, CRASH_FILE).delete() }
    }

    companion object {
        private const val CRASH_FILE = "last_crash.txt"
    }
}
