package com.w2018.procmanager.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.w2018.procmanager.ui.AppUi
import com.w2018.procmanager.ui.components.BtnKind
import com.w2018.procmanager.ui.components.Ic
import com.w2018.procmanager.ui.components.ProcButton
import com.w2018.procmanager.ui.components.ProcSwitch
import com.w2018.procmanager.ui.components.SegControl
import com.w2018.procmanager.ui.components.SliderRow
import com.w2018.procmanager.ui.components.LocalConfirm
import com.w2018.procmanager.ui.components.SwitchRow
import com.w2018.procmanager.ui.components.TagC
import com.w2018.procmanager.ui.theme.C
import com.w2018.procmanager.ui.theme.ThemeState

@Composable
fun SettingsScreen(ui: AppUi) {
    val scroll = rememberScrollState()
    var showWhite by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showAutoStart by remember { mutableStateOf(false) }
    var showDeep by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = com.w2018.procmanager.data.ConfigBackup.exportJson(ctx)
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(ctx, "配置已导出", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(ctx, "导出失败：${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) Toast.makeText(ctx, "读取失败或文件为空", Toast.LENGTH_SHORT).show()
            else pendingImport = text
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Column(Modifier.padding(top = 20.dp, bottom = 14.dp)) {
            Text("设置", color = C.text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Text("看门狗与省电策略 · 开关即时生效，规则阈值需在规则页保存", color = C.text2, fontSize = 11.sp)
        }

        // ---------------- 守护服务 ----------------
        SetGroupLabel("守护服务")
        SetGroupCard {
            SwitchRow("shield", "前台服务保活", "常驻通知栏，维持后台运行权限", ui.cfg.guardian) { v ->
                ui.setGuardian(v)
            }
            SetDivider()
            SwitchRow("activity", "启用看门狗", "独立开关；关闭后仅保留前台服务，不再自动扫描/清理", ui.cfg.watchdog) { v ->
                ui.setCfg { it.copy(watchdog = v) }
            }
            SetDivider()
            SwitchRow("unlock", "开机自启动", "设备重启后自动恢复守护", ui.cfg.autoStart) { v ->
                ui.setCfg { it.copy(autoStart = v) }
            }
            SetDivider()
            SwitchRow("bell", "状态通知", "清理/冻结事件通知总开关（含下方清理清单）；常驻通知用于前台保活，不可关闭", ui.cfg.notify) { v ->
                ui.setCfg { it.copy(notify = v) }
            }
            SwitchRow("bell", "通知栏提示关闭应用清单", "每次清理后单独弹一条通知，列出本次关闭的应用", ui.cfg.notifyKillList) { v ->
                ui.setCfg { it.copy(notifyKillList = v) }
            }
        }

        // ---------------- 监控范围 ----------------
        SetGroupLabel("监控范围")
        SetGroupCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                Text("监控哪些应用", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("全部用户应用=默认管理所有用户应用；仅勾选=只管理应用详情中手动加入的应用",
                    color = C.text2, fontSize = 10.5.sp, modifier = Modifier.padding(top = 1.dp, bottom = 8.dp))
                SegControl(listOf("全部用户应用", "仅勾选"), if (ui.cfg.monitorMode == "all") 0 else 1) { i ->
                    ui.setMonitorMode(if (i == 0) "all" else "selected")
                }
            }
        }

        // ---------------- 看门狗 / 省电 ----------------
        SetGroupLabel("看门狗 / 省电")
        SetGroupCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                Text("扫描间隔", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("间隔越大越省电，发现越延迟", color = C.text2, fontSize = 10.5.sp, modifier = Modifier.padding(top = 1.dp, bottom = 8.dp))
                val opts = listOf("15s", "30s", "60s", "120s")
                val vals = listOf(15, 30, 60, 120)
                SegControl(opts, vals.indexOf(ui.cfg.scan).coerceAtLeast(0)) { i -> ui.setScan(vals[i]) }
            }
            SetDivider()
            SliderRow("扫描频率上限", ui.cfg.adbFreq, 5, 60, "次/分") { v -> ui.setCfg { it.copy(adbFreq = v) } }
            SetDivider()
            SwitchRow("moon", "锁屏深度省电", "锁屏后暂停扫描（充电且开启充电豁免时除外）", ui.cfg.screenOffSave) { v -> ui.setCfg { it.copy(screenOffSave = v) } }
            SetDivider()
            SwitchRow("battery", "充电豁免", "仅在『锁屏深度省电』时生效：开启后充电时仍保持监控（不暂停扫描/清理）", ui.cfg.chargeExempt) { v -> ui.setCfg { it.copy(chargeExempt = v) } }
            SetDivider()
            SwitchRow("clock", "夜间严格模式", "23:00–07:00 更积极清理后台", ui.cfg.nightMode) { v -> ui.setCfg { it.copy(nightMode = v) } }
        }

        // ---------------- 外观 ----------------
        SetGroupLabel("外观")
        SetGroupCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                Text("主题模式", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("跟随系统，或固定使用深色 / 浅色", color = C.text2, fontSize = 10.5.sp, modifier = Modifier.padding(top = 1.dp, bottom = 8.dp))
                val modes = listOf("system", "dark", "light")
                val labels = listOf("跟随系统", "深色", "浅色")
                SegControl(labels, modes.indexOf(ThemeState.mode).coerceAtLeast(0)) { i ->
                    ThemeState.mode = modes[i]
                    ui.app.settings.themeMode = modes[i]
                }
            }
        }

        // ---------------- 权限通道 ----------------
        SetGroupLabel("权限通道")
        SetGroupCard {
            // Shizuku
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(C.card2), contentAlignment = Alignment.Center) {
                    Ic("shield", 16, C.text2)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Shizuku（推荐）", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(6.dp))
                        TagC(ui.shizukuText.ifBlank { "检测中" }, C.accent)
                    }
                    Text("通过 Shizuku 获得 shell 权限，无需反复授权", color = C.text2, fontSize = 10.5.sp, modifier = Modifier.padding(top = 1.dp))
                }
                val shzAuth = ui.app.channels.shizukuAuthorized()
                MiniAction(if (shzAuth) "连接" else "授权") {
                    if (shzAuth) ui.connectShizuku() else ui.requestShizuku()
                }
            }
            SetDivider()
            // 无线 ADB
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(C.card2), contentAlignment = Alignment.Center) {
                        Ic("cable", 16, C.text2)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("无线 ADB（本机自连）", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("直连本机 adbd（默认扫描 5555/5557 等端口）", color = C.text2, fontSize = 10.5.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.adbTarget,
                    onValueChange = { ui.adbTarget = it },
                    singleLine = true,
                    label = { Text("地址 host:port", color = C.muted, fontSize = 11.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = C.text, fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = C.accent, unfocusedBorderColor = C.border,
                        focusedContainerColor = C.card2, unfocusedContainerColor = C.card2,
                        cursorColor = C.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProcButton("扫描端口", onClick = { ui.scanAdb() }, kind = BtnKind.Ghost, modifier = Modifier.weight(1f),
                        leading = { Ic("search", 16, C.text) })
                    ProcButton("连接", onClick = { ui.connectAdbTarget() }, kind = BtnKind.Primary, modifier = Modifier.weight(1f),
                        leading = { Ic("cable", 16, C.onAccent) })
                }
                if (ui.scanning) {
                    Text("正在扫描…", color = C.text2, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                }
                if (ui.scanPorts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ui.scanPorts.forEach { p ->
                            Box(
                                Modifier.clip(RoundedCornerShape(20.dp)).background(C.accent.copy(alpha = 0.12f))
                                    .border(1.dp, C.accent, RoundedCornerShape(20.dp))
                                    .clickable { ui.connectAdb("127.0.0.1", p) }.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text("127.0.0.1:$p", color = C.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(ui.channelDetail, color = if (ui.channelReady) C.success else C.text2, fontSize = 10.5.sp, lineHeight = 15.sp)
            }
            SetDivider()
            // 自动连接
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自动连接", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("优先 Shizuku，失败自动降级本机无线 ADB", color = C.text2, fontSize = 10.5.sp)
                }
                MiniAction(if (ui.channelReady) "已连接" else "连接") { ui.autoConnect() }
            }
            SetDivider()
            // 无障碍服务
            Row(
                Modifier.fillMaxWidth().clickable {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(C.card2), contentAlignment = Alignment.Center) {
                    Ic("accessibility", 16, C.text2)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("无障碍服务", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (ui.a11y) "前台切换：无障碍事件（低功耗）· 关闭后看门狗自动降级为轮询兜底"
                        else "未开启：纯轮询兜底（较耗电），建议开启以省电",
                        color = C.text2, fontSize = 10.5.sp, lineHeight = 14.sp)

                }
                TagC(if (ui.a11y) "已开启" else "未开启", if (ui.a11y) C.accent else C.muted)
                Spacer(Modifier.width(6.dp))
                Ic("chevron", 16, C.text2)
            }
        }
        Text("提示：无线 ADB 需设备已开启「无线调试」或 adb tcpip；真机首次连接需在系统弹窗中允许该调试密钥。",
            color = C.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp), lineHeight = 15.sp)

        // ---------------- 其他 ----------------
        SetGroupLabel("其他")
        SetGroupCard {
            RowItem("star", "白名单管理", "永不清理的应用", "${ui.whitelist.size} 个") { showWhite = true }
            SetDivider()
            RowItem("power", "后台自启管理", "禁止应用后台自启（限制后台运行，不影响前台）", "") { showAutoStart = true }
            RowItem("lock", "后台深度限制", "限制后台唤醒锁 / 前台服务（AppOps）", "${ui.bgLimited.size} 个") { showDeep = true }
            SetDivider()
            RowItem("info", "关于进程杀手", "版本 0.6.1 · Shizuku / ADB", "") { showAbout = true }
        }

        // ---------------- 备份与恢复 ----------------
        SetGroupLabel("备份与恢复")
        SetGroupCard {
            RowItem("storage", "导出规则配置", "备份全部规则 / 开关 / 名单为 JSON 文件", "") {
                exportLauncher.launch("prockiller-config-${System.currentTimeMillis()}.json")
            }
            SetDivider()
            RowItem("refresh", "导入规则配置", "从 JSON 文件恢复（覆盖当前全部配置）", "") {
                importPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }
        Text("省电设计：非精确闹钟周期唤醒 · 短时持锁及时释放 · 调用频率上限 · 无变化跳过处理",
            color = C.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 10.dp), lineHeight = 15.sp)
    }

    if (showWhite) WhitelistDialog(ui) { showWhite = false }
    if (showAbout) AboutDialog { showAbout = false }
    if (showAutoStart) AutoStartDialog(ui) { showAutoStart = false }
    if (showDeep) DeepLimitDialog(ui) { showDeep = false }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("确认导入配置", color = C.text) },
            text = { Text("将用该文件覆盖当前全部规则与设置（白名单 / 监控名单 / 单应用规则 / 开关等），是否继续？", color = C.text2) },
            confirmButton = {
                TextButton(onClick = {
                    val n = com.w2018.procmanager.data.ConfigBackup.importJson(ctx, text)
                    pendingImport = null
                    if (n >= 0) {
                        ui.reloadAll()
                        Toast.makeText(ctx, "已导入 $n 项配置", Toast.LENGTH_SHORT).show()
                    } else Toast.makeText(ctx, "导入失败：文件格式不正确", Toast.LENGTH_LONG).show()
                }) { Text("覆盖导入", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("取消", color = C.text2) } },
            containerColor = C.card
        )
    }
}

@Composable
private fun MiniAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(9.dp)).background(C.accent.copy(alpha = 0.14f))
            .border(1.dp, C.accent, RoundedCornerShape(9.dp)).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) { Text(text, color = C.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun SetGroupLabel(t: String) {
    Text(t, color = C.muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp))
}

@Composable
private fun SetGroupCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card)
            .border(1.dp, C.border, RoundedCornerShape(16.dp)),
    ) { content() }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun SetDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(C.border.copy(alpha = 0.6f)))
}

@Composable
private fun RowItem(icon: String, title: String, desc: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(C.card2), contentAlignment = Alignment.Center) {
            Ic(icon, 16, C.text2)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = C.text2, fontSize = 10.5.sp)
        }
        if (value.isNotEmpty()) { Text(value, color = C.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.width(4.dp)) }
        Ic("chevron", 16, C.text2)
    }
}

@Composable
private fun WhitelistDialog(ui: AppUi, onClose: () -> Unit) {
    val apps = ui.snapshot?.apps ?: emptyList()
    var q by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(18.dp)).background(C.bg2).padding(16.dp)) {
            Text("白名单管理", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("白名单中的应用永不清理、永不冻结", color = C.text2, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text("搜索应用名称或包名", color = C.muted, fontSize = 12.5.sp) },
                leadingIcon = { Ic("search", 16, C.muted) },
                trailingIcon = {
                    if (q.isNotEmpty()) Box(Modifier.clip(RoundedCornerShape(50)).clickable { q = "" }.padding(6.dp)) { Ic("x", 14, C.muted) }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = C.card, unfocusedContainerColor = C.card,
                    focusedBorderColor = C.accent, unfocusedBorderColor = C.border,
                    focusedTextColor = C.text, unfocusedTextColor = C.text, cursorColor = C.accent,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            val shown = apps
                .filter { !it.isSystem && (q.isBlank() || it.label.contains(q, true) || it.packageName.contains(q, true)) }
                .sortedWith(compareBy({ if (ui.whitelist.contains(it.packageName)) 0 else 1 }, { it.label }))
            LazyColumn(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                items(shown, key = { it.packageName }) { a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = C.text, fontSize = 13.sp, maxLines = 1)
                            Text(a.packageName, color = C.muted, fontSize = 9.5.sp, maxLines = 1)
                        }
                        ProcSwitch(ui.whitelist.contains(a.packageName)) { ui.toggleWhite(a.packageName) }
                    }
                }
                if (shown.isEmpty()) {
                    item { Text("没有符合条件的应用", color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            ProcButton("完成", onClick = onClose, kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AutoStartDialog(ui: AppUi, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val confirm = LocalConfirm.current
    LaunchedEffect(Unit) { ui.refreshBoot() }
    val snap = ui.snapshot
    val memMap = remember(snap) {
        val m = HashMap<String, Long>()
        snap?.processes?.forEach { p ->
            m[p.packageName] = (m[p.packageName] ?: 0L) + (if (p.pssKb > 0) p.pssKb else p.rssKb)
        }
        m
    }
    val bootPkgs = ui.bootReceivers.map { it.pkg }.toSet()
    val autoApps = (snap?.apps ?: emptyList())
        .filter { !it.isSystem && it.packageName != ui.app.packageName && (it.autoStart || it.packageName in bootPkgs) }
        .sortedWith(compareBy({ if (ui.isAutoStartBlocked(it.packageName)) 0 else 1 }, { -(memMap[it.packageName] ?: 0L) }))
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(18.dp)).background(C.bg2).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("后台自启管理", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("共 ${autoApps.size} 个", color = C.muted, fontSize = 11.sp)
            }
            Text("禁止后限制其后台运行，不影响前台使用，可随时恢复", color = C.text2, fontSize = 11.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(autoApps, key = { it.packageName }) { a ->
                    val mem = (memMap[a.packageName] ?: 0L) / 1024
                    val blocked = ui.isAutoStartBlocked(a.packageName)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = C.text, fontSize = 13.sp, maxLines = 1)
                            Text("${a.packageName} · ${mem}MB", color = C.muted, fontSize = 9.5.sp, maxLines = 1)
                        }
                        TagC(if (blocked) "已禁止" else "允许", if (blocked) C.warn else C.accent)

                        Spacer(Modifier.width(8.dp))
                        MiniAction(if (blocked) "恢复" else "禁止") {
                            confirm.show(
                                if (blocked) "恢复「${a.label}」后台自启?" else "禁止「${a.label}」后台自启?",
                                "限制该应用后台运行，不影响前台使用，可随时恢复。"
                            ) { scope.launch { ui.setAutoStartBlocked(a.packageName, !blocked) } }
                        }
                    }
                }
            }
            if (autoApps.isEmpty()) {
                Text("暂无自启动应用", color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
            Spacer(Modifier.height(8.dp))
            ProcButton("完成", onClick = onClose, kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DeepLimitDialog(ui: AppUi, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val confirm = LocalConfirm.current
    val apps = ui.snapshot?.apps ?: emptyList()
    var q by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(18.dp)).background(C.bg2).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("后台深度限制", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("已限制 ${ui.bgLimited.size} 个", color = C.muted, fontSize = 11.sp)
            }
            Text("限制后台唤醒锁与前台服务启动（配合『后台自启管理』可全面限制后台），不影响前台使用", color = C.text2, fontSize = 11.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text("搜索应用名称或包名", color = C.muted, fontSize = 12.5.sp) },
                leadingIcon = { Ic("search", 16, C.muted) },
                trailingIcon = {
                    if (q.isNotEmpty()) Box(Modifier.clip(RoundedCornerShape(50)).clickable { q = "" }.padding(6.dp)) { Ic("x", 14, C.muted) }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = C.card, unfocusedContainerColor = C.card,
                    focusedBorderColor = C.accent, unfocusedBorderColor = C.border,
                    focusedTextColor = C.text, unfocusedTextColor = C.text, cursorColor = C.accent,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            val shown = apps
                .filter { !it.isSystem && it.packageName != ui.app.packageName && (q.isBlank() || it.label.contains(q, true) || it.packageName.contains(q, true)) }
                .sortedWith(compareBy({ if (ui.isBgLimited(it.packageName)) 0 else 1 }, { it.label }))
            LazyColumn(Modifier.fillMaxWidth().padding(top = 6.dp).weight(1f, fill = false)) {
                items(shown, key = { it.packageName }) { a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = C.text, fontSize = 13.sp, maxLines = 1)
                            Text(a.packageName, color = C.muted, fontSize = 9.5.sp, maxLines = 1)
                        }
                        TagC(if (ui.isBgLimited(a.packageName)) "已限制" else "允许", if (ui.isBgLimited(a.packageName)) C.warn else C.accent)
                        Spacer(Modifier.width(8.dp))
                        ProcSwitch(ui.isBgLimited(a.packageName)) {
                            val nowLimited = ui.isBgLimited(a.packageName)
                            confirm.show(
                                if (nowLimited) "恢复「${a.label}」后台能力?" else "深度限制「${a.label}」后台能力?",
                                "限制该应用后台唤醒锁与前台服务启动，不影响前台使用，可随时恢复。"
                            ) { scope.launch { ui.setBgLimited(a.packageName, !nowLimited) } }
                        }
                    }
                }
                if (shown.isEmpty()) {
                    item { Text("没有符合条件的应用", color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            ProcButton("完成", onClick = onClose, kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AboutDialog(onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.bg2).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Ic("shield", 22, C.accent)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("进程杀手", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("版本 0.6.1", color = C.text2, fontSize = 11.sp)
                }
            }
            Text("面向旧设备的后台进程治理工具：通过 Shizuku / 无线 ADB 获得 shell 权限，读取并管理（含系统应用）后台进程，按规则自动清理以降低发热与卡顿。所有操作仅限「读取进程 / 冻结停用 / 终止运行」，不会卸载应用或清除数据。",
                color = C.text2, fontSize = 11.5.sp, modifier = Modifier.padding(top = 14.dp), lineHeight = 17.sp)
            Spacer(Modifier.height(16.dp))
            ProcButton("知道了", onClick = onClose, kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth())
        }
    }
}
