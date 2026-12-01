package com.innocentdigitals.layerkeys

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Layer(
    val sf: String,
    val preset: Int,
    val presetName: String,
    val volume: Float = 1f,
    val pan: Float = 0f,
    val transpose: Int = 0,
    val keyLow: Int = 0,
    val keyHigh: Int = 127,
    val velLow: Int = 1,
    val velHigh: Int = 127,
    val enabled: Boolean = true
)

data class Patch(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val layers: List<Layer> = emptyList()
)

data class Tile(
    val patchId: String,
    val color: Int = -1,   // index into TILE_COLORS, -1 = default
    val wide: Boolean = false
)

data class SetList(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val columns: Int = 3,
    val tiles: List<Tile> = emptyList()
)

val TILE_COLORS = longArrayOf(
    0xFF6C63FF, 0xFF00A894, 0xFFE67E22, 0xFFD64545,
    0xFF3498DB, 0xFF9B59B6, 0xFFC9A400, 0xFF2E9E5B
)

object PatchJson {
    fun toJson(patches: List<Patch>, setLists: List<SetList> = emptyList()): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("setlists", setListsToJson(setLists))
        val arr = JSONArray()
        for (p in patches) {
            val po = JSONObject()
            po.put("id", p.id)
            po.put("name", p.name)
            val la = JSONArray()
            for (l in p.layers) {
                val lo = JSONObject()
                lo.put("sf", l.sf)
                lo.put("preset", l.preset)
                lo.put("presetName", l.presetName)
                lo.put("volume", l.volume.toDouble())
                lo.put("pan", l.pan.toDouble())
                lo.put("transpose", l.transpose)
                lo.put("keyLow", l.keyLow)
                lo.put("keyHigh", l.keyHigh)
                lo.put("velLow", l.velLow)
                lo.put("velHigh", l.velHigh)
                lo.put("enabled", l.enabled)
                la.put(lo)
            }
            po.put("layers", la)
            arr.put(po)
        }
        root.put("patches", arr)
        return root.toString(2)
    }

    fun setListsToJson(lists: List<SetList>): JSONArray {
        val arr = JSONArray()
        for (sl in lists) {
            val o = JSONObject()
            o.put("id", sl.id)
            o.put("name", sl.name)
            o.put("columns", sl.columns)
            val ta = JSONArray()
            for (t in sl.tiles) {
                val to = JSONObject()
                to.put("patchId", t.patchId)
                to.put("color", t.color)
                to.put("wide", t.wide)
                ta.put(to)
            }
            o.put("tiles", ta)
            arr.put(o)
        }
        return arr
    }

    fun setListsFromJson(arr: JSONArray?): List<SetList> {
        if (arr == null) return emptyList()
        val out = ArrayList<SetList>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val ta = o.optJSONArray("tiles") ?: JSONArray()
            val tiles = ArrayList<Tile>()
            for (j in 0 until ta.length()) {
                val to = ta.getJSONObject(j)
                tiles.add(Tile(to.optString("patchId"), to.optInt("color", -1), to.optBoolean("wide", false)))
            }
            out.add(
                SetList(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = o.optString("name", "Setlist"),
                    columns = o.optInt("columns", 3).coerceIn(1, 6),
                    tiles = tiles.distinctBy { it.patchId }
                )
            )
        }
        return out
    }

    fun setListsFromText(text: String): List<SetList> = setListsFromJson(JSONObject(text).optJSONArray("setlists"))

    fun fromJson(text: String): List<Patch> {
        val root = JSONObject(text)
        val arr = root.optJSONArray("patches") ?: return emptyList()
        val out = ArrayList<Patch>()
        for (i in 0 until arr.length()) {
            val po = arr.getJSONObject(i)
            val la = po.optJSONArray("layers") ?: JSONArray()
            val layers = ArrayList<Layer>()
            for (j in 0 until la.length()) {
                val lo = la.getJSONObject(j)
                layers.add(
                    Layer(
                        sf = lo.optString("sf"),
                        preset = lo.optInt("preset", 0),
                        presetName = lo.optString("presetName", ""),
                        volume = lo.optDouble("volume", 1.0).toFloat(),
                        pan = lo.optDouble("pan", 0.0).toFloat(),
                        transpose = lo.optInt("transpose", 0),
                        keyLow = lo.optInt("keyLow", 0),
                        keyHigh = lo.optInt("keyHigh", 127),
                        velLow = lo.optInt("velLow", 1),
                        velHigh = lo.optInt("velHigh", 127),
                        enabled = lo.optBoolean("enabled", true)
                    )
                )
            }
            out.add(Patch(id = po.optString("id", UUID.randomUUID().toString()), name = po.optString("name", "Patch"), layers = layers))
        }
        return out
    }
}

class PatchStore(ctx: Context) {
    private val file = File(ctx.filesDir, "patches.json")

    fun load(): List<Patch> = try {
        if (file.exists()) PatchJson.fromJson(file.readText()) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    fun save(list: List<Patch>) {
        try {
            val tmp = File(file.parentFile, "patches.json.tmp")
            tmp.writeText(PatchJson.toJson(list))
            if (!tmp.renameTo(file)) file.writeText(PatchJson.toJson(list))
        } catch (e: Exception) {
            // ignore
        }
    }
}

fun noteName(n: Int): String {
    val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    return names[n % 12] + (n / 12 - 1)
}

class SetListStore(ctx: Context) {
    private val file = File(ctx.filesDir, "setlists.json")

    fun load(): List<SetList> = try {
        if (file.exists()) PatchJson.setListsFromJson(JSONObject(file.readText()).optJSONArray("setlists")) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    fun save(list: List<SetList>) {
        try {
            val root = JSONObject()
            root.put("setlists", PatchJson.setListsToJson(list))
            val tmp = File(file.parentFile, "setlists.json.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file)) file.writeText(root.toString())
        } catch (e: Exception) {
            // ignore
        }
    }
}
