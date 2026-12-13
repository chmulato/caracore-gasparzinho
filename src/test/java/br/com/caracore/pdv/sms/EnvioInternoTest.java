// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.telephony.SmsManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowToast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.robolectric.Shadows.shadowOf;

/**
 * O envio feito pela propria tela, que o manifesto declara nao exportada: ninguem de fora
 * aciona esta porta. Aqui o que se confere e que o celular so manda o que o dono pode
 * mandar: numero e corpo obrigatorios, numero limpo antes de sair, corpo dentro do teto,
 * app desligado recusa, cota do dia esgotada recusa, permissao pedida antes do envio e
 * radio que quebrou nao derruba a tela. O radio e um simulacro: nada de operadora.
 */
@RunWith(RobolectricTestRunner.class)
public class EnvioInternoTest {

    private static final String NUMERO = "+5541999998888";
    private static final String LIMPO = "41999998888";
    private static final String CORPO = "Sangria autorizada no caixa 2.";

    private Application app;
    private MockedStatic<SmsManager> radio;
    private SmsManager fingido;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        fingido = Mockito.mock(SmsManager.class);
        radio = Mockito.mockStatic(SmsManager.class);
        radio.when(SmsManager::getDefault).thenReturn(fingido);
    }

    @After
    public void desliga() {
        radio.close();
    }

    // ------------------------------------------------------------------ recusas da porta

    @Test
    public void semNumeroENemCorpoRecusaSemTocarNoRadio() {
        SendSmsActivity tela = monta(null, null, true);

        assertTrue("tela que recusou nao pode ficar aberta", tela.isFinishing());
        assertEquals("Acionamento externo desativado", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void numeroSoComEspacoRecusado() {
        SendSmsActivity tela = monta("   ", CORPO, true);

        assertEquals("Acionamento externo desativado", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void numeroCurtoRecusado() {
        SendSmsActivity tela = monta("123456789", CORPO, true);

        assertTrue(tela.isFinishing());
        assertEquals("Número inválido", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void numeroLongoDemaisRecusado() {
        SendSmsActivity tela = monta(repete('9', 16), CORPO, true);

        assertEquals("Número inválido", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void corpoAcimaDoTetoRecusado() {
        SendSmsActivity tela = monta(NUMERO, repete('a', 481), true);

        assertEquals("Mensagem acima de 480 caracteres", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    // ------------------------------------------------------------------ o que passa

    @Test
    public void corpoNoTetoDeQuatrocentosEOitentaPassa() {
        String noTeto = repete('b', 480);
        SendSmsActivity tela = monta(NUMERO, noTeto, true);

        verify(fingido).sendTextMessage(eq(NUMERO), isNull(), eq(noTeto), isNull(), isNull());
        assertEquals("SMS enviado", ShadowToast.getTextOfLatestToast());
        assertTrue(tela.isFinishing());
    }

    @Test
    public void numeroComPontuacaoELimpoAntesDeSairDoCelular() {
        SendSmsActivity tela = monta("(41) 99999-8888", CORPO, true);

        verify(fingido).sendTextMessage(eq(LIMPO), isNull(), eq(CORPO), isNull(), isNull());
        assertEquals("SMS enviado", ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void comPermissaoJaConcedidaEnviaNaPrimeiraChamada() {
        SendSmsActivity tela = monta(NUMERO, CORPO, true);

        verify(fingido).sendTextMessage(eq(NUMERO), isNull(), eq(CORPO), isNull(), isNull());
        semPedidoDePermissao(tela);
    }

    // ------------------------------------------------------------------ trancas do celular

    @Test
    public void appDesligadoNoPainelRecusaSemEncostarNoRadio() {
        new SmsPreferences(app).setAtivo(false);

        SendSmsActivity tela = monta(NUMERO, CORPO, true);

        assertTrue(tela.isFinishing());
        assertEquals("App desativado. Ative em Configurações.", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void cotaDoDiaEsgotadaNaoEnvia() {
        SmsPreferences prefs = new SmsPreferences(app);
        int gastas = 0;
        while (gastas < SmsPreferences.DAILY_LIMIT && prefs.consumeSmsQuota()) {
            gastas++;
        }
        assertFalse("a cota do dia tinha de se esgotar nesta maquina", prefs.consumeSmsQuota());
        assertEquals(SmsPreferences.DAILY_LIMIT, gastas);

        SendSmsActivity tela = monta(NUMERO, CORPO, true);

        assertTrue(tela.isFinishing());
        assertEquals("Aguarde o próximo dia para enviar mais SMS", ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void semPermissaoAPedeAntesEDepoisRecusaSemEnviar() {
        SendSmsActivity tela = monta(NUMERO, CORPO, false);

        assertFalse("a tela espera a resposta da permissao", tela.isFinishing());
        ShadowActivity.PermissionsRequest pedido = shadowOf(tela).getLastRequestedPermission();
        assertNotNull("o celular tem de pedir a permissao de envio", pedido);
        assertEquals(1, pedido.requestedPermissions.length);
        assertEquals(Manifest.permission.SEND_SMS, pedido.requestedPermissions[0]);

        tela.onRequestPermissionsResult(pedido.requestCode, pedido.requestedPermissions,
                new int[]{PackageManager.PERMISSION_DENIED});

        assertTrue(tela.isFinishing());
        assertEquals("Permissão Enviar e receber SMS negada. Ative em Configurações do app.",
                ShadowToast.getTextOfLatestToast());
        semEnvio();
    }

    @Test
    public void permissaoConcedidaDepoisDePedirEnvia() {
        SendSmsActivity tela = monta(NUMERO, CORPO, false);

        ShadowActivity.PermissionsRequest pedido = shadowOf(tela).getLastRequestedPermission();
        assertNotNull(pedido);
        tela.onRequestPermissionsResult(pedido.requestCode, pedido.requestedPermissions,
                new int[]{PackageManager.PERMISSION_GRANTED});

        verify(fingido).sendTextMessage(eq(NUMERO), isNull(), eq(CORPO), isNull(), isNull());
        assertTrue(tela.isFinishing());
    }

    @Test
    public void respostaDeOutroPedidoNaoEnviaNada() {
        SendSmsActivity tela = monta(NUMERO, CORPO, false);

        ShadowActivity.PermissionsRequest pedido = shadowOf(tela).getLastRequestedPermission();
        assertNotNull(pedido);
        tela.onRequestPermissionsResult(pedido.requestCode + 1, pedido.requestedPermissions,
                new int[]{PackageManager.PERMISSION_GRANTED});

        assertTrue("codigo estranho fecha a tela sem decidir nada", tela.isFinishing());
        semEnvio();
    }

    @Test
    public void radioQuebradoNaoDerrubaATela() {
        Mockito.doThrow(new IllegalStateException("radio quebrou")).when(fingido)
                .sendTextMessage(any(), any(), any(), any(), any());

        SendSmsActivity tela = monta(NUMERO, CORPO, true);

        assertTrue("a tela fecha mesmo com o radio quebrado", tela.isFinishing());
        assertEquals("Falha ao enviar SMS. Tente novamente.", ShadowToast.getTextOfLatestToast());
    }

    // ------------------------------------------------------------------ miudezas

    private SendSmsActivity monta(String numero, String corpo, boolean permissaoConcedida) {
        if (permissaoConcedida) {
            shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS);
        } else {
            shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS);
        }
        Intent intent = new Intent(app, SendSmsActivity.class);
        if (numero != null) {
            intent.putExtra("number", numero);
        }
        if (corpo != null) {
            intent.putExtra("body", corpo);
        }
        return Robolectric.buildActivity(SendSmsActivity.class, intent).setup().get();
    }

    private void semEnvio() {
        verify(fingido, never()).sendTextMessage(any(), any(), any(), any(), any());
    }

    private void semPedidoDePermissao(SendSmsActivity tela) {
        ShadowActivity.PermissionsRequest pedido = shadowOf(tela).getLastRequestedPermission();
        assertTrue("com a permissao de fabrica a tela nao precisa pedir nada de novo",
                pedido == null || pedido.requestedPermissions.length == 0);
    }

    private static String repete(char letra, int vezes) {
        StringBuilder sb = new StringBuilder(vezes);
        for (int i = 0; i < vezes; i++) {
            sb.append(letra);
        }
        return sb.toString();
    }
}