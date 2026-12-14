// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Activity;
import android.content.Context;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;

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
import org.robolectric.shadows.ShadowToast;

import java.security.SecureRandom;
import java.util.Calendar;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;

/**
 * As tres telas de configuracao lidas do jeito que a regra do acoplamento pede: com o
 * celular ligado ao Gaspar, o que veio do acoplamento e so para leitura; desligado, tudo
 * volta a ser editavel. E a saida existe no proprio lugar — o botao de desconectar —,
 * porque uma trava sem porta de saida prende o dono dentro dela.
 *
 * O que fica de fora da trava e conferido junto, para a regra nao virar jaula: a pausa do
 * envio, o QR de ligar de novo e os testes que nada gravam.
 *
 * A chave do aparelho so existe no celular: entra a cifra da banca. Nada de rede, nada
 * de celular, nada de senha em claro.
 */
@RunWith(RobolectricTestRunner.class)
public class TelasTravadasPeloPareamentoTest {

    private Context app;
    private MockedStatic<CifraDoKeystore> cifra;
    private MockedStatic<EmailKeystore> cofreEmail;
    private MockedStatic<WifiCredentialStore> cofreRede;
    /** O que o cofre da rede responde quando alguem tenta gravar uma rede nova. */
    private boolean redeGravada;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        redeGravada = false;
        cifra = Mockito.mockStatic(CifraDoKeystore.class);
        cifra.when(CifraDoKeystore::doAparelho).thenReturn(new CifraDaBanca("chave-da-banca"));
        cofreEmail = Mockito.mockStatic(EmailKeystore.class);
        cofreEmail.when(() -> EmailKeystore.temSenhaDeApp(any())).thenReturn(false);
        cofreEmail.when(() -> EmailKeystore.guardarSenhaDeApp(any(), anyString())).thenReturn(true);
        cofreRede = Mockito.mockStatic(WifiCredentialStore.class);
        cofreRede.when(() -> WifiCredentialStore.ssid(any(Context.class))).thenReturn(null);
        cofreRede.when(() -> WifiCredentialStore.temSenha(any(Context.class))).thenReturn(false);
        cofreRede.when(() -> WifiCredentialStore.senha(any(Context.class), anyBoolean())).thenReturn(null);
        cofreRede.when(() -> WifiCredentialStore.guardar(any(Context.class), anyString(), anyString()))
                .thenAnswer(chamada -> {
                    redeGravada = true;
                    return true;
                });
    }

    @After
    public void desliga() {
        cofreRede.close();
        cofreEmail.close();
        cifra.close();
    }

    // ------------------------------------------------------------------ painel principal

    @Test
    public void painelLigadoAoGasparTravaOCanalEAChaveDeLicenca() {
        pareia();
        ConfigActivity tela = abrePainel();

        assertTrue("o canal veio do acoplamento: ninguem mexe", travado(tela, R.id.switchCanalAvisa));
        assertTrue("a chave de licenca veio no QR: ninguem mexe", travado(tela, R.id.editChaveLicenca));
        assertTrue("sem campo para editar, guardar tambem fica fora", travado(tela, R.id.btnSalvarChave));
        assertEquals("a tela diz por que esta travada", View.VISIBLE, visibilidade(tela, R.id.cardTrava));
        assertEquals("o titulo da secao vai junto com o cartao", View.VISIBLE,
                visibilidade(tela, R.id.textTravaTitulo));
    }

    @Test
    public void painelDesligadoDoGasparDeixaTudoEditavel() {
        ConfigActivity tela = abrePainel();

        assertTrue("sem pareamento o lojista configura a mao",
                tela.findViewById(R.id.switchCanalAvisa).isEnabled());
        assertTrue(tela.findViewById(R.id.editChaveLicenca).isEnabled());
        assertTrue(tela.findViewById(R.id.btnSalvarChave).isEnabled());
        assertEquals("sem ligacao nao ha nada a explicar", View.GONE, visibilidade(tela, R.id.cardTrava));
        assertEquals("sem ligacao nao ha titulo de ligacao a mostra", View.GONE,
                visibilidade(tela, R.id.textTravaTitulo));
    }

    @Test
    public void ligadoAoGasparGuardarChaveDeLicencaNaoGraveNada() {
        pareia();
        ConfigActivity tela = abrePainel();
        ((EditText) tela.findViewById(R.id.editChaveLicenca)).setText(chaveDoMesCorrente());

        tela.findViewById(R.id.btnSalvarChave).performClick();

        assertNull("a trava vale na escrita, nao so no dedo", prefs().getChaveLicenca());
        assertEquals(tela.getString(R.string.config_trava_negada), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void ligadoAoGasparInterruptorDoCanalVoltaAoQueEstavaGuardado() {
        pareia();
        ConfigActivity tela = abrePainel();
        MemoriaDoCanal memoria = new MemoriaDoCanal(new PreferenciasDoCanal(app));
        assertFalse("o canal nasce desligado", memoria.estaLigado());

        ((Switch) tela.findViewById(R.id.switchCanalAvisa)).setChecked(true);

        assertFalse("nada se liga com a trava posta", memoria.estaLigado());
        assertFalse("o interruptor volta ao lugar de antes",
                ((Switch) tela.findViewById(R.id.switchCanalAvisa)).isChecked());
        assertEquals(tela.getString(R.string.config_trava_negada), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void pausaDoEnvioFicaLivreMesmoComATravaPosta() {
        pareia();
        ConfigActivity tela = abrePainel();

        assertTrue("pausar o envio e a saida de emergencia do dono",
                tela.findViewById(R.id.switchAtivo).isEnabled());

        ((Switch) tela.findViewById(R.id.switchAtivo)).setChecked(false);

        assertFalse("e continua funcionando com o celular ligado ao Gaspar", prefs().isAtivo());
    }

    @Test
    public void lerOQrDeLigarDeNovoFicaLivreMesmoComATravaPosta() {
        pareia();
        ConfigActivity tela = abrePainel();

        assertTrue("o caminho de parear nao pode ser travado",
                tela.findViewById(R.id.btnSetupQr).isEnabled());
        assertTrue(tela.findViewById(R.id.btnWifiManage).isEnabled());
        assertTrue(tela.findViewById(R.id.btnEmailManage).isEnabled());
    }

    @Test
    public void desconectarDevolveAEdicaoNoProprioLugar() {
        pareia();
        ConfigActivity tela = abrePainel();
        assertTrue("antes, esta travado", travado(tela, R.id.switchCanalAvisa));

        tela.findViewById(R.id.btnDesconectar).performClick();

        assertFalse("a chave de pareamento saiu do cofre", TravaDoPareamento.pareado(prefs()));
        assertTrue("a edicao volta sem fechar a tela", tela.findViewById(R.id.switchCanalAvisa).isEnabled());
        assertTrue("a chave de licenca volta a ser digitavel",
                tela.findViewById(R.id.editChaveLicenca).isFocusable());
        assertEquals("o cartao da ligacao some", View.GONE, visibilidade(tela, R.id.cardTrava));
        assertEquals(tela.getString(R.string.config_pareado_nenhum), lido(tela, R.id.textPareamento));
        assertEquals(tela.getString(R.string.config_trava_desconectado), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void desconectarTrazAEdicaoDeVoltaParaAsOutrasTelas() {
        pareia();
        ConfigActivity painel = abrePainel();
        painel.findViewById(R.id.btnDesconectar).performClick();

        EmailActivity email = Robolectric.buildActivity(EmailActivity.class).setup().get();
        WifiActivity rede = Robolectric.buildActivity(WifiActivity.class).setup().get();

        assertTrue("a caixa de e-mail volta a ser editavel", email.findViewById(R.id.editEmailUsuario).isEnabled());
        assertTrue("a rede da loja volta a ser editavel", rede.findViewById(R.id.editWifiSsid).isEnabled());
        assertEquals(View.GONE, visibilidade(email, R.id.textTravaAviso));
        assertEquals(View.GONE, visibilidade(rede, R.id.textTravaAviso));
    }

    // ------------------------------------------------------------------ ponte de e-mail

    @Test
    public void telaDeEmailLigadaAoGasparTravaACaixaInteira() {
        pareia();
        EmailActivity tela = Robolectric.buildActivity(EmailActivity.class).setup().get();

        assertTrue("quem liga a ponte e o computador", travado(tela, R.id.switchEmailAtiva));
        for (int id : new int[]{R.id.editEmailUsuario, R.id.editEmailSenha, R.id.editEmailEntrada,
                R.id.editEmailEntradaPorta, R.id.editEmailSaida, R.id.editEmailSaidaPorta,
                R.id.editEmailCaixa}) {
            assertTrue("campo da caixa " + id + " veio do acoplamento", travado(tela, id));
        }
        assertTrue("sem campo para editar, guardar fica fora", travado(tela, R.id.btnEmailSalvar));
        assertEquals("a tela diz por que esta travada", View.VISIBLE, visibilidade(tela, R.id.textTravaAviso));
    }

    @Test
    public void telaDeEmailDesligadaDoGasparDeixaACaixaEditavel() {
        EmailActivity tela = Robolectric.buildActivity(EmailActivity.class).setup().get();

        assertTrue(tela.findViewById(R.id.switchEmailAtiva).isEnabled());
        assertTrue(tela.findViewById(R.id.editEmailUsuario).isEnabled());
        assertTrue(tela.findViewById(R.id.editEmailSenha).isEnabled());
        assertTrue(tela.findViewById(R.id.btnEmailSalvar).isEnabled());
        assertEquals(View.GONE, visibilidade(tela, R.id.textTravaAviso));
    }

    @Test
    public void emailLigadoAoGasparGuardarDadosDaCaixaNaoGraveNada() {
        pareia();
        EmailActivity tela = Robolectric.buildActivity(EmailActivity.class).setup().get();
        ((EditText) tela.findViewById(R.id.editEmailUsuario)).setText("outra@outra.local");

        tela.findViewById(R.id.btnEmailSalvar).performClick();

        assertEquals("a trava vale na escrita, nao so no dedo", "",
                new EmailPreferencias(app).usuario());
        assertEquals(tela.getString(R.string.config_trava_negada), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void emailLigadoAoGasparInterruptorDaPonteVoltaAoQueEstava() {
        pareia();
        EmailActivity tela = Robolectric.buildActivity(EmailActivity.class).setup().get();

        ((Switch) tela.findViewById(R.id.switchEmailAtiva)).setChecked(true);

        assertFalse("ninguem liga a ponte com a trava posta", new EmailPreferencias(app).estaAtiva());
        assertFalse("o interruptor volta ao lugar de antes",
                ((Switch) tela.findViewById(R.id.switchEmailAtiva)).isChecked());
        assertEquals(tela.getString(R.string.config_trava_negada), ShadowToast.getTextOfLatestToast());
    }

    // ------------------------------------------------------------------ rede da loja

    @Test
    public void telaDeRedeLigadaAoGasparTravaRedeESenha() {
        pareia();
        WifiActivity tela = Robolectric.buildActivity(WifiActivity.class).setup().get();

        assertTrue("a rede veio do acoplamento", travado(tela, R.id.editWifiSsid));
        assertTrue("a senha da rede veio do acoplamento", travado(tela, R.id.editWifiSenha));
        assertTrue("sem campo para editar, guardar fica fora", travado(tela, R.id.btnWifiSalvar));
        assertEquals("a tela diz por que esta travada", View.VISIBLE, visibilidade(tela, R.id.textTravaAviso));
    }

    @Test
    public void telaDeRedeDesligadaDoGasparDeixaRedeEditavel() {
        WifiActivity tela = Robolectric.buildActivity(WifiActivity.class).setup().get();

        assertTrue(tela.findViewById(R.id.editWifiSsid).isEnabled());
        assertTrue(tela.findViewById(R.id.editWifiSenha).isEnabled());
        assertTrue(tela.findViewById(R.id.btnWifiSalvar).isEnabled());
        assertEquals(View.GONE, visibilidade(tela, R.id.textTravaAviso));
    }

    @Test
    public void redeLigadaAoGasparGuardarRedeNovaNaoGraveNada() {
        pareia();
        WifiActivity tela = Robolectric.buildActivity(WifiActivity.class).setup().get();
        ((EditText) tela.findViewById(R.id.editWifiSsid)).setText("Outra Rede");
        ((EditText) tela.findViewById(R.id.editWifiSenha)).setText("senha-forte-123");

        tela.findViewById(R.id.btnWifiSalvar).performClick();

        assertFalse("a trava vale na escrita, nao so no dedo", redeGravada);
        assertEquals(tela.getString(R.string.config_trava_negada), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void redeLigadaAoGasparMostrarCopiarETestarSeguemLivres() {
        pareia();
        WifiActivity tela = Robolectric.buildActivity(WifiActivity.class).setup().get();

        assertTrue("mostrar a senha nao muda a configuracao",
                tela.findViewById(R.id.btnWifiMostrar).isEnabled());
        assertTrue("copiar a senha nao muda a configuracao",
                tela.findViewById(R.id.btnWifiCopiar).isEnabled());
        assertTrue("testar a ligacao so pergunta", tela.findViewById(R.id.btnWifiTestar).isEnabled());
    }

    // ------------------------------------------------------------------ miudezas

    private ConfigActivity abrePainel() {
        ActivityController<ConfigActivity> controlador = Robolectric.buildActivity(ConfigActivity.class);
        return controlador.setup().get();
    }

    private void pareia() {
        prefs().setGatewaySharedSecret(chaveBase64());
    }

    private SmsPreferences prefs() {
        return new SmsPreferences(app);
    }

    /** O controle esta fora do alcance do dedo: desligado, sem foco e sem cursor. */
    private static boolean travado(Activity tela, int id) {
        View controle = tela.findViewById(id);
        assertNotNull("a tela tem de ter a vista " + id, controle);
        if (controle instanceof EditText) {
            EditText campo = (EditText) controle;
            return !campo.isEnabled() && !campo.isFocusable() && !campo.isFocusableInTouchMode()
                    && !campo.isCursorVisible();
        }
        return !controle.isEnabled();
    }

    private static int visibilidade(Activity tela, int id) {
        View vista = tela.findViewById(id);
        assertNotNull("a tela tem de ter a vista " + id, vista);
        return vista.getVisibility();
    }

    private static String lido(Activity tela, int id) {
        TextView vista = (TextView) tela.findViewById(id);
        assertNotNull("a tela tem de ter a vista " + id, vista);
        return vista.getText().toString();
    }

    /** Chave no formato da casa para o mes que esta correndo, para a licencia nao vencer no meio do teste. */
    private static String chaveDoMesCorrente() {
        Calendar agora = Calendar.getInstance(Locale.US);
        return String.format(Locale.US, "CC-%04d%02d-abcd1234",
                agora.get(Calendar.YEAR), agora.get(Calendar.MONTH) + 1);
    }

    /** Uma chave de pareamento de verdade: 32 bytes em base64, como o PDV manda. */
    private static String chaveBase64() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }
}