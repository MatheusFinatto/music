package br.musica.marmotatuner.treino

import org.junit.Assert.assertEquals
import org.junit.Test

class EstatisticasTest {
    private fun dia(data: String, secao: String, respostas: Int, acertos: Int, segundos: Double) = Dia(data, secao, respostas, acertos, segundos)

    @Test fun somaSequenciasEGrade() {
        val hoje = "2026-12-02" // a Wednesday
        val dias = arrayOf(
            dia("2026-11-20", "ouvido", 10, 8, 300.0),
            dia("2026-11-21", "ouvido", 5, 5, 120.0),
            dia("2026-11-22", "voz", 4, 2, 90.0),
            dia("2026-12-01", "ouvido", 6, 3, 200.0),
            dia("2026-12-02", "voz", 2, 1, 20.0),
            dia("2026-12-02", "ouvido", 3, 3, 40.0),
            dia("2025-01-01", "ouvido", 99, 99, 9999.0), // older than the kept days: ignored
        )
        val e = estatisticas(dias, hoje, "")
        assertEquals(5, e.diasPraticados)
        assertEquals(2, e.sequencia)
        assertEquals(3, e.melhorSequencia)
        assertEquals(13, e.minutos) // 770 s
        assertEquals(30, e.respostas)
        assertEquals(22, e.acertos)
        val ouvido = estatisticas(dias, hoje, "ouvido")
        assertEquals(4, ouvido.diasPraticados)
        assertEquals(24, ouvido.respostas)
        assertEquals(19, ouvido.acertos)
        assertEquals(2, ouvido.sequencia)
        val voz = estatisticas(dias, hoje, "voz")
        assertEquals(1, voz.sequencia) // only today
        assertEquals(2, voz.diasPraticados)
        // The grid starts on a Monday and ends today.
        assertEquals(0, diaDaSemana(e.inicioGrade))
        assertEquals(numeroDoDia(hoje), e.inicioGrade + e.grade.size - 1)
        assertEquals(1, e.grade.last()) // 60 s today
        assertEquals((SEMANAS_DA_GRADE - 1) * 7 + 3, e.grade.size)
    }

    @Test fun semNadaDaZeros() {
        val e = estatisticas(emptyArray(), "2026-12-02", "")
        assertEquals(0, e.minutos)
        assertEquals(0, e.sequencia)
        assertEquals(0, e.diasPraticados)
    }

    @Test fun metronomoContaTempoSemRespostas() {
        val hoje = "2026-12-02"
        var d = emptyArray<Dia>()
        d = registrarTempo(d, "2026-11-30", "metronomo", 30.0) // under a minute: not a day of practice
        d = registrarTempo(d, "2026-12-01", "metronomo", 2 * 3600.0) // no ceiling
        d = registrarTempo(d, hoje, "metronomo", 40.0)
        d = registrarTempo(d, hoje, "metronomo", 40.0) // the same day adds up
        d = registrarDia(d, hoje, "ouvido", true, 10.0)
        val m = estatisticas(d, hoje, "metronomo")
        assertEquals(2, m.diasPraticados)
        assertEquals(2, m.sequencia)
        assertEquals(121, m.minutos) // 7280 s
        assertEquals(0, m.respostas)
        assertEquals(1, m.grade.last()) // 80 s today
        assertEquals(0, m.grade[m.grade.size - 3])
        // All together: the metronome day of 30 s still does not count; today counts once.
        assertEquals(2, estatisticas(d, hoje, "").diasPraticados)
        assertEquals(1, estatisticas(d, hoje, "ouvido").diasPraticados)
    }

    @Test fun registrarTempoIgnoraZeroENegativo() {
        val d = registrarTempo(emptyArray(), "2026-12-02", "metronomo", -5.0)
        assertEquals(0, d.size)
        assertEquals(0, registrarTempo(d, "2026-12-02", "metronomo", Double.NaN).size)
    }
}
