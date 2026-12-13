// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.BroadcastReceiver.PendingResult;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.telephony.SmsManager;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLog;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.robolectric.Shadows.shadowOf;

/**
 * O que o radio do celular conta depois que o pedido saiu: aceito pela operadora, entregue
 * ao cliente ou nao saiu. Este aviso e o unico que o Gaspar do computador tem de saber o
 * que aconteceu, e ele volta por onde o pedido entrou -- pela caixa de quem escreveu quando
 * a loja esta na rua e nao ha Wi-Fi.
 */
@RunWith(RobolectricTestRunner.class)
public class ResultadoDoRadioTest {

    private static final String NUMERO = "+5541999998888";
    private static final String CAIXA = "compras@loja.local";

    private Context contexto;

    @Before
    public void liga() {
        contexto = RuntimeEnvironment.getApplication();
    }

    @Test
    public void entregaAoClienteVoltaPelaCaixaDeQuemEscreveu() throws Exception {
        registraTrilhaPeloEmail("radio-1");

        assertTrue("o recibo nao pode esperar o receptor inteiro",
                recebeu(SmsStatusReceiver.ACTION_DELIVERED, Activity.RESULT_OK, "radio-1"));

        EmailBridge.Comprovante comprovante = esperaChegarNaFila("radio-1");
        assertEquals(EmailEnvelope.ESTADO_ENTREGUE, comprovante.estado);
        assertEquals(CAIXA, comprovante.destino);
        assertEquals("PDV", comprovante.origem);
    }

    @Test
    public void radioQueSaiuVoltaComoEnviado() throws Exception {
        registraTrilhaPeloEmail("radio-2");

        recebeu(SmsStatusReceiver.ACTION_SENT, Activity.RESULT_OK, "radio-2");

        assertEquals(EmailEnvelope.ESTADO_ENVIADO, esperaChegarNaFila("radio-2").estado);
    }

    @Test
    public void radioSemServicoDeCelularVoltaComoFalha() throws Exception {
        registraTrilhaPeloEmail("radio-3");

        assertTrue(recebeu(SmsStatusReceiver.ACTION_SENT, SmsManager.RESULT_ERROR_NO_SERVICE, "radio-3"));

        assertEquals("sem servico o pedido nao saiu",
                EmailEnvelope.ESTADO_FALHOU, esperaChegarNaFila("radio-3").estado);
    }

    @Test
    public void entregaQueAOperadoraNaoConfirmaVoltaComoEnviadoENaoComoPerda() throws Exception {
        registraTrilhaPeloEmail("radio-4");

        recebeu(SmsStatusReceiver.ACTION_DELIVERED, SmsManager.RESULT_ERROR_GENERIC_FAILURE, "radio-4");

        assertEquals("a entrega nao confirmada ainda e um pedido que saiu",
                EmailEnvelope.ESTADO_ENVIADO, esperaChegarNaFila("radio-4").estado);
    }

    @Test
    public void pedidoSemTrilhaENemPareamentoNaoVaiALocalENaoQuebra() throws Exception {
        boolean foiAsync = recebeu(SmsStatusReceiver.ACTION_SENT, Activity.RESULT_OK, "radio-9");

        assertTrue("sem resposta do radio o receptor tem de ficar vivo", foiAsync);
        assertEquals("sem pareamento nao ha para quem devolver o comprovante",
                0, fila().size());
    }

    @Test
    public void intentNuloAcaoEstranhaESemIdentificadorNaoVaoAsync() throws Exception {
        assertFalse("intent vazia nao e pedido nenhum", recebeu(null, Activity.RESULT_OK, "radio-5"));
        assertFalse("acao que nao e do radio nao e assunto deste receptor",
                recebeu("android.action.OUTRA_COSA", Activity.RESULT_OK, "radio-5"));
        assertFalse("comprovante sem identificador nao tem a quem pertencer",
                recebeu(SmsStatusReceiver.ACTION_SENT, Activity.RESULT_OK, null));
        assertFalse("identificador vazio tambem nao",
                recebeu(SmsStatusReceiver.ACTION_SENT, Activity.RESULT_OK, ""));
    }

    @Test
    public void cadaCodigoDeFalhaDoRadioTemUmMotivoDito() throws Exception {
        registraTrilhaPeloEmail("radio-6");
        recebeu(SmsStatusReceiver.ACTION_SENT, SmsManager.RESULT_ERROR_RADIO_OFF, "radio-6");
        assertEquals(EmailEnvelope.ESTADO_FALHOU, esperaChegarNaFila("radio-6").estado);

        registraTrilhaPeloEmail("radio-7");
        recebeu(SmsStatusReceiver.ACTION_SENT, SmsManager.RESULT_ERROR_NULL_PDU, "radio-7");
        assertEquals(EmailEnvelope.ESTADO_FALHOU, esperaChegarNaFila("radio-7").estado);
    }

    @Test
    public void falhaInesperadaNaVoltaDoComprovanteViraLogENaoMorre() throws Exception {
        // contexto sem aplicacao estoura o PreferenciasChaveValor dentro da thread do receptor
        Context semAplicacao = new ContextWrapper(contexto) {
            @Override
            public Context getApplicationContext() {
                return null;
            }
        };
        SmsStatusReceiver receptor = new SmsStatusReceiver();
        Intent intent = new Intent(SmsStatusReceiver.ACTION_SENT);
        intent.putExtra(SmsStatusReceiver.EXTRA_ID, "radio-explosao");
        entregaOCodigoDoRadio(receptor, Activity.RESULT_OK);
        receptor.onReceive(semAplicacao, intent);

        assertTrue("o receptor continua async mesmo com a volta quebrada",
                shadowOf(receptor).wentAsync());
        assertTrue("a falha inesperada tem de virar log com o id do pedido",
                logApareceu("[Comprovante] falha ao devolver comprovante radio-explosao"));
        assertFalse("e nao pode subir como excecao nao capturada", logApareceu("[UncaughtException]"));
    }

    // ------------------------------------------------------------------ miudezas

    /** true quando o receptor foi async, que e o que segura a resposta do radio. */
    private boolean recebeu(String action, int codigoDoRadio, String id) throws Exception {
        SmsStatusReceiver receptor = new SmsStatusReceiver();
        Intent intent = action == null ? null : new Intent(action);
        if (intent != null && id != null) {
            intent.putExtra(SmsStatusReceiver.EXTRA_ID, id);
        }
        entregaOCodigoDoRadio(receptor, codigoDoRadio);
        receptor.onReceive(contexto, intent);
        return shadowOf(receptor).wentAsync();
    }

    /**
     * O codigo que o radio devolve so chega ao receptor com a plataforma: quem entrega um
     * broadcast deixa um resultado pendente no receptor antes do onReceive, e sem ele o
     * setResultCode estoura. O pendente e montado do jeito que o framework o monta.
     */
    private static void entregaOCodigoDoRadio(BroadcastReceiver receptor, int codigoDoRadio) throws Exception {
        Constructor<PendingResult> construtor = PendingResult.class.getDeclaredConstructor();
        construtor.setAccessible(true);
        PendingResult pendente = construtor.newInstance();
        Field campoCodigo = PendingResult.class.getDeclaredField("mResultCode");
        campoCodigo.setAccessible(true);
        campoCodigo.setInt(pendente, codigoDoRadio);
        Field campoPendente = BroadcastReceiver.class.getDeclaredField("mPendingResult");
        campoPendente.setAccessible(true);
        campoPendente.set(receptor, pendente);
    }

    /** O pedido entrou pela caixa de quem escreveu: o recibo volta por ali. */
    private void registraTrilhaPeloEmail(String jobId) {
        new TrilhaDoPedido(new PreferenciasChaveValor(contexto), new CifraDaBanca("chave-do-aparelho"))
                .registrar(jobId, "PDV", TrilhaDoPedido.CANAL_EMAIL, NUMERO, CAIXA);
    }

    private List<EmailBridge.Comprovante> fila() {
        return new EmailMemoria(new PreferenciasChaveValor(contexto),
                CifraDoKeystore.doAparelho()).comprovantesPendentes();
    }

    /** O recibo sai em linha propria; espera ate ele chegar sem correr para sempre. */
    private EmailBridge.Comprovante esperaChegarNaFila(String jobId) {
        long fim = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < fim) {
            for (EmailBridge.Comprovante comprovante : fila()) {
                if (jobId.equals(comprovante.referencia)) {
                    return comprovante;
                }
            }
            esperarUmPouco();
        }
        fail("o comprovante do pedido " + jobId + " nao voltou para quem escreveu");
        return null;
    }

    /** Espera o trecho aparecer no log sem correr para sempre. */
    private boolean logApareceu(String trecho) {
        long fim = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < fim) {
            for (ShadowLog.LogItem item : ShadowLog.getLogsForTag(PdvSmsLogger.TAG)) {
                if (item.msg != null && item.msg.contains(trecho)) {
                    return true;
                }
            }
            esperarUmPouco();
        }
        return false;
    }

    private static void esperarUmPouco() {
        try {
            Thread.sleep(20L);
        } catch (InterruptedException interrompeu) {
            Thread.currentThread().interrupt();
        }
    }
}