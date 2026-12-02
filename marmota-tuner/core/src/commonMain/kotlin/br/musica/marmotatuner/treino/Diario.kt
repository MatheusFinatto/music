@file:OptIn(kotlin.js.ExperimentalJsExport::class)
@file:kotlin.js.JsExport

package br.musica.marmotatuner.treino

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

// The practice log: one entry per day and section (metronomo, ouvido, voz) with answers, right answers and seconds practiced. It
// feeds the "Hoje" card (today, the last 7 days and the streak of days in a row) and the statistics. Kept on the device; the
// website and the apps share it. The metronome has no answers: only the time it played.
// Dates are local calendar days as "YYYY-MM-DD" (the caller knows the time zone).

/** One day of one section. */
class Dia(val data: String, val secao: String, val respostas: Int, val acertos: Int, val segundos: Double)

/** The sections of the log, in the order the statistics show them. */
val SECOES_DO_DIARIO: Array<String> = arrayOf("metronomo", "ouvido", "voz")

/** How many days the log keeps. */
const val DIAS_GUARDADOS = 120

/** Seconds above this for one answer count as this (the person left the screen open). */
const val TETO_RESPOSTA_S = 90.0

/** The log with one more answer (or one voice attempt) of [secao] on [data]. Drops days older than [DIAS_GUARDADOS]. */
fun registrarDia(dias: Array<Dia>, data: String, secao: String, certo: Boolean, segundos: Double): Array<Dia> {
    val s = segundos.coerceIn(0.0, TETO_RESPOSTA_S)
    val i = dias.indexOfFirst { it.data == data && it.secao == secao }
    val antes = if (i >= 0) dias[i] else Dia(data, secao, 0, 0, 0.0)
    val novo = Dia(data, secao, antes.respostas + 1, antes.acertos + (if (certo) 1 else 0), antes.segundos + s)
    val junto = if (i >= 0) dias.copyOf().also { it[i] = novo } else dias + novo
    val limite = numeroDoDia(data) - DIAS_GUARDADOS
    return junto.filter { numeroDoDia(it.data) > limite }.toTypedArray()
}

/**
 * The log with [segundos] more of [secao] on [data], without answers and without a ceiling (the metronome: left playing, it is
 * heard, unlike a silent question left open). Drops days older than [DIAS_GUARDADOS].
 */
fun registrarTempo(dias: Array<Dia>, data: String, secao: String, segundos: Double): Array<Dia> {
    val s = if (segundos.isFinite()) segundos.coerceAtLeast(0.0) else 0.0
    if (s == 0.0) return dias
    val i = dias.indexOfFirst { it.data == data && it.secao == secao }
    val antes = if (i >= 0) dias[i] else Dia(data, secao, 0, 0, 0.0)
    val novo = Dia(data, secao, antes.respostas, antes.acertos, antes.segundos + s)
    val junto = if (i >= 0) dias.copyOf().also { it[i] = novo } else dias + novo
    val limite = numeroDoDia(data) - DIAS_GUARDADOS
    return junto.filter { numeroDoDia(it.data) > limite }.toTypedArray()
}

/** Without answers, a day counts as practice from this many seconds on (starting the metronome to check a tempo is not). */
const val MINIMO_SEM_RESPOSTAS_S = 60.0

/** Whether a log entry counts as a day of practice. */
fun contaComoTreino(d: Dia): Boolean = d.respostas > 0 || d.segundos >= MINIMO_SEM_RESPOSTAS_S

/** What the "Hoje" card shows for [secao]: today, the minutes of the last 7 days (oldest first, today last) and the streak. */
class ResumoDiario(val respostasHoje: Int, val acertosHoje: Int, val minutosHoje: Int, val semana: IntArray, val sequencia: Int)

fun resumoDiario(dias: Array<Dia>, hoje: String, secao: String): ResumoDiario {
    val meus = dias.filter { it.secao == secao }.associateBy { numeroDoDia(it.data) }
    val n = numeroDoDia(hoje)
    val d = meus[n]
    val minutos = { x: Dia? -> if (x == null) 0 else (x.segundos / 60).roundToInt().coerceAtLeast(if (x.respostas > 0) 1 else 0) }
    val semana = IntArray(7) { k -> minutos(meus[n - 6 + k]) }
    // Days in a row with practice, ending today (or yesterday: today may not have started yet).
    var k = if (d != null) n else n - 1
    var seq = 0
    while (meus[k] != null) { seq++; k-- }
    return ResumoDiario(d?.respostas ?: 0, d?.acertos ?: 0, minutos(d), semana, seq)
}

/** Days since 1970-01-01 for a "YYYY-MM-DD" date (proleptic Gregorian); a malformed date gives 0. */
fun numeroDoDia(data: String): Int {
    val p = data.split("-")
    val y0 = p.getOrNull(0)?.toIntOrNull() ?: return 0
    val m = p.getOrNull(1)?.toIntOrNull() ?: return 0
    val d = p.getOrNull(2)?.toIntOrNull() ?: return 0
    // Howard Hinnant's days_from_civil.
    val y = if (m <= 2) y0 - 1 else y0
    val era = floor(y / 400.0).toInt()
    val yoe = y - era * 400
    val mp = (m + 9) % 12
    val doy = (153 * mp + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

/**
 * The statistics screen for one section ([secao]) or all of them ([secao] empty): totals of every kept day ([DIAS_GUARDADOS]),
 * the current and best streak, the answers and right answers (none for the metronome), and a grid of weeks for the calendar.
 * [grade] holds the minutes of each day from [inicioGrade] (a Monday, as a day number) up to today; the calendar draws it in
 * columns of 7 (Monday at the top), today being the last cell.
 */
class Estatisticas(
    val minutos: Int,
    val diasPraticados: Int,
    val sequencia: Int,
    val melhorSequencia: Int,
    val respostas: Int,
    val acertos: Int,
    val inicioGrade: Int,
    val grade: IntArray,
)

/** Weeks in the calendar: 17 weeks fit in the [DIAS_GUARDADOS] days kept. */
const val SEMANAS_DA_GRADE = 17

/** Day of the week of a day number, Monday = 0 (1970-01-01 was a Thursday). */
fun diaDaSemana(n: Int): Int = ((n + 3) % 7 + 7) % 7

fun estatisticas(dias: Array<Dia>, hoje: String, secao: String): Estatisticas {
    val n = numeroDoDia(hoje)
    val limite = n - DIAS_GUARDADOS
    val validos = dias.filter { numeroDoDia(it.data) in (limite + 1)..n && (secao.isEmpty() || it.secao == secao) && contaComoTreino(it) }
    val porDia = validos.groupBy { numeroDoDia(it.data) }.mapValues { (_, l) -> l.sumOf { it.segundos } }
    val minutosDe = { s: Double -> (s / 60).roundToInt() }
    // Streaks: days in a row with practice. The current one may end yesterday (today may not have started yet).
    var k = if (porDia.containsKey(n)) n else n - 1
    var seq = 0
    while (porDia.containsKey(k)) { seq++; k-- }
    var melhor = 0
    var corrida = 0
    for (d in (limite + 1)..n) { if (porDia.containsKey(d)) { corrida++; melhor = max(melhor, corrida) } else corrida = 0 }
    val inicio = n - diaDaSemana(n) - (SEMANAS_DA_GRADE - 1) * 7
    val grade = IntArray(n - inicio + 1) { i -> porDia[inicio + i]?.let { s -> minutosDe(s).coerceAtLeast(1) } ?: 0 }
    return Estatisticas(
        minutosDe(porDia.values.sum()).coerceAtLeast(if (porDia.isNotEmpty()) 1 else 0), porDia.size, seq, melhor,
        validos.sumOf { it.respostas }, validos.sumOf { it.acertos }, inicio, grade,
    )
}
