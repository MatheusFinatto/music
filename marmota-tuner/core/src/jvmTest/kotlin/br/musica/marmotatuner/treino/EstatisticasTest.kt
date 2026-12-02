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
        val e = estatisticas(dias, hoje)
        assertEquals(5, e.diasPraticados)
        assertEquals(2, e.sequencia)
        assertEquals(3, e.melhorSequencia)
        assertEquals(13, e.minutos) // 770 s
        assertEquals(listOf("ouvido", "voz"), e.secoes.map { it.secao })
        assertEquals(24, e.secoes[0].respostas)
        assertEquals(19, e.secoes[0].acertos)
        // The grid starts on a Monday and ends today.
        assertEquals(0, diaDaSemana(e.inicioGrade))
        assertEquals(numeroDoDia(hoje), e.inicioGrade + e.grade.size - 1)
        assertEquals(1, e.grade.last()) // 60 s today
        assertEquals((SEMANAS_DA_GRADE - 1) * 7 + 3, e.grade.size)
    }

    @Test fun semNadaDaZeros() {
        val e = estatisticas(emptyArray(), "2026-12-02")
        assertEquals(0, e.minutos)
        assertEquals(0, e.sequencia)
        assertEquals(0, e.secoes.size)
    }
}
