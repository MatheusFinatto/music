package br.musica.marmotatuner.treino

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CadenciaTest {
    @Test fun passosBatemComOQueToca() {
        val passos = passosDaCadencia()
        assertEquals(listOf("I", "IV", "V", "I"), passos.map { it.grau })
        // Each step starts exactly when its chord sounds, and the question comes after the last one.
        val inicios = cadencia(60).map { it.at }.distinct()
        assertEquals(inicios, passos.map { it.at })
        assertTrue(passos.last().at + PASSO_DA_CADENCIA < INICIO_DA_NOTA)
    }
}
