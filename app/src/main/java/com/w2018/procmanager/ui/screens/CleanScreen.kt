package com.w2018.procmanager.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.w2018.procmanager.core.rule.KillCandidate
import com.w2018.procmanager.ui.AppUi
import com.w2018.procmanager.ui.components.AppIcon
import com.w2018.procmanager.ui.components.BtnKind
import com.w2018.procmanager.ui.components.DotM
import com.w2018.procmanager.ui.components.Ic
import com.w2018.procmanager.ui.components.ProcButton
import com.w2018.procmanager.ui.components.TagC
import com.w2018.procmanager.ui.theme.C
import kotlinx.coroutines.delay

/**
 * 「一键清理」弹窗式过程反馈：先列出需要清理的应用，逐项清理并显示旋转进度环，完成显示 ✔。
 * 采用弹窗（非全屏覆盖），结束展示清理结果。
 */
@Composable
fun CleanScreen(ui: AppUi, onClose: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<KillCandidate>>(emptyList()) }
    var done by remember { mutableStateOf<Set<String>>(emptySet()) }
    var current by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    var freed by remember { mutableLongStateOf(0L) }
    var count by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        val list = ui.prepareClean()
        items = list
        loading = false
        if (list.isEmpty()) { finished = true; return@LaunchedEffect }
        val ds = HashSet<String>()
        val pkgs = ArrayList<String>()
        for (c in list) {
            current = c.pkg
            delay(320)
            val ok = ui.forceStopOne(c.pkg)
            if (ok) { count++; freed += c.freedKb; pkgs.add(c.pkg) }
            ds.add(c.pkg)
            done = ds.toSet()
            delay(110)
        }
        current = null
        ui.finishInteractiveClean(count, freed, pkgs)
        finished = true
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = { if (finished) onClose() }) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(18.dp)).background(C.bg2).padding(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("一键清理", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (!loading && items.isNotEmpty()) Text("共 ${items.size} 个", color = C.muted, fontSize = 11.sp)
            }
            Text(
                when {
                    loading -> "正在统计需要清理的后台应用…"
                    items.isEmpty() -> "当前没有可清理的后台应用"
                    finished -> "清理完成：已清理 $count 个，约释放 ${freed / 1024} MB"
                    else -> "正在清理，请稍候…"
                },
                color = C.text2, fontSize = 11.5.sp, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp),
            )
            if (loading) {
                Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    SpinRing(22, 3, C.accent); Spacer(Modifier.width(10.dp)); Text("扫描中…", color = C.text2, fontSize = 12.sp)
                }
            } else if (items.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(64.dp).background(C.accent.copy(alpha = 0.12f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) { Ic("check", 34, C.accent) }
                        Spacer(Modifier.height(12.dp)); Text("后台很干净", color = C.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.pkg }) { c ->
                        CleanRow(ui, c, isDone = done.contains(c.pkg), isCurrent = current == c.pkg)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (finished) {
                ProcButton("完成", onClick = onClose, kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth())
            } else {
                ProcButton("取消", onClick = onClose, kind = BtnKind.Ghost, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CleanRow(ui: AppUi, c: KillCandidate, isDone: Boolean, isCurrent: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(c.pkg, ui.labelOf(c.pkg), 34)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ui.labelOf(c.pkg), color = C.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                TagC(c.reason, if (c.reason.contains("运行中")) C.blue else C.warn)
                Spacer(Modifier.width(8.dp))
                Text("${c.freedKb / 1024} MB", color = C.text2, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            isDone -> Ic("check", 22, C.accent)
            isCurrent -> SpinRing(22, 3, C.accent)
            else -> DotM(C.muted, 8)
        }
    }
}

@Composable
private fun SpinRing(sizeDp: Int, strokeDp: Int, color: androidx.compose.ui.graphics.Color) {
    val t = rememberInfiniteTransition(label = "clean")
    val angle by t.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle",
    )
    Canvas(Modifier.size(sizeDp.dp)) {
        val stroke = strokeDp.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(color = color.copy(alpha = 0.18f), startAngle = 0f, sweepAngle = 360f, useCenter = false,
            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        rotate(angle) {
            drawArc(color = color, startAngle = -90f, sweepAngle = 100f, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
