package com.example.player

import com.example.BuildConfig
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight, zero-logging recomposition counter used only inside the hidden
 * Developer Diagnostics panel. Counters are incremented via atomic longs when
 * running a debuggable build or when explicitly enabled from Diagnostics.
 *
 * Compose compiler metrics note:
 * To inspect stability and skippability reports during local builds, pass
 * `-PcomposeCompilerReports=true` or configure `composeCompiler { reportsDestination = ... }`
 * and review the generated `*-composables.txt` and `*-classes.txt` reports.
 */
object RecompDiagnostics {
    private val enabled = AtomicBoolean(BuildConfig.DEBUG)
    private val counters = ConcurrentHashMap<String, AtomicLong>()

    val trackedScreens: List<String> = listOf(
        "VeloPlayRoot",
        "VideosScreen",
        "MusicScreen",
        "ToolsScreen",
        "SettingsScreen",
        "MiniPlayerBar",
        "AudioPlayerSheet",
        "VideoPlayerScreen"
    )

    fun isEnabled(): Boolean = enabled.get()

    fun setEnabled(value: Boolean) {
        enabled.set(value)
    }

    fun record(name: String) {
        if (!enabled.get()) return
        val counter = counters.getOrPut(name) { AtomicLong(0L) }
        counter.incrementAndGet()
    }

    fun snapshot(): Map<String, Long> {
        val out = LinkedHashMap<String, Long>(trackedScreens.size + counters.size)
        for (screen in trackedScreens) {
            out[screen] = counters[screen]?.get() ?: 0L
        }
        for ((key, value) in counters) {
            if (!out.containsKey(key)) {
                out[key] = value.get()
            }
        }
        return out
    }

    fun reset() {
        counters.values.forEach { it.set(0L) }
    }
}
