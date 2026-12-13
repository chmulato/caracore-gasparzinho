// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;
import org.mockito.MockedStatic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * O pedido que chega pela caixa de e-mail passa pelos mesmos portoes do pedido que chega
 * pelo Wi-Fi e devolve a palavra que a ponte espera ler: null quando o pedido ja foi visto
 * (avisar duas vezes do mesmo numero e pior que nao avisar), "falhou" quando o portao
 * recusou, "enviado" quando saiu. So o destino do aviso muda, e isso fica na trilha.
 */
public class DespachoDeEmailTest {

    private static final String NUMERO = "+5541999998888";
    private static final String CAIXA = "compras@loja.local";

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final CifraDaBanca casa = new CifraDaBanca("chave-do-aparelho");

    private ChaveValor store() {
        return new PreferenciasChaveValor(guarda.contexto);
    }

    private String executar(SmsDispatch.Ack ack) {
        try (MockedStatic<SmsDispatch> gate = mockStatic(SmsDispatch.class);
             MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            gate.when(() -> SmsDispatch.enviar(any(SmsDispatch.Estado.class), any(SmsDispatch.Radio.class),
                    any(), any(), anyLong(), any(), any())).thenReturn(ack);
            return new EmailDespacho(guarda.contexto, store())
                    .executar("PDV", "pdv-1", NUMERO, "Sua nota 7 esta pronta.", CAIXA);
        }
    }

    @Test
    public void pedidoRepetidoNaoDevolveEstadoNenhum() {
        SmsDispatch.Ack repetido = mock(SmsDispatch.Ack.class);
        when(repetido.repetido()).thenReturn(true);
        when(repetido.ok()).thenReturn(false);
        assertNull("repetido e silencio, nao um comprovante a mais", executar(repetido));
        assertEquals("nada se registra quando o pedido ja tinha trilha", 0,
                new TrilhaDoPedido(store(), casa).tamanho());
    }

    @Test
    public void recusaDoPortaoViraFalhoParaAPonte() {
        SmsDispatch.Ack recusado = mock(SmsDispatch.Ack.class);
        when(recusado.repetido()).thenReturn(false);
        when(recusado.ok()).thenReturn(false);
        assertEquals(EmailEnvelope.ESTADO_FALHOU, executar(recusado));
        assertEquals(0, new TrilhaDoPedido(store(), casa).tamanho());
    }

    @Test
    public void aceitoGuardaACaixaDeOrigemEDevolveEnviado() {
        SmsDispatch.Ack aceito = mock(SmsDispatch.Ack.class);
        when(aceito.repetido()).thenReturn(false);
        when(aceito.ok()).thenReturn(true);
        assertEquals(EmailEnvelope.ESTADO_ENVIADO, executar(aceito));

        TrilhaDoPedido.Registro trilha = new TrilhaDoPedido(store(), casa).de("pdv-1");
        assertTrue("a trilha existe para o comprovante achar o caminho de volta", trilha != null);
        assertEquals(TrilhaDoPedido.CANAL_EMAIL, trilha.canal);
        assertEquals(CAIXA, trilha.destino);
        assertEquals("o numero volta igual ao que chegou: " + trilha.para, NUMERO, trilha.para);
    }

    @Test
    public void appPausadoRecusaOPedidoDeEmailSemMexerNaTrilha() {
        new SmsPreferences(guarda.contexto, casa).setAtivo(false);
        String devolvido;
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            devolvido = new EmailDespacho(guarda.contexto, store())
                    .executar("PDV", "pdv-2", NUMERO, "Sua nota 7 esta pronta.", CAIXA);
        }
        assertEquals(EmailEnvelope.ESTADO_FALHOU, devolvido);
        assertNull(new TrilhaDoPedido(store(), casa).de("pdv-2"));
    }
}
