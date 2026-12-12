package sbr.recruitlens.devicetest

import android.os.Debug
import android.os.SystemClock
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.io.InterruptedIOException
import java.util.concurrent.atomic.AtomicBoolean

/** Real LiteRT-LM inference. Synthetic readiness checks only, not applicant scoring. */
object GemmaLocal {
    @JvmStatic
    @Synchronized
    fun probe(model: File, cache: File, stop: AtomicBoolean): String {
        fun check() { if (stop.get()) throw InterruptedIOException("Cancelled") }
        check()
        require(model.isFile && cache.isDirectory)
        val started = SystemClock.elapsedRealtime()
        val before = Debug.getPss()
        val report = StringBuilder("LiteRT-LM 0.18.0 / CPU / context 1024\n")
        val config = EngineConfig(modelPath = model.absolutePath, backend = Backend.CPU(),
            maxNumTokens = 1024, cacheDir = cache.absolutePath)
        val probes = listOf(
            "What is 2 + 3? Reply with only the number." to "5",
            "จงตอบเฉพาะตัวเลข: 2 + 3 เท่ากับเท่าไร" to "5",
            "Copy exactly: SBR TEST 123" to "SBR TEST 123",
            "Synthetic resume: experience 3 years. Return only the number of years." to "3",
            "เอกสารจำลอง: ทักษะ Excel ไม่ระบุวันเริ่มงาน ตอบวันเริ่มงานว่า ไม่ระบุ เท่านั้น" to "ไม่ระบุ"
        )
        var passed = 0
        Engine(config).use { engine ->
            engine.initialize()
            check()
            report.append("Load ms: ").append(SystemClock.elapsedRealtime() - started).append('\n')
            for ((prompt, expected) in probes) {
                check()
                val t = SystemClock.elapsedRealtime()
                // New conversation per probe, no history or tools supplied.
                val answer = engine.createConversation().use { it.sendMessage(prompt).toString().trim() }
                check()
                val valid = answer == expected && !AiDiagnostics.repeated(answer)
                if (valid) passed++
                report.append(if(valid) "PASS " else "FAIL ").append(expected)
                    .append(" · ").append(SystemClock.elapsedRealtime()-t).append(" ms\n")
                    .append(answer.take(500)).append('\n')
            }
            report.append("PSS before/loaded MiB: ").append(before / 1024)
                .append(" / ").append(Debug.getPss()/1024).append('\n')
        }
        report.append("Synthetic probes: ").append(passed).append("/").append(probes.size)
        report.append("\nNot a qualification for production document processing.")
        return report.toString()
    }
}
