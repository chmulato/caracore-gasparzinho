// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Preferências da aplicação (ativo/inativo, licença, configurações).
 * Por padrão o app inicia ativo para manter compatibilidade com instalações existentes.
 *
 * Os segredos (pareamento e token do backup) não moram aqui em claro: vão para o
 * {@link CofreDeSegredos}, cifrados pela chave do Keystore deste aparelho, e o que uma
 * versão anterior gravou em claro migra na primeira leitura. O resto — cota, sequência,
 * licença, endereço do computador — é configuração, não segredo, e continua nestas preferências.
 */
public final class SmsPreferences {

    private static final String PREFS_NAME = "pdv_sms_prefs";
    /** O arquivo só dos segredos, ao lado das preferências normais. */
    private static final String PREFS_SEGS = "pdv_sms_segs";
    private static final String KEY_ATIVO = "ativo";
    private static final String KEY_CHAVE_LICENCA = "chave_licenca";
    private static final String KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp";
    private static final String KEY_LAST_BACKUP_STATUS = "last_backup_status";
    private static final String KEY_BACKUP_TOKEN = "backup_token";
    /** Chave compartilhada (Base64) para criptografia PDV ↔ APK — mesma do PDV (mobile.gateway.shared.secret). */
    private static final String KEY_GATEWAY_SHARED_SECRET = "gateway_shared_secret";
    /** Chave de pareamento de uma só origem: gateway_shared_secret_pdv / _hub. */
    private static final String KEY_GATEWAY_POR_ORIGEM = "gateway_shared_secret_";
    /** URL base do PDV (ex.: http://192.168.1.10:8080) para setup/diagnóstico. */
    private static final String KEY_PDV_BASE_URL = "pdv_base_url";
    private static final String KEY_QUOTA_DAY = "quota_day";
    private static final String KEY_QUOTA_COUNT = "quota_count";
    private static final String KEY_LAST_SEQUENCE = "last_sequence";
    private static final String KEY_SEEN_JOBS = "seen_jobs";
    /** Par de chaves da criptografia de ponta a ponta (privada protegida pelo Keystore). */
    private static final String KEY_E2E_PRIVATE = "e2e_private";
    private static final String KEY_E2E_PUBLIC = "e2e_public";
    private static final String KEY_E2E_CARIMBO = "e2e_private.carimbo";
    private static final String KEY_E2E_SONDA = "e2e_private.sonda";
    private static final String KEY_E2E_AVISO = "e2e_aviso";

    public static final int DAILY_LIMIT = 300;
    private static final int SEEN_JOBS_LIMIT = 100;

    /** Formato CC-YYYYMM-{hex8}; usamos o grupo 1 para YYYYMM. */
    private static final Pattern PREFIX_LICENCA = Pattern.compile("^CC-(\\d{6})-[0-9a-fA-F]{8}$");

    private final SharedPreferences prefs;
    private final CofreDeSegredos cofre;

    public SmsPreferences(Context context) {
        this(context, CifraDoKeystore.doAparelho());
    }

    /** A cifra entra por parâmetro nos testes: sem celular no meio, não existe Keystore. */
    SmsPreferences(Context context, CarimboDeFormato.Cifra cifra) {
        Context alvo = context.getApplicationContext();
        this.prefs = alvo.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.cofre = new CofreDeSegredos(
                new ChaveValorDePreferencias(alvo.getSharedPreferences(PREFS_SEGS, Context.MODE_PRIVATE)),
                new ChaveValorDePreferencias(this.prefs),
                cifra);
    }

    /** Uma preferência do app vista como texto por chave, para o cofre não depender do Android. */
    private static final class ChaveValorDePreferencias implements ChaveValor {

        private final SharedPreferences prefs;

        ChaveValorDePreferencias(SharedPreferences prefs) {
            this.prefs = prefs;
        }

        @Override
        public String texto(String chave) {
            return prefs.getString(chave, null);
        }

        @Override
        public void gravarTexto(String chave, String valor) {
            SharedPreferences.Editor editor = prefs.edit();
            if (valor == null) {
                editor.remove(chave);
            } else {
                editor.putString(chave, valor);
            }
            editor.apply();
        }
    }

    /**
     * Indica se o app está autorizado a enviar SMS via ADB. true = ativo.
     * Valor padrão: true.
     */
    public boolean isAtivo() {
        return prefs.getBoolean(KEY_ATIVO, true);
    }

    public void setAtivo(boolean ativo) {
        prefs.edit().putBoolean(KEY_ATIVO, ativo).apply();
    }

    // --- Licença Premium (chave digitada na tela ou recebida no QR de configuração) ---

    public String getChaveLicenca() {
        return prefs.getString(KEY_CHAVE_LICENCA, null);
    }

    public void setChaveLicenca(String chave) {
        prefs.edit().putString(KEY_CHAVE_LICENCA, chave).apply();
    }

    /**
     * Verifica se a chave armazenada ainda está dentro do prazo de validade mensal.
     * Espera formato CC-YYYYMM-{hex8}. Retorna false se não houver chave ou formato inválido.
     */
    public boolean isLicencaValida() {
        String chave = getChaveLicenca();
        if (chave == null || (chave = chave.trim()).isEmpty()) {
            return false;
        }
        Matcher m = PREFIX_LICENCA.matcher(chave);
        if (!m.matches()) {
            return false;
        }
        int yyyymm = Integer.parseInt(m.group(1), 10);
        int anoChave = yyyymm / 100;
        int mesChave = yyyymm % 100;
        if (mesChave < 1 || mesChave > 12) {
            return false;
        }
        Calendar cal = Calendar.getInstance();
        int anoAtual = cal.get(Calendar.YEAR);
        int mesAtual = cal.get(Calendar.MONTH) + 1;
        int yyyymmAtual = anoAtual * 100 + mesAtual;
        return yyyymm >= yyyymmAtual;
    }

    // --- Último backup do banco (enviado pelo PDV via broadcast BACKUP_UPDATE) ---

    /** Data/hora do último backup em YYYY_MM_DD_HH_MM_SS, ou null. */
    public String getLastBackupTimestamp() {
        return prefs.getString(KEY_LAST_BACKUP_TIMESTAMP, null);
    }

    public void setLastBackupTimestamp(String timestamp) {
        prefs.edit().putString(KEY_LAST_BACKUP_TIMESTAMP, timestamp != null ? timestamp.trim() : null).apply();
    }

    /** Status do último backup: "OK", "ERRO" ou null. */
    public String getLastBackupStatus() {
        return prefs.getString(KEY_LAST_BACKUP_STATUS, null);
    }

    public void setLastBackupStatus(String status) {
        prefs.edit().putString(KEY_LAST_BACKUP_STATUS, status != null ? status.trim() : null).apply();
    }

    /** Token que o PDV inclui no aviso de backup; sem ele o receptor recusa o aviso. */
    public String getBackupToken() {
        return cofre.abrir(KEY_BACKUP_TOKEN);
    }

    public void setBackupToken(String token) {
        cofre.guardar(KEY_BACKUP_TOKEN, token);
    }

    public String getGatewaySharedSecret() {
        return cofre.abrir(KEY_GATEWAY_SHARED_SECRET);
    }

    public void setGatewaySharedSecret(String secret) {
        String novo = secret != null ? secret.trim() : null;
        String atual = getGatewaySharedSecret();
        boolean mudou = novo == null ? atual != null : !novo.equals(atual);
        cofre.guardar(KEY_GATEWAY_SHARED_SECRET, novo);
        if (mudou) {
            limparRepeticoes(null);
        }
    }

    /** A chave daquela fala; sem chave propria vale a chave da loja, a que o QR gravou. */
    public String getGatewaySecretFor(String origem) {
        String porOrigem = getGatewaySecretOf(origem);
        return porOrigem != null ? porOrigem : getGatewaySharedSecret();
    }

    /** A gravada so para aquela origem, ou null quando a loja nao tem chave propria. */
    public String getGatewaySecretOf(String origem) {
        String chave = chaveDeOrigem(origem);
        if (chave == null) {
            return null;
        }
        String valor = cofre.abrir(chave);
        if (valor == null || valor.trim().isEmpty()) {
            return null;
        }
        return valor;
    }

    public void setGatewaySecretFor(String origem, String secret) {
        String chave = chaveDeOrigem(origem);
        if (chave == null) {
            return;
        }
        String novo = secret == null ? null : secret.trim();
        if (novo != null && novo.isEmpty()) {
            novo = null;
        }
        String atual = cofre.abrir(chave);
        boolean mudou = novo == null ? atual != null : !novo.equals(atual);
        cofre.guardar(chave, novo);
        if (mudou) {
            // re-parear uma origem nao apaga a fala da outra: a outra continua com a sua chave
            limparRepeticoes(origem);
        }
    }

    /**
     * Desliga o celular do computador: sai a chave da loja e a chave de cada fala, e a
     * contagem de cada uma recomeça junto, porque chave nova começa do zero. O resto da
     * casa fica — licença, endereço, e-mail e a cota do dia: desconectar não apaga nada
     * que a pessoa digitou, só encerra o pareamento.
     */
    public void esquecerPareamento() {
        setGatewaySharedSecret(null);
        for (String origem : PareamentoPorOrigem.ORIGENS) {
            setGatewaySecretFor(origem, null);
            // o setter so limpa quando o valor muda; aqui tem de limpar sempre
            limparRepeticoes(origem);
        }
        limparRepeticoes(null);
    }

    /** O nome da preferencia daquela origem; null para o que nao e origem conhecida. */
    private static String chaveDeOrigem(String origem) {
        String nome = nomeDeOrigem(origem);
        return nome == null ? null : KEY_GATEWAY_POR_ORIGEM + nome;
    }

    /** PDV ou HUB em minusculo; null quando nao e uma origem que a barra conhece. */
    private static String nomeDeOrigem(String origem) {
        if (origem == null) {
            return null;
        }
        String nome = origem.trim().toUpperCase(Locale.US);
        for (String conhecida : PareamentoPorOrigem.ORIGENS) {
            if (conhecida.equals(nome)) {
                return nome.toLowerCase(Locale.US);
            }
        }
        return null;
    }

    /**
     * Contador daquela fala: o rotulo que o computador declarou, sanitizado. O celular
     * nao conhece produtos: qualquer rotulo vira bucket proprio, e o vazio vale pelo
     * contador comum de sempre.
     */
    private static String comOrigem(String base, String origem) {
        if (origem == null) {
            return base;
        }
        String rotulo = origem.trim().toUpperCase(Locale.US).replaceAll("[^A-Z0-9]", "");
        return rotulo.isEmpty() ? base : base + "_" + rotulo.toLowerCase(Locale.US);
    }

    public String getE2ePrivateKey() {
        return prefs.getString(KEY_E2E_PRIVATE, null);
    }

    public String getE2ePublicKey() {
        return prefs.getString(KEY_E2E_PUBLIC, null);
    }

    /** O formato de blob de quem gravou a chave privada; null = veio de versao anterior. */
    public String getE2eCarimbo() {
        return prefs.getString(KEY_E2E_CARIMBO, null);
    }

    /** A sonda selada que prova se a chave do aparelho ainda e a mesma de quem gravou. */
    public String getE2eSonda() {
        return prefs.getString(KEY_E2E_SONDA, null);
    }

    public void setE2eKeys(String wrappedPrivateKey, String publicKey, String carimbo, String sonda) {
        prefs.edit()
                .putString(KEY_E2E_PRIVATE, wrappedPrivateKey)
                .putString(KEY_E2E_PUBLIC, publicKey)
                .putString(KEY_E2E_CARIMBO, carimbo)
                .putString(KEY_E2E_SONDA, sonda)
                .apply();
    }

    /** Descarta o par que a chave deste aparelho nao abre mais. */
    public void esquecerE2e() {
        prefs.edit().remove(KEY_E2E_PRIVATE).remove(KEY_E2E_PUBLIC)
                .remove(KEY_E2E_CARIMBO).remove(KEY_E2E_SONDA).apply();
    }

    /**
     * O nome do estado da protegao de ponta a ponta, para a tela explicar. Null quando a
     * ponta a ponta esta de pe: o aviso nao e um recado gravado, e o retrato de agora.
     */
    public String getE2eAviso() {
        return prefs.getString(KEY_E2E_AVISO, null);
    }

    public void setE2eAviso(String estado) {
        if (estado == null) {
            prefs.edit().remove(KEY_E2E_AVISO).apply();
        } else {
            prefs.edit().putString(KEY_E2E_AVISO, estado).apply();
        }
    }

    /** Consome uma unidade da cota comum do dia; false quando o celular atingiu o teto. */
    public synchronized boolean consumeSmsQuota() {
        return consumeSmsQuota(null);
    }

    /**
     * Consome uma unidade da cota do dia daquela origem; false quando ela atingiu o teto.
     * Assim um PDV falante nao esgota o dia do Hub, e vice-versa.
     *
     * A origem que ainda nao contou nada neste aparelho herda a contagem da loja inteira,
     * para a isolacao nao devolver cota a quem ja a gastou hoje. Null ou origem
     * desconhecida e o contador comum de sempre: vale o do celular, o do envio feito na
     * propria tela.
     */
    public synchronized boolean consumeSmsQuota(String origem) {
        int hoje = diaDeHoje();
        String chaveDia = comOrigem(KEY_QUOTA_DAY, origem);
        String chaveUso = comOrigem(KEY_QUOTA_COUNT, origem);
        boolean herda = !chaveDia.equals(KEY_QUOTA_DAY) && !prefs.contains(chaveDia);
        int dia = prefs.getInt(herda ? KEY_QUOTA_DAY : chaveDia, 0);
        int usados = dia != hoje ? 0 : prefs.getInt(herda ? KEY_QUOTA_COUNT : chaveUso, 0);
        if (usados >= DAILY_LIMIT) {
            return false;
        }
        prefs.edit().putInt(chaveDia, hoje).putInt(chaveUso, usados + 1).apply();
        return true;
    }

    public long getLastSequence(String origem) {
        String chave = comOrigem(KEY_LAST_SEQUENCE, origem);
        if (prefs.contains(chave)) {
            return prefs.getLong(chave, 0L);
        }
        return prefs.getLong(KEY_LAST_SEQUENCE, 0L);
    }

    public void setLastSequence(String origem, long sequencia) {
        if (sequencia > 0) {
            prefs.edit().putLong(comOrigem(KEY_LAST_SEQUENCE, origem), sequencia).apply();
        }
    }

    /** True quando o identificador do pedido ja foi aceito por esta origem. */
    public synchronized boolean isKnownJobId(String origem, String id) {
        String texto = id != null ? id.trim() : "";
        if (texto.isEmpty()) {
            return false;
        }
        for (String visto : readSeenJobs(origem)) {
            if (visto.equals(texto)) {
                return true;
            }
        }
        return false;
    }

    public synchronized void rememberJobId(String origem, String id) {
        String texto = id != null ? id.trim() : "";
        if (texto.isEmpty()) {
            return;
        }
        ArrayList<String> ids = new ArrayList<>();
        for (String visto : readSeenJobs(origem)) {
            if (!visto.equals(texto)) {
                ids.add(visto);
            }
        }
        ids.add(texto);
        while (ids.size() > SEEN_JOBS_LIMIT) {
            ids.remove(0);
        }
        prefs.edit().putString(comOrigem(KEY_SEEN_JOBS, origem), TextUtils.join("|", ids)).apply();
    }

    /** A lista de ids daquela origem; na primeira vez dela vale a lista comum de antes. */
    private String[] readSeenJobs(String origem) {
        String chave = comOrigem(KEY_SEEN_JOBS, origem);
        String texto = prefs.contains(chave) || chave.equals(KEY_SEEN_JOBS)
                ? prefs.getString(chave, "")
                : prefs.getString(KEY_SEEN_JOBS, "");
        if (texto == null || texto.isEmpty()) {
            return new String[0];
        }
        return texto.split("\\|");
    }

    /**
     * Esquece a fala da origem que acabou de mudar de chave; a das outras fica. Em vez de
     * apagar as chaves, escreve-as vazias: uma lista que nao existe ainda herda a da loja
     * inteira, e o que um pareamento novo precisa e de comeco, nao da heranca.
     */
    private void limparRepeticoes(String origem) {
        prefs.edit().putLong(comOrigem(KEY_LAST_SEQUENCE, origem), 0L)
                .putString(comOrigem(KEY_SEEN_JOBS, origem), "").apply();
    }

    private static int diaDeHoje() {
        Calendar cal = Calendar.getInstance();
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR);
    }

    public String getPdvBaseUrl() {
        return prefs.getString(KEY_PDV_BASE_URL, null);
    }

    public void setPdvBaseUrl(String url) {
        prefs.edit().putString(KEY_PDV_BASE_URL, url != null ? url.trim() : null).apply();
    }
}
