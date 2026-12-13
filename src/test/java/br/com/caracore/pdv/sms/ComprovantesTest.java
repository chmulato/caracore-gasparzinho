// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;

import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

/**
 * O comprovante do radio tem de voltar por onde o pedido entrou. Uma loja na rua, sem
 * Wi-Fi, so recebe o aviso pela caixa de e-mail de quem escreveu: se esta escolha errar,
 * o aviso se perde na rede que nao existe.
 */
public class ComprovantesTest {

    private static final String NUMERO = "+5541999998888";
    private static final String CAIXA = "compras@loja.local";

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final CifraDaBanca casa = new CifraDaBanca("chave-do-aparelho");

    private ChaveValor store() {
        return new PreferenciasChaveValor(guarda.contexto);
    }

    private void registrarTrilha(String jobId, String canal, String para, String destino) {
        new TrilhaDoPedido(store(), casa).registrar(jobId, "PDV", canal, para, destino);
    }

    private static TrilhaDoPedido.Registro trilha(String canal, String para, String destino) {
        return new TrilhaDoPedido.Registro("pdv-1", "PDV", canal, para, destino);
    }

    @Test
    public void voltaPeloEmailSoQuandoOHaviaEFecharam() {
        assertFalse(Comprovantes.voltaPeloEmail(null, SmsStatusReceiver.ESTADO_DELIVERED));
        assertFalse("pelo wi-fi o aviso sempre voltou pelo radio",
                Comprovantes.voltaPeloEmail(trilha(TrilhaDoPedido.CANAL_WIFI, NUMERO, ""),
                        SmsStatusReceiver.ESTADO_DELIVERED));
        assertFalse("estado que o radio nao conta nao devolve nada",
                Comprovantes.voltaPeloEmail(trilha(TrilhaDoPedido.CANAL_EMAIL, NUMERO, CAIXA), "lido"));
        assertFalse("sem caixa de volta nao ha para quem responder",
                Comprovantes.voltaPeloEmail(trilha(TrilhaDoPedido.CANAL_EMAIL, NUMERO, ""),
                        SmsStatusReceiver.ESTADO_SENT));
        assertTrue(Comprovantes.voltaPeloEmail(trilha(TrilhaDoPedido.CANAL_EMAIL, NUMERO, CAIXA),
                SmsStatusReceiver.ESTADO_FAILED));
    }

    @Test
    public void pedidoQueVeioDeEmailEntraNaFilaENaoSaiPeloRadio() {
        registrarTrilha("pdv-9", TrilhaDoPedido.CANAL_EMAIL, NUMERO, CAIXA);
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class);
             MockedStatic<SmsReceiptSender> radio = mockStatic(SmsReceiptSender.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            radio.when(() -> SmsReceiptSender.send(any(), anyString(), anyString(), any()))
                    .thenReturn(true);
            assertTrue("a saida SMTP e do servico da ponte: aqui so entra na fila",
                    Comprovantes.devolver(guarda.contexto, "pdv-9",
                            SmsStatusReceiver.ESTADO_DELIVERED, ""));
            radio.verify(() -> SmsReceiptSender.send(any(), any(), any(), any()), never());
        }
        List<EmailBridge.Comprovante> fila = new EmailMemoria(store(), casa).comprovantesPendentes();
        assertEquals(1, fila.size());
        assertEquals("pdv-9", fila.get(0).referencia);
        assertEquals("o numero volta o mesmo que entrou: " + fila.get(0).para, NUMERO, fila.get(0).para);
        assertEquals("entregue", fila.get(0).estado);
        assertEquals(CAIXA, fila.get(0).destino);
    }

    @Test
    public void pedidoDoWifiVoltaPeloRadioENadaEntraNaFila() {
        registrarTrilha("pdv-10", TrilhaDoPedido.CANAL_WIFI, NUMERO, "");
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            assertFalse("sem endereco do Gaspar guardado nao ha para quem avisar",
                    Comprovantes.devolver(guarda.contexto, "pdv-10",
                            SmsStatusReceiver.ESTADO_SENT, ""));
        }
        assertEquals(0, new EmailMemoria(store(), casa).comprovantesNaFila());
    }

    @Test
    public void estadoQueORadioNaoConheceNaoGastaAFila() {
        registrarTrilha("pdv-11", TrilhaDoPedido.CANAL_EMAIL, NUMERO, CAIXA);
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            assertFalse(Comprovantes.devolver(guarda.contexto, "pdv-11", "lido", ""));
        }
        assertEquals(0, new EmailMemoria(store(), casa).comprovantesNaFila());
    }

    @Test
    public void pedidoSemTrilhaValeOCaminhoDeSempre() {
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(CifraDoKeystore::doAparelho).thenReturn(casa);
            assertFalse(Comprovantes.devolver(guarda.contexto, "pdv-12",
                    SmsStatusReceiver.ESTADO_DELIVERED, ""));
        }
        assertEquals(0, new EmailMemoria(store(), casa).comprovantesNaFila());
    }

    @Test
    public void comprovanteComPreferenciasQuebradasViraFalsoENaoLanca() {
        // sem aplicacao o PreferenciasChaveValor estoura na porta da casa: devolver cai no log
        Context quebrado = mock(Context.class);
        try (MockedStatic<PdvSmsLogger> logs = mockStatic(PdvSmsLogger.class)) {
            assertFalse("falha ao devolver vira false controlado, nao excecao",
                    Comprovantes.devolver(quebrado, "pdv-13", SmsStatusReceiver.ESTADO_SENT, ""));
            logs.verify(() -> PdvSmsLogger.w(eq("Comprovante"), contains("pdv-13"), any(Throwable.class)));
        }
    }
}
