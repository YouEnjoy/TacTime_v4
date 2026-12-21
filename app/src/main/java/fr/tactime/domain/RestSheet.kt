package fr.tactime.domain

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

data class RestItem(val name: String, val seconds: Int)

/** Lecture de l'onglet « Repos » d'un classeur Google Sheets exporté en .xlsx. */
object RestSheet {
    private val restHeader = Regex("repos|récup|recup|\\brest\\b", RegexOption.IGNORE_CASE)
    private val nameHeader = Regex("exercice|mouvement|bloc|exo|nom|type", RegexOption.IGNORE_CASE)

    fun parse(xlsx: ByteArray, tab: String = "Repos"): List<RestItem> = items(rows(xlsx, tab))

    fun items(rows: List<List<String>>): List<RestItem> {
        // Ligne d'en-tête : au moins deux cellules, dont une parle de repos.
        val h = rows.indexOfFirst { r -> r.count { it.isNotBlank() } >= 2 && r.any { restHeader.containsMatchIn(it) } }
        require(h >= 0) { "Colonne « Repos » introuvable dans l'onglet." }
        val head = rows[h]
        val rest = head.indexOfFirst { restHeader.containsMatchIn(it) }
        val named = head.indices.firstOrNull { it != rest && nameHeader.containsMatchIn(head[it]) }
            ?: head.indices.first { it != rest && head[it].isNotBlank() }
        val minutes = Regex("\\bmin", RegexOption.IGNORE_CASE).containsMatchIn(head[rest])
        return rows.drop(h + 1).mapNotNull { r ->
            val name = r.getOrNull(named)?.trim().orEmpty()
            val sec = seconds(r.getOrNull(rest).orEmpty(), minutes)
            if (name.isEmpty() || sec == null) null else RestItem(name, sec)
        }
    }

    /** « 90 », « 90 s », « 2 min 30 », « 1:30 », « 2'30 », « 2-3 min » (borne basse). */
    fun seconds(raw: String, headerInMinutes: Boolean = false): Int? {
        val t = raw.trim().lowercase().replace(',', '.')
        if (t.isEmpty()) return null
        val clock = Regex("^(\\d+)\\s*(?::|'|’|min|mn|m)\\s*(\\d{1,2})").find(t)
        val result = if (clock != null) {
            clock.groupValues[1].toInt() * 60 + clock.groupValues[2].toInt()
        } else {
            val m = Regex("^(\\d+(?:\\.\\d+)?)\\s*(?:(?:-|–|à)\\s*\\d+(?:\\.\\d+)?)?\\s*(.*)$").find(t) ?: return null
            val n = m.groupValues[1].toDouble()
            val unit = m.groupValues[2]
            when {
                unit.startsWith("m") || unit.startsWith("'") -> n * 60
                unit.startsWith("s") || unit.startsWith("\"") -> n
                headerInMinutes -> n * 60
                // Cellule au format horaire : fraction de jour (1:30 saisi = 1 h 30 pour le tableur).
                n < 1 -> (n * 86400).let { if (it >= 3600) it / 60 else it }
                n <= 10 -> n * 60
                else -> n
            }.let { Math.round(it.toDouble()).toInt() }
        }
        return result.takeIf { it in 1..3600 }
    }

    private fun rows(xlsx: ByteArray, tab: String): List<List<String>> {
        val files = HashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(xlsx)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name.endsWith(".xml") || e.name.endsWith(".rels")) files[e.name] = z.readBytes()
            }
        }
        require("xl/workbook.xml" in files) { "Fichier illisible : vérifie que le partage « Tous les utilisateurs disposant du lien » est actif." }
        fun tags(path: String, tag: String): List<Element> {
            val bytes = files[path] ?: return emptyList()
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            val l = doc.getElementsByTagName(tag)
            return List(l.length) { l.item(it) as Element }
        }
        fun Element.all(tag: String) = getElementsByTagName(tag).let { l -> List(l.length) { l.item(it) as Element } }
        val sheet = tags("xl/workbook.xml", "sheet").firstOrNull { it.getAttribute("name").trim().equals(tab, true) }
        requireNotNull(sheet) { "Onglet « $tab » introuvable dans le Google Sheet." }
        val target = tags("xl/_rels/workbook.xml.rels", "Relationship")
            .first { it.getAttribute("Id") == sheet.getAttribute("r:id") }.getAttribute("Target").removePrefix("/").removePrefix("xl/")
        val shared = tags("xl/sharedStrings.xml", "si").map { si -> si.all("t").joinToString("") { it.textContent } }
        return tags("xl/$target", "row").map { row ->
            val cells = sortedMapOf<Int, String>()
            row.all("c").forEach { c ->
                val col = c.getAttribute("r").takeWhile { it.isLetter() }.fold(0) { a, ch -> a * 26 + (ch - 'A' + 1) } - 1
                val v = c.all("v").firstOrNull()?.textContent
                cells[col] = when (c.getAttribute("t")) {
                    "s" -> v?.toIntOrNull()?.let { shared.getOrNull(it) }.orEmpty()
                    "inlineStr" -> c.all("t").joinToString("") { it.textContent }
                    else -> v.orEmpty()
                }
            }
            List((cells.keys.maxOrNull() ?: -1) + 1) { cells[it].orEmpty() }
        }
    }
}
