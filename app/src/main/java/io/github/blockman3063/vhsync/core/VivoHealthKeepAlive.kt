package io.github.blockman3063.vhsync.core

import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 让 vivo 健康尽量留在后台。
 *
 * 为什么需要它：读取端是 LSPosed 模块，寄生在 vivo 健康进程里；vivo 健康
 * 的库还是 SQLCipher 加密的，密钥在它进程内存里，所以 VHSync 不能绕开它
 * 自己读数据库文件。vivo 健康被系统杀掉，模块就没加载，后台读不到数据；
 * 而且手表的新数据也要靠 vivo 健康在后台才能同步到手机上。
 *
 * 做法分两层：
 *   1. 系统级白名单（这里，Root 命令）：省电白名单 + 待机桶 ACTIVE +
 *      允许后台运行 + 取消闲置标记。系统杀后台时这几项是最先看的。
 *   2. 手机设置里用户自己开（见设置页文案）：自启动、后台耗电管理允许
 *      后台运行、多任务界面锁定 vivo 健康。系统级白名单管不住 vivo 自家
 *      的后台冻结，这两层要一起做。
 */
object VivoHealthKeepAlive {

    const val TARGET_PACKAGE = "com.vivo.health"

    private const val TAG = "VHSyncVivoKA"
    private const val KEY_LAST_WL = "vivo_whitelist_last_at"

    /** 自动加白名单最多一天一次，手动点按钮不受限。 */
    private const val AUTO_MIN_INTERVAL_MS = 24 * 60 * 60 * 1000L

    private val COMMANDS = listOf(
        "省电白名单" to "cmd deviceidle whitelist +$TARGET_PACKAGE",
        "待机桶" to "am set-standby-bucket $TARGET_PACKAGE 10",
        "后台运行" to "cmd appops set $TARGET_PACKAGE RUN_IN_BACKGROUND allow",
        "取消闲置" to "am set-inactive $TARGET_PACKAGE false",
    )

    /**
     * 把 vivo 健康加进系统后台白名单，返回一句话结果（会写进运行日志）。
     * 没有 Root 时返回失败说明，不抛异常。
     */
    fun ensureWhitelisted(context: Context, force: Boolean = false): String {
        val prefs = context.getSharedPreferences("ohsync_settings", Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_WL, 0L)
        if (!force && System.currentTimeMillis() - last < AUTO_MIN_INTERVAL_MS) {
            return "24 小时内已加过白名单，跳过"
        }
        if (!RootShell.isRooted()) {
            return "没有 Root 权限，加白名单失败（请确认手机已 Root）"
        }
        val results = COMMANDS.map { (name, cmd) ->
            val out = RootShell.run(cmd)
            "$name：${if (out.isNotEmpty()) "成功" else "失败"}"
        }
        prefs.edit().putLong(KEY_LAST_WL, System.currentTimeMillis()).apply()
        Log.i(TAG, results.joinToString("；"))
        return "vivo 健康后台白名单：${results.joinToString("，")}"
    }

    /** 打开 vivo 健康（用于静默提醒的点按入口）。 */
    fun openVivoHealth(context: Context): Boolean {
        val intent = context.packageManager
            .getLaunchIntentForPackage(TARGET_PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }
}
