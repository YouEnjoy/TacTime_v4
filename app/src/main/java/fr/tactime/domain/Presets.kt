package fr.tactime.domain

/** Préréglage de minuteur personnalisé (dialogue « Nouveau préréglage »). */
data class TimerPreset(val name: String, val minutes: Int) {
    companion object {
        const val MIN_MINUTES = 1
        const val MAX_MINUTES = 1140
        const val MAX_NAME = 20

        /** Retourne un message d'erreur ou null si valide. */
        fun validate(name: String, minutesText: String, existing: List<TimerPreset>): String? {
            if (name.isBlank()) return "Donnez un nom au préréglage."
            if (name.trim().length > MAX_NAME) return "Nom trop long ($MAX_NAME caractères max)."
            val m = minutesText.trim().toIntOrNull() ?: return "Saisissez un nombre de minutes."
            if (m < MIN_MINUTES || m > MAX_MINUTES) return "Minutes : $MIN_MINUTES à $MAX_MINUTES."
            if (existing.any { it.name.equals(name.trim(), ignoreCase = true) }) return "Ce nom existe déjà."
            return null
        }

        fun encode(list: List<TimerPreset>): String =
            list.joinToString("\n") { "${it.minutes}\t${it.name.replace("\n", " ").replace("\t", " ")}" }

        fun decode(text: String?): List<TimerPreset> {
            if (text.isNullOrBlank()) return emptyList()
            return text.split('\n').mapNotNull { line ->
                val i = line.indexOf('\t')
                if (i <= 0) return@mapNotNull null
                val m = line.substring(0, i).toIntOrNull() ?: return@mapNotNull null
                TimerPreset(line.substring(i + 1), m)
            }
        }
    }
}
