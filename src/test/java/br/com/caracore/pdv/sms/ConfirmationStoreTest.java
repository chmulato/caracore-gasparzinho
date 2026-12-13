// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;

import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

public class ConfirmationStoreTest {

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();

    private static ConfirmationRequest pedido(String id, String origem) {
        return new ConfirmationRequest(id, "desconto", "VENDA-1", 100L, "",
                1_800_000_000_000L, 1_700_000_000_000L, origem);
    }

    @Test
    public void pedidoDuplicadoNaoEntraNovamenteNemDepoisDaDecisao() {
        ConfirmationRequest pedido = pedido("p1", "PDV");
        assertTrue(ConfirmationStore.enfileirar(guarda.contexto, pedido));
        assertFalse(ConfirmationStore.enfileirar(guarda.contexto, pedido));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "biometria");
        assertFalse(ConfirmationStore.enfileirar(guarda.contexto, pedido));
        assertTrue(ConfirmationStore.pendentesIds(guarda.contexto).isEmpty());
        assertEquals(1, ConfirmationStore.filaDeEnvio(guarda.contexto).size());
    }

    @Test
    public void filaDePendentesGuardaOsVinteMaisRecentes() {
        for (int i = 0; i < 21; i++) {
            assertTrue(ConfirmationStore.enfileirar(guarda.contexto, pedido("p" + i, "PDV")));
        }
        List<String> ids = ConfirmationStore.pendentesIds(guarda.contexto);
        assertEquals(20, ids.size());
        assertEquals("p20", ids.get(0));
        assertFalse(ids.contains("p0"));
        assertTrue(ids.contains("p1"));
    }

    @Test
    public void decisaoAguardaEnvioEEnviadaNaoEReenfileirada() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1", "PDV"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "negado", "manual");
        List<ConfirmationStore.Envio> fila = ConfirmationStore.filaDeEnvio(guarda.contexto);
        assertEquals(1, fila.size());
        assertEquals("p1", fila.get(0).pedido.id);
        assertEquals("negado", fila.get(0).status);
        assertEquals("manual", fila.get(0).metodo);
        ConfirmationStore.marcarEnviado(guarda.contexto, "p1");
        assertTrue(ConfirmationStore.marcadoEnviado(guarda.contexto, "p1"));
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "p1"));
    }

    @Test
    public void pedidoDeTesteFicaNoHistoricoMasNaoVaiParaOComputador() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("teste-1", "teste"));
        ConfirmationStore.decidir(guarda.contexto, "teste-1", "aprovado", "biometria");
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "teste-1"));
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
    }

    @Test
    public void decididoSoMarcaQuemJaTemRegistroNoHistorico() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1", "PDV"));
        assertFalse("pendente ainda nao foi decidido", ConfirmationStore.decidido(guarda.contexto, "p1"));
        assertFalse("inexistente nao foi decidido", ConfirmationStore.decidido(guarda.contexto, "p9"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "biometria");
        assertTrue("decidido fica sabido pelo historico", ConfirmationStore.decidido(guarda.contexto, "p1"));
        ConfirmationStore.marcarDescarte(guarda.contexto, "p1", "prazo vencido");
        assertTrue("descartado continua sendo decidido", ConfirmationStore.decidido(guarda.contexto, "p1"));
        assertTrue("o descarte nao apaga a decisao", ConfirmationStore.conhecido(guarda.contexto, "p1"));
    }

    @Test
    public void decisaoDescartadaNaoContaComoGuardada() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1", "PDV"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "manual");
        assertTrue(ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        ConfirmationStore.marcarDescarte(guarda.contexto, "p1", "o computador nao recebe decisoes por esta porta");
        assertFalse("descartado nao volta a bater na porta", ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        assertFalse(ConfirmationStore.marcadoEnviado(guarda.contexto, "p1"));
        assertTrue("o descarte nao apaga a decisao", ConfirmationStore.conhecido(guarda.contexto, "p1"));
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p2", "PDV"));
        ConfirmationStore.decidir(guarda.contexto, "p2", "negado", "manual");
        assertTrue("o descarte de um pedido nao fecha a fila dos outros",
                ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        ConfirmationStore.marcarEnviado(guarda.contexto, "p2");
        assertFalse(ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
    }

    @Test
    public void historicoConservaAsCemDecisoesMaisRecentes() {
        for (int i = 0; i < 101; i++) {
            String id = "p" + i;
            ConfirmationStore.enfileirar(guarda.contexto, pedido(id, "PDV"));
            ConfirmationStore.decidir(guarda.contexto, id, "expirado", "");
        }
        assertEquals(100, ConfirmationStore.filaDeEnvio(guarda.contexto).size());
        assertFalse(ConfirmationStore.conhecido(guarda.contexto, "p0"));
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "p1"));
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "p100"));
    }

    @Test
    public void preferenciasQuebradasViramRetornoControladoENaoLancam() {
        // sem aplicacao o prefs(context) estoura: o contrato e retorno controlado, nao queda
        Context quebrado = mock(Context.class);
        try (MockedStatic<PdvSmsLogger> logs = mockStatic(PdvSmsLogger.class)) {
            assertFalse("enfileirar sem preferencias devolve false em vez de lancar",
                    ConfirmationStore.enfileirar(quebrado, pedido("p-quebra", "PDV")));
            assertTrue("a fila de envio sem preferencias vem vazia",
                    ConfirmationStore.filaDeEnvio(quebrado).isEmpty());
            ConfirmationStore.marcarEnviado(quebrado, "p-quebra");
            ConfirmationStore.marcarDescarte(quebrado, "p-quebra", "motivo qualquer");
            assertNull("a leitura do pedido devolve null em vez de lancar",
                    ConfirmationStore.pendente(quebrado, "p-quebra"));
            assertFalse("a consulta de decisao devolve false em vez de lancar",
                    ConfirmationStore.decidido(quebrado, "p-quebra"));
            assertTrue("a fila de pendentes devolve vazia em vez de lancar",
                    ConfirmationStore.pendentesIds(quebrado).isEmpty());
            assertFalse("marcadoEnviado devolve false em vez de lancar",
                    ConfirmationStore.marcadoEnviado(quebrado, "p-quebra"));
            assertTrue("o historico devolve vazio em vez de lancar",
                    ConfirmationStore.historicoFormatado(quebrado).isEmpty());
            logs.verify(() -> PdvSmsLogger.w(eq("ConfirmationStore"), contains("falha"), any(Throwable.class)),
                    atLeast(9));
        }
    }
}
