// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.text.TextUtils;

import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

/**
 * O que ha atras dos portoes de {@link SmsDispatch} no celular real: a mesma guarda que o
 * painel escreve. Se o estado local mentir para um portao, o app ou envia SMS sem licenca
 * ou gasta a cota do dia de uma origem que nao pediu nada.
 */
public class EstadoLocalTest {

    private static final int HOJE;

    static {
        Calendar c = Calendar.getInstance();
        HOJE = c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    }

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final SmsPreferences prefs = new SmsPreferences(guarda.contexto, new CifraDaBanca("chave-do-aparelho"));
    private final SmsLocalState estado = new SmsLocalState(guarda.contexto);

    @Test
    public void oEstadoLeOAparelhoDeVerdadeEUNaUMapaDeTeste() {
        assertTrue("o app comeca ligado", estado.ativo());
        prefs.setAtivo(false);
        assertFalse("pausar no painel pausa o portao", estado.ativo());
    }

    @Test
    public void pedidoJaVistoESequenciaVemDaGuardaDaOrigem() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            assertFalse(estado.jaConhecido("PDV", "pdv-1"));
            prefs.rememberJobId("PDV", "pdv-1");
            assertTrue(estado.jaConhecido("PDV", "pdv-1"));
            assertEquals(0L, estado.ultimaSequencia("PDV"));
            prefs.setLastSequence("PDV", 9L);
            assertEquals(9L, estado.ultimaSequencia("PDV"));
        }
    }

    @Test
    public void registrarLembraOPedidoEMoverSequenciaSoQuandoHaNumero() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            estado.registrar("PDV", "pdv-7", 0L);
            assertTrue(estado.jaConhecido("PDV", "pdv-7"));
            assertEquals("sequencia zero e a ausencia, nao um salto para zero", 0L, estado.ultimaSequencia("PDV"));

            estado.registrar("PDV", "pdv-8", 5L);
            assertEquals(5L, estado.ultimaSequencia("PDV"));
        }
        assertTrue(guarda.valores.containsKey("last_sequence_pdv"));
    }

    @Test
    public void aCotaDoDiaEContadaPorOrigemTambemAqui() {
        assertTrue(estado.consumirCota("PDV"));
        assertEquals(Integer.valueOf(HOJE), guarda.valores.get("quota_day_pdv"));
        assertEquals(Integer.valueOf(1), guarda.valores.get("quota_count_pdv"));
        assertFalse("o contador comum nao se move por pedido de uma origem",
                guarda.valores.containsKey("quota_count"));
    }

    @Test
    public void esgotarUmaOrigemNaoEsgotaAOutraPeloEstadoLocal() {
        for (int i = 0; i < SmsPreferences.DAILY_LIMIT; i++) {
            assertTrue(estado.consumirCota("PDV"));
        }
        assertFalse(estado.consumirCota("PDV"));
        assertTrue("o Hub continua com o teto dele", estado.consumirCota("HUB"));
    }

    @Test
    public void origemSemNomeUsaOContadorDaLojaInteira() {
        assertTrue(estado.consumirCota(null));
        assertEquals(Integer.valueOf(1), guarda.valores.get("quota_count"));
        assertEquals(Integer.valueOf(HOJE), guarda.valores.get("quota_day"));
    }

    /** A lista de pedidos vistos e escrita com o join do Android; na maquina e o join de sempre. */
    private static MockedStatic<TextUtils> simularJoin() {
        MockedStatic<TextUtils> texto = mockStatic(TextUtils.class);
        texto.when(() -> TextUtils.join(anyString(), any(Iterable.class)))
                .thenAnswer(chamada -> {
                    ArrayList<String> itens = new ArrayList<>();
                    for (Object item : (Iterable<?>) chamada.getArgument(1)) {
                        itens.add(item.toString());
                    }
                    return String.join(chamada.getArgument(0), itens);
                });
        return texto;
    }
}
