package io.github.blockman3063.vhsync.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.blockman3063.vhsync.core.HcClient
import io.github.blockman3063.vhsync.core.PreviewSnapshot
import io.github.blockman3063.vhsync.core.PreviewStore
import io.github.blockman3063.vhsync.core.RecordType
import io.github.blockman3063.vhsync.core.Settings
import io.github.blockman3063.vhsync.core.SyncEngine
import io.github.blockman3063.vhsync.core.SyncStatus
import io.github.blockman3063.vhsync.core.TriggerSender
import io.github.blockman3063.vhsync.core.VivoHealthKeepAlive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())

private val DAY_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault())

private val CLOCK_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

/**
 * iOS 26 Liquid Glass 风格。
 *
 * 底部导航栏：独立悬浮胶囊，不贴底、不随手拖动移位；左右滑动内容区
 * （HorizontalPager）即可切换页面，点导航栏也能切换。导航栏用半透明
 * 渐变 + 顶部高光 + 斜向反光 + 柔和阴影模拟液态玻璃质感。
 * （注：曾试过 Haze 库做真实 backdrop blur，但点「数据」「设置」页签
 * 会闪退，已改回半透明玻璃实现。）
 * 配色以黑白灰为主（只留红色作错误提示），适配浅色 / 深色模式。
 * 功能不变：vivo 健康 → Health Connect 单向同步，不做双向同步。
 */

// ── 液态玻璃色板（黑白灰为主） ──────────────────────────────────────
private val GlassRed = Color(0xFFFF3B30)
private val GlassInk = Color(0xFF1C1C1E)
private val GlassSecondaryLight = Color(0xFF8E8E93)
private val GlassSecondaryDark = Color(0xFF98989D)

@Composable
private fun inkColor() = if (isSystemInDarkTheme()) Color.White else GlassInk

@Composable
private fun secondaryColor() =
    if (isSystemInDarkTheme()) GlassSecondaryDark else GlassSecondaryLight

private enum class GlassTab(val label: String, val icon: ImageVector) {
    Sync("同步", Icons.Filled.Refresh),
    Data("数据", Icons.Filled.List),
    Settings("设置", Icons.Filled.Settings),
}

/** 半透明磨砂玻璃卡：圆角 28dp、柔和阴影、顶部高光，几乎没有硬边框。 */
@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = if (dark) 0.25f else 0.08f),
                spotColor = Color.Black.copy(alpha = 0.06f),
            )
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    if (dark) {
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.08f),
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.72f),
                            Color.White.copy(alpha = 0.50f),
                        )
                    }
                )
            )
            .padding(20.dp)
    ) {
        // 顶部一道细腻高光，模拟玻璃折射
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = if (dark) 0.35f else 0.9f))
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun glassTitleStyle() = MaterialTheme.typography.titleMedium.copy(
    fontWeight = FontWeight.SemiBold,
    color = inkColor(),
)

@Composable
private fun glassBodyStyle() = MaterialTheme.typography.bodyMedium.copy(color = inkColor())

@Composable
private fun glassCaptionStyle() =
    MaterialTheme.typography.bodySmall.copy(color = secondaryColor())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VHSyncScreen() {
    val ctx = LocalContext.current
    val status by SyncEngine.status.collectAsState()
    val logs by SyncEngine.logs.collectAsState()

    val hc = remember { HcClient(ctx) }
    val required = remember(hc) { hc.requiredPermissions }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        SyncEngine.notePermission(result.isNotEmpty() && result.values.all { it })
    }

    fun openHcAuth() = permissionLauncher.launch(required.toTypedArray())

    var tab by remember { mutableStateOf(GlassTab.Sync) }
    var interval by remember { mutableIntStateOf(Settings.intervalMinutes(ctx)) }
    var window by remember { mutableIntStateOf(Settings.windowDays(ctx)) }
    var showLogs by remember { mutableStateOf(false) }
    var keepAlive by remember { mutableStateOf(Settings.keepAlive(ctx)) }

    LaunchedEffect(Unit) {
        SyncEngine.notePermission(hc.isWriteGranted())
        SyncEngine.pingReader()
    }

    val dark = isSystemInDarkTheme()
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { GlassTab.entries.size },
    )
    val scope = rememberCoroutineScope()

    // 左右滑动切换页面时，同步导航栏的选中态。
    LaunchedEffect(pagerState.currentPage) {
        tab = GlassTab.entries[pagerState.currentPage]
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (dark) {
                        listOf(Color(0xFF1C1C1E), Color(0xFF2C2C2E), Color(0xFF1C1C1E))
                    } else {
                        listOf(Color(0xFFF5F5F7), Color(0xFFEDEDEF), Color(0xFFF5F5F7))
                    }
                )
            )
    ) {
        // 背景里的两团柔和色光，透过玻璃产生折射感
        Box(
            modifier = Modifier
                .size(280.dp)
                .graphicsLayer { translationX = 260f; translationY = -60f }
                .blur(72.dp)
                .background(
                    if (dark) Color.White.copy(alpha = 0.07f)
                    else Color.White.copy(alpha = 0.55f),
                    CircleShape,
                )
        )
        Box(
            modifier = Modifier
                .size(240.dp)
                .graphicsLayer { translationX = -80f; translationY = 900f }
                .blur(72.dp)
                .background(
                    if (dark) Color.White.copy(alpha = 0.05f)
                    else Color(0xFFE5E5EA).copy(alpha = 0.65f),
                    CircleShape,
                )
        )

        // 内容区：左右滑动即可切换页面（拖动切换，不用点导航栏）
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val current = GlassTab.entries[page]
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { Spacer(Modifier.height(28.dp)) }
                item {
                    Text(
                        current.label,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkColor(),
                    )
                }
                item {
                    Text(
                        when (current) {
                            GlassTab.Sync -> "vivo 健康 → Health Connect · 单向同步"
                            GlassTab.Data -> "同步哪些数据，一目了然"
                            GlassTab.Settings -> "同步节奏与后台运行"
                        },
                        style = glassCaptionStyle(),
                        fontSize = 15.sp,
                    )
                }
                when (current) {
                    GlassTab.Sync -> {
                        if (!status.hcPermissionGranted) {
                            item {
                                GlassCard {
                                    Text("还没有 Health Connect 写入权限", style = glassTitleStyle())
                                    Text(
                                        "没有授权的话，数据读出来也写不进 Health Connect。",
                                        style = glassBodyStyle(),
                                    )
                                    Text(
                                        "提示：在 Health Connect 的「应用权限」里，本应用可能显示在" +
                                            "「非活跃应用」下。那是因为应用每次更新，Health Connect " +
                                            "都会撤销它的授权记录；点下面的按钮重新授权即可恢复正常。",
                                        style = glassCaptionStyle(),
                                    )
                                    Button(
                                        onClick = { openHcAuth() },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (dark) Color.White else GlassInk,
                                            contentColor = if (dark) Color.Black else Color.White,
                                        ),
                                        shape = RoundedCornerShape(18.dp),
                                    ) { Text("去授权") }
                                }
                            }
                        }
                        item { StatusCard(status, onSync = { SyncEngine.requestBackfill() }) }
                        item { PreviewCard(ctx) }
                    }
                    GlassTab.Data -> {
                        item { DataCard() }
                        item { DiscardedCard() }
                    }
                    GlassTab.Settings -> {
                        item {
                            IntervalCard(
                                interval = interval,
                                window = window,
                                keepAlive = keepAlive,
                                onInterval = { interval = it; Settings.setIntervalMinutes(ctx, it) },
                                onWindow = { window = it; Settings.setWindowDays(ctx, it) },
                                onKeepAlive = { keepAlive = it; Settings.setKeepAlive(ctx, it) },
                                onWhitelist = {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            VivoHealthKeepAlive.ensureWhitelisted(ctx, force = true)
                                        }
                                        SyncEngine.logLine(result)
                                    }
                                },
                            )
                        }
                        item { LogCard(showLogs, logs) { showLogs = !showLogs } }
                    }
                }
                // 给悬浮导航栏留出空间
                item { Spacer(Modifier.height(120.dp)) }
            }
        }

        // ── 悬浮式液态玻璃导航栏：胶囊形，不贴底，固定位置 ──
        // 半透明渐变 + 顶部高光 + 斜向反光 + 柔和阴影，模拟液态玻璃。
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // 底部留 28dp 安全区域，不贴合屏幕底边
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(50),
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.10f),
                )
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        if (dark) {
                            listOf(
                                Color(0xFF3A3A3C).copy(alpha = 0.85f),
                                Color(0xFF2C2C2E).copy(alpha = 0.75f),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                Color.White.copy(alpha = 0.62f),
                            )
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (dark) 0.18f else 0.60f),
                    shape = RoundedCornerShape(50),
                )
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            // 斜向反光：模拟玻璃表面的光线折射
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (dark) 0.18f else 0.55f),
                                Color.White.copy(alpha = 0.0f),
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTab.entries.forEachIndexed { index, item ->
                    val selected = tab == item
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        label = "tabScale",
                    )
                    Box(
                        modifier = Modifier
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(RoundedCornerShape(50))
                            .background(
                                // 选中态：液态玻璃质感的胶囊形高亮区域
                                if (selected) {
                                    if (dark) Color.White.copy(alpha = 0.18f)
                                    else GlassInk.copy(alpha = 0.10f)
                                } else Color.Transparent
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = if (selected) inkColor() else secondaryColor(),
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                item.label,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) inkColor() else secondaryColor(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 状态 + 唯一的主动作。 */
@Composable
private fun StatusCard(status: SyncStatus, onSync: () -> Unit) {
    val dark = isSystemInDarkTheme()
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("同步状态", style = glassTitleStyle())
            StatusDot("读取端", status.hookConnected)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot("写入权限", status.hcPermissionGranted)
        }

        Text(
            "上次同步：${
                status.lastSyncAtMillis
                    ?.let { TIME_FMT.format(Instant.ofEpochMilli(it)) }
                    ?: "还没同步过"
            }",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = inkColor(),
        )
        Text(
            "累计写入 ${status.syncedCount} 条" +
                if (status.failedCount > 0) "，失败 ${status.failedCount} 条" else "",
            style = glassCaptionStyle(),
            fontSize = 15.sp,
        )

        if (!status.hookConnected) {
            Text(
                "读取端未响应。请确认：LSPosed 里已启用本模块、作用域勾选了「vivo 健康」，" +
                    "然后打开一次 vivo 健康。已开常驻时服务会定时检查，发现静默会自动" +
                    "加白名单并提醒你；也可以去设置页点「一键加白名单」。",
                style = glassBodyStyle(),
                color = GlassRed,
            )
        }

        Button(
            onClick = onSync,
            enabled = !status.pendingBackfill,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (dark) Color.White else GlassInk,
                contentColor = if (dark) Color.Black else Color.White,
                disabledContainerColor = (if (dark) Color.White else GlassInk).copy(alpha = 0.4f),
            ),
            shape = RoundedCornerShape(28.dp),
        ) {
            Text(
                if (status.pendingBackfill) "正在同步…" else "立即同步",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (status.pendingBackfill) {
            Text(
                "已通知读取端，正在读取并写入，通常几秒内完成。",
                style = glassCaptionStyle(),
            )
        }
    }
}

/** 一个小小的状态点 + 文字。 */
@Composable
private fun StatusDot(label: String, ok: Boolean) {
    val color = if (ok) inkColor() else secondaryColor()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(color, CircleShape)
        )
        Text(
            "$label${if (ok) "正常" else "未就绪"}",
            style = glassCaptionStyle(),
            fontSize = 14.sp,
        )
    }
}

/** 同步间隔与时间窗口，两个都让用户直接选。 */
@Composable
private fun IntervalCard(
    interval: Int,
    window: Int,
    keepAlive: Boolean,
    onInterval: (Int) -> Unit,
    onWindow: (Int) -> Unit,
    onKeepAlive: (Boolean) -> Unit,
    onWhitelist: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    GlassCard {
        Text("同步设置", style = glassTitleStyle())

        Text("兜底检查间隔", style = glassBodyStyle())
        ChipRow(
            options = Settings.INTERVAL_OPTIONS,
            selected = interval,
            onSelect = onInterval,
        )
        Text(
            "数据一变就会自动同步（vivo 健康写库后约 10 秒）。这个间隔只是兜底：" +
                "万一漏掉写信号，也会每隔这么久比一次。",
            style = glassCaptionStyle(),
        )

        Text("回填时间范围", style = glassBodyStyle())
        ChipRow(
            options = Settings.WINDOW_OPTIONS,
            selected = window,
            onSelect = onWindow,
        )
        Text(
            "只读取这段时间内的数据，避免一次灌入几年的记录。",
            style = glassCaptionStyle(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("保持后台运行", style = glassBodyStyle())
                Text(
                    if (keepAlive) {
                        "常驻一个轻量进程（一条静音通知），vivo 健康一写库就能自动同步，" +
                            "不需要打开本应用。建议同时在系统设置里允许「自启动」、" +
                            "并把本应用加入电池优化白名单，否则系统可能把服务清掉。"
                    } else {
                        "已关闭：自动同步不会生效，只能在本应用里手动同步。"
                    },
                    style = glassCaptionStyle(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = keepAlive,
                onCheckedChange = onKeepAlive,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (dark) Color.Black else Color.White,
                    checkedTrackColor = if (dark) Color.White else GlassInk,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFE5E5EA),
                ),
            )
        }

        Text("vivo 健康后台保活", style = glassBodyStyle())
        Text(
            "读取端寄生在 vivo 健康进程里：它被系统杀掉，后台就读不到数据，" +
                "手表的新数据也同步不到手机上。下面这个按钮用 Root 把 vivo 健康" +
                "加进系统后台白名单（省电白名单、待机桶、后台运行）。另外还要在" +
                "手机设置里开：vivo 健康自启动、后台耗电管理允许后台运行、" +
                "多任务界面锁定 vivo 健康。常驻服务每隔一个同步间隔会检查一次，" +
                "发现读取端静默会自动加白名单并提醒你打开一次 vivo 健康。",
            style = glassCaptionStyle(),
        )
        OutlinedButton(
            onClick = onWhitelist,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) { Text("一键加白名单（需 Root）") }
        Text(
            "结果会写进下面的运行日志。",
            style = glassCaptionStyle(),
        )
    }
}

/** 一行可换行的选项小胶囊。 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = if (dark) Color.White.copy(alpha = 0.16f)
                    else GlassInk.copy(alpha = 0.10f),
                    selectedLabelColor = inkColor(),
                    containerColor = Color.White.copy(alpha = if (dark) 0.10f else 0.55f),
                    labelColor = inkColor(),
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = value == selected,
                    borderColor = if (value == selected) inkColor().copy(alpha = 0.35f)
                    else Color.White.copy(alpha = if (dark) 0.25f else 0.8f),
                    selectedBorderColor = inkColor().copy(alpha = 0.35f),
                    borderWidth = 1.dp,
                    selectedBorderWidth = 1.dp,
                ),
            )
        }
    }
}

/**
 * 读取端预览卡：只读地看一眼源库的条数与时间范围，确认注入链路是否贯通。
 * 这一步本身不触发同步、不写 Health Connect；写入由上面的「立即同步」负责。
 */
@Composable
private fun PreviewCard(ctx: android.content.Context) {
    val dark = isSystemInDarkTheme()
    val snap by PreviewStore.snapshot.collectAsState()
    var requested by remember { mutableStateOf(false) }

    GlassCard {
        Text("读取端预览", style = glassTitleStyle())
        Text(
            "从 vivo 健康库里只读地取一次步数和心率的原始条数与时间范围，" +
                "用来确认读取链是否贯通。这一步不写入 Health Connect。",
            style = glassCaptionStyle(),
        )
        Button(
            onClick = {
                requested = true
                TriggerSender.preview(ctx)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (dark) Color.White else GlassInk,
                contentColor = if (dark) Color.Black else Color.White,
            ),
            shape = RoundedCornerShape(26.dp),
        ) { Text("读取预览", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        Text(
            "需要 vivo 健康正在运行（读取端跟着它加载）。点了没反应的话，" +
                "先打开一次 vivo 健康再回来点。",
            style = glassCaptionStyle(),
        )

        val s = snap
        if (s == null) {
            if (requested) {
                Text("已发出请求，等待读取端回话…", style = glassCaptionStyle())
            }
        } else {
            PreviewRow("采集时间", TIME_FMT.format(Instant.ofEpochMilli(s.at)))
            PreviewRow("回话进程", s.process.ifBlank { "—" })
            PreviewRow("步数", "${s.stepsRows} 天 / 合计 ${s.stepsSum} 步")
            PreviewRow("步数范围", rangeOf(s.stepsFirst, s.stepsLast))
            PreviewRow("心率", "${s.hrRows} 天")
            PreviewRow("心率范围", rangeOf(s.hrFirst, s.hrLast))
            PreviewRow(
                "最近一天",
                if (s.hrPointsLastDay <= 0) "—"
                else "${s.hrPointsLastDay} 个点（${clock(s.hrLastDayFirst)}–${clock(s.hrLastDayLast)}）",
            )
            if (s.note.isNotBlank()) {
                Text(
                    s.note,
                    style = glassBodyStyle(),
                    color = GlassRed,
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = glassCaptionStyle(), fontSize = 14.sp)
        Text(value, style = glassCaptionStyle(), fontSize = 14.sp, color = inkColor())
    }
}

/** 时间戳区间显示：同一天只显示一个日期。 */
private fun rangeOf(a: Long, b: Long): String {
    if (a <= 0L || b <= 0L) return "—"
    val da = DAY_FMT.format(Instant.ofEpochMilli(a))
    val db = DAY_FMT.format(Instant.ofEpochMilli(b))
    return if (da == db) da else "$da → $db"
}

private fun clock(ms: Long): String =
    if (ms <= 0L) "—" else CLOCK_FMT.format(Instant.ofEpochMilli(ms))

/** 会同步哪些数据；以及需要时清除本应用写入的数据。 */
@Composable
private fun DataCard() {
    // 只列当前里程碑真正会写的类型，不列能力清单，避免界面说同步几十类、实际只写两类。
    val synced = RecordType.active
    GlassCard {
        Text("本阶段同步的数据（共 ${synced.size} 类）", style = glassTitleStyle())
        Text(
            synced.joinToString("、") { it.label },
            style = glassBodyStyle(),
            fontSize = 17.sp,
        )
        Text(
            "其余类型会在后续里程碑逐类实测对账后再接入；Health Connect 无对应类型的数据见下方清单。",
            style = glassCaptionStyle(),
        )
        Text(
            "数据来源：vivo 健康数据库。读取在 vivo 健康进程内完成，只做查询，不修改它的任何数据。",
            style = glassCaptionStyle(),
        )
        OutlinedButton(
            onClick = { SyncEngine.clearAll() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) { Text("清除本应用已写入的数据", color = GlassRed) }
        Text(
            "只删除 VHSync 自己写进 Health Connect 的记录，不动其他应用的数据。",
            style = glassCaptionStyle(),
        )
    }
}

/** Health Connect 没有对应记录类型的数据，明确列出来，不静默丢弃。 */
@Composable
private fun DiscardedCard() {
    val discarded = RecordType.discarded
    GlassCard {
        Text("不同步的数据（共 ${discarded.size} 类）", style = glassTitleStyle())
        Text(
            "下面这些在 Health Connect 里没有对应的记录类型，因此不写入：" +
                discarded.joinToString("、") { it.label },
            style = glassCaptionStyle(),
        )
    }
}

/** 折叠的日志：平时不占地方，出问题时才展开。 */
@Composable
private fun LogCard(expanded: Boolean, logs: List<String>, onToggle: () -> Unit) {
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("运行日志", style = glassTitleStyle())
            OutlinedButton(
                onClick = onToggle,
                shape = RoundedCornerShape(50),
            ) { Text(if (expanded) "收起" else "展开") }
        }
        if (expanded) {
            if (logs.isEmpty()) {
                Text("暂无日志", style = glassCaptionStyle())
            } else {
                logs.takeLast(40).reversed().forEach { line ->
                    Text(
                        line,
                        style = glassCaptionStyle(),
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        } else {
            Text(logs.lastOrNull() ?: "暂无日志", style = glassCaptionStyle())
        }
    }
}
