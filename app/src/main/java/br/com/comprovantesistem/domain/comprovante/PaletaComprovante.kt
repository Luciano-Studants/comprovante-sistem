package br.com.comprovantesistem.domain.comprovante

/** Cor de fundo suave (pastel) do comprovante e a cor de destaque combinada com ela. Valores ARGB. */
data class CorComprovante(val id: String, val nome: String, val fundo: Int, val destaque: Int)

object PaletaComprovante {
    val CORES = listOf(
        CorComprovante("branco", "Branco", 0xFFFFFFFF.toInt(), 0xFF1E2433.toInt()),
        CorComprovante("azul", "Azul suave", 0xFFEAF0FF.toInt(), 0xFF2448C9.toInt()),
        CorComprovante("rosa", "Rosa suave", 0xFFFDE8EF.toInt(), 0xFFB8325F.toInt()),
        CorComprovante("verde", "Verde suave", 0xFFE6F5EC.toInt(), 0xFF1F7A47.toInt()),
        CorComprovante("lilas", "Lilás suave", 0xFFF0EAFB.toInt(), 0xFF6240B5.toInt()),
        CorComprovante("pessego", "Pêssego", 0xFFFFEDE0.toInt(), 0xFFA34F12.toInt()),
        CorComprovante("amarelo", "Amarelo suave", 0xFFFFF7DB.toInt(), 0xFF8A6A00.toInt()),
        CorComprovante("cinza", "Cinza claro", 0xFFF1F3F6.toInt(), 0xFF3E4756.toInt()),
    )

    val PADRAO = CORES.first()

    fun porId(id: String?): CorComprovante = CORES.firstOrNull { it.id == id } ?: PADRAO

    private fun luminancia(argb: Int): Double {
        fun canal(v: Int): Double {
            val c = v / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * canal((argb shr 16) and 0xFF) + 0.7152 * canal((argb shr 8) and 0xFF) + 0.0722 * canal(argb and 0xFF)
    }

    /** Razão de contraste entre duas cores (1 a 21). */
    fun contraste(a: Int, b: Int): Double {
        val la = luminancia(a); val lb = luminancia(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }
}
