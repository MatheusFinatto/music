// Shared with the website: compiled to JS (see core/build.gradle.kts) and exported to TypeScript.
@file:OptIn(kotlin.js.ExperimentalJsExport::class)
@file:kotlin.js.JsExport

package br.musica.marmotatuner.treino

import kotlin.math.floor
import kotlin.math.max

// Ear training: drawing the questions and checking the answers. Pure (no audio, no screen). The notes come out as PianoNote
// for the piano to play. Every call to rng() happens in the same order as in the website's former engine.ts, so a seeded
// generator gives the same questions on both sides (TreinoParidadeTest checks it).

val EXERCICIOS: Array<String> = arrayOf("intervalos", "acordes", "afinacao", "achar", "eco", "campo", "cadencias", "progressoes", "ritmo")
/** Melodic echo: how many notes the melody has (the items of "eco"). */
val TAMANHOS_ECO: Array<String> = arrayOf("3", "4", "5")
/** The harmony exercises: chords inside a major key. */
val HARMONIA: Array<String> = arrayOf("campo", "cadencias", "progressoes")
/** Tuning margin, in cents: from obvious to fine. */
val MARGENS: Array<Int> = arrayOf(50, 30, 20, 10)
/** The tuning answers: the second note is flat, in tune or sharp. */
val RESPOSTAS_AFINACAO: Array<String> = arrayOf("baixo", "afinado", "alto")
val DIRECOES: Array<String> = arrayOf("asc", "desc", "harm", "misto")

/**
 * A classic-mode setup. [itens] are the chosen items of [exercicio] only (interval, chord, degree, cadence or progression ids).
 * [direcao]: asc, desc, harm or misto. [margem]: tuning margin in cents. [tonica]: "do" (C4) or "sorteada" (drawn).
 */
class ConfigClassica(val exercicio: String, val itens: Array<String>, val direcao: String, val margem: Int, val tonica: String)

class ConfigFuncional(val tonica: String, val graus: Array<String>)

/**
 * A classic-mode question: what to play and the right answer. Optional fields: [cents] (tuning: how far the second note was
 * moved, 0 = in tune), [tonica] and [acordes] (harmony: the key and the degrees asked, without the tonic chord that sets the key),
 * [reveal] (notes to light up after answering), [dada] and [alvo] ("achar": the given note and the one to find), [intervalo]
 * (tuning: the interval played, which the person names too, besides flat, in tune or sharp).
 */
class PerguntaClassica(
    val chave: String,
    val resposta: String,
    val notas: Array<PianoNote>,
    val cents: Int? = null,
    val tonica: Int? = null,
    val acordes: Array<String>? = null,
    val reveal: Array<Int>? = null,
    val dada: Int? = null,
    val alvo: Int? = null,
    val intervalo: String? = null,
)

/** A functional-mode question: the cadence that sets the key and the note, apart or together. */
class PerguntaFuncional(
    val chave: String,
    val resposta: String,
    val tonica: Int,
    val cadencia: Array<PianoNote>,
    val nota: Array<PianoNote>,
    val tudo: Array<PianoNote>,
)

/**
 * History of one item (kept on the device): how many right answers out of how many, ever, and the last [JANELA] answers in
 * order ("1" right, "0" wrong) in [recentes]. Weak spots and reinforcement read the recent window: someone who learned an
 * item stops paying for old mistakes. Old saved data has no window; then the totals stand in.
 */
class HistoricoItem(val chave: String, val certo: Int, val total: Int, val recentes: String = "")

/** How many recent answers per item count for weak spots and reinforcement. */
const val JANELA = 20

/** The hit rate that counts now: the recent window when it has at least two answers, else the totals; null if too few. */
fun taxaAtual(x: HistoricoItem): Double? = when {
    x.recentes.length >= 2 -> x.recentes.count { it == '1' }.toDouble() / x.recentes.length
    x.total >= 2 -> x.certo.toDouble() / x.total
    else -> null
}

/** The history with one more answer for [chave]. Keeps the order; a new key goes at the end. */
fun registrar(h: Array<HistoricoItem>, chave: String, certo: Boolean): Array<HistoricoItem> {
    val i = h.indexOfFirst { it.chave == chave }
    val antes = if (i >= 0) h[i] else HistoricoItem(chave, 0, 0)
    val novo = HistoricoItem(chave, antes.certo + (if (certo) 1 else 0), antes.total + 1, (antes.recentes + (if (certo) "1" else "0")).takeLast(JANELA))
    return if (i >= 0) h.copyOf().also { it[i] = novo } else h + novo
}

/**
 * How often an item should come up: one not seen enough weighs 2 (to get to know it), and from then on 1 (always right) to 5
 * (always wrong). Training goes back to what the person misses, without forgetting the rest.
 */
fun peso(h: Array<HistoricoItem>, chave: String): Double = pesoDe(h.firstOrNull { it.chave == chave })

private fun pesoDe(x: HistoricoItem?): Double {
    val taxa = x?.let(::taxaAtual) ?: return 2.0
    return 1 + 4 * (1 - taxa)
}

/** Draws from the list; with a history, the items with more mistakes come up more. */
private fun <T> sortearComPeso(lista: List<T>, chave: (T) -> String, h: Array<HistoricoItem>?, rng: Rng): T {
    if (h == null) return sortear(lista, rng)
    val porChave = h.associateBy { it.chave }
    val pesos = lista.map { pesoDe(porChave[chave(it)]) }
    var r = rng() * pesos.sum()
    for (i in lista.indices) {
        r -= pesos[i]
        if (r < 0) return lista[i]
    }
    return lista.last()
}

internal fun inteiro(rng: Rng, min: Int, max: Int): Int = min + floor(rng() * (max - min + 1)).toInt()
internal fun <T> sortear(lista: List<T>, rng: Rng): T = lista[floor(rng() * lista.size).toInt()]

/** Only the chosen items that exist; if none is left, all of them (the screen won't let it go empty, but saved data may be old). */
private fun <T> piscina(todos: Array<T>, escolhidos: Array<String>, id: (T) -> String): List<T> {
    val ok = todos.filter { id(it) in escolhidos }
    return ok.ifEmpty { todos.toList() }
}

/**
 * Tuning: the interval plays with the second note flat, in tune or sharp (a third each, on average), in equal temperament. The
 * person names both: which interval it is ([PerguntaClassica.intervalo]) and how the second note sounds ([PerguntaClassica.resposta]).
 */
fun perguntaAfinacao(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>? = null): PerguntaClassica {
    // The key is the interval (not the margin): Pontos fracos then says which interval goes out of tune, and reinforcement weighs it.
    val i = sortearComPeso(piscina(INTERVALOS, cfg.itens) { it.id }, { "afinacao:${it.id}" }, historico, rng)
    val direcao = if (cfg.direcao == "misto") sortear(listOf("asc", "desc", "harm"), rng) else cfg.direcao
    val base = inteiro(rng, 48, 64)
    val a = if (direcao == "desc") base + i.semitons else base
    val b = if (direcao == "desc") base else base + i.semitons
    val cents = sortear(listOf(-cfg.margem, 0, cfg.margem), rng)
    val resposta = if (cents < 0) "baixo" else if (cents > 0) "alto" else "afinado"
    val notas = if (direcao == "harm") {
        arrayOf(PianoNote(a, 0.0, 2.2), PianoNote(b, 0.0, 2.2, cents.toDouble()))
    } else {
        arrayOf(PianoNote(a, 0.0, 1.0), PianoNote(b, 1.1, 1.4, cents.toDouble()))
    }
    return PerguntaClassica("afinacao:${i.id}", resposta, notas, cents = cents, intervalo = i.id)
}

private val NOMES_SUSTENIDO = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
private val NOMES_BEMOL = arrayOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
private val TONS_COM_BEMOL = setOf(1, 3, 5, 8, 10)

/** Name of the tonic as a letter: flats in the keys that use flats (Db, Eb, F, Ab, Bb), sharps in the others. */
fun nomeTom(tonica: Int): String {
    val pc = mod(tonica, 12)
    return (if (pc in TONS_COM_BEMOL) NOMES_BEMOL else NOMES_SUSTENIDO)[pc]
}

/** Chord symbol of a field degree in the key: I in C is C, vi is Am, viio is Bdim. */
fun nomeAcorde(tonica: Int, grau: String): String {
    val c = CAMPO.first { it.id == grau }
    val pc = mod(tonica + c.raiz, 12)
    val letra = (if (mod(tonica, 12) in TONS_COM_BEMOL) NOMES_BEMOL else NOMES_SUSTENIDO)[pc]
    return letra + when (grau) {
        "ii", "iii", "vi" -> "m"
        "viio" -> "dim"
        else -> ""
    }
}

/** A field chord: bass an octave below the root and the triad above. */
private fun acorde(tonica: Int, grau: String, at: Double, dur: Double): List<PianoNote> {
    val c = CAMPO.first { it.id == grau }
    return listOf(PianoNote(tonica + c.raiz - 12, at, dur)) + c.semitons.map { PianoNote(tonica + it, at, dur) }
}

/** Harmony: the tonic sets the key, then come one chord (field degrees), two (cadences) or four (progressions). */
fun perguntaHarmonia(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>?): PerguntaClassica {
    val tonica = if (cfg.tonica == "do") 60 else inteiro(rng, 55, 62)
    when (cfg.exercicio) {
        "campo" -> {
            val g = sortearComPeso(piscina(CAMPO, cfg.itens) { it.id }, { "campo:${it.id}" }, historico, rng)
            val notas = cadencia(tonica).toList() + acorde(tonica, g.id, INICIO_DA_NOTA, 2.0)
            return PerguntaClassica(
                "campo:${g.id}", g.id, notas.toTypedArray(),
                tonica = tonica, acordes = arrayOf(g.id), reveal = g.semitons.map { tonica + it }.toTypedArray(),
            )
        }
        "cadencias" -> {
            val c = sortearComPeso(piscina(CADENCIAS, cfg.itens) { it.id }, { "cadencias:${it.id}" }, historico, rng)
            val par = sortear(c.variantes.toList(), rng)
            val notas = acorde(tonica, "I", 0.0, 1.0) + acorde(tonica, par[0], 1.2, 1.0) + acorde(tonica, par[1], 2.4, 1.8)
            return PerguntaClassica("cadencias:${c.id}", c.id, notas.toTypedArray(), tonica = tonica, acordes = par.copyOf())
        }
    }
    val p = sortearComPeso(piscina(PROGRESSOES, cfg.itens) { it.id }, { "progressoes:${it.id}" }, historico, rng)
    val ultimo = p.acordes.size - 1
    val notas = acorde(tonica, "I", 0.0, 1.0) +
        p.acordes.withIndex().flatMap { (k, g) -> acorde(tonica, g, 1.6 + k * 1.1, if (k == ultimo) 1.8 else 1.0) }
    return PerguntaClassica("progressoes:${p.id}", p.id, notas.toTypedArray(), tonica = tonica, acordes = p.acordes.copyOf())
}

/** To compare: the notes as they were and then the same notes in tune, a pause later. */
fun compararAfinacao(notas: Array<PianoNote>): Array<PianoNote> {
    val fim = notas.maxOf { it.at + it.dur }
    return notas + notas.map { it.copy(cents = 0.0, at = it.at + fim + 0.6) }
}

/** Find it on the keyboard: two notes in a row; the first is marked and the person looks for the second by ear. */
fun perguntaAchar(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>?): PerguntaClassica {
    val i = sortearComPeso(piscina(INTERVALOS, cfg.itens) { it.id }, { "achar:${it.id}" }, historico, rng)
    // The notes sound one after the other here (together, the second can't be found); "misto" draws between up and down.
    val direcao = when (cfg.direcao) {
        "desc" -> "desc"
        "misto" -> sortear(listOf("asc", "desc"), rng)
        else -> "asc"
    }
    val base = if (direcao == "desc") inteiro(rng, 60, 72) else inteiro(rng, 48, 64)
    val alvo = if (direcao == "desc") base - i.semitons else base + i.semitons
    val notas = arrayOf(PianoNote(base, 0.0, 1.0), PianoNote(alvo, 1.1, 1.4))
    return PerguntaClassica("achar:${i.id}", i.id, notas, dada = base, alvo = alvo)
}

/** C major, as pitch classes: the echo melodies walk on it. */
private val DO_MAIOR = intArrayOf(0, 2, 4, 5, 7, 9, 11)

/**
 * Melodic echo: a short melody in C major (3 to 5 notes, steps of one to three scale degrees up or down, no repeated note) plays;
 * the first note is marked and the person plays the rest on the instrument, in order. [PerguntaClassica.resposta] is the melody
 * as MIDI numbers joined by "-"; [reveal] the whole melody; [dada] the first note.
 */
fun perguntaEco(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>?): PerguntaClassica {
    val n = sortearComPeso(piscina(TAMANHOS_ECO.toList().toTypedArray(), cfg.itens) { it }, { "eco:$it" }, historico, rng).toInt()
    // Scale degrees counted from C4 = 0 (C4 D4 E4 … C5 = 7); the melody stays between G3 (-3) and E5 (9).
    val grau = { g: Int -> 60 + 12 * floor(g / 7.0).toInt() + DO_MAIOR[((g % 7) + 7) % 7] }
    var g = inteiro(rng, 0, 6)
    val graus = mutableListOf(g)
    while (graus.size < n) {
        val passo = sortear(listOf(-3, -2, -1, 1, 2, 3, -1, 1), rng) // the small steps twice as likely
        val prox = (g + passo).let { if (it < -3 || it > 9) g - passo else it }
        g = prox
        graus += g
    }
    val midis = graus.map(grau)
    val notas = midis.mapIndexed { k, m -> PianoNote(m, k * 0.6, 0.55) }.toTypedArray()
    return PerguntaClassica("eco:$n", midis.joinToString("-"), notas, reveal = midis.toTypedArray(), dada = midis[0])
}

/**
 * A one-bar rhythm in 4/4 for the rhythmic dictation: where each note starts, in eighths (0 to 7). A note lasts until the next
 * one (or the end of the bar). Patterns that would sound alike on a decaying piano (a long note vs. a note and a rest) are left out.
 */
class PadraoRitmo(val id: String, val inicios: Array<Int>)

val RITMOS: Array<PadraoRitmo> = arrayOf(
    PadraoRitmo("s4", arrayOf(0, 2, 4, 6)),
    PadraoRitmo("c3", arrayOf(0, 2, 4, 5, 6)),
    PadraoRitmo("c1", arrayOf(0, 1, 2, 4, 6)),
    PadraoRitmo("c4", arrayOf(0, 2, 4, 6, 7)),
    PadraoRitmo("m", arrayOf(0, 4, 6)),
    PadraoRitmo("c24", arrayOf(0, 2, 3, 4, 6, 7)),
    PadraoRitmo("pont", arrayOf(0, 3, 4, 6)),
    PadraoRitmo("sinc", arrayOf(0, 1, 3, 4, 6)),
    PadraoRitmo("c8", arrayOf(0, 1, 2, 3, 4, 5, 6, 7)),
)

/** The eighth note of the dictation, in seconds (90 bpm). */
const val COLCHEIA_RITMO_S = 1.0 / 3

/**
 * Rhythmic dictation: a bar of four clicks counts in (high, soft), then the rhythm plays on one note. The answer is the
 * pattern id; [reveal] is unused (the screen draws the pattern from [RITMOS]).
 */
fun perguntaRitmo(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>?): PerguntaClassica {
    val p = sortearComPeso(piscina(RITMOS, cfg.itens) { it.id }, { "ritmo:${it.id}" }, historico, rng)
    val c = COLCHEIA_RITMO_S
    val contagem = (0 until 4).map { PianoNote(84, it * 2 * c, 0.12) }
    val inicio = 8 * c
    val notas = p.inicios.mapIndexed { k, e ->
        val fim = p.inicios.getOrElse(k + 1) { 8 }
        PianoNote(72, inicio + e * c, (fim - e) * c * 0.9)
    }
    return PerguntaClassica("ritmo:${p.id}", p.id, (contagem + notas).toTypedArray())
}

fun perguntaClassica(cfg: ConfigClassica, rng: Rng, historico: Array<HistoricoItem>?): PerguntaClassica {
    if (cfg.exercicio == "ritmo") return perguntaRitmo(cfg, rng, historico)
    if (cfg.exercicio == "eco") return perguntaEco(cfg, rng, historico)
    if (cfg.exercicio == "afinacao") return perguntaAfinacao(cfg, rng, historico)
    if (cfg.exercicio == "achar") return perguntaAchar(cfg, rng, historico)
    if (cfg.exercicio in HARMONIA) return perguntaHarmonia(cfg, rng, historico)
    if (cfg.exercicio == "acordes") {
        val a = sortearComPeso(piscina(ACORDES, cfg.itens) { it.id }, { "acordes:${it.id}" }, historico, rng)
        val raiz = inteiro(rng, 48, 64)
        return PerguntaClassica("acordes:${a.id}", a.id, a.semitons.map { PianoNote(raiz + it, 0.0, 2.2) }.toTypedArray())
    }
    val i = sortearComPeso(piscina(INTERVALOS, cfg.itens) { it.id }, { "intervalos:${it.id}" }, historico, rng)
    val direcao = if (cfg.direcao == "misto") sortear(listOf("asc", "desc", "harm"), rng) else cfg.direcao
    val base = inteiro(rng, 48, 64)
    val a = if (direcao == "desc") base + i.semitons else base
    val b = if (direcao == "desc") base else base + i.semitons
    val notas = if (direcao == "harm") {
        arrayOf(PianoNote(a, 0.0, 2.2), PianoNote(b, 0.0, 2.2))
    } else {
        arrayOf(PianoNote(a, 0.0, 1.0), PianoNote(b, 1.1, 1.4))
    }
    return PerguntaClassica("intervalos:${i.id}", i.id, notas)
}

/** Seconds between the chords of the cadence that sets the key. */
const val PASSO_DA_CADENCIA = 0.95

/** I-IV-V-I cadence with the bass an octave below each chord's root; [PASSO_DA_CADENCIA] s per chord. */
fun cadencia(tonica: Int): Array<PianoNote> =
    CADENCIA.withIndex().flatMap { (k, c) ->
        val at = k * PASSO_DA_CADENCIA
        listOf(PianoNote(tonica + c.grau - 12, at, 0.85)) + c.semitons.map { PianoNote(tonica + it, at, 0.85) }
    }.toTypedArray()

/** One chord of the cadence, to show while it plays: its field degree ("IV") and when it starts, in seconds. */
class PassoDaCadencia(val grau: String, val at: Double)

/** The cadence as degrees and start times, in the order it plays. The question's chord or note comes at [INICIO_DA_NOTA]. */
fun passosDaCadencia(): Array<PassoDaCadencia> =
    CADENCIA.withIndex().map { (k, c) -> PassoDaCadencia(CAMPO.first { it.raiz == c.grau }.id, k * PASSO_DA_CADENCIA) }.toTypedArray()

/** When the question's chord (field degrees) or note (functional) starts, after the cadence. */
const val INICIO_DA_NOTA = 4.5

fun perguntaFuncional(cfg: ConfigFuncional, rng: Rng, historico: Array<HistoricoItem>?): PerguntaFuncional {
    val g = sortearComPeso(piscina(GRAUS, cfg.graus) { it.id }, { "graus:${it.id}" }, historico, rng)
    val tonica = if (cfg.tonica == "do") 60 else inteiro(rng, 55, 62)
    val midi = tonica + g.semitons + (if (rng() < 0.5) 12 else 0)
    val cad = cadencia(tonica)
    return PerguntaFuncional(
        "graus:${g.id}", g.id, tonica, cad,
        arrayOf(PianoNote(midi, 0.0, 1.8)),
        cad + PianoNote(midi, INICIO_DA_NOTA, 1.8),
    )
}

/** Session score. */
class Placar(val acertos: Int, val total: Int, val sequencia: Int, val melhor: Int)

val PLACAR_ZERO: Placar = Placar(0, 0, 0, 0)

fun somar(p: Placar, certo: Boolean): Placar {
    val sequencia = if (certo) p.sequencia + 1 else 0
    return Placar(p.acertos + (if (certo) 1 else 0), p.total + 1, sequencia, max(p.melhor, sequencia))
}

/** Note name as letter and octave, like the rest of the site: 60 = C4 (middle C), 61 = C#4. */
fun nomeNota(midi: Int): String = NOMES_SUSTENIDO[mod(midi, 12)] + (floor(midi / 12.0).toInt() - 1)

/**
 * First and last key of the on-screen keyboard: from the C of the lowest note, two octaves (more only if the notes don't fit).
 * Returns [lo, hi].
 */
fun faixaDoTeclado(janela: Array<Int>): Array<Int> {
    val lo = floor(janela.min() / 12.0).toInt() * 12
    return arrayOf(lo, max(lo + 23, floor(janela.max() / 12.0).toInt() * 12 + 11))
}
