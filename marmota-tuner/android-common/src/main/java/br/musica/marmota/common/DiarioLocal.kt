package br.musica.marmota.common

import android.content.Context
import android.content.SharedPreferences
import br.musica.marmotatuner.treino.Dia
import br.musica.marmotatuner.treino.SECOES_DO_DIARIO
import br.musica.marmotatuner.treino.registrarTempo
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * This device's practice log ("musica:treino-diario", the website's src/core/treino/diario.ts): read and written the same way by
 * both apps. The Trainer writes ear and voice answers; the Tuner writes the time the metronome played. Writes go through
 * [Conta.gravarLocal], so the log syncs (per device) when signed in.
 */
object DiarioLocal {
    private const val CHAVE = "treino-diario"
    private val DATA = Regex("""\d{4}-\d{2}-\d{2}""")

    fun ler(prefs: SharedPreferences): Array<Dia> {
        val a = runCatching { JSONObject(prefs.getString("musica:$CHAVE", null) ?: return emptyArray()).optJSONArray("dias") }.getOrNull()
            ?: return emptyArray()
        return (0 until a.length()).mapNotNull { i ->
            val x = a.optJSONObject(i) ?: return@mapNotNull null
            val data = x.optString("data"); val secao = x.optString("secao")
            if (!DATA.matches(data) || secao !in SECOES_DO_DIARIO) return@mapNotNull null
            Dia(data, secao, x.optInt("respostas").coerceAtLeast(0), x.optInt("acertos").coerceAtLeast(0),
                x.optDouble("segundos", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0)
        }.toTypedArray()
    }

    fun gravar(prefs: SharedPreferences, dias: Array<Dia>) {
        val a = JSONArray()
        dias.forEach { a.put(JSONObject().put("data", it.data).put("secao", it.secao).put("respostas", it.respostas).put("acertos", it.acertos).put("segundos", it.segundos)) }
        Conta.gravarLocal(prefs, CHAVE, JSONObject().put("version", 1).put("dias", a).toString())
    }

    /** [segundos] more of [secao] today, without answers and without a ceiling (the metronome). */
    fun anotarTempo(ctx: Context, secao: String, segundos: Double) {
        if (segundos <= 0) return
        val prefs = Conta.prefs(ctx)
        gravar(prefs, registrarTempo(ler(prefs), hoje(), secao, segundos))
    }

    /** Today in the local calendar, "YYYY-MM-DD". */
    fun hoje(): String = LocalDate.now().toString()
}
