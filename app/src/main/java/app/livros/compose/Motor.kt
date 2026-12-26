package app.livros.compose

import kotlin.math.ln

private val PARADAS = "a o e de da do das dos que em um uma para por com no na nos nas os as qual quais como sobre me fala diz onde quando quem se ao mais".split(" ").toSet()
private val SINONIMOS = mapOf(
    "carro" to "automovel veiculo", "remedio" to "medicamento", "medico" to "doutor", "casa" to "lar residencia",
    "comida" to "alimento", "crianca" to "menino filho", "trabalho" to "emprego servico", "dinheiro" to "valor preco",
    "doenca" to "enfermidade", "comeco" to "inicio origem", "fim" to "final conclusao",
)
private val SUFIXO = Regex("(mente|coes|cao|oes|aes|ais|ando|endo|indo|ados|idos|ado|ido|ar|er|ir|es|am|em|ou|as|os|a|o|e|s)$")

fun termos(t: String) = normal(t).split(Regex("[^a-z0-9]+")).filter { it.length > 1 && it !in PARADAS }
private fun raiz(w: String) = if (w.length > 4) w.replace(SUFIXO, "") else w
fun ampliar(q: String) = q + " " + termos(q).joinToString(" ") { SINONIMOS[it] ?: "" }

data class Frase(val livro: Livro, val pagina: Int, val texto: String, val palavras: List<String>)

private fun frases(livros: List<Livro>) = livros.flatMap { l ->
    l.paginas.flatMapIndexed { i, p ->
        p.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }.flatMap { it.trim().chunked(400) }
            .map { Frase(l, i + 1, it, normal(it).split(Regex("[^a-z0-9]+")).filter(String::isNotEmpty).map(::raiz)) }
    }
}

/** Ordena frases pela raiz e raridade das palavras (BM25), sem internet. */
fun responder(pergunta: String, livros: List<Livro>): List<Frase> {
    val t = termos(pergunta).map(::raiz).distinct()
    val fr = frases(livros)
    if (t.isEmpty() || fr.isEmpty()) return emptyList()
    val media = fr.sumOf { it.palavras.size }.toDouble() / fr.size
    val idf = t.map { x -> val n = fr.count { x in it.palavras }; ln(1 + (fr.size - n + .5) / (n + .5)) }
    return fr.map { f ->
        var acertos = 0
        var pontos = 0.0
        t.forEachIndexed { k, x ->
            val c = f.palavras.count { it == x }
            if (c > 0) { acertos++; pontos += idf[k] * c * 2.2 / (c + 1.2 * (.25 + .75 * f.palavras.size / media)) }
        }
        Triple(f, acertos, pontos)
    }.filter { it.second > 0 && it.second >= (t.size + 2) / 3 }
        .sortedWith(compareByDescending<Triple<Frase, Int, Double>> { it.second }.thenByDescending { it.third })
        .take(3).map { it.first }
}

/** Resumo offline: as frases com as palavras mais repetidas. */
fun resumir(livros: List<Livro>): List<Frase> {
    val fr = frases(livros).filter { it.palavras.size >= 3 }
    val freq = fr.flatMap { it.palavras }.groupingBy { it }.eachCount()
    val melhores = fr.sortedByDescending { f -> f.palavras.sumOf { freq[it]!! }.toDouble() / f.palavras.size }.take(5).toSet()
    return fr.filter { it in melhores }
}
