// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * O que a tela de historico mostra e o que a fila de reenvio deixa passar. Um pedido que
 * nao chegou por causa do prazo ou da porta fechada continua no disco com o motivo: se ele
 * voltar para a fila, a loja ve a mesma decisao duas vezes; se sumir, ninguem sabe que ela
 * existiu.
 */
public class ConfirmacaoHistoricoTest {

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();

    private static ConfirmationRequest pedido(String id) {
        return new ConfirmationRequest(id, "desconto", "VENDA-1", 123_45L, "",
                1_800_000_000_000L, 1_700_000_000_000L, "PDV");
    }

    private MockedStatic<android.text.format.DateFormat> relogioFixo() {
        MockedStatic<android.text.format.DateFormat> quando =
                Mockito.mockStatic(android.text.format.DateFormat.class);
        quando.when(() -> android.text.format.DateFormat.format(anyString(), any(Date.class)))
                .thenReturn("01/01 00:00");
        return quando;
    }

    @Test
    public void linhaDoHistoricoContaODecididoEOPorQueNaoChegou() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "biometria");
        try (MockedStatic<android.text.format.DateFormat> quando = relogioFixo()) {
            List<String> linhas = ConfirmationStore.historicoFormatado(guarda.contexto);
            assertEquals(1, linhas.size());
            String linha = linhas.get(0);
            assertTrue(linha, linha.contains("VENDA-1"));
            assertTrue(linha, linha.contains("aprovado"));
            assertTrue("diz por onde foi decidido: " + linha, linha.contains("via biometria"));
            assertTrue("sem descarte nao h motivo de queda: " + linha, !linha.contains("chegou"));
        }
        ConfirmationStore.marcarDescarte(guarda.contexto, "p1", "prazo vencido");
        try (MockedStatic<android.text.format.DateFormat> quando = relogioFixo()) {
            String linha = ConfirmationStore.historicoFormatado(guarda.contexto).get(0);
            assertTrue("o motivo da queda aparece: " + linha, linha.contains("prazo vencido"));
        }
    }

    @Test
    public void decisaoDescartadaParaDeSerReenviada() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "biometria");
        assertEquals(1, ConfirmationStore.filaDeEnvio(guarda.contexto).size());
        assertTrue(ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        ConfirmationStore.marcarDescarte(guarda.contexto, "p1", "sem porta");
        assertTrue("o que nao tem porta nao volta a bater: ",
                ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        assertFalse(ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        assertTrue("mas continua sabido: ", ConfirmationStore.conhecido(guarda.contexto, "p1"));
    }

    @Test
    public void listaQuebradaNaoDerrubaATela() {
        guarda.valores.put("pendentes", "{isso nao e uma lista");
        guarda.valores.put("historico", "[{\"id\":");
        assertTrue(ConfirmationStore.pendentesIds(guarda.contexto).isEmpty());
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        assertFalse(ConfirmationStore.conhecido(guarda.contexto, "p1"));
        assertNull(ConfirmationStore.pendente(guarda.contexto, "p1"));
        assertFalse(ConfirmationStore.haDecisoesGuardadas(guarda.contexto));
        assertTrue(ConfirmationStore.historicoFormatado(guarda.contexto).isEmpty());
        // a lista voltando a ser lista, o pedido novo entra por cima do lixo
        assertTrue(ConfirmationStore.enfileirar(guarda.contexto, pedido("p1")));
        assertEquals(1, ConfirmationStore.pendentesIds(guarda.contexto).size());
    }

    @Test
    public void itemSemFormatoDePedidoSaiDasContasMasODeLadoFica() {
        guarda.valores.put("pendentes", "[1,\"texto\",{\"id\":\"p1\"}]");
        guarda.valores.put("historico", "[null,{\"id\":\"p2\",\"enviado\":false}]");
        assertEquals(1, ConfirmationStore.pendentesIds(guarda.contexto).size());
        assertEquals("p1", ConfirmationStore.pendentesIds(guarda.contexto).get(0));
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "p1"));
        assertTrue(ConfirmationStore.conhecido(guarda.contexto, "p2"));
        assertFalse("inexistente nao e conhecido: ", ConfirmationStore.conhecido(guarda.contexto, "p9"));
        assertEquals(1, ConfirmationStore.filaDeEnvio(guarda.contexto).size());
        ConfirmationStore.marcarDescarte(guarda.contexto, "p1", "prazo vencido");
        assertTrue(ConfirmationStore.pendentesIds(guarda.contexto).contains("p1"));
    }

    @Test
    public void pendenteDevolveOMesmoPedidoQueEnfileirou() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1"));
        ConfirmationRequest achado = ConfirmationStore.pendente(guarda.contexto, "p1");
        assertNotNull(achado);
        assertEquals("p1", achado.id);
        assertEquals("desconto", achado.tipo);
        assertEquals("VENDA-1", achado.referencia);
        assertEquals(12345L, achado.valorCentavos);
        assertEquals("PDV", achado.origem);
        assertNull(ConfirmationStore.pendente(guarda.contexto, "outra"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "negado", "manual");
        assertNotNull("no historico tambem achado: ", ConfirmationStore.pendente(guarda.contexto, "p1"));
    }

    @Test
    public void decidirSemOFilaENaoInventaHistorico() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1"));
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p2"));
        ConfirmationStore.decidir(guarda.contexto, "p9", "aprovado", "biometria");
        assertEquals("nada mudou: ", 2, ConfirmationStore.pendentesIds(guarda.contexto).size());
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        ConfirmationStore.decidir(guarda.contexto, "p2", "aprovado", "biometria");
        List<String> restantes = ConfirmationStore.pendentesIds(guarda.contexto);
        assertEquals("o vizinho fica na fila: ", 1, restantes.size());
        assertEquals("p1", restantes.get(0));
        assertEquals(1, ConfirmationStore.filaDeEnvio(guarda.contexto).size());
    }

    @Test
    public void enviadoNaoVoltaparafilaEOMarcadoFicaNoDisco() {
        ConfirmationStore.enfileirar(guarda.contexto, pedido("p1"));
        ConfirmationStore.decidir(guarda.contexto, "p1", "aprovado", "biometria");
        assertFalse(ConfirmationStore.marcadoEnviado(guarda.contexto, "p1"));
        ConfirmationStore.marcarEnviado(guarda.contexto, "p1");
        assertTrue(ConfirmationStore.marcadoEnviado(guarda.contexto, "p1"));
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        assertFalse(ConfirmationStore.marcadoEnviado(guarda.contexto, "p9"));
        String gravado = (String) guarda.valores.get("historico");
        assertTrue(gravado, gravado.contains("\"enviado\":true"));
    }
}
