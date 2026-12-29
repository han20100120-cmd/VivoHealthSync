package io.github.blockman3063.vhsync.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * 桌面图标开关：通过启用 / 禁用启动器别名（LauncherAlias）来显示或隐藏图标。
 *
 * 图标只是个入口，开关它不影响同步本身：LSPosed 注入端在 vivo 健康进程里，
 * 写入端是前台服务，两边都不走启动器。
 *
 * 藏起来之后再想打开界面：点通知栏里 VHSync 的常驻通知（保持后台运行开着才有），
 * 或在 Health Connect 的应用权限页点本应用，或用 adb / 终端：
 *   am start -n io.github.blockman3063.vhsync/io.github.blockman3063.vhsync.ui.MainActivity
 */
object LauncherIcon {
    private const val ALIAS_CLASS = "io.github.blockman3063.vhsync.ui.LauncherAlias"

    /** 没显式设置过时返回 DEFAULT，按清单里的 android:enabled="true" 算显示。 */
    fun isShown(ctx: Context): Boolean {
        val state = ctx.packageManager.getComponentEnabledSetting(ComponentName(ctx, ALIAS_CLASS))
        return state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }

    fun setShown(ctx: Context, shown: Boolean) {
        ctx.packageManager.setComponentEnabledSetting(
            ComponentName(ctx, ALIAS_CLASS),
            if (shown) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}
