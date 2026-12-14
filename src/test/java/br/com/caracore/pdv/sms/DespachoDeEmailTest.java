// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;
import org.mockito.MockedStatic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * O pedido que chega pela caixa de e-mail passa pelos mesmos portoes do pedido que chega
 * pelo Wi-Fi e devolve so a palavra que a ponte precisa para andar: falso quando o pedido
 * ja tinha sido visto (repetir seria contar duas vezes), verdadeiro quando a tentativa
 * aconteceu, tenha ela saido ou recusado no portao -- reler a caixa nao destrava nada.
 * O que sobra de cada tentativa e a trilha local.
 */
public class DespachoDeEmailTest {

    private static final String NUMERO = "+5541999998888";
    private static final String CAIXA = "compras@loja.local";

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final CifraDaBanca casa = new CifraDaBanca("chave-do-aparelho");

    private ChaveValor store() {
        return new PreferenciasChaveValor(guarda.contexto);
    }

    private boolean executar(SmsDispatch.Ack ack) {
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
    public void pedidoRepetidoNaoContaComoRecadoNovo() {
        SmsDispatch.Ack repetido = mock(SmsDispatch.Ack.class);
        when(repetido.repetido()).thenReturn(true);
        when(repetido.ok()).thenReturn(false);
        assertFalse("repetido e silencio, nao uma entrega a mais", executar(repetido));
        assertEquals("nada se registra quando o pedido ja tinha trilha", 0,
                new TrilhaDoPedido(store(), casa).tamanho());
    }

    @Test
    public void recusaDoPortaoConsomeSemTrilha() {
        SmsDispatch.Ack recusado = mock(SmsDispatch.Ack.class);
        when(recusado.repetido()).thenReturn(false);
        when(recusado.ok()).thenReturn(false);
        assertTrue("recusado nao volta: reler a caixa nao destrava o portao", executar(recusado));
        assertEquals(0, new TrilhaDoPedido(store(), casa).tamanho());
    }

    @Test
    public void aceitoGuardaACaixaDeOrigemNaTrilhaLocal() {
        SmsDispatch.Ack aceito = mock(SmsDispatch.Ack.class);
        when(aceito.repetido()).thenReturn(false);
        when(aceito.ok()).thenReturn(true);
        assertTrue(executar(aceito));

        TrilhaDoPedido.Registro trilha = new TrilhaDoPedido(store(), casa).de("pdv-1");
        assertTrue("a trilha e a memoria local do que a ponte fez", trilha != null);
        assertEquals(TrilhaDoPedido.CANAL_EMAIL, trilha.canal);
        assertEquals(CAIXA, trilha.destino);
        assertEquals("o numero volta igual ao que chegou: " + trilha.para, NUMERO, trilha.para);
    }

    @Test
    public void appPausadoConsomeOPedidoDeEmailSemMexerNaTrilha() {
        new SmsPreferences(guarda.contexto, casa).setAtivo(false);
        boolean devolvido;
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            devolvido = new EmailDespacho(guarda.contexto, store())
                    .executar("PDV", "pdv-2", NUMERO, "Sua nota 7 esta pronta.", CAIXA);
        }
        assertTrue("o portao do app pausado recusa, e recusa nao se relê", devolvido);
        assertNull(new TrilhaDoPedido(store(), casa).de("pdv-2"));
    }

    /** O portao de verdade, com o estado do celular: sem Wi-Fi, so a caixa de e-mail. */
    private boolean peloPortaoReal(String referencia, String texto) {
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            return new EmailDespacho(guarda.contexto, store())
                    .executar("PDV", referencia, NUMERO, texto, CAIXA);
        }
    }

    private void confereQueNaoCotouENaoDeixouTrilha(String referencia) {
        assertNull("recusa nao deixa trilha local",
                new TrilhaDoPedido(store(), casa).de(referencia));
        for (String chave : guarda.valores.keySet()) {
            assertFalse("texto sem conteudo nao consome cota: achou a chave " + chave,
                    chave.startsWith("quota"));
        }
    }

    @Test
    public void textoVazioPeloEmailRecusaSemCotarENemDeixarTrilha() {
        assertTrue("recusado se consome e nao se rele", peloPortaoReal("pdv-3", ""));
        confereQueNaoCotouENaoDeixouTrilha("pdv-3");
    }

    @Test
    public void textoSoDeEspacosPeloEmailRecusaSemCotarENemDeixarTrilha() {
        assertTrue(peloPortaoReal("pdv-4", "   "));
        confereQueNaoCotouENaoDeixouTrilha("pdv-4");
        assertTrue(peloPortaoReal("pdv-5", "\t\n "));
        confereQueNaoCotouENaoDeixouTrilha("pdv-5");
    }
}
