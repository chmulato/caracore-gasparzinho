// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.util.Base64;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowApplication;

import java.security.SecureRandom;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * O que o celular faz sozinho depois que o dono liga o aparelho de novo: sem isto o
 * gateway da loja fica mudo ate alguem abrir o app a mao, e o PDV para de receber
 * pedido. A regra da casa e ligar so o que a loja ja ligou: sem pareamento nao acende
 * ouvidor, sem ponte de e-mail ligada nao acende a ponte.
 */
@RunWith(RobolectricTestRunner.class)
public class ReligaAoReiniciarTest {

    private Context contexto;
    private ShadowApplication bancada;

    @Before
    public void liga() {
        contexto = RuntimeEnvironment.getApplication();
        bancada = shadowOf((Application) contexto);
    }

    @Test
    public void outraAcaoNaoReligaNada() {
        religa(new Intent("android.action.OUTRA_COSA"));

        assertEquals("receptor de boot so atende a acao de ligar", 0, bancada.getAllStartedServices().size());
    }

    @Test
    public void intentNuloNaoQuebraONatal() {
        religa(null);

        assertEquals(0, bancada.getAllStartedServices().size());
    }

    @Test
    public void celularSemPareamentoNaoAcendeOuvidorDaLoja() {
        religa(ligado());

        assertTrue("sem chave de pareamento nao ha para quem atender",
                bancada.getAllStartedServices().isEmpty());
    }

    @Test
    public void comPareamentoERadioLigadoReligaOAguiaDaLoja() {
        pareiaLojaAntiga(PareamentoPorOrigem.PDV);
        new SmsPreferences(contexto).setAtivo(true);

        religa(ligado());

        assertEquals("o ouvidor da loja tem de voltar sozinho", 1, bancada.getAllStartedServices().size());
        assertEquals(GatewayListenerService.class.getName(),
                bancada.getAllStartedServices().get(0).getComponent().getClassName());
    }

    @Test
    public void comAPonteDeEmailLigadaReligaATambem() {
        new EmailPreferencias(contexto).setAtiva(true);

        religa(ligado());

        assertEquals("a ponte de e-mail guarda recado na fila e tem de voltar",
                1, bancada.getAllStartedServices().size());
        assertEquals(EmailPonteServico.class.getName(),
                bancada.getAllStartedServices().get(0).getComponent().getClassName());
    }

    @Test
    public void comOsDoisLigadosReligaOsDois() {
        pareiaLojaAntiga(PareamentoPorOrigem.HUB);
        new SmsPreferences(contexto).setAtivo(true);
        new EmailPreferencias(contexto).setAtiva(true);

        religa(ligado());

        assertEquals("as duas portas de entrada voltam juntas", 2, bancada.getAllStartedServices().size());
    }

    @Test
    public void radioDesligadoNaoReligaOOuvidorMesmoComPareamento() {
        pareiaLojaAntiga(PareamentoPorOrigem.PDV);
        new SmsPreferences(contexto).setAtivo(false);

        religa(ligado());

        assertTrue("app pausado pelo dono nao volta a escutar sozinho",
                bancada.getAllStartedServices().isEmpty());
    }

    @Test
    public void ponteDeEmailDesligadaNaoReligaMesmoComPareamento() {
        pareiaLojaAntiga(PareamentoPorOrigem.PDV);
        new SmsPreferences(contexto).setAtivo(true);
        new EmailPreferencias(contexto).setAtiva(false);

        religa(ligado());

        assertEquals("so o que a loja ligou volta a subir", 1, bancada.getAllStartedServices().size());
        assertEquals("a ponte de e-mail desligada nao sobe junto com o ouvidor",
                GatewayListenerService.class.getName(),
                bancada.getAllStartedServices().get(0).getComponent().getClassName());
    }

    // ------------------------------------------------------------------ miudezas

    private void religa(Intent intent) {
        new BootReceiver().onReceive(contexto, intent);
    }

    private static Intent ligado() {
        return new Intent(Intent.ACTION_BOOT_COMPLETED);
    }

    /**
     * O pareamento de uma loja como ele chega de uma versao anterior: o segredo em claro
     * no arquivo de antes, que o cofre migra na primeira leitura. E assim que o celular
     * atualizado continua pareado depois de religar, sem o dono refazer nada.
     */
    private void pareiaLojaAntiga(String origem) {
        String chave = chaveDePareamento();
        contexto.getSharedPreferences("pdv_sms_prefs", Context.MODE_PRIVATE).edit()
                .putString("gateway_shared_secret_" + origem.toLowerCase(Locale.US), chave)
                .apply();
        assertEquals("o pareamento gravado por uma versao anterior tem de ser lido",
                chave, new SmsPreferences(contexto).getGatewaySecretFor(origem));
    }

    /** Uma chave de pareamento de verdade: 32 bytes em base64, como o PDV manda. */
    private static String chaveDePareamento() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }
}