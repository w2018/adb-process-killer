package com.w2018.procmanager.data

import android.content.Context
import org.json.JSONObject

/**
 * 配置备份/恢复：导出 proc_settings 全部键值为 JSON；导入时做格式校验，并采用「先清空再生效」的原子写，
 * 失败自动回滚到导入前的旧数据，避免半截写入损坏配置（PM-16）。
 *
 * 注意：冻结名单(frozenPkgs)、AppOps 禁止自启(autoStartBlocked)、深度限制(bgLimited) 是「设备实际状态」的
 * 镜像，不随配置导入/导出——否则备份文件会在另一台/已还原设备上伪造出并不成立的状态（PM-16）。导入会清空它们，
 * 界面据真实设备读取，保证准确。
 */
object ConfigBackup {
    private const val FORMAT = "prockiller-config"
    private const val FORMAT_VER = 1
    private const val PREFS = "proc_settings"

    /** 不参与备份/导入的副作用镜像键。 */
    private val SIDE_EFFECT_KEYS = setOf("frozenPkgs", "autoStartBlocked", "bgLimited")

    fun exportJson(ctx: Context): String {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val data = JSONObject()
        for ((k, v) in sp.all) {
            if (k in SIDE_EFFECT_KEYS) continue
            val e = JSONObject()
            when (v) {
                is Boolean -> { e.put("t", "b"); e.put("v", v) }
                is Int -> { e.put("t", "i"); e.put("v", v) }
                is Long -> { e.put("t", "l"); e.put("v", v) }
                is Float -> { e.put("t", "f"); e.put("v", v.toDouble()) }
                is String -> { e.put("t", "s"); e.put("v", v) }
                is Set<*> -> { e.put("t", "ss"); e.put("v", org.json.JSONArray(v.map { it.toString() })) }
                else -> { e.put("t", "s"); e.put("v", v.toString()) }
            }
            data.put(k, e)
        }
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("formatVer", FORMAT_VER)
        root.put("app", "com.w2018.procmanager")
        root.put("time", System.currentTimeMillis())
        root.put("count", data.length())
        root.put("data", data)
        return root.toString(2)
    }

    /**
     * 从 JSON 覆盖导入。成功返回写入条目数（>=0），失败返回 -1。
     * 原子性：先解析校验全部条目到内存，成功后一次性 clear+put+commit；commit 失败则回滚旧数据。
     */
    fun importJson(ctx: Context, text: String): Int {
        return runCatching {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) return -1
            val data = root.optJSONObject("data") ?: return -1
            val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

            // 1) 先把所有条目解析到内存（失败即中止，不改动现状）
            data class Op(val key: String, val type: String, val value: Any)
            val ops = ArrayList<Op>()
            val keys = data.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k in SIDE_EFFECT_KEYS) continue
                val e = data.optJSONObject(k) ?: continue
                val t = e.optString("t")
                val v: Any = when (t) {
                    "b" -> e.optBoolean("v")
                    "i" -> e.optInt("v")
                    "l" -> e.optLong("v")
                    "f" -> e.optDouble("v").toFloat()
                    "s" -> e.optString("v")
                    "ss" -> {
                        val arr = e.optJSONArray("v") ?: org.json.JSONArray()
                        val set = HashSet<String>()
                        for (i in 0 until arr.length()) set.add(arr.optString(i))
                        set
                    }
                    else -> continue
                }
                ops.add(Op(k, t, v))
            }

            // 2) 记录旧值以便回滚
            val old = HashMap<String, Any?>(sp.all)

            // 3) 原子写：clear + 全部 put + commit
            val ed = sp.edit().clear()
            for (op in ops) putTyped(ed, op.key, op.type, op.value)
            val ok = ed.commit()
            if (!ok) {
                // 回滚
                val re = sp.edit().clear()
                for ((k, v) in old) putAny(re, k, v)
                re.commit()
                return -1
            }
            ops.size
        }.getOrDefault(-1)
    }

    private fun putTyped(ed: android.content.SharedPreferences.Editor, key: String, type: String, value: Any) {
        when (type) {
            "b" -> ed.putBoolean(key, value as Boolean)
            "i" -> ed.putInt(key, value as Int)
            "l" -> ed.putLong(key, value as Long)
            "f" -> ed.putFloat(key, value as Float)
            "ss" -> ed.putStringSet(key, value as Set<String>)
            else -> ed.putString(key, value.toString())
        }
    }

    private fun putAny(ed: android.content.SharedPreferences.Editor, key: String, v: Any?) {
        when (v) {
            is Boolean -> ed.putBoolean(key, v)
            is Int -> ed.putInt(key, v)
            is Long -> ed.putLong(key, v)
            is Float -> ed.putFloat(key, v)
            is String -> ed.putString(key, v)
            is Set<*> -> ed.putStringSet(key, v.map { it.toString() }.toSet())
        }
    }
}
