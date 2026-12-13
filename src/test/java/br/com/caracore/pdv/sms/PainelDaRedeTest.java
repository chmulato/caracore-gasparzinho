// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowClipboardManager;
import org.robolectric.shadows.ShadowToast;

import java.net.ServerSocket;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.robolectric.Shadows.shadowOf;

/**
 * O painel da rede da loja. A senha do roteador mora cifrado neste celular e so sai dela
 * depois que o dono confirma que e ele; o QR leva a mesma senha para outro aparelho; e o
 * botao de testar diz a verdade sobre o computador do PDV. Aqui o que se confere e cada
 * uma dessas promessas, com a rede guardada fingida e um servidor de mentira na propria
 * maquina: nada de roteador, nada de celular.
 */
@RunWith(RobolectricTestRunner.class)
public class PainelDaRedeTest {

    private static final String REDE = "Loja da Rua";
    private static final String SENHA = "senha-forte-123";

    private Context app;
    private MockedStatic<WifiCredentialStore> cofre;
    private MockedStatic<DeviceAuth> autorizacao;
    private DeviceAuth.Callback capturada;
    private ActivityController<WifiActivity> controlador;

    private String ssidGuardada;
    private String senhaGuardada;
    private boolean senhaPresente;
    private boolean guardarDeuCerto;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        ssidGuardada = null;
        senhaGuardada = null;
        senhaPresente = false;
        guardarDeuCerto = true;
        ShadowClipboardManager.reset();

        // A chave da rede da loja e do Android Keystore, que so existe no aparelho.
        cofre = Mockito.mockStatic(WifiCredentialStore.class);
        cofre.when(() -> WifiCredentialStore.ssid(any(Context.class))).thenAnswer(c -> ssidGuardada);
        cofre.when(() -> WifiCredentialStore.temSenha(any(Context.class))).thenAnswer(c -> senhaPresente);
        cofre.when(() -> WifiCredentialStore.senha(any(Context.class), anyBoolean()))
                .thenAnswer(c -> senhaPresente ? senhaGuardada : null);
        cofre.when(() -> WifiCredentialStore.guardar(any(Context.class), anyString(), anyString()))
                .thenAnswer(c -> {
                    if (guardarDeuCerto) {
                        ssidGuardada = c.getArgument(1);
                        senhaGuardada = c.getArgument(2);
                        senhaPresente = true;
                    }
                    return guardarDeuCerto;
                });

        autorizacao = Mockito.mockStatic(DeviceAuth.class);
        autorizacao.when(() -> DeviceAuth.confirmar(any(FragmentActivity.class), anyString(), anyString(),
                any(DeviceAuth.Callback.class))).thenAnswer(chamada -> {
            capturada = chamada.getArgument(3);
            return null;
        });
    }

    @After
    public void desliga() {
        autorizacao.close();
        cofre.close();
    }

    // ------------------------------------------------------------------ abrir e mostrar

    @Test
    public void telaAbertaMostraARedeGuardadaEScondeASenha() {
        ssidGuardada = REDE;
        senhaPresente = true;
        senhaGuardada = SENHA;

        WifiActivity tela = abre();

        assertEquals(REDE, texto(tela, R.id.editWifiSsid));
        assertEquals("a senha guardada nunca aparece em claro sem pedido do dono",
                tela.getString(R.string.wifi_senha_mascarada), texto(tela, R.id.textWifiGuardada));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiAviso));
        assertEquals(View.GONE, visibilidade(tela, R.id.imgWifiQr));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiQrAjuda));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiTeste));
    }

    @Test
    public void telaAbertaSemRedeGuardadaDeixaOCampoVazio() {
        WifiActivity tela = abre();

        assertEquals("", texto(tela, R.id.editWifiSsid));
        assertEquals(tela.getString(R.string.wifi_nenhuma_senha), texto(tela, R.id.textWifiGuardada));
    }

    // ------------------------------------------------------------------ guardar

    @Test
    public void guardarSemNomeDeRedeRecusaENaoGrava() {
        WifiActivity tela = abre();
        escreve(tela, R.id.editWifiSsid, "");
        escreve(tela, R.id.editWifiSenha, SENHA);

        botao(tela, R.id.btnWifiSalvar).performClick();

        assertEquals(tela.getString(R.string.wifi_invalido), ShadowToast.getTextOfLatestToast());
        cofre.verify(() -> WifiCredentialStore.guardar(any(Context.class), anyString(), anyString()), never());
        assertFalse(senhaPresente);
    }

    @Test
    public void guardarComSenhaCurtaDemaisRecusa() {
        WifiActivity tela = abre();
        escreve(tela, R.id.editWifiSsid, REDE);
        escreve(tela, R.id.editWifiSenha, "1234567");

        botao(tela, R.id.btnWifiSalvar).performClick();

        assertEquals(tela.getString(R.string.wifi_invalido), ShadowToast.getTextOfLatestToast());
        cofre.verify(() -> WifiCredentialStore.guardar(any(Context.class), anyString(), anyString()), never());
    }

    @Test
    public void guardarComSenhaLongaDemaisRecusa() {
        WifiActivity tela = abre();
        escreve(tela, R.id.editWifiSsid, REDE);
        StringBuilder longa = new StringBuilder();
        for (int i = 0; i < 64; i++) {
            longa.append('x');
        }
        escreve(tela, R.id.editWifiSenha, longa.toString());

        botao(tela, R.id.btnWifiSalvar).performClick();

        assertEquals(tela.getString(R.string.wifi_invalido), ShadowToast.getTextOfLatestToast());
        cofre.verify(() -> WifiCredentialStore.guardar(any(Context.class), anyString(), anyString()), never());
    }

    @Test
    public void guardarComSenhaDeOitoPassaELimpaACaixa() {
        WifiActivity tela = abre();
        escreve(tela, R.id.editWifiSsid, REDE);
        escreve(tela, R.id.editWifiSenha, "senha123");

        botao(tela, R.id.btnWifiSalvar).performClick();

        assertEquals("senha123", senhaGuardada);
        assertEquals(REDE, ssidGuardada);
        assertEquals("a senha sai da caixa depois de guardada", "", texto(tela, R.id.editWifiSenha));
        assertEquals(tela.getString(R.string.wifi_salvo), ShadowToast.getTextOfLatestToast());
        assertEquals(tela.getString(R.string.wifi_senha_mascarada), texto(tela, R.id.textWifiGuardada));
    }

    @Test
    public void guardarQueRecusaDeixaASenhaNaCaixa() {
        guardarDeuCerto = false;
        WifiActivity tela = abre();
        escreve(tela, R.id.editWifiSsid, REDE);
        escreve(tela, R.id.editWifiSenha, SENHA);

        botao(tela, R.id.btnWifiSalvar).performClick();

        assertFalse("o que nao foi guardado nao pode aparecer como guardado", senhaPresente);
        assertEquals("sem guarda a caixa continua com o que o dono digitou", SENHA, texto(tela, R.id.editWifiSenha));
        assertEquals("o painel nao pode dizer que ha senha guardada quando nao ha",
                tela.getString(R.string.wifi_nenhuma_senha), texto(tela, R.id.textWifiGuardada));
    }

    // ------------------------------------------------------------------ revelar e copiar

    @Test
    public void revelarSemSenhaGuardadaNemPerguntaAoDono() {
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiMostrar).performClick();

        assertEquals(tela.getString(R.string.wifi_nenhuma_senha), ShadowToast.getTextOfLatestToast());
        autorizacao.verify(() -> DeviceAuth.confirmar(any(FragmentActivity.class), anyString(), anyString(),
                any(DeviceAuth.Callback.class)), never());
        assertEquals("sem senha guardada o painel diz isso em vez de mostrar mascara",
                tela.getString(R.string.wifi_nenhuma_senha), texto(tela, R.id.textWifiGuardada));
    }

    @Test
    public void revelarSemTravaNoAparelhoRecusa() {
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(false);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiMostrar).performClick();

        assertEquals("sem trava o celular na rua devolve a senha para qualquer um",
                tela.getString(R.string.wifi_sem_trava), ShadowToast.getTextOfLatestToast());
        autorizacao.verify(() -> DeviceAuth.confirmar(any(FragmentActivity.class), anyString(), anyString(),
                any(DeviceAuth.Callback.class)), never());
    }

    @Test
    public void revelarComAutorizacaoMostraESomeEmTrintaSegundos() {
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiMostrar).performClick();
        assertNotNull("o dono tem de confirmar antes de a senha aparecer", capturada);
        capturada.onSuccess("biometria");

        assertEquals(SENHA, texto(tela, R.id.textWifiGuardada));
        assertEquals(tela.getString(R.string.wifi_revelada_aviso), texto(tela, R.id.textWifiAviso));
        assertEquals(View.VISIBLE, visibilidade(tela, R.id.textWifiAviso));

        shadowOf(Looper.getMainLooper()).idleFor(31, TimeUnit.SECONDS);

        assertEquals("a senha some da tela depois de trinta segundos",
                tela.getString(R.string.wifi_senha_mascarada), texto(tela, R.id.textWifiGuardada));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiAviso));
    }

    @Test
    public void revelarComAutorizacaoCanceladaDeixaATelaComoEstava() {
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiMostrar).performClick();
        assertNotNull(capturada);
        capturada.onCancelado();

        assertEquals(tela.getString(R.string.wifi_autorizacao_cancelada), ShadowToast.getTextOfLatestToast());
        assertEquals(tela.getString(R.string.wifi_senha_mascarada), texto(tela, R.id.textWifiGuardada));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiAviso));
    }

    @Test
    public void copiarComAutorizacaoLevaParaAAreaEsomeEmSessentaSegundos() {
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiCopiar).performClick();
        assertNotNull(capturada);
        capturada.onSuccess("biometria");

        ClipboardManager area = (ClipboardManager) tela.getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = area.getPrimaryClip();
        assertNotNull("a senha tem de chegar na area de transferencia", clip);
        assertEquals(1, clip.getItemCount());
        assertEquals(SENHA, clip.getItemAt(0).getText().toString());
        assertEquals(tela.getString(R.string.wifi_copiado), ShadowToast.getTextOfLatestToast());

        shadowOf(Looper.getMainLooper()).idleFor(61, TimeUnit.SECONDS);

        assertFalse("a senha nao pode ficar na area de transferencia para sempre", area.hasPrimaryClip());
    }

    @Test
    public void copiarSemSenhaGuardadaNaoMexaNaArea() {
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiCopiar).performClick();

        assertEquals(tela.getString(R.string.wifi_nenhuma_senha), ShadowToast.getTextOfLatestToast());
        ClipboardManager area = (ClipboardManager) tela.getSystemService(Context.CLIPBOARD_SERVICE);
        assertFalse(area.hasPrimaryClip());
    }

    // ------------------------------------------------------------------ QR

    @Test
    public void qrComAutorizacaoDesenhaAAeituraParaOutroAparelho() throws Exception {
        ssidGuardada = REDE;
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiQr).performClick();
        assertNotNull(capturada);
        capturada.onSuccess("biometria");

        ImageView imagem = (ImageView) tela.findViewById(R.id.imgWifiQr);
        Bitmap bitmap = ((BitmapDrawable) imagem.getDrawable()).getBitmap();
        assertNotNull("o QR tem de ser desenhado", bitmap);
        assertEquals(640, bitmap.getWidth());
        assertEquals(640, bitmap.getHeight());
        assertEquals(View.VISIBLE, visibilidade(tela, R.id.imgWifiQr));
        assertEquals(View.VISIBLE, visibilidade(tela, R.id.textWifiQrAjuda));
        assertEquals(tela.getString(R.string.config_wifi_rede_guardada, REDE), ShadowToast.getTextOfLatestToast());

        shadowOf(Looper.getMainLooper()).idleFor(61, TimeUnit.SECONDS);

        assertEquals("o QR nao pode ficar na tela para sempre", View.GONE, visibilidade(tela, R.id.imgWifiQr));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiQrAjuda));
    }

    @Test
    public void qrSemSenhaGuardadaNaoDesenhaNada() {
        ssidGuardada = REDE;
        senhaPresente = true;
        senhaGuardada = null;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiQr).performClick();
        capturada.onSuccess("biometria");

        assertEquals(View.GONE, visibilidade(tela, R.id.imgWifiQr));
        assertEquals(View.GONE, visibilidade(tela, R.id.textWifiQrAjuda));
    }

    // ------------------------------------------------------------------ testar ligacao

    @Test
    public void testarSemPareamentoDizParaConfigurarPrimeiro() {
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiTestar).performClick();

        assertEquals(tela.getString(R.string.wifi_teste_sem_pareamento), texto(tela, R.id.textWifiTeste));
        assertEquals(View.VISIBLE, visibilidade(tela, R.id.textWifiTeste));
        assertTrue("sem conversa iniciada o botao nao pode ficar preso",
                botao(tela, R.id.btnWifiTestar).isEnabled());
    }

    @Test
    public void testarComComputadorNoArRespondeEDevolveOBotao() throws Exception {
        try (ServerSocket escuta = new ServerSocket(0)) {
            new SmsPreferences(app).setPdvBaseUrl("http://127.0.0.1:" + escuta.getLocalPort());
            WifiActivity tela = abre();

            botao(tela, R.id.btnWifiTestar).performClick();
            assertFalse("enquanto testa o botao fica fechado", botao(tela, R.id.btnWifiTestar).isEnabled());

            esperarResultado(tela, "Computador respondeu em");
            String dito = texto(tela, R.id.textWifiTeste);
            assertTrue("a resposta tem de dizer para onde: " + dito,
                    dito.contains("127.0.0.1:" + escuta.getLocalPort()));
            assertTrue("o botao volta a ficar disponivel", botao(tela, R.id.btnWifiTestar).isEnabled());
        }
    }

    @Test
    public void testarComComputadorDesligadoDizQueNadaResponde() throws Exception {
        new SmsPreferences(app).setPdvBaseUrl("http://127.0.0.1:1");
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiTestar).performClick();

        esperarResultado(tela, "Sem resposta do computador em 127.0.0.1:1");
        assertTrue("o botao volta a ficar disponivel", botao(tela, R.id.btnWifiTestar).isEnabled());
    }

    @Test
    public void testarComEnderecoQuebradoMostraOEnderecoCru() throws Exception {
        new SmsPreferences(app).setPdvBaseUrl("endereco-sem-protocolo");
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiTestar).performClick();

        esperarResultado(tela, "endereco-sem-protocolo");
    }

    @Test
    public void voltarFechaOPainelESuspendeoQueEstavaAgendado() {
        senhaPresente = true;
        senhaGuardada = SENHA;
        trava(true);
        WifiActivity tela = abre();

        botao(tela, R.id.btnWifiMostrar).performClick();
        capturada.onSuccess("biometria");
        botao(tela, R.id.btnWifiVoltar).performClick();
        controlador.destroy();

        assertTrue(tela.isFinishing());
    }

    // ------------------------------------------------------------------ miudezas

    private WifiActivity abre() {
        controlador = Robolectric.buildActivity(WifiActivity.class);
        return controlador.setup().get();
    }

    private void trava(boolean temTrava) {
        KeyguardManager km = (KeyguardManager) app.getSystemService(Context.KEYGUARD_SERVICE);
        assertNotNull("a maquina de testes nao tem keyguard", km);
        shadowOf(km).setIsDeviceSecure(temTrava);
    }

    private void esperarResultado(WifiActivity tela, String trecho) throws InterruptedException {
        TextView alvo = (TextView) tela.findViewById(R.id.textWifiTeste);
        long prazo = System.currentTimeMillis() + 15_000L;
        while (!textoDe(alvo).contains(trecho) && System.currentTimeMillis() < prazo) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(20L);
        }
        assertTrue("o teste de ligacao nao chegou em: " + trecho + " (dito: " + textoDe(alvo) + ")",
                textoDe(alvo).contains(trecho));
    }

    private static Button botao(WifiActivity tela, int id) {
        Button alvo = (Button) tela.findViewById(id);
        assertNotNull("a tela nao tem o botao " + id, alvo);
        return alvo;
    }

    private static void escreve(WifiActivity tela, int id, String valor) {
        EditText campo = (EditText) tela.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, campo);
        campo.setText(valor);
    }

    private static int visibilidade(WifiActivity tela, int id) {
        View alvo = tela.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, alvo);
        return alvo.getVisibility();
    }

    private static String texto(WifiActivity tela, int id) {
        TextView alvo = (TextView) tela.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, alvo);
        return textoDe(alvo);
    }

    private static String textoDe(TextView alvo) {
        CharSequence bruto = alvo.getText();
        return bruto == null ? "" : bruto.toString();
    }
}