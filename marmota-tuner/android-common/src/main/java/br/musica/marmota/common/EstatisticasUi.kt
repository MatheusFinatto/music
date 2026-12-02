package br.musica.marmota.common

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import br.musica.marmotatuner.conta.somarDiarios
import br.musica.marmotatuner.treino.Dia
import br.musica.marmotatuner.treino.Estatisticas
import br.musica.marmotatuner.treino.estatisticas
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The statistics of ear and voice training (the website's /estatisticas, Estatisticas.tsx): the kept days as a calendar of weeks
 * in pixel squares, the totals and each training. Reads this device's practice log and, signed in, the other devices' too.
 * Opened from the account dialog ("Ver estatísticas"). The calendar uses ivory steps: green, blue and orange mean something else.
 */
object EstatisticasUi {
    private val BAR = Paleta.soft
    private val INK = Paleta.ink
    private val MUTED = Paleta.muted
    private val LINE = Paleta.line

    private fun dp(c: Context, v: Number) = (v.toFloat() * c.resources.displayMetrics.density).roundToInt()

    /** This device's log (musica:treino-diario, written by the Trainer) plus the other devices' (signed in). */
    private fun dias(act: Activity): Array<Dia> {
        val local = runCatching {
            val a = JSONObject(Conta.prefs(act).getString("musica:treino-diario", null) ?: return@runCatching emptyArray<Dia>()).getJSONArray("dias")
            (0 until a.length()).mapNotNull { k ->
                val d = a.optJSONObject(k) ?: return@mapNotNull null
                Dia(d.optString("data"), d.optString("secao"), d.optInt("respostas"), d.optInt("acertos"), d.optDouble("segundos", 0.0))
            }.toTypedArray()
        }.getOrDefault(emptyArray())
        return somarDiarios(arrayOf(local) + Conta.diariosOutros(act))
    }

    fun abrir(act: Activity) {
        val e = estatisticas(dias(act), LocalDate.now().toString())
        val d = Dialog(act)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(act, 20), dp(act, 12), dp(act, 20), dp(act, 20))
            background = GradientDrawable().apply { cornerRadius = dp(act, 22).toFloat(); setColor(BAR) }
        }
        val info = texto(act, act.getString(R.string.stats_info), 14f, MUTED).apply { visibility = View.GONE; setPadding(0, 0, 0, dp(act, 12)) }
        val head = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(texto(act, act.getString(R.string.stats_titulo), 19f, INK, negrito = true), LinearLayout.LayoutParams(0, -2, 1f))
        // The explanation stays behind a "?" (the site's Info), never as text on the screen.
        head.addView(texto(act, "?", 18f, MUTED, negrito = true).apply {
            gravity = Gravity.CENTER
            contentDescription = act.getString(R.string.stats_titulo)
            setOnClickListener { info.visibility = if (info.visibility == View.GONE) View.VISIBLE else View.GONE }
        }, LinearLayout.LayoutParams(dp(act, 48), dp(act, 48)))
        head.addView(texto(act, "×", 24f, MUTED).apply {
            gravity = Gravity.CENTER
            contentDescription = act.getString(R.string.conta_fechar)
            setOnClickListener { d.dismiss() }
        }, LinearLayout.LayoutParams(dp(act, 48), dp(act, 48)))
        card.addView(head)
        card.addView(info)

        if (e.diasPraticados == 0) {
            card.addView(texto(act, act.getString(R.string.stats_vazio), 16f, INK))
        } else {
            val semanas = ceil(e.grade.size / 7.0).toInt()
            card.addView(texto(act, act.getString(R.string.stats_calendario, semanas), 15f, INK, negrito = true).apply { setPadding(0, 0, 0, dp(act, 10)) })
            card.addView(Grade(act, e), LinearLayout.LayoutParams(-1, -2))
            fun dias(n: Int) = act.getString(if (n == 1) R.string.stats_dia else R.string.stats_dias, n)
            val totais = listOf(
                act.getString(R.string.stats_minutos, e.minutos) to act.getString(R.string.stats_tempo),
                "${e.diasPraticados}" to act.getString(R.string.stats_diasPraticados),
                dias(e.sequencia) to act.getString(R.string.stats_sequencia),
                dias(e.melhorSequencia) to act.getString(R.string.stats_melhor),
            )
            card.addView(linha(act), LinearLayout.LayoutParams(-1, dp(act, 1)).apply { topMargin = dp(act, 18) })
            totais.chunked(2).forEach { par ->
                val l = LinearLayout(act).apply { setPadding(0, dp(act, 12), 0, 0) }
                par.forEach { (n, r) ->
                    l.addView(LinearLayout(act).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(texto(act, n, 22f, INK, negrito = true))
                        addView(texto(act, r, 13f, MUTED))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                }
                card.addView(l)
            }
            card.addView(linha(act), LinearLayout.LayoutParams(-1, dp(act, 1)).apply { topMargin = dp(act, 16); bottomMargin = dp(act, 12) })
            card.addView(texto(act, act.getString(R.string.stats_porTreino), 15f, INK, negrito = true))
            e.secoes.forEach { s ->
                val taxa = if (s.respostas > 0) (s.acertos * 100.0 / s.respostas).roundToInt() else 0
                val l = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(act, 48) }
                l.addView(texto(act, act.getString(if (s.secao == "voz") R.string.stats_voz else R.string.stats_ouvido), 15f, INK, negrito = true), LinearLayout.LayoutParams(0, -2, 1f))
                l.addView(texto(act, "${act.getString(R.string.stats_minutos, s.minutos)}  ·  ${act.getString(R.string.stats_acerto, taxa)}", 14f, MUTED))
                card.addView(l)
            }
        }
        d.setContentView(ScrollView(act).apply { addView(card) })
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(min(act.resources.displayMetrics.widthPixels - dp(act, 32), dp(act, 440)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        d.show()
    }

    private fun texto(c: Context, s: String, tam: Float, cor: Int, negrito: Boolean = false) = TextView(c).apply {
        text = s; textSize = tam; setTextColor(cor); if (negrito) typeface = Typeface.DEFAULT_BOLD
    }

    private fun linha(c: Context) = View(c).apply { setBackgroundColor(LINE) }

    /** The calendar: columns of 7 days (Monday on top), today being the last square, outlined. Square side fits the width. */
    private class Grade(ctx: Context, private val e: Estatisticas) : View(ctx) {
        private val p = Paint()
        private val contorno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = INK }
        private val semanas = ceil(e.grade.size / 7.0).toInt()
        private val maior = maxOf(1, e.grade.maxOrNull() ?: 1)
        private val cores = intArrayOf(Paleta.soft, Paleta.fur2, Paleta.fur, Paleta.muted, Paleta.ink)

        init {
            contentDescription = ctx.getString(R.string.stats_calendario, semanas)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        }

        private fun lado(w: Int): Float = minOf(w / (semanas * 1.25f), resources.displayMetrics.density * 24f)

        override fun onMeasure(wm: Int, hm: Int) {
            val w = MeasureSpec.getSize(wm)
            val l = lado(w)
            setMeasuredDimension(w, (7 * l * 1.25f).roundToInt())
        }

        override fun onDraw(c: Canvas) {
            val l = lado(width)
            val passo = l * 1.25f
            contorno.strokeWidth = l * 0.16f
            e.grade.forEachIndexed { k, m ->
                val x = (k / 7) * passo
                val y = (k % 7) * passo
                val nivel = if (m == 0) 0 else minOf(4, ceil(m * 4.0 / maior).toInt())
                p.color = cores[nivel]
                c.drawRect(x, y, x + l, y + l, p)
                if (k == e.grade.size - 1) {
                    val h = contorno.strokeWidth / 2
                    contorno.color = if (nivel == 4) Paleta.ground else INK
                    c.drawRect(x + h, y + h, x + l - h, y + l - h, contorno)
                }
            }
        }
    }
}
