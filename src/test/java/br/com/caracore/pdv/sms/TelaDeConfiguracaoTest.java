// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.Manifest;
import android.app.AlertDialog;
import android.app.BackgroundServiceStartNotAllowedException;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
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
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowPowerManager;
import org.robolectric.shadows.ShadowToast;

import java.security.SecureRandom;
import java.util.Calendar;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.robolectric.Shadows.shadowOf;

/**
 * O painel que o dono do celular abre para ligar e desligar a loja. Cada botao desta tela
 * e uma promessa: guardar a chave, abrir a tela do lugar, dizer na letra se o sigilo esta
 * de pe, se a licencia vale e se o ultimo backup deu certo. Aqui o que se confere e que a
 * tela cumpre essas promessas e grava o que a pessoa decidiu, sem rede e sem celular.
 */
@RunWith(RobolectricTestRunner.class)
public class TelaDeConfiguracaoTest {

    private MockedStatic<CifraDoKeystore> cofre;
    private ActivityController<ConfigActivity> controlador;
    private ConfigActivity tela;

    @Before
    public void liga() {
        // a chave do aparelho so existe no celular: na maquina entra a cifra da banca,
        // que e a mesma casa de formato e guarda o segredo de verdade
        cofre = Mockito.mockStatic(CifraDoKeystore.class);
        cofre.when(() -> CifraDoKeystore.doAparelho()).thenReturn(new CifraDaBanca("chave-da-banca"));
        controlador = Robolectric.buildActivity(ConfigActivity.class);
    }

    @After
    public void desliga() {
        cofre.close();
    }

    @Test
    public void telaAbertaMostraAVersaoEOSitioDeCadaCartao() {
        tela = controlador.setup().get();

        assertFalse("a tela nao pode nascer morta", tela.isFinishing());
        assertTrue("a versao instalada tem de aparecer no rodape",
                texto(R.id.textVersao).contains(BuildConfig.VERSION_NAME));
        assertEquals("o envio nasce ligado e o cartao diz isso",
                tela.getString(R.string.config_status_ativo), texto(R.id.textStatus));
        assertEquals(tela.getString(R.string.config_pareado_nenhum), texto(R.id.textPareamento));
        assertEquals(tela.getString(R.string.config_licenca_inativa), texto(R.id.textStatusLicenca));
        assertEquals(tela.getString(R.string.config_backup_status_nenhum), texto(R.id.textStatusBackupCard));
        assertEquals(tela.getString(R.string.config_backup_data_hora_nd), texto(R.id.textDataHoraBackupCard));
        assertEquals(tela.getString(R.string.config_email_off), texto(R.id.textEmailPainel));
        assertEquals(tela.getString(R.string.config_wifi_rede_nenhuma), texto(R.id.textWifiRede));
        assertEquals(tela.getString(R.string.config_canal_off), texto(R.id.textCanalEstado));
        assertEquals(View.GONE, tela.findViewById(R.id.cardCanalNovidade).getVisibility());
    }

    @Test
    public void ligarOLojanaTelaGravaEDizNaLetra() {
        prefs().setAtivo(false);
        tela = controlador.setup().get();

        ((Switch) tela.findViewById(R.id.switchAtivo)).setChecked(true);

        assertTrue("o que a pessoa ligados tem de ficar gravado", prefs().isAtivo());
        assertEquals(tela.getString(R.string.config_status_ativo), texto(R.id.textStatus));
        assertEquals(tela.getString(R.string.config_app_ativo_toast_ativado), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void desligarOLojanaTelaGravaEDizNaLetra() {
        prefs().setAtivo(true);
        tela = controlador.setup().get();

        ((Switch) tela.findViewById(R.id.switchAtivo)).setChecked(false);

        assertFalse("pausar pelo dono tem de ficar gravado", prefs().isAtivo());
        assertEquals(tela.getString(R.string.config_status_inativo), texto(R.id.textStatus));
        assertEquals(tela.getString(R.string.config_app_ativo_toast_desativado), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void confirmacaoLigadaNaTelaFicaGravadaEditaOCartao() {
        prefs().setConfirmacaoAtiva(false);
        tela = controlador.setup().get();

        ((Switch) tela.findViewById(R.id.switchConfirmacao)).setChecked(true);

        assertTrue("a decisao pelo celular so existe se ficar gravada", prefs().isConfirmacaoAtiva());
        assertEquals(tela.getString(R.string.config_confirmacao_status_on), texto(R.id.textConfirmacaoStatus));
    }

    @Test
    public void opcoesExtrasAbremEFecharNoLugarDoBotao() {
        tela = controlador.setup().get();
        View extras = tela.findViewById(R.id.maisOpcoes);
        Button botao = tela.findViewById(R.id.btnMaisOpcoes);
        boolean antes = extras.getVisibility() == View.VISIBLE;

        botao.performClick();
        assertNotEquals("o botao tem de inverter o cartao de opcoes", antes,
                extras.getVisibility() == View.VISIBLE);
        assertEquals("o botao passa a dizer o que faz depois do clique",
                antes ? tela.getString(R.string.config_mais_opcoes)
                     : tela.getString(R.string.config_menos_opcoes),
                botao.getText().toString());

        botao.performClick();
        assertEquals("clicar de novo volta ao lugar de antes", antes,
                extras.getVisibility() == View.VISIBLE);
    }

    @Test
    public void licencaDigitadaComoSmsEGuardadaNoFormatoDaCasa() {
        tela = controlador.setup().get();
        String chave = chaveDoMesCorrente();

        campo(R.id.editChaveLicenca).setText("CC-LICENSE: " + chave);
        tela.findViewById(R.id.btnSalvarChave).performClick();

        assertEquals("a chave sai do SMS inteira e entra limpa", chave, prefs().getChaveLicenca());
        assertEquals(chave, ((EditText) tela.findViewById(R.id.editChaveLicenca)).getText().toString());
        assertEquals(tela.getString(R.string.config_licenca_chave_salva), ShadowToast.getTextOfLatestToast());
        assertEquals("licenca do mes corrente vale o envio",
                tela.getString(R.string.config_licenca_ativa), texto(R.id.textStatusLicenca));
    }

    @Test
    public void licencaForaDoFormatoDaCasaNaoEGuardada() {
        tela = controlador.setup().get();

        campo(R.id.editChaveLicenca).setText("isto nao e chave");
        tela.findViewById(R.id.btnSalvarChave).performClick();

        assertNull("chave que nao e a da casa nao entra", prefs().getChaveLicenca());
        assertEquals(tela.getString(R.string.config_licenca_chave_invalida), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void tokenDeBackupApareceNaTelaEVaParaAAreaDeTransferencia() {
        tela = controlador.setup().get();
        String token = prefs().getBackupToken();

        assertNotNull("o painel nasce com um token de backup para o dono anotar", token);
        assertTrue("o token tem de aparecer na tela", texto(R.id.textBackupToken).contains(token));

        tela.findViewById(R.id.btnCopiarToken).performClick();
        ClipboardManager clipboard = (ClipboardManager) tela.getSystemService(Context.CLIPBOARD_SERVICE);
        assertEquals(token, clipboard.getPrimaryClip().getItemAt(0).getText().toString());
        assertEquals(tela.getString(R.string.config_backup_token_copiado), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void backupDoBancoDizNaTelaSeDeuCertoOuDeuErrado() {
        prefs().setLastBackupTimestamp("2026_12_09_10_00_00");
        prefs().setLastBackupStatus("OK");
        tela = controlador.setup().get();

        assertEquals(tela.getString(R.string.config_backup_status_ok), texto(R.id.textStatusBackupCard));
        assertTrue("a hora do ultimo backup tem de aparecer",
                texto(R.id.textDataHoraBackupCard).contains("2026_12_09_10_00_00"));

        prefs().setLastBackupStatus("ERRO");
        controlador = Robolectric.buildActivity(ConfigActivity.class);
        tela = controlador.setup().get();
        assertEquals(tela.getString(R.string.config_backup_status_erro), texto(R.id.textStatusBackupCard));
    }

    @Test
    public void semPareamentoAResumeNaoLigaOOuridorDaLoja() {
        tela = controlador.setup().get();

        assertEquals("sem chave de pareamento nao ha ouvidor para ligar",
                0, shadowOf(tela).getAllStartedServices().size());
    }

    @Test
    public void comPareamentoAResumeReligaOOuridorDaLojaEDizQuemEstaPareado() {
        pareia(PareamentoPorOrigem.PDV);
        tela = controlador.setup().get();

        assertEquals("o ouvidor da loja volta quando o painel reabre",
                1, shadowOf(tela).getAllStartedServices().size());
        assertEquals(GatewayListenerService.class.getName(),
                shadowOf(tela).getAllStartedServices().get(0).getComponent().getClassName());
        assertEquals(tela.getString(R.string.config_pareado_com, PareamentoPorOrigem.PDV),
                texto(R.id.textPareamento));
    }

    @Test
    public void osDoisProdutosPareadosSaoDitosNaTela() {
        pareia(PareamentoPorOrigem.PDV);
        pareia(PareamentoPorOrigem.HUB);
        tela = controlador.setup().get();

        assertEquals(tela.getString(R.string.config_pareado_com, "PDV e HUB"), texto(R.id.textPareamento));
    }

    @Test
    public void botaoDaChaveGuardaaOrigemEscolhidaELigaOOuridor() {
        tela = controlador.setup().get();
        String chave = chaveBase64();

        campo(R.id.editGatewaySecret).setText(chave);
        tela.findViewById(R.id.btnGatewayStart).performClick();

        assertEquals(chave, prefs().getGatewaySecretFor(PareamentoPorOrigem.PDV));
        assertEquals(tela.getString(R.string.config_gateway_iniciado), ShadowToast.getTextOfLatestToast());
        assertEquals("guardar a chave liga o ouvidor na hora",
                1, shadowOf(tela).getAllStartedServices().size());
    }

    @Test
    public void chaveApagadaDaTelaDespareiaALoja() {
        pareia(PareamentoPorOrigem.PDV);
        tela = controlador.setup().get();
        assertEquals("ao abrir com a loja pareada a tela deixa o ouvidor de pe",
                1, shadowOf(tela).getAllStartedServices().size());

        campo(R.id.editGatewaySecret).setText("");
        tela.findViewById(R.id.btnGatewayStart).performClick();

        assertNull("campo vazio apag o pareamento desta origem",
                prefs().getGatewaySecretFor(PareamentoPorOrigem.PDV));
        assertEquals(tela.getString(R.string.config_gateway_apagada), ShadowToast.getTextOfLatestToast());
        assertEquals("desparear nao liga um ouvidor que nao estava la",
                1, shadowOf(tela).getAllStartedServices().size());
    }

    @Test
    public void aOrigemEscolhidaNaTelaMostraAChaveDelaENadaDaOutra() {
        pareia(PareamentoPorOrigem.PDV, "chave-do-pdv");
        pareia(PareamentoPorOrigem.HUB, "chave-do-hub");
        tela = controlador.setup().get();
        EditText campo = tela.findViewById(R.id.editGatewaySecret);

        assertEquals("a tela nasce na origem do PDV", "chave-do-pdv", campo.getText().toString());

        ((RadioGroup) tela.findViewById(R.id.radioGatewayOrigem)).check(R.id.radioGatewayHub);
        assertEquals("trocar a origem troca a chave que a tela mostra", "chave-do-hub", campo.getText().toString());
    }

    @Test
    public void cadaCartaoAbreATelaDoSeuLugar() {
        tela = controlador.setup().get();

        tela.findViewById(R.id.btnSetupQr).performClick();
        assertEquals(ScanSetupActivity.class.getName(), componenteDoProximoIntent());

        tela.findViewById(R.id.btnWifiManage).performClick();
        assertEquals(WifiActivity.class.getName(), componenteDoProximoIntent());

        tela.findViewById(R.id.btnEmailManage).performClick();
        assertEquals(EmailActivity.class.getName(), componenteDoProximoIntent());
    }

    @Test
    public void historicoDeConfirmacaoSemDecisaoDizQueNaoHa() {
        tela = controlador.setup().get();

        tela.findViewById(R.id.btnConfirmacaoHistorico).performClick();

        AlertDialog caixa = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("o historico tem de aparecer como caixa de dialogo", caixa);
        assertEquals(tela.getString(R.string.config_confirmacao_historico_titulo),
                shadowOf(caixa).getTitle().toString());
        assertEquals(tela.getString(R.string.config_confirmacao_historico_vazio),
                shadowOf(caixa).getMessage().toString());
    }

    @Test
    public void pedidoDeTesteSoAbreComConfirmacaoLigada() {
        prefs().setConfirmacaoAtiva(false);
        tela = controlador.setup().get();

        tela.findViewById(R.id.btnConfirmacaoTeste).performClick();
        assertNull("com a confirmacao desligada nao ha pedido para abrir", pedidoDeTesteAberto());
        assertEquals(tela.getString(R.string.config_confirmacao_status_off), ShadowToast.getTextOfLatestToast());

        ((Switch) tela.findViewById(R.id.switchConfirmacao)).setChecked(true);
        tela.findViewById(R.id.btnConfirmacaoTeste).performClick();

        Intent aberto = pedidoDeTesteAberto();
        assertNotNull("com a confirmacao ligada o pedido de teste abre a tela dele", aberto);
        assertEquals(ConfirmationActivity.class.getName(), aberto.getComponent().getClassName());
        assertTrue("o pedido de teste se reconhece pelo identificador",
                aberto.getStringExtra(ConfirmationActivity.EXTRA_ID).startsWith("teste"));
    }

    @Test
    public void pedidoDeTesteQueNaoEnfileiraNaoAbreTelaNemAviso() {
        prefs().setConfirmacaoAtiva(true);
        tela = controlador.setup().get();

        try (MockedStatic<ConfirmationStore> loja = Mockito.mockStatic(ConfirmationStore.class)) {
            loja.when(() -> ConfirmationStore.enfileirar(any(), any())).thenReturn(false);

            tela.findViewById(R.id.btnConfirmacaoTeste).performClick();

            assertNull("sem fila nao ha pedido de teste para abrir", pedidoDeTesteAberto());
            assertEquals(tela.getString(R.string.config_confirmacao_teste_sem_fila),
                    ShadowToast.getTextOfLatestToast());
            loja.verify(() -> ConfirmationStore.enfileirar(any(), any()));
        }
    }

    @Test
    public void semChaveDeSigiloATelaDizQueFaltaPareamento() {
        tela = controlador.setup().get();

        assertEquals(tela.getString(R.string.config_cifra_sem_pareamento), texto(R.id.textStatusCifra));
    }

    @Test
    public void oAvisoDoSigiloDizNaTelaOQueODonoTemQueFazer() {
        prefs().setE2eAviso(CarimboDeFormato.Estado.ABRE.name());
        tela = controlador.setup().get();
        assertEquals(tela.getString(R.string.config_cifra_ok), texto(R.id.textStatusCifra));

        prefs().setE2eAviso(CarimboDeFormato.Estado.CHAVE_TROCADA.name());
        controlador = Robolectric.buildActivity(ConfigActivity.class);
        tela = controlador.setup().get();
        assertEquals(tela.getString(R.string.config_cifra_refazer), texto(R.id.textStatusCifra));

        prefs().setE2eAviso("gravado_por_outra_versao");
        controlador = Robolectric.buildActivity(ConfigActivity.class);
        tela = controlador.setup().get();
        assertEquals("o que esta versao nao le e dito como app mais novo",
                tela.getString(R.string.config_cifra_app_mais_novo), texto(R.id.textStatusCifra));
    }

    @Test
    public void ponteDeEmailLigadaSemDadosDizNaTelaQueFaltaConfigurar() {
        new EmailPreferencias(RuntimeEnvironment.getApplication()).setAtiva(true);
        tela = controlador.setup().get();

        assertEquals(tela.getString(R.string.config_email_sem_dados), texto(R.id.textEmailPainel));
    }

    @Test
    public void ponteDeEmailConfiguradaDizNaTelaQuemAssina() {
        EmailPreferencias ponte = new EmailPreferencias(RuntimeEnvironment.getApplication());
        ponte.setAtiva(true);
        ponte.salvarAjustes("imap.loja.local", 993, "smtp.loja.local", 465, true,
                "loja@loja.local", "compras@loja.local", "CaraCore PDV");
        try (MockedStatic<EmailKeystore> chave = Mockito.mockStatic(EmailKeystore.class)) {
            chave.when(() -> EmailKeystore.temSenhaDeApp(any(Context.class))).thenReturn(true);
            tela = controlador.setup().get();

            assertEquals(tela.getString(R.string.config_email_on, "loja@loja.local"), texto(R.id.textEmailPainel));
        }
    }

    @Test
    public void verificarUsbDizNaTelaSeODepuramentoEstaLigado() {
        tela = controlador.setup().get();

        Settings.Global.putInt(tela.getContentResolver(), "adb_enabled", 1);
        tela.findViewById(R.id.btnVerificarUsb).performClick();
        assertEquals(tela.getString(R.string.config_usb_ativa), ShadowToast.getTextOfLatestToast());

        Settings.Global.putInt(tela.getContentResolver(), "adb_enabled", 0);
        tela.findViewById(R.id.btnVerificarUsb).performClick();
        assertEquals(tela.getString(R.string.config_usb_inativa), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void bateriaForaDaOtimizacaoJaEstaDitaNaTela() {
        tela = controlador.setup().get();
        shadowOf((PowerManager) tela.getSystemService(Context.POWER_SERVICE))
                .setIgnoringBatteryOptimizations(tela.getPackageName(), true);

        tela.findViewById(R.id.btnBateria).performClick();

        assertEquals(tela.getString(R.string.config_bateria_ja), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void bateriaDentroDaOtimizacaoPedeLiberacaoSemTravarATela() {
        tela = controlador.setup().get();
        shadowOf((PowerManager) tela.getSystemService(Context.POWER_SERVICE))
                .setIgnoringBatteryOptimizations(tela.getPackageName(), false);

        tela.findViewById(R.id.btnBateria).performClick();

        assertFalse("a tela nao pode morrer ao pedir a liberacao", tela.isFinishing());
        assertEquals(tela.getString(R.string.config_bateria_pedido), ShadowToast.getTextOfLatestToast());
        Intent aberta = shadowOf(tela).getNextStartedActivity();
        assertNotNull("o pedido abre a tela do proprio Android", aberta);
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, aberta.getAction());
    }

    @Test
    public void permissaoDeSmsNegadaAvisaESeguiParaAsNotificacoes() {
        tela = controlador.setup().get();
        ShadowActivity.PermissionsRequest sms = shadowOf(tela).getLastRequestedPermission();
        assertEquals("a primeira caixa e a de enviar SMS",
                Manifest.permission.SEND_SMS, sms.requestedPermissions[0]);

        tela.onRequestPermissionsResult(sms.requestCode, sms.requestedPermissions,
                new int[]{PackageManager.PERMISSION_DENIED});
        assertEquals(tela.getString(R.string.config_sms_permission_negada), ShadowToast.getTextOfLatestToast());

        ShadowActivity.PermissionsRequest notificacoes = shadowOf(tela).getLastRequestedPermission();
        assertEquals("uma caixa por vez: a de notificacoes vem depois",
                Manifest.permission.POST_NOTIFICATIONS, notificacoes.requestedPermissions[0]);
        tela.onRequestPermissionsResult(notificacoes.requestCode, notificacoes.requestedPermissions,
                new int[]{PackageManager.PERMISSION_DENIED});
        assertEquals(tela.getString(R.string.config_notificacao_negada), ShadowToast.getTextOfLatestToast());
    }

    @Test
    public void permissaoDeSmsConcedidaNaoAvisaENaoTravaONatal() {
        tela = controlador.setup().get();
        ShadowActivity.PermissionsRequest sms = shadowOf(tela).getLastRequestedPermission();

        tela.onRequestPermissionsResult(sms.requestCode, sms.requestedPermissions,
                new int[]{PackageManager.PERMISSION_GRANTED});

        assertNull("sem negativa nao ha aviso", ShadowToast.getLatestToast());
        assertEquals("a caixa seguinte e a de notificacoes",
                Manifest.permission.POST_NOTIFICATIONS,
                shadowOf(tela).getLastRequestedPermission().requestedPermissions[0]);
    }

    // ------------------------------------------------------------------ miudezas

    private String texto(int id) {
        TextView view = tela.findViewById(id);
        assertNotNull("a tela tem de ter a vista " + id, view);
        return view.getText().toString();
    }

    /**
     * O pedido de teste que a tela abriu, se abriu. A fila de saida tambem guarda a
     * cobranca de permissao que a plataforma faz antes, por isso se olha so a tela dele.
     */
    private Intent pedidoDeTesteAberto() {
        Intent intent;
        while ((intent = shadowOf(tela).getNextStartedActivity()) != null) {
            if (intent.getComponent() != null
                    && ConfirmationActivity.class.getName().equals(intent.getComponent().getClassName())) {
                return intent;
            }
        }
        return null;
    }

    private String componenteDoProximoIntent() {
        Intent intent = shadowOf(tela).getNextStartedActivity();
        assertNotNull("o botao tem de abrir alguma tela", intent);
        assertNotNull("a tela aberta tem de ser do proprio app", intent.getComponent());
        return intent.getComponent().getClassName();
    }

    @Test
    public void pareadoAbreALigarAescutaDoGateway() {
        pareia(PareamentoPorOrigem.PDV);
        controlador.setup();
        assertNotNull("pareado, a abertura do painel tem de ligar a escuta do gateway",
                shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
    }

    @Test
    public void abrirComOAndroidRecusandoFundoNaoDerrubaOProcesso() {
        tela = controlador.setup().get();
        pareia(PareamentoPorOrigem.PDV);
        ConfigActivity espiado = Mockito.spy(tela);
        Mockito.doThrow(new BackgroundServiceStartNotAllowedException("inicio em background"))
                .when(espiado).startService(any(Intent.class));

        espiado.onResume();

        assertNull("com o inicio recusado nada liga nesta abertura",
                shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
        Mockito.reset(espiado);
        espiado.onResume();
        assertNotNull("a escuta volta a ligar na abertura seguinte em primeiro plano",
                shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
    }

    /** Campo de texto da tela, ja tipado para quem vai digitar nela. */
    private EditText campo(int id) {
        return tela.findViewById(id);
    }

    private SmsPreferences prefs() {
        return new SmsPreferences(RuntimeEnvironment.getApplication());
    }

    private void pareia(String origem) {
        pareia(origem, chaveBase64());
    }

    private void pareia(String origem, String chave) {
        prefs().setGatewaySecretFor(origem, chave);
    }

    /** Uma chave de pareamento de verdade: 32 bytes em base64, como o PDV manda. */
    private static String chaveBase64() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }

    /** Chave no formato da casa para o mes que esta correndo, para a licencia nao vencer no meio do teste. */
    private static String chaveDoMesCorrente() {
        Calendar agora = Calendar.getInstance(Locale.US);
        return String.format(Locale.US, "CC-%04d%02d-abcd1234",
                agora.get(Calendar.YEAR), agora.get(Calendar.MONTH) + 1);
    }
}