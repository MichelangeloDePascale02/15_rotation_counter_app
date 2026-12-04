package it.mdp.rotation_15

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CompletedGame(
    val timestamp: Long = System.currentTimeMillis(),
    val players: List<PlayerData>
) {
    val formattedDate: String
        get() {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
}