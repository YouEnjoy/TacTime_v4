package fr.tactime.data

import fr.tactime.domain.LapCodec
import fr.tactime.domain.TimeFormat
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryRepository(private val dao: HistoryDao) {
    fun observeAll(): Flow<List<HistoryEntity>> = dao.observeAll()
    fun observe(id: Long): Flow<HistoryEntity?> = dao.observeById(id)
    suspend fun add(e: HistoryEntity): Long = dao.insert(e)
    suspend fun delete(id: Long) = dao.deleteById(id)
    suspend fun delete(ids: List<Long>) { ids.chunked(500).forEach { dao.deleteByIds(it) } }
}

/** Export CSV (UTF-8 avec BOM pour Excel). Une ligne par séance ; les tours sont listés dans la dernière colonne. */
object CsvExporter {
    private fun esc(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

    fun build(entries: List<HistoryEntity>): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE)
        val time = SimpleDateFormat("HH:mm:ss", Locale.FRANCE)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,type,titre,date,heure,duree_ms,duree,parametres,resultat,tours (n | temps du tour ms | cumul ms)\r\n")
        for (e in entries) {
            val d = Date(e.startedAt)
            val laps = LapCodec.decode(e.laps).joinToString(" ; ") { "${it.number}|${it.lapMs}|${it.totalMs}" }
            sb.append(e.id).append(',')
                .append(esc(ActivityType.label(e.type))).append(',')
                .append(esc(e.title)).append(',')
                .append(date.format(d)).append(',')
                .append(time.format(d)).append(',')
                .append(e.durationMs).append(',')
                .append(TimeFormat.hms(e.durationMs)).append(',')
                .append(esc(e.params)).append(',')
                .append(esc(e.result)).append(',')
                .append(esc(laps)).append("\r\n")
        }
        return sb.toString()
    }
}
