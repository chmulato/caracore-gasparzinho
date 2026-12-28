package br.com.caracore.pdv.sms;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Painel administrativo CaraCore PDV - Envio SMS.
 * Primeira dobra: o CTA de leitura do QR do Gaspar desktop e o estado do vinculo.
 * Informacoes tecnicas (licenca, token de backup, porta do gateway) ficam atras
 * de um botao discreto, escondidas por padrao.
 * Ativa ou pausa o envio de SMS e verifica conexao USB.
 * Componente do Enlace de Contingencia (operacao sem internet) do CaraCore-PDV.
 */
public class ConfigActivity extends Activity {

    private static final int REQ_SMS = 1001;
    private static final int REQ_NOTIFICACOES = 1002;

    private SmsPreferences prefs;
    private Switch switchAtivo;
    private TextView textStatus;
    private TextView textStatusLicenca;
    private TextView textStatusBackupCard;
    private TextView textDataHoraBackupCard;
    private TextView textVinculoStatus;
    private Button btnDesvincular;
    private LinearLayout cardParearManual;
    private Button btnParearManualToggle;
    private LinearLayout cardTecnicas;
    private Button btnOpcoesTecnicasToggle;
    private View btnMenuToggle;
    private View btnMenuClose;
    private View drawerScrim;
    private GavetaDragHelper drawerPanel;
    private TextView drawerStatus;
    private ScrollView configScroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            super.onCreate(savedInstanceState);
            setContentView(R.layout.activity_config);

            prefs = new SmsPreferences(this);
            textStatus = findViewById(R.id.textStatus);
            switchAtivo = findViewById(R.id.switchAtivo);
            textStatusLicenca = findViewById(R.id.textStatusLicenca);
            textStatusBackupCard = findViewById(R.id.textStatusBackupCard);
            textDataHoraBackupCard = findViewById(R.id.textDataHoraBackupCard);
            textVinculoStatus = findViewById(R.id.textVinculoStatus);
            btnDesvincular = findViewById(R.id.btnDesvincular);
            cardParearManual = findViewById(R.id.cardParearManual);
            btnParearManualToggle = findViewById(R.id.btnParearManualToggle);
            cardTecnicas = findViewById(R.id.cardTecnicas);
            btnOpcoesTecnicasToggle = findViewById(R.id.btnOpcoesTecnicasToggleVisible);
            btnMenuToggle = findViewById(R.id.btnMenuToggle);
            btnMenuClose = findViewById(R.id.btnMenuClose);
            drawerScrim = findViewById(R.id.drawerScrim);
            drawerPanel = (GavetaDragHelper) findViewById(R.id.drawerPanel);
            drawerStatus = findViewById(R.id.drawerStatus);
            configScroll = findViewById(R.id.configScroll);

            solicitarPermissoesSms();
            if (checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                solicitarPermissaoNotificacoes();
            }

            switchAtivo.setChecked(prefs.isAtivo());
            atualizarStatus();
            atualizarStatusLicenca();
            atualizarStatusBackup();
            atualizarVinculo();

            switchAtivo.setOnCheckedChangeListener((buttonView, isChecked) -> {
                prefs.setAtivo(isChecked);
                atualizarStatus();
                PdvSmsLogger.i("Config.switchAtivo", "App ativo=" + isChecked);
                Toast.makeText(ConfigActivity.this,
                        isChecked ? R.string.config_app_ativo_toast_ativado : R.string.config_app_ativo_toast_desativado,
                        Toast.LENGTH_SHORT).show();
            });

            Button btnUsb = findViewById(R.id.btnVerificarUsb);
            if (btnUsb != null) {
                btnUsb.setOnClickListener(v -> verificarConexaoUsb());
            }
            EditText editGatewaySecret = findViewById(R.id.editGatewaySecret);
            if (editGatewaySecret != null && prefs.getGatewaySharedSecret() != null) {
                editGatewaySecret.setText(prefs.getGatewaySharedSecret());
            }
            Button btnGatewayStart = findViewById(R.id.btnGatewayStart);
            if (btnGatewayStart != null) {
                btnGatewayStart.setOnClickListener(v -> {
                    EditText edit = findViewById(R.id.editGatewaySecret);
                    String secret = edit != null ? edit.getText().toString().trim() : "";
                    prefs.setGatewaySharedSecret(secret.isEmpty() ? null : secret);
                    if (!secret.isEmpty()) {
                        startService(new Intent(ConfigActivity.this, GatewayListenerService.class));
                        Toast.makeText(ConfigActivity.this, "Gateway iniciado. PDV na mesma rede Wi‑Fi pode enviar comandos.", Toast.LENGTH_SHORT).show();
                    }
                    atualizarVinculo();
                });
            }
            Button btnSetupQr = findViewById(R.id.btnSetupQr);
            if (btnSetupQr != null) {
                btnSetupQr.setOnClickListener(v -> startActivity(new Intent(ConfigActivity.this, ScanSetupActivity.class)));
            }
            if (btnDesvincular != null) {
                btnDesvincular.setOnClickListener(v -> desvincularComputador());
            }
            if (btnParearManualToggle != null && cardParearManual != null) {
                btnParearManualToggle.setOnClickListener(v -> {
                    boolean abrir = cardParearManual.getVisibility() != View.VISIBLE;
                    cardParearManual.setVisibility(abrir ? View.VISIBLE : View.GONE);
                    btnParearManualToggle.setText(getString(abrir
                            ? R.string.config_btn_parear_manual_fechar : R.string.config_btn_parear_manual));
                });
            }
            if (btnOpcoesTecnicasToggle != null && cardTecnicas != null) {
                btnOpcoesTecnicasToggle.setOnClickListener(v -> {
                    boolean abrir = cardTecnicas.getVisibility() != View.VISIBLE;
                    cardTecnicas.setVisibility(abrir ? View.VISIBLE : View.GONE);
                    btnOpcoesTecnicasToggle.setText(getString(abrir
                            ? R.string.config_btn_opcoes_tecnicas_fechar : R.string.config_btn_opcoes_tecnicas));
                });
            }

            // Gaveta: abrir, fechar, tocar fora, voltar, e cada rota secundaria.
            if (btnMenuToggle != null) {
                btnMenuToggle.setOnClickListener(v -> {
                    if (isGavetaAberta()) {
                        fecharGaveta();
                    } else {
                        abrirGaveta();
                    }
                });
            }
            if (btnMenuClose != null) {
                btnMenuClose.setOnClickListener(v -> fecharGaveta());
            }
            if (drawerScrim != null) {
                drawerScrim.setOnClickListener(v -> fecharGaveta());
            }
            if (drawerPanel != null) {
                drawerPanel.setFocusableInTouchMode(true);
                drawerPanel.vincularScrim(drawerScrim, new GavetaDragHelper.Vinculos() {
                    @Override
                    public void aoAbrir() {
                        if (drawerScrim != null) {
                            // Scrim acessivel so enquanto a gaveta esta aberta.
                            drawerScrim.setFocusable(true);
                            drawerScrim.setImportantForAccessibility(
                                    View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                        }
                        if (btnMenuToggle != null) {
                            btnMenuToggle.setContentDescription(getString(R.string.menu_fechar));
                        }
                    }

                    @Override
                    public void aoFechar(boolean porAnimacao, long ciclo) {
                        // Fim do ciclo de fechamento: esconder e apagar o rastro do
                        // ViewPropertyAnimator, sem listener nem transform presos. O
                        // painel so e tocado se a sessao liberar (ciclo valido, 1 vez).
                        esconderGaveta(ciclo);
                    }
                });
                aplicarLimiteDeLarguraDaGaveta();
                drawerPanel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                    @Override
                    public void onViewAttachedToWindow(View v) {
                    }

                    @Override
                    public void onViewDetachedFromWindow(View v) {
                        // Rotacao ou janela morrendo: nenhuma animacao nem callback em voo.
                        drawerPanel.cancelarAnimacoes();
                        drawerPanel.setTranslationX(0f);
                        if (drawerScrim != null) {
                            drawerScrim.animate().cancel();
                            drawerScrim.setAlpha(1f);
                        }
                    }
                });
            }
            View itemVinculo = findViewById(R.id.menuItemVinculo);
            if (itemVinculo != null) {
                itemVinculo.setOnClickListener(v -> {
                    esconderGaveta();
                    Toast.makeText(ConfigActivity.this, textoVinculoAtual(), Toast.LENGTH_LONG).show();
                });
            }
            View itemParear = findViewById(R.id.menuItemParearManual);
            if (itemParear != null) {
                itemParear.setOnClickListener(v -> {
                    esconderGaveta();
                    abrirPareamentoManual();
                });
            }
            View itemDiagnostico = findViewById(R.id.menuItemDiagnostico);
            if (itemDiagnostico != null) {
                itemDiagnostico.setOnClickListener(v -> {
                    esconderGaveta();
                    mostrarDiagnostico();
                });
            }
            View itemTecnicas = findViewById(R.id.menuItemOpcoesTecnicas);
            if (itemTecnicas != null) {
                itemTecnicas.setOnClickListener(v -> {
                    esconderGaveta();
                    Button gancho = findViewById(R.id.btnOpcoesTecnicasToggle);
                    if (gancho != null) {
                        gancho.performClick();
                    } else if (btnOpcoesTecnicasToggle != null) {
                        btnOpcoesTecnicasToggle.performClick();
                    }
                });
            }
            View itemAjuda = findViewById(R.id.menuItemAjuda);
            if (itemAjuda != null) {
                itemAjuda.setOnClickListener(v -> {
                    esconderGaveta();
                    Toast.makeText(ConfigActivity.this, R.string.config_ajuda_desc, Toast.LENGTH_LONG).show();
                });
            }
            Button btnWifiManage = findViewById(R.id.btnWifiManage);
            if (btnWifiManage != null) {
                btnWifiManage.setOnClickListener(v -> startActivity(new Intent(ConfigActivity.this, WifiActivity.class)));
            }
            Switch switchConfirmacao = findViewById(R.id.switchConfirmacao);
            if (switchConfirmacao != null) {
                switchConfirmacao.setChecked(prefs.isConfirmacaoAtiva());
                switchConfirmacao.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    prefs.setConfirmacaoAtiva(isChecked);
                    atualizarStatusConfirmacao();
                });
            }
            Button btnHistorico = findViewById(R.id.btnConfirmacaoHistorico);
            if (btnHistorico != null) {
                btnHistorico.setOnClickListener(v -> mostrarHistoricoConfirmacao());
            }
            Button btnTeste = findViewById(R.id.btnConfirmacaoTeste);
            if (btnTeste != null) {
                btnTeste.setOnClickListener(v -> abrirPedidoDeTeste());
            }
            atualizarStatusConfirmacao();
            Button btnBateria = findViewById(R.id.btnBateria);
            if (btnBateria != null) {
                btnBateria.setOnClickListener(v -> pedirBateriaLivre());
            }
            EditText editChaveLicenca = findViewById(R.id.editChaveLicenca);
            if (editChaveLicenca != null) {
                String chave = prefs.getChaveLicenca();
                if (chave != null) {
                    editChaveLicenca.setText(chave);
                }
            }
            Button btnSalvarChave = findViewById(R.id.btnSalvarChave);
            if (btnSalvarChave != null) {
                btnSalvarChave.setOnClickListener(v -> salvarChaveLicenca());
            }
            garantirBackupToken();
            Button btnCopiarToken = findViewById(R.id.btnCopiarToken);
            if (btnCopiarToken != null) {
                btnCopiarToken.setOnClickListener(v -> copiarBackupToken());
            }

            TextView textVersao = findViewById(R.id.textVersao);
            try {
                String v = BuildConfig.VERSION_NAME != null ? BuildConfig.VERSION_NAME : "?";
                textVersao.setText(getString(R.string.config_versao, v));
            } catch (Exception e) {
                ErrorReporter.log("Config.versao", e);
                textVersao.setText(getString(R.string.config_versao, "1.0"));
            }
        } catch (Exception e) {
            ErrorReporter.show(this, "Config.onCreate", e);
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        atualizarStatusLicenca();
        atualizarStatusWifi();
        atualizarStatusConfirmacao();
        if (prefs.getGatewaySharedSecret() != null && !prefs.getGatewaySharedSecret().isEmpty()) {
            startService(new Intent(this, GatewayListenerService.class));
        }
        atualizarVinculo();
    }

    @Override
    protected void onDestroy() {
        // Janela morrendo: nenhuma animacao, transform ou callback da gaveta pode
        // sobreviver ao detach (onViewDetachedFromWindow nao roda em todo encerramento).
        if (drawerPanel != null) {
            drawerPanel.cancelarAnimacoes();
            drawerPanel.setTranslationX(0f);
        }
        if (drawerScrim != null) {
            drawerScrim.animate().cancel();
            drawerScrim.animate().setListener(null);
            drawerScrim.setAlpha(1f);
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_SMS) {
            if (grantResults != null && grantResults.length > 0) {
                for (int r : grantResults) {
                    if (r != PackageManager.PERMISSION_GRANTED) {
                        Toast.makeText(this, getString(R.string.config_sms_permission_negada), Toast.LENGTH_LONG).show();
                        break;
                    }
                }
            }
            // Uma caixa de permissão por vez: a de notificações só abre depois desta.
            solicitarPermissaoNotificacoes();
            return;
        }
        if (requestCode == REQ_NOTIFICACOES && grantResults != null && grantResults.length > 0
                && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, getString(R.string.config_notificacao_negada), Toast.LENGTH_LONG).show();
        }
    }

    private void solicitarPermissoesSms() {
        if (Build.VERSION.SDK_INT < 23) return;
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.SEND_SMS}, REQ_SMS);
        }
    }

    private void solicitarPermissaoNotificacoes() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICACOES);
        }
    }

    private void atualizarStatus() {
        if (textStatus != null) {
            textStatus.setText(prefs.isAtivo() ? R.string.config_status_ativo : R.string.config_status_inativo);
        }
    }

    private void atualizarStatusLicenca() {
        if (textStatusLicenca == null) return;
        boolean valida = prefs.isLicencaValida();
        textStatusLicenca.setText(valida ? R.string.config_licenca_ativa : R.string.config_licenca_inativa);
        textStatusLicenca.setTextColor(getResources().getColor(valida ? R.color.licenca_ativa : R.color.licenca_inativa, getTheme()));
    }

    private void atualizarStatusBackup() {
        if (textStatusBackupCard == null || textDataHoraBackupCard == null) return;
        String timestamp = prefs.getLastBackupTimestamp();
        String status = prefs.getLastBackupStatus();
        if (timestamp == null || timestamp.isEmpty()) {
            textStatusBackupCard.setText(R.string.config_backup_status_nenhum);
            textDataHoraBackupCard.setText(R.string.config_backup_data_hora_nd);
            return;
        }
        if ("OK".equalsIgnoreCase(status)) {
            textStatusBackupCard.setText(R.string.config_backup_status_ok);
        } else {
            textStatusBackupCard.setText(R.string.config_backup_status_erro);
        }
        textDataHoraBackupCard.setText(getString(R.string.config_backup_data_hora, timestamp));
    }

    private void pedirBateriaLivre() {
        if (Build.VERSION.SDK_INT < 23 || SetupDiagnosticHelper.checkBatteryOptimizationIgnored(this)) {
            Toast.makeText(this, R.string.config_bateria_ja, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            Toast.makeText(this, R.string.config_bateria_pedido, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.config_bateria_sem_tela, Toast.LENGTH_LONG).show();
        }
    }

    private void salvarChaveLicenca() {
        EditText edit = findViewById(R.id.editChaveLicenca);
        if (edit == null) return;
        String chave = LicenseSms.chaveDe(edit.getText().toString());
        if (chave == null) {
            Toast.makeText(this, R.string.config_licenca_chave_invalida, Toast.LENGTH_LONG).show();
            return;
        }
        prefs.setChaveLicenca(chave);
        edit.setText(chave);
        atualizarStatusLicenca();
        Toast.makeText(this, R.string.config_licenca_chave_salva, Toast.LENGTH_LONG).show();
        PdvSmsLogger.i("Config.chaveLicenca", "Chave de licença salva.");
    }

    private void garantirBackupToken() {
        String token = prefs.getBackupToken();
        if (token == null || token.isEmpty()) {
            token = BackupToken.gerar();
            prefs.setBackupToken(token);
        }
        TextView textToken = findViewById(R.id.textBackupToken);
        if (textToken != null) {
            textToken.setText(getString(R.string.config_backup_token, token));
        }
    }

    private void copiarBackupToken() {
        String token = prefs.getBackupToken();
        if (token == null || token.isEmpty()) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("token-backup", token));
        Toast.makeText(this, R.string.config_backup_token_copiado, Toast.LENGTH_LONG).show();
    }

    private void verificarConexaoUsb() {
        int v = Settings.Global.getInt(getContentResolver(), "adb_enabled", 0);
        boolean adbAtiva = (v == 1);
        Toast.makeText(this, adbAtiva ? R.string.config_usb_ativa : R.string.config_usb_inativa, Toast.LENGTH_LONG).show();
    }

    private void atualizarStatusWifi() {
        TextView textWifiRede = findViewById(R.id.textWifiRede);
        if (textWifiRede == null) return;
        String ssid = WifiCredentialStore.ssid(this);
        if (ssid == null) {
            textWifiRede.setText(R.string.config_wifi_rede_nenhuma);
        } else {
            textWifiRede.setText(getString(R.string.config_wifi_rede_guardada, ssid));
        }
    }

    /** Estado do vinculo na primeira dobra: ligado/Desligado + refazer ou desvincular. */
    private void atualizarVinculo() {
        String secret = prefs.getGatewaySharedSecret();
        boolean vinculado = secret != null && !secret.isEmpty();
        if (textVinculoStatus != null) {
            textVinculoStatus.setText(vinculado
                    ? R.string.config_vinculo_ativo : R.string.config_vinculo_inativo);
            textVinculoStatus.setTextColor(getResources().getColor(
                    vinculado ? R.color.status_on : R.color.text_primary, getTheme()));
        }
        if (btnDesvincular != null) {
            btnDesvincular.setVisibility(vinculado ? View.VISIBLE : View.GONE);
        }
        if (drawerStatus != null) {
            drawerStatus.setText(textoVinculoAtual());
        }
        EditText editTech = findViewById(R.id.editGatewaySecretTech);
        if (editTech != null && secret != null) {
            editTech.setText(secret);
        }
    }

    private void desvincularComputador() {
        prefs.setGatewaySharedSecret(null);
        stopService(new Intent(this, GatewayListenerService.class));
        EditText editManual = findViewById(R.id.editGatewaySecret);
        if (editManual != null) {
            editManual.setText("");
        }
        EditText editTech = findViewById(R.id.editGatewaySecretTech);
        if (editTech != null) {
            editTech.setText("");
        }
        atualizarVinculo();
        Toast.makeText(this, R.string.config_desvinculado, Toast.LENGTH_LONG).show();
        PdvSmsLogger.i("Config.desvincular", "Vínculo com o computador removido deste celular.");
    }

    private String textoVinculoAtual() {
        String secret = prefs.getGatewaySharedSecret();
        return (secret != null && !secret.isEmpty())
                ? getString(R.string.config_vinculo_ativo) : getString(R.string.config_vinculo_inativo);
    }

    private boolean isGavetaAberta() {
        return drawerPanel != null && drawerPanel.getVisibility() == View.VISIBLE;
    }

    /**
     * A gaveta nunca cobre a tela inteira: em viewport estreito ela fica limitada
     * a (largura da tela - 56dp), preservando uma faixa visivel do conteudo e do
     * CTA. Em telas normais ela fica na faixa de mercado [264dp..320dp].
     */
    private void aplicarLimiteDeLarguraDaGaveta() {
        if (drawerPanel == null) return;
        android.graphics.Point tamanho = new android.graphics.Point();
        getWindowManager().getDefaultDisplay().getSize(tamanho);
        int larguraTela = Math.max(tamanho.x, 1);
        float densidade = getResources().getDisplayMetrics().density;
        if (densidade <= 0f) {
            densidade = 1f;
        }
        int reservaBorda = Math.round(56f * densidade);
        int desejada = Math.round(320f * densidade);
        int minimo = Math.round(264f * densidade);
        // Em telas muito estreitas a faixa visivel encolhe antes do painel estourar.
        reservaBorda = Math.min(reservaBorda, Math.round(larguraTela * 0.25f));
        int largura = Math.min(desejada, larguraTela - reservaBorda);
        if (largura < minimo) {
            largura = Math.max(160, larguraTela - reservaBorda);
        }
        ViewGroup.LayoutParams lp = drawerPanel.getLayoutParams();
        if (lp != null && lp.width != largura) {
            lp.width = largura;
            drawerPanel.setLayoutParams(lp);
        }
    }

    private void abrirGaveta() {
        if (drawerPanel == null) return;
        if (drawerStatus != null) {
            drawerStatus.setText(textoVinculoAtual());
        }
        // O teto de largura e aplicado na mesma passada de layout, antes do deslize.
        // Visibilidade, scrim acessivel e rotulo ficam com o painel (callback aoAbrir).
        drawerPanel.abrir(1f, new Runnable() {
            @Override
            public void run() {
                aplicarLimiteDeLarguraDaGaveta();
            }
        });
        drawerPanel.requestFocus();
    }

    private void fecharGaveta() {
        if (drawerPanel != null && drawerPanel.getVisibility() == View.VISIBLE) {
            drawerPanel.fechar();
        } else {
            esconderGaveta();
        }
    }

    /** Esconde as duas camadas sem animacao e devolve os rotulos ao estado fechado. */
    private void esconderGaveta() {
        esconderGaveta(drawerPanel != null ? drawerPanel.cicloUsuario() : -1L);
    }

    /**
     * Esconde com a licenca de fechamento da sessao: um GONE de ciclo velho ou de
     * reentrada nunca toca o painel (fica registrado na trilha). Scrim e rotulos
     * sao sempre da janela; o painel obedece somente a SessaoGaveta.
     */
    private void esconderGaveta(long ciclo) {
        if (drawerPanel != null && drawerPanel.esconderAgora("esconderGaveta(janela)", ciclo)) {
            drawerPanel.cancelarAnimacoes();
        }
        if (drawerScrim != null) {
            drawerScrim.setVisibility(View.GONE);
            drawerScrim.setAlpha(1f);
            drawerScrim.setFocusable(false);
            drawerScrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        rotuloGavetaFechada();
    }

    private void rotuloGavetaFechada() {
        if (btnMenuToggle != null) {
            btnMenuToggle.setContentDescription(getString(R.string.menu_abrir));
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration novo) {
        super.onConfigurationChanged(novo);
        // Rotacao: recomputa o teto de largura e assenta a gaveta sem travar o scrim.
        aplicarLimiteDeLarguraDaGaveta();
        if (drawerPanel != null) {
            drawerPanel.reposicionarSeAberto();
        }
    }

    @Override
    public void onBackPressed() {
        if (isGavetaAberta()) {
            fecharGaveta();
            return;
        }
        super.onBackPressed();
    }

    /** Rota secundaria: revela o cartao manual e leva a tela ate ele. */
    private void abrirPareamentoManual() {
        if (cardParearManual != null) {
            cardParearManual.setVisibility(View.VISIBLE);
            if (btnParearManualToggle != null) {
                btnParearManualToggle.setText(getString(R.string.config_btn_parear_manual_fechar));
            }
            if (configScroll != null) {
                configScroll.post(() -> configScroll.smoothScrollTo(0, cardParearManual.getTop()));
            }
        }
    }

    /** Retrato do estado em frases de leigo, sem token nem chave na tela. */
    private void mostrarDiagnostico() {
        StringBuilder sb = new StringBuilder();
        sb.append(textoVinculoAtual()).append("\n");
        sb.append(getString(prefs.isAtivo() ? R.string.diag_sms_on : R.string.diag_sms_off)).append("\n");
        sb.append(getString(prefs.isConfirmacaoAtiva()
                ? R.string.diag_confirmacao_on : R.string.diag_confirmacao_off)).append("\n");
        String ssid = WifiCredentialStore.ssid(this);
        sb.append("Wi‑Fi da loja: ").append(ssid != null ? ssid : "nenhuma rede guardada").append("\n");
        String ts = prefs.getLastBackupTimestamp();
        if (ts == null || ts.isEmpty()) {
            sb.append("Backup: nenhum recebido pela USB.");
        } else {
            sb.append("Backup: ultimo em ").append(ts)
                    .append(" (").append(prefs.getLastBackupStatus()).append(").");
        }
        sb.append("\n").append(getString(prefs.isLicencaValida()
                ? R.string.diag_licenca_on : R.string.diag_licenca_off));
        if (drawerPanel != null) {
            // Trilha da gaveta para a bancada: quem escondeu, quantas vezes, o que foi bloqueado.
            SessaoGaveta gaveta = drawerPanel.sessaoDaGaveta();
            java.util.List<String> linhas = gaveta.trilha();
            StringBuilder trilha = new StringBuilder();
            for (int i = Math.max(0, linhas.size() - 5); i < linhas.size(); i++) {
                if (trilha.length() > 0) {
                    trilha.append("; ");
                }
                trilha.append(linhas.get(i));
            }
            sb.append("\n").append(getString(R.string.diag_gaveta,
                    gaveta.escondidasAplicadas(), gaveta.escondidasBloqueadas(),
                    trilha.toString()));
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.menu_item_diagnostico)
                .setMessage(sb.toString())
                .setPositiveButton(R.string.confirm_fechar, null)
                .show();
    }

    private void atualizarStatusConfirmacao() {
        TextView text = findViewById(R.id.textConfirmacaoStatus);
        if (text == null) return;
        boolean ativa = prefs.isConfirmacaoAtiva();
        text.setText(ativa ? R.string.config_confirmacao_status_on : R.string.config_confirmacao_status_off);
        text.setTextColor(getResources().getColor(ativa ? R.color.status_on : R.color.status_off, getTheme()));
    }

    private void mostrarHistoricoConfirmacao() {
        java.util.List<String> linhas = ConfirmationStore.historicoFormatado(this);
        String texto = linhas.isEmpty()
                ? getString(R.string.config_confirmacao_historico_vazio)
                : android.text.TextUtils.join("\n\n", linhas);
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.config_confirmacao_historico_titulo)
                .setMessage(texto)
                .setPositiveButton(R.string.confirm_fechar, null)
                .show();
    }

    private void abrirPedidoDeTeste() {
        if (!prefs.isConfirmacaoAtiva()) {
            Toast.makeText(this, R.string.config_confirmacao_status_off, Toast.LENGTH_LONG).show();
            return;
        }
        long agora = System.currentTimeMillis();
        String id = "teste" + agora;
        ConfirmationRequest pedido = new ConfirmationRequest(id,
                ConfirmationRequest.TIPO_DESCONTO, "TESTE-0001", 1500L,
                "Pedido de teste gerado no próprio celular", agora + 120_000L, agora, "teste");
        ConfirmationStore.enfileirar(this, pedido);
        ConfirmationNotifier.notificar(this, pedido);
        Intent intent = new Intent(this, ConfirmationActivity.class);
        intent.putExtra(ConfirmationActivity.EXTRA_ID, id);
        startActivity(intent);
    }
}
