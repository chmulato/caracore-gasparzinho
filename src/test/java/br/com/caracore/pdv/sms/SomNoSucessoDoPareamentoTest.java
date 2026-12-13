// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.media.SoundPool;
import android.os.Looper;

import com.google.zxing.integration.android.IntentIntegrator;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowToast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * O plim so toca quando o pareamento fecha com o Gaspar de verdade: o leitor de
 * QR real do zxing devolve o resultado e o "Gaspar" e um servidor de loopback que
 * diz sim (200) ou nao (500). Cancelado, QR invalido e erro ficam em silencio.
 */
@RunWith(RobolectricTestRunner.class)
public class SomNoSucessoDoPareamentoTest {

    private ServerSocket servidor;
    private Thread guardao;
    private volatile int codigoResposta = 200;
    private MockedConstruction<SoundPool> constroiSom;
    private final AtomicReference<SoundPool.OnLoadCompleteListener> ouvinte = new AtomicReference<>();

    @Before
    public void liga() throws Exception {
        servidor = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        guardao = new Thread(this::serve);
        guardao.setDaemon(true);
        guardao.start();
        constroiSom = Mockito.mockConstruction(SoundPool.class, (fake, construido) ->
                doAnswer(invocacao -> {
                    ouvinte.set(invocacao.getArgument(0));
                    return null;
                }).when(fake).setOnLoadCompleteListener(Mockito.any()));
    }

    /** O "Gaspar" de teste: um soquete de loopback que le o diagnostico e diz sim ou nao. */
    private void serve() {
        while (!servidor.isClosed()) {
            try {
                atende(servidor.accept());
            } catch (Exception fechou) {
                return;
            }
        }
    }

    private void atende(Socket soquete) throws Exception {
        try (Socket conexao = soquete) {
            InputStream entrada = conexao.getInputStream();
            ByteArrayOutputStream cru = new ByteArrayOutputStream();
            int lido;
            while ((lido = entrada.read()) >= 0) {
                cru.write(lido);
                byte[] ateAgora = cru.toByteArray();
                if (ateAgora.length >= 4
                        && ateAgora[ateAgora.length - 4] == '\r'
                        && ateAgora[ateAgora.length - 3] == '\n'
                        && ateAgora[ateAgora.length - 2] == '\r'
                        && ateAgora[ateAgora.length - 1] == '\n') {
                    break;
                }
            }
            byte[] cabecalhos = cru.toByteArray();
            String texto = new String(cabecalhos, StandardCharsets.US_ASCII);
            int fim = texto.indexOf("\r\n\r\n");
            if (fim < 0) {
                fim = cabecalhos.length;
            }
            int comprimento = 0;
            for (String linha : texto.substring(0, fim).split("\r\n")) {
                if (linha.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    comprimento = Integer.parseInt(linha.substring(15).trim());
                }
            }
            int corpoRecebido = cabecalhos.length - fim - 4;
            byte[] pedaco = new byte[4096];
            while (corpoRecebido < comprimento) {
                lido = entrada.read(pedaco);
                if (lido < 0) {
                    break;
                }
                corpoRecebido += lido;
            }
            String resposta = "HTTP/1.1 " + codigoResposta + " OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            conexao.getOutputStream().write(resposta.getBytes(StandardCharsets.US_ASCII));
            conexao.getOutputStream().flush();
        }
    }

    @After
    public void desliga() throws Exception {
        constroiSom.close();
        servidor.close();
        guardao.join(2000);
    }

    @Test
    public void pareamentoCanceladoNaoTocaSom() {
        ScanSetupActivity tela = abreTela();

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, new Intent());

        assertEquals(tela.getString(R.string.setup_scan_cancelled), ShadowToast.getTextOfLatestToast());
        assertTrue(tela.isFinishing());
        assertEquals("cancelar e silencio", 0, constroiSom.constructed().size());
    }

    @Test
    public void qrcodeInvalidoNaoTocaSom() {
        ScanSetupActivity tela = abreTela();
        Intent recado = new Intent();
        recado.putExtra("SCAN_RESULT", "isso nao e um qr da gente");

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, recado);

        assertEquals(tela.getString(R.string.setup_scan_invalid), ShadowToast.getTextOfLatestToast());
        assertTrue(tela.isFinishing());
        assertEquals("QR invalido e silencio", 0, constroiSom.constructed().size());
    }

    @Test
    public void sucessoComOGasparTocaOPlimESoltaOPlayer() {
        codigoResposta = 200;
        ScanSetupActivity tela = abreTela();
        Intent recado = new Intent();
        recado.putExtra("SCAN_RESULT", payloadDoServidorLocal());

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, recado);
        esperaToast();

        assertEquals(tela.getString(R.string.setup_success), ShadowToast.getTextOfLatestToast());
        assertEquals(1, constroiSom.constructed().size());
        SoundPool player = constroiSom.constructed().get(0);
        assertNotNull("o som foi pedido antes do fim", ouvinte.get());

        ouvinte.get().onLoadComplete(player, 5, 0);
        verify(player).play(5, 0.55f, 0.55f, 1, 0, 1f);

        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
        verify(player).release();
        assertTrue(tela.isFinishing());
    }

    @Test
    public void erroDoComputadorNaoTocaSom() {
        codigoResposta = 500;
        ScanSetupActivity tela = abreTela();
        Intent recado = new Intent();
        recado.putExtra("SCAN_RESULT", payloadDoServidorLocal());

        tela.onActivityResult(IntentIntegrator.REQUEST_CODE, Activity.RESULT_OK, recado);
        esperaToast();

        assertEquals(tela.getString(R.string.setup_report_error, "O computador respondeu 500"),
                ShadowToast.getTextOfLatestToast());
        assertEquals("erro do computador e silencio", 0, constroiSom.constructed().size());
    }

    // ------------------------------------------------------------------ miudezas

    private ScanSetupActivity abreTela() {
        return Robolectric.buildActivity(ScanSetupActivity.class).setup().get();
    }

    private String payloadDoServidorLocal() {
        return "CARACORE-SETUP|127.0.0.1|" + servidor.getLocalPort()
                + "|Y2hhdmUtdGVzdGU=|token-7|CC-000001-cafe1234";
    }

    /** O diagnostico sai em thread de fundo; espera o toast aparecer sem travar. */
    private void esperaToast() {
        long limite = System.currentTimeMillis() + 8000;
        while (ShadowToast.getTextOfLatestToast() == null && System.currentTimeMillis() < limite) {
            shadowOf(Looper.getMainLooper()).idleFor(25, TimeUnit.MILLISECONDS);
        }
        assertNotNull("o pareamento tinha de responder", ShadowToast.getTextOfLatestToast());
    }
}