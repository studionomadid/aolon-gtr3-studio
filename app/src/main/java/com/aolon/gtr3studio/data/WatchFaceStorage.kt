package com.aolon.gtr3studio.data

import android.content.Context
import com.aolon.gtr3studio.model.WatchFaceConfig
import org.json.JSONArray

class WatchFaceStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSavedFaces(): List<WatchFaceConfig> {
        val raw = prefs.getString(KEY_SAVED_FACES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(WatchFaceConfig.fromJson(obj))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAllFaces(faces: List<WatchFaceConfig>) {
        val array = JSONArray()
        faces.forEach { array.put(it.toJson()) }
        prefs.edit().putString(KEY_SAVED_FACES, array.toString()).apply()
    }

    fun loadFavoritePresetIds(): Set<String> =
        prefs.getStringSet(KEY_FAVORITE_PRESETS, emptySet())?.toSet() ?: emptySet()

    fun saveFavoritePresetIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITE_PRESETS, ids).apply()
    }

    companion object {
        private const val PREFS_NAME = "aolon_gtr3_studio_prefs"
        private const val KEY_SAVED_FACES = "saved_watch_faces_v1"
        private const val KEY_FAVORITE_PRESETS = "favorite_presets_v1"
    }
}
