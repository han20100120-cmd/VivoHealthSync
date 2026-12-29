package io.github.blockman3063.vhsync.core

import android.util.Log
import java.util.concurrent.TimeUnit

/**
 * 用 su 跑一条 shell 命令。本应用要求 Root（KernelSU / Magisk），
 * 没有 Root 时所有命令都会失败，调用方要按失败处理，不要当成功。
 */
object RootShell {

    private const val TAG = "VHSyncRoot"

    fun isRooted(): Boolean = run("id").contains("uid=0")

    /**
     * 成功返回命令输出（stdout，空白时返回 "ok"），失败返回 ""。
     * 输出都很小，先等进程退出再读流不会堵。
     */
    fun run(command: String): String {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val done = p.waitFor(15, TimeUnit.SECONDS)
            if (!done) {
                runCatching { p.destroy() }
                return ""
            }
            val out = p.inputStream.bufferedReader().readText().trim()
            val err = p.errorStream.bufferedReader().readText().trim()
            if (p.exitValue() == 0) {
                out.ifBlank { "ok" }
            } else {
                Log.w(TAG, "su 失败：$command → $err")
                ""
            }
        } catch (t: Throwable) {
            Log.w(TAG, "su 执行失败：$command", t)
            ""
        }
    }
}
