// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.net.InetAddress;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

public class ComunicacaoPdvTest {
    /** A cifra da maquina, no mesmo formato da do Keystore do celular. */
    private static final CifraDaBanca CASA = new CifraDaBanca("chave-do-aparelho");

    private static final String SEGREDO = "Z2FzcGFyLXBvbnRlLWN1cnRh";
    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final LinkedBlockingQueue<String[]> recebidos = new LinkedBlockingQueue<>();
    private final AtomicInteger codigo = new AtomicInteger(200);
    private final AtomicInteger falhasRestantes = new AtomicInteger();
    private ServerSocket servidor;
    private Thread linha;
    private final AtomicReference<Exception> erroServidor = new AtomicReference<>();
    private MockedStatic<Base64> base64;
    private MockedStatic<PdvSmsLogger> logs;
    private MockedStatic<CifraDoKeystore> cifra;

    @Before
    public void iniciar() throws Exception {
        base64 = mockStatic(Base64.class);
        base64.when(() -> Base64.decode(anyString(), anyInt()))
                .thenAnswer(c -> java.util.Base64.getDecoder().decode((String) c.getArgument(0)));
        base64.when(() -> Base64.encodeToString(any(byte[].class), anyInt()))
                .thenAnswer(c -> java.util.Base64.getEncoder().encodeToString((byte[]) c.getArgument(0)));
        logs = mockStatic(PdvSmsLogger.class);
        // as classes de produto constroem as preferencias sozinhas: aqui elas usam a cifra
        // da maquina em vez do Keystore, que nao existe num teste de maquina.
        cifra = mockStatic(CifraDoKeystore.class);
        cifra.when(() -> CifraDoKeystore.doAparelho()).thenReturn(CASA);
        servidor = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        linha = new Thread(this::atender, "pdv-http-de-teste");
        linha.setDaemon(true);
        linha.start();
    }

    @After
    public void fechar() throws Exception {
        try {
            if (servidor != null) servidor.close();
            if (linha != null) {
                linha.join(5000);
                assertFalse("servidor de teste nao encerrou", linha.isAlive());
            }
            if (erroServidor.get() != null) {
                throw new AssertionError("servidor de teste falhou", erroServidor.get());
            }
        } finally {
            if (cifra != null) cifra.close();
            if (logs != null) logs.close();
            if (base64 != null) base64.close();
        }
    }

    @Test
    public void diagnosticoEnviaCamposEPropagaRespostaDoPdv() throws Exception {
        assertNull(SetupDiagnosticHelper.reportToPdv(url() + "///", "token-ficticio",
                true, false, null, "chave-publica"));
        String[] chamada = proxima();
        assertEquals("POST", chamada[0]);
        assertEquals("/api/mobile/diagnostic", chamada[1]);
        JSONObject corpo = new JSONObject(chamada[2]);
        assertEquals("token-ficticio", corpo.getString("token"));
        assertTrue(corpo.getBoolean("sms_ok"));
        assertFalse(corpo.getBoolean("battery_ok"));
        assertEquals("", corpo.getString("message"));
        assertEquals("chave-publica", corpo.getString("phone_public_key"));

        codigo.set(403);
        assertEquals("O computador respondeu 403",
                SetupDiagnosticHelper.reportToPdv(url(), "token", false, true, "erro", ""));
        assertFalse(new JSONObject(proxima()[2]).has("phone_public_key"));
    }

    @Test
    public void diagnosticoRecusaDadosAusentesSemChamarPdv() {
        assertEquals("Dados inválidos", SetupDiagnosticHelper.reportToPdv(null, "token", true, true, "", ""));
        assertEquals("Dados inválidos", SetupDiagnosticHelper.reportToPdv(url(), "", true, true, "", ""));
        assertTrue(recebidos.isEmpty());
    }

    @Test
    public void comprovanteCifradoRepeteUmaVezEEnviaOsCampos() throws Exception {
        parear();
        falhasRestantes.set(1);
        assertTrue(SmsReceiptSender.send(guarda.contexto, "sms-1", "entregue", null));
        String[] primeira = proxima();
        String[] segunda = proxima();
        assertEquals("/api/mobile/receipt", primeira[1]);
        assertEquals(primeira[1], segunda[1]);
        JSONObject claro = decifrar(segunda[2]);
        assertEquals("sms-1", claro.getString("id"));
        assertEquals("entregue", claro.getString("status"));
        assertEquals("", claro.getString("detail"));
        assertTrue(claro.getLong("ts") > 0);
        assertTrue(recebidos.isEmpty());
    }

    @Test
    public void chavePublicaETransmitidaCifradaSomenteQuandoHaPareamento() throws Exception {
        assertFalse(E2EKeySender.send(guarda.contexto));
        parear();
        assertFalse(E2EKeySender.send(guarda.contexto));
        new SmsPreferences(guarda.contexto, CASA).setE2eKeys("privada-ficticia", "publica-ficticia", null, null);
        assertTrue(E2EKeySender.send(guarda.contexto));
        String[] chamada = proxima();
        assertEquals("/api/mobile/key", chamada[1]);
        assertEquals("publica-ficticia", decifrar(chamada[2]).getString("phone_public_key"));
        codigo.set(403);
        assertFalse(E2EKeySender.send(guarda.contexto));
    }

    @Test
    public void decisaoFicaPendenteSePdvRecusarEEnviadaAposSucesso() throws Exception {
        parear();
        ConfirmationRequest pedido = new ConfirmationRequest("pedido-1", "desconto", "venda",
                100, "", 1_800_000_000_000L, 1_700_000_000_000L, "PDV");
        ConfirmationStore.enfileirar(guarda.contexto, pedido);
        ConfirmationStore.decidir(guarda.contexto, pedido.id, "negado", "manual");
        codigo.set(503);
        ConfirmationResponder.reenviarPendentes(guarda.contexto);
        assertFalse(ConfirmationStore.marcadoEnviado(guarda.contexto, pedido.id));
        assertEquals("/api/mobile/confirmacao", proxima()[1]);
        codigo.set(200);
        ConfirmationResponder.reenviarPendentes(guarda.contexto);
        String[] chamada = proxima();
        JSONObject claro = decifrar(chamada[2]);
        assertEquals("pedido-1", claro.getString("id"));
        assertEquals("negado", claro.getString("status"));
        assertEquals("manual", claro.getString("metodo"));
        assertTrue(ConfirmationStore.marcadoEnviado(guarda.contexto, pedido.id));
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
    }

    @Test
    public void portaSemConfirmacaoParaOBaterDeNovoSemPerderADecisao() throws Exception {
        parear();
        ConfirmationRequest pedido = new ConfirmationRequest("pedido-2", "desconto", "venda",
                100, "", 1_800_000_000_000L, 1_700_000_000_000L, "PDV");
        ConfirmationStore.enfileirar(guarda.contexto, pedido);
        ConfirmationStore.decidir(guarda.contexto, pedido.id, "aprovado", "manual");
        codigo.set(404);
        ConfirmationResponder.reenviarPendentes(guarda.contexto);
        assertEquals("/api/mobile/confirmacao", proxima()[1]);
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
        assertFalse("descartar nao e dizer que chegou", ConfirmationStore.marcadoEnviado(guarda.contexto, pedido.id));
        ConfirmationResponder.reenviarPendentes(guarda.contexto);
        assertTrue("a decisao sem porta nao bate na porta de novo", recebidos.isEmpty());
    }

    @Test
    public void decisaoDePedidoVencidoSaiDaFilaSemChamarOPdv() {
        parear();
        long agora = System.currentTimeMillis();
        ConfirmationRequest pedido = new ConfirmationRequest("pedido-3", "sangria", "caixa",
                100, "", agora - 1000L, agora - 60_000L, "PDV");
        ConfirmationStore.enfileirar(guarda.contexto, pedido);
        ConfirmationStore.decidir(guarda.contexto, pedido.id, "expirado", "prazo");
        ConfirmationResponder.reenviarPendentes(guarda.contexto);
        assertTrue("pedido vencido nao tem mais para onde voltar", recebidos.isEmpty());
        assertTrue(ConfirmationStore.filaDeEnvio(guarda.contexto).isEmpty());
    }

    @Test
    public void pedidoDeTesteNaoEnviaDadosParaPdv() {
        ConfirmationRequest teste = new ConfirmationRequest("teste", "desconto", "venda",
                100, "", 1_800_000_000_000L, 1_700_000_000_000L, "teste");
        assertTrue(ConfirmationResponder.enviar(guarda.contexto, teste, "aprovado", "manual"));
        assertTrue(recebidos.isEmpty());
    }

    @Test
    public void reenvioDePendentesComFilaQuebradaViraLogENaoLanca() {
        try (MockedStatic<ConfirmationStore> loja = mockStatic(ConfirmationStore.class)) {
            loja.when(() -> ConfirmationStore.filaDeEnvio(any()))
                    .thenThrow(new IllegalStateException("historico corrompido"));
            ConfirmationResponder.reenviarPendentes(guarda.contexto);
            logs.verify(() -> PdvSmsLogger.w(eq("ConfirmationSender"), contains("falha"), any(Throwable.class)));
        }
    }

    @Test
    public void entregaComPreferenciasQuebradasDevolveTentaDepoisENaoLanca() {
        // sem aplicacao o SmsPreferences estoura na porta da casa: a decisao fica para depois
        Context quebrado = mock(Context.class);
        ConfirmationRequest pedido = new ConfirmationRequest("pedido-quebra", "desconto", "venda",
                100, "", 1_800_000_000_000L, 1_700_000_000_000L, "PDV");
        assertEquals(ConfirmationResponder.TENTA_DEPOIS,
                ConfirmationResponder.entregar(quebrado, pedido, "aprovado", "biometria"));
        logs.verify(() -> PdvSmsLogger.w(eq("ConfirmationSender"), contains("falha"), any(Throwable.class)));
    }

    private void parear() {
        SmsPreferences prefs = new SmsPreferences(guarda.contexto, CASA);
        prefs.setPdvBaseUrl(url() + "/");
        prefs.setGatewaySharedSecret(SEGREDO);
    }

    private String url() {
        return "http://127.0.0.1:" + servidor.getLocalPort();
    }

    private void atender() {
        while (!servidor.isClosed()) {
            try (Socket cliente = servidor.accept()) {
                cliente.setSoTimeout(5000);
                BufferedInputStream entrada = new BufferedInputStream(cliente.getInputStream());
                String requisicao = Bancada.leLinha(entrada);
                if (requisicao == null) throw new EOFException("requisicao ausente");
                String[] partes = requisicao.split(" ");
                if (partes.length < 2) throw new IOException("requisicao invalida: " + requisicao);
                int tamanho = -1;
                String cabecalho;
                while ((cabecalho = Bancada.leLinha(entrada)) != null && !cabecalho.isEmpty()) {
                    if (cabecalho.toLowerCase(Locale.ROOT).startsWith("content-length:")) {
                        tamanho = Integer.parseInt(cabecalho.substring(cabecalho.indexOf(':') + 1).trim());
                    }
                }
                if (tamanho < 0) throw new IOException("Content-Length ausente");
                ByteArrayOutputStream corpo = new ByteArrayOutputStream();
                for (int i = 0; i < tamanho; i++) {
                    int b = entrada.read();
                    if (b < 0) throw new EOFException("corpo incompleto");
                    corpo.write(b);
                }
                recebidos.add(new String[]{partes[0], partes[1],
                        new String(corpo.toByteArray(), StandardCharsets.UTF_8)});
                int resposta = falhasRestantes.getAndUpdate(n -> Math.max(0, n - 1)) > 0 ? 503 : codigo.get();
                Bancada.escrever(cliente.getOutputStream(),
                        "HTTP/1.1 " + resposta + " Test\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
            } catch (Exception falha) {
                if (!servidor.isClosed()) erroServidor.compareAndSet(null, falha);
                break;
            }
        }
    }

    private String[] proxima() throws Exception {
        String[] chamada = recebidos.poll(2, TimeUnit.SECONDS);
        assertNotNull("esperava requisicao local", chamada);
        return chamada;
    }

    private JSONObject decifrar(String corpo) throws Exception {
        byte[] blob = java.util.Base64.getDecoder().decode(new JSONObject(corpo).getString("blob"));
        GatewayCrypto cifra = new GatewayCrypto(java.util.Base64.getDecoder().decode(SEGREDO));
        return new JSONObject(new String(cifra.decrypt(blob), StandardCharsets.UTF_8));
    }
}
