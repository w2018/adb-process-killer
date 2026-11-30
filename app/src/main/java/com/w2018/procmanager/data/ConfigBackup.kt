package com.w2018.procmanager.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 全量配置备份/恢复：导出/导入 proc_settings 中的全部键值（含规则阈值、开关、白名单、
 * 监控名单、单应用规则 pa_*、后台自启/深度限制集合、主题、连接参数等）。
 * 存储型键（Set<String>）以数组保存，导入时还原。不含运行统计（proc_stats）。
 */
object ConfigBackup {
    private const val PREF = "proc_settings"
    private const val FORMAT = "prockiller-config"
    private const val FORMAT_VER = 1

    fun exportJson(ctx: Context): String {
        val all = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).all
        val data = JSONObject()
        for ((k, v) in all) {
            val o = when (v) {
                is Boolean -> JSONObject().put("t", "b").put("v", v)
                is Int -> JSONObject().put("t", "i").put("v", v)
                is Long -> JSONObject().put("t", "l").put("v", v)
                is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                is Set<*> -> {
                    val arr = JSONArray()
                    v.forEach { arr.put(it.toString()) }
                    JSONObject().put("t", "s").put("v", arr)
                }
                else -> JSONObject().put("t", "str").put("v", v.toString())
            }
            data.put(k, o)
        }
        val root = JSONObject()
            .put("format", FORMAT)
            .put("formatVer", FORMAT_VER)
            .put("app", ctx.packageName)
            .put("time", System.currentTimeMillis())
            .put("count", data.length())
            .put("data", data)
        return root.toString(2)
    }

    /** 导入：成功返回条目数(>=0)，失败返回 -1。会先清空现有 proc_settings 再整份还原。 */
    fun importJson(ctx: Context, text: String): Int {
        return runCatching {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) return -1
            val data = root.optJSONObject("data") ?: return -1
            val ed = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear()
            val it = data.keys()
            var n = 0
            while (it.hasNext()) {
                val k = it.next()
                val o = data.optJSONObject(k) ?: continue
                when (o.optString("t")) {
                    "b" -> ed.putBoolean(k, o.optBoolean("v"))
                    "i" -> ed.putInt(k, o.optInt("v"))
                    "l" -> ed.putLong(k, o.optLong("v"))
                    "f" -> ed.putFloat(k, o.optDouble("v").toFloat())
                    "s" -> {
                        val arr = o.optJSONArray("v") ?: JSONArray()
                        val set = HashSet<String>()
                        for (idx in 0 until arr.length()) set.add(arr.getString(idx))
                        ed.putStringSet(k, set)
                    }
                    else -> ed.putString(k, o.optString("v"))
                }
                n++
            }
            if (!ed.commit()) return -1
            n
        }.getOrDefault(-1)
    }
}
