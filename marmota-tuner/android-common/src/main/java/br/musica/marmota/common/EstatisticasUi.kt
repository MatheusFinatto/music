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
import br.musica.marmotatuner.treino.SECOES_DO_DIARIO
import br.musica.marmotatuner.treino.estatisticas
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The statistics (the website's /estatisticas, Estatisticas.tsx), in tabs: all together, metronome, ear and voice. Each shows the
 * kept days as a calendar of weeks in pixel squares and the totals; ear and voice also the answers and the right-answer rate.
 * Reads this device's practice log and, signed in, the other devices' too. Opened from the account dialog ("Ver estatísticas").
 * The calendar uses ivory steps: green, blue and orange mean something else.
 */
object EstatisticasUi {
    private val BAR = Paleta.soft
    private val INK = Paleta.ink
    private val MUTED = Paleta.muted
    private val LINE = Paleta.line

    /** The tabs: "" = all together, then each section of the log. */
    private val ABAS = arrayOf("") + SECOES_DO_DIARIO

    private fun dp(c: Context, v: Number) = (v.toFloat() * c.resources.displayMetrics.density).roundToInt()

    /** This device's log (musica:treino-diario) plus the other devices' (signed in). */
    private fun dias(act: Activity): Array<Dia> = somarDiarios(arrayOf(DiarioLocal.ler(Conta.prefs(act))) + Conta.diariosOutros(act))

    private fun nomeDaAba(act: Activity, a: String) = act.getString(when (a) {
        "metronomo" -> R.string.stats_metronomo
        "ouvido" -> R.string.stats_ouvido
        "voz" -> R.string.stats_voz
        else -> R.string.stats_tudo
    })

    private fun vazioDaAba(act: Activity, a: String) = act.getString(when (a) {
        "metronomo" -> R.string.stats_vazioMetronomo
        "ouvido" -> R.string.stats_vazioOuvido
        "voz" -> R.string.stats_vazioVoz
        else -> R.string.stats_vazio
    })

    fun abrir(act: Activity) {
        val todos = dias(act)
        val hoje = DiarioLocal.hoje()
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

        // The tabs: the same pill switcher as the website (the chosen one filled with ink). Switching only redraws the content.
        val conteudo = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val seg = LinearLayout(act).apply {
            setPadding(dp(act, 4), dp(act, 4), dp(act, 4), dp(act, 4))
            background = GradientDrawable().apply { cornerRadius = dp(act, 999).toFloat(); setColor(Paleta.ground); setStroke(dp(act, 1), LINE) }
        }
        val botoes = ABAS.map { a ->
            texto(act, nomeDaAba(act, a), 14f, MUTED, negrito = true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
            }
        }
        fun mostrar(aba: String) {
            botoes.forEachIndexed { k, b ->
                val sel = ABAS[k] == aba
                b.setTextColor(if (sel) Paleta.ground else MUTED)
                b.background = if (sel) GradientDrawable().apply { cornerRadius = dp(act, 999).toFloat(); setColor(INK) } else null
                b.isSelected = sel
            }
            conteudo.removeAllViews()
            preencher(act, conteudo, estatisticas(todos, hoje, aba), aba)
        }
        botoes.forEachIndexed { k, b ->
            b.setOnClickListener { mostrar(ABAS[k]) }
            seg.addView(b, LinearLayout.LayoutParams(0, dp(act, 44), 1f))
        }
        card.addView(seg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(act, 18) })
        card.addView(conteudo)
        mostrar("")

        d.setContentView(ScrollView(act).apply { addView(card) })
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(min(act.resources.displayMetrics.widthPixels - dp(act, 32), dp(act, 440)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        d.show()
    }

    /** One tab: the calendar and the totals; with answers (ear, voice), also the answers and the rate. */
    private fun preencher(act: Activity, card: LinearLayout, e: Estatisticas, aba: String) {
        if (e.diasPraticados == 0) {
            card.addView(texto(act, vazioDaAba(act, aba), 16f, INK))
            return
        }
        val semanas = ceil(e.grade.size / 7.0).toInt()
        card.addView(texto(act, act.getString(R.string.stats_calendario, semanas), 15f, INK, negrito = true).apply { setPadding(0, 0, 0, dp(act, 10)) })
        card.addView(Grade(act, e), LinearLayout.LayoutParams(-1, -2))
        fun dias(n: Int) = act.getString(if (n == 1) R.string.stats_dia else R.string.stats_dias, n)
        val totais = mutableListOf(
            act.getString(R.string.stats_minutos, e.minutos) to act.getString(R.string.stats_tempo),
            "${e.diasPraticados}" to act.getString(R.string.stats_diasPraticados),
            dias(e.sequencia) to act.getString(R.string.stats_sequencia),
            dias(e.melhorSequencia) to act.getString(R.string.stats_melhor),
        )
        // The rate only in a section with answers: on "Tudo" it would mix ear and voice, and the metronome has none.
        if (aba.isNotEmpty() && e.respostas > 0) {
            totais += "${e.respostas}" to act.getString(R.string.stats_respostas)
            totais += "${(e.acertos * 100.0 / e.respostas).roundToInt()}%" to act.getString(R.string.stats_acertoRotulo)
        }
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
