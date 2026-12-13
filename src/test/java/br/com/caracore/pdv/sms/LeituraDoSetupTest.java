// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.os.PowerManager;

import com.google.zxing.integration.android.IntentIntegrator;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowToast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.robolectric.Shadows.shadowOf;

/**
 * A leitura do QR de setup, conferida sem celular nem PDV de verdade. O que se cobra aqui
 * e o contrato desta porta: ela so abre o leitor da casa, so aceita o que volta com o
 * codigo de pedido do leitor, e so grava no celular o que o QR traz -- endereco, chave de
 * pareamento e, quando houver, a licenca. Um QR cancelado, estranho ou sem chave nao pode
 * gravar nada nem avisar o computador.
 *
 * O computador que recebe o diagnostico e uma porta desta maquina falando HTTP de verdade:
 * o corpo que chega la e lido de volta, entao o que se confere e o que o QR virou no ar,
 * na ordem em que os avisos se juntam, e o que a tela mostra quando o PC aceita ou recusa.
 * A chave de pareamento passa pelo cofre; na maquina de testes a cifra e a da banca, porque
 * o Keystore so existe no aparelho.
 */
@RunWith(RobolectricTestRunner.class)
public class LeituraDoSetupTest {

    private static final String CHAVE = "chave-da-banca";
    private static final String TOKEN = "token-do-setup";
    private static final String LICENCA = "CC-202612-aabbccdd";
    private static final String CHAVE_PUBLICA = "chave-publica-da-banca";

    private Application app;
    private MockedStatic<CifraDoKeystore> cifra;
    private MockedStatic<E2ECrypto> pontaAPonta;
    private PdvFalso pdv;
    private boolean falhaNaChave;

    @Before
    public void liga() throws IOException {
        app = RuntimeEnvironment.getApplication();
        ShadowToast.reset();
        cifra = Mockito.mockStatic(CifraDoKeystore.class);
        cifra.when(CifraDoKeystore::doAparelho).thenReturn(new CifraDaBanca(CHAVE));
        pontaAPonta = Mockito.mockStatic(E2ECrypto.class);
        pontaAPonta.when(() -> E2ECrypto.ensureKeyPair(any(Context.class))).thenAnswer(chamada -> {
            if (falhaNaChave) {
                throw new IllegalStateException("keystore deste aparelho esta fechado");
            }
            return CHAVE_PUBLICA;
        });
        pdv = new PdvFalso();
        sombraDeBateria(true);
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS);
    }

    @After
    public void desliga() {
        pdv.fechar();
        pontaAPonta.close();
        cifra.close();
    }

    // ------------------------------------------------------------------ abrir o leitor

    @Test
    public void aoAbrirATelaChamaOLeitorDaCasacomOSoQr() {
        ScanSetupActivity tela = abre();

        Intent aberto = shadowOf(tela).getNextStartedActivity();
        assertNotNull("a tela de setup tem de abrir o leitor", aberto);
        assertEquals("com.google.zxing.client.android.SCAN", aberto.getAction());
        assertEquals("QR_CODE", aberto.getStringExtra("SCAN_FORMATS"));
        assertEquals(tela.getString(R.string.setup_scan_prompt), aberto.getStringExtra("PROMPT_MESSAGE"));
        assertEquals(true, aberto.getExtras().get("BEEP_ENABLED"));
        assertFalse("abrir o leitor nao fecha a tela", tela.isFinishing());
    }

    // ------------------------------------------------------------------ o que volta do leitor

    @Test
    public void respostaDeOutroPedidoNaoGraveNadaENaoFecha() {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(4321, Activity.RESULT_OK, recadoDeLeitura("CARACORE-SETUP|lixo"));

        assertNull("pedido de outra origem nao gera aviso", ShadowToast.getTextOfLatestToast());
        assertFalse("a tela segue aberta esperando o leitor certo", tela.isFinishing());
        nadaGravado();
    }

    @Test
    public void leituraCanceladaFechaASemGravarNada() {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_CANCELED, new Intent());

        assertTrue(tela.isFinishing());
        assertEquals("Leitura cancelada.", ShadowToast.getTextOfLatestToast());
        nadaGravado();
        assertEquals(0, pdv.corpos.size());
    }

    @Test
    public void qrQueNaoEPayloadDaCasaRecusadoSemReportar() {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK,
                recadoDeLeitura("aponte-a-camera"));

        assertTrue(tela.isFinishing());
        assertEquals(tela.getString(R.string.setup_scan_invalid),
                ShadowToast.getTextOfLatestToast());
        nadaGravado();
        assertEquals(0, pdv.corpos.size());
    }

    @Test
    public void qrSemChaveDePareamentoRecusado() {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK,
                recadoDeLeitura("CARACORE-SETUP|127.0.0.1|8080||" + TOKEN + "|" + LICENCA));

        assertTrue(tela.isFinishing());
        assertEquals(tela.getString(R.string.setup_scan_invalid),
                ShadowToast.getTextOfLatestToast());
        nadaGravado();
    }

    // ------------------------------------------------------------------ o que o QR grava

    @Test
    public void qrBomGravaPareamentoEnderecoELicencaEContaAoPdv() throws Exception {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK,
                recadoDeLeitura(payloadCompleto()));
        espera();

        SmsPreferences prefs = new SmsPreferences(app);
        assertEquals("http://127.0.0.1:" + pdv.porta(), prefs.getPdvBaseUrl());
        assertEquals(CHAVE, prefs.getGatewaySharedSecret());
        assertEquals(LICENCA, prefs.getChaveLicenca());

        assertEquals("o diagnostico tem de chegar uma so vez ao PDV", 1, pdv.corpos.size());
        assertTrue("caminho do diagnostico: " + pdv.caminhos.get(0),
                pdv.caminhos.get(0).startsWith("/api/mobile/diagnostic"));
        JSONObject corpo = new JSONObject(pdv.corpos.get(0));
        assertEquals(TOKEN, corpo.getString("token"));
        assertTrue(corpo.getBoolean("sms_ok"));
        assertTrue(corpo.getBoolean("battery_ok"));
        assertEquals(CHAVE_PUBLICA, corpo.getString("phone_public_key"));
        assertEquals("com tudo em ordem nao ha aviso nenhum", "", corpo.getString("message"));

        assertNotNull("o gateway tem de subir depois do setup", shadowOf(app).getNextStartedService());
        assertEquals(tela.getString(R.string.setup_success), ShadowToast.getTextOfLatestToast());
        assertTrue(tela.isFinishing());
    }

    @Test
    public void qrSemLicencaNaoGravaChaveDeLicenca() throws Exception {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, recadoDeLeitura(
                "CARACORE-SETUP|127.0.0.1|" + pdv.porta() + "|" + CHAVE + "|" + TOKEN + "|"));
        espera();

        SmsPreferences prefs = new SmsPreferences(app);
        assertNull("sem licenca no QR nao se grava licenca nenhuma", prefs.getChaveLicenca());
        assertEquals("http://127.0.0.1:" + pdv.porta(), prefs.getPdvBaseUrl());
        assertEquals(CHAVE, prefs.getGatewaySharedSecret());
        assertEquals(1, pdv.corpos.size());
        assertEquals(tela.getString(R.string.setup_success), ShadowToast.getTextOfLatestToast());
    }

    // ------------------------------------------------------------------ os avisos que vao no relatorio

    @Test
    public void semChaveSemSmsSemBateriaONavisoVaiNaOrdemCerta() throws Exception {
        falhaNaChave = true;
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS);
        sombraDeBateria(false);
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK,
                recadoDeLeitura(payloadCompleto()));
        espera();

        assertEquals(1, pdv.corpos.size());
        JSONObject corpo = new JSONObject(pdv.corpos.get(0));
        assertEquals("Chave de criptografia: este celular não conseguiu criar a chave. "
                        + "Permissões SMS: conceda no app. "
                        + "Bateria: desative otimização para este app.",
                corpo.getString("message"));
        assertFalse("sem chave publica o campo nem aparece", corpo.has("phone_public_key"));
        assertFalse(corpo.getBoolean("sms_ok"));
        assertFalse(corpo.getBoolean("battery_ok"));
        assertTrue("o setup continua mesmo com avisos", tela.isFinishing());
    }

    @Test
    public void pcQueRecusaDeixaOAvisoNaTelaEMesmoAssimLigaOGateway() throws Exception {
        pdv.status = "500 Internal Server Error";
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK,
                recadoDeLeitura(payloadCompleto()));
        espera();

        assertEquals("Configuração salva, mas o PC não recebeu o diagnóstico: O computador respondeu 500",
                ShadowToast.getTextOfLatestToast());
        assertNotNull(shadowOf(app).getNextStartedService());
        assertTrue(tela.isFinishing());
        assertEquals(CHAVE, new SmsPreferences(app).getGatewaySharedSecret());
    }

    @Test
    public void pcForaDoArNaoImpedeDeGuardarONoCelular() throws Exception {
        ScanSetupActivity tela = abre();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, recadoDeLeitura(
                "CARACORE-SETUP|127.0.0.1|1|" + CHAVE + "|" + TOKEN + "|" + LICENCA));
        espera();

        SmsPreferences prefs = new SmsPreferences(app);
        assertEquals("http://127.0.0.1:1", prefs.getPdvBaseUrl());
        assertEquals(CHAVE, prefs.getGatewaySharedSecret());
        assertEquals(LICENCA, prefs.getChaveLicenca());
        assertNotNull("o gateway sobe mesmo sem o PC no ar", shadowOf(app).getNextStartedService());
        assertTrue(tela.isFinishing());
        String aviso = ShadowToast.getTextOfLatestToast();
        assertTrue("o aviso tem de dizer que o PC nao recebeu: " + aviso,
                aviso.startsWith("Configuração salva, mas o PC não recebeu o diagnóstico: "));
    }

    // ------------------------------------------------------------------ miudezas da bancada

    private ScanSetupActivity abre() {
        return Robolectric.buildActivity(ScanSetupActivity.class).setup().get();
    }

    private String payloadCompleto() {
        return "CARACORE-SETUP|127.0.0.1|" + pdv.porta() + "|" + CHAVE + "|" + TOKEN + "|" + LICENCA;
    }

    private static Intent recadoDeLeitura(String conteudo) {
        Intent volta = new Intent();
        volta.putExtra("SCAN_RESULT", conteudo);
        return volta;
    }

    private void nadaGravado() {
        SmsPreferences prefs = new SmsPreferences(app);
        assertNull(prefs.getPdvBaseUrl());
        assertNull(prefs.getGatewaySharedSecret());
        assertNull(prefs.getChaveLicenca());
    }

    private void sombraDeBateria(boolean ignorada) {
        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        shadowOf(pm).setIgnoringBatteryOptimizations(app.getPackageName(), ignorada);
    }

    /** Espera o relatorio sair em linha separada e a tela receber a resposta dele. */
    private void espera() {
        long prazo = System.currentTimeMillis() + 8000;
        while (ShadowToast.getLatestToast() == null && System.currentTimeMillis() < prazo) {
            shadowOf(Looper.getMainLooper()).idle();
            try {
                Thread.sleep(20L);
            } catch (InterruptedException ignorado) {
                // o prazo ja cuida do resto
            }
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    /**
     * O PDV de mentirinha: uma porta desta maquina que fala HTTP de verdade e guarda o corpo
     * de cada diagnostico. A porta e sorteada na hora, entao nada depende de rede externa.
     */
    private static final class PdvFalso {
        final List<String> corpos = Collections.synchronizedList(new ArrayList<String>());
        final List<String> caminhos = Collections.synchronizedList(new ArrayList<String>());
        private final ServerSocket escuta;
        private volatile String status = "200 OK";

        PdvFalso() throws IOException {
            escuta = new ServerSocket(0);
            escuta.setSoTimeout(50);
            Thread linha = new Thread(this::servir);
            linha.setDaemon(true);
            linha.start();
        }

        int porta() {
            return escuta.getLocalPort();
        }

        void fechar() {
            try {
                escuta.close();
            } catch (IOException ignorado) {
                // ja estava fechada
            }
        }

        private void servir() {
            while (!escuta.isClosed()) {
                Socket cliente;
                try {
                    cliente = escuta.accept();
                } catch (SocketTimeoutException vagaroso) {
                    continue;
                } catch (IOException caiu) {
                    if (escuta.isClosed()) {
                        return;
                    }
                    continue;
                }
                try {
                    atender(cliente);
                } catch (IOException ignorado) {
                    // o HttpURLConnection corta a conversa do jeito dele
                } finally {
                    try {
                        cliente.close();
                    } catch (IOException ignorado) {
                        // ja estava
                    }
                }
            }
        }

        private void atender(Socket cliente) throws IOException {
            InputStream entrada = cliente.getInputStream();
            OutputStream saida = cliente.getOutputStream();
            ByteArrayOutputStream cru = new ByteArrayOutputStream();
            int b;
            while ((b = entrada.read()) >= 0) {
                cru.write(b);
                String texto = new String(cru.toByteArray(), StandardCharsets.ISO_8859_1);
                if (!texto.endsWith("\r\n\r\n")) {
                    continue;
                }
                String cabecalho = texto.substring(0, texto.length() - 4);
                byte[] faltando = new byte[tamanhoDoCorpo(cabecalho)];
                int lidos = 0;
                while (lidos < faltando.length && (b = entrada.read()) >= 0) {
                    faltando[lidos++] = (byte) b;
                }
                String primeira = cabecalho.split("\r\n")[0];
                String[] pedaco = primeira.split(" ");
                caminhos.add(pedaco.length > 1 ? pedaco[1] : "");
                corpos.add(new String(faltando, 0, lidos, StandardCharsets.UTF_8));
                saida.write(("HTTP/1.1 " + status + "\r\nContent-Length: 0\r\n"
                        + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                saida.flush();
                return;
            }
        }

        private static int tamanhoDoCorpo(String cabecalho) {
            for (String linha : cabecalho.split("\r\n")) {
                if (linha.toLowerCase(Locale.US).startsWith("content-length:")) {
                    try {
                        return Integer.parseInt(linha.substring(linha.indexOf(':') + 1).trim());
                    } catch (NumberFormatException invalido) {
                        return 0;
                    }
                }
            }
            return 0;
        }
    }
}