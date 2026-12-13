// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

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
import static org.mockito.Mockito.mockStatic;

/**
 * O que o celular ainda diz ao computador por HTTP: o diagnostico do pareamento e a
 * chave publica do E2E. As duas falam cifrado com a chave da ponte e so saem quando ha
 * pareamento. O celular receptor nao devolve comprovante nem decisao de pedido: essas
 * portas nao existem mais.
 */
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
