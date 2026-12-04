package it.mdp.rotation_15

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.edit

class HistoryManager(context: Context) {
    private val prefs = context.getSharedPreferences("history_prefs", Context.MODE_PRIVATE)

    fun saveGame(players: List<PlayerData>) {
        val history = getHistoryArray()

        val gameObj = JSONObject().apply {
            put("timestamp", System.currentTimeMillis())
            val playersArr = JSONArray()
            players.forEach { p ->
                playersArr.put(JSONObject().apply {
                    put("name", p.name)
                    put("score", p.score)
                })
            }
            put("players", playersArr)
        }

        val newHistory = JSONArray().put(gameObj)
        for (i in 0 until history.length()) {
            newHistory.put(history.get(i))
        }

        prefs.edit { putString("raw_history", newHistory.toString()) }
    }

    fun getHistory(): List<CompletedGame> {
        val array = getHistoryArray()
        val list = mutableListOf<CompletedGame>()

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val timestamp = obj.getLong("timestamp")
            val playersArr = obj.getJSONArray("players")
            val players = mutableListOf<PlayerData>()

            for (j in 0 until playersArr.length()) {
                val p = playersArr.getJSONObject(j)
                players.add(PlayerData(p.getString("name"), p.getInt("score")))
            }
            list.add(CompletedGame(timestamp, players))
        }
        return list
    }

    private fun getHistoryArray(): JSONArray {
        val raw = prefs.getString("raw_history", null) ?: return JSONArray()
        return JSONArray(raw)
    }

    fun clearHistory() {
        prefs.edit { remove("raw_history") }
    }
}