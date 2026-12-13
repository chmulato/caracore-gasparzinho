// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * O plim do fantasminha sem celular: o arquivo de audio conferido byte a byte e o
 * player interceptado para provar a trilha de sonoridade, o volume modesto e a
 * soltura do recurso depois que o som acaba.
 */
@RunWith(RobolectricTestRunner.class)
public class SomDoPareamentoTest {

    @Test
    public void oArquivoDoSomEUmWavCurtoMono16BitsESuave() throws Exception {
        InputStream bruto = RuntimeEnvironment.getApplication().getResources()
                .openRawResource(R.raw.som_fantasminha);
        byte[] dados = lerTudo(bruto);
        assertEquals("RIFF", texto(dados, 0, 4));
        assertEquals("WAVE", texto(dados, 8, 4));

        int pos = 12;
        int formato = -1;
        int canais = -1;
        int taxa = -1;
        int bits = -1;
        byte[] corpo = null;
        while (pos + 8 <= dados.length) {
            String nome = texto(dados, pos, 4);
            int tamanho = leIntPequeno(dados, pos + 4);
            byte[] conteudo = new byte[tamanho];
            System.arraycopy(dados, pos + 8, conteudo, 0, tamanho);
            if ("fmt ".equals(nome)) {
                formato = leShortPequeno(conteudo, 0);
                canais = leShortPequeno(conteudo, 2);
                taxa = leIntPequeno(conteudo, 4);
                bits = leShortPequeno(conteudo, 14);
            } else if ("data".equals(nome)) {
                corpo = conteudo;
            }
            pos += 8 + tamanho + (tamanho % 2);
        }

        assertEquals("formato PCM", 1, formato);
        assertEquals("mono", 1, canais);
        assertEquals("16 bits", 16, bits);
        assertTrue("taxa fora do comum: " + taxa, taxa >= 8000 && taxa <= 48000);
        assertNotNull("sem bloco de dados", corpo);
        double duracao = corpo.length / (double) (taxa * (bits / 8));
        assertTrue("duracao fora de 0,3-0,6 s: " + duracao, duracao >= 0.3 && duracao <= 0.6);

        int pico = 0;
        for (int i = 0; i + 1 < corpo.length; i += 2) {
            pico = Math.max(pico, Math.abs(amostraAssinada(corpo, i)));
        }
        assertTrue("pico alto demais (estouraria): " + pico, pico <= 0.6 * 32767);
        assertTrue("pico baixo demais (nao se ouve): " + pico, pico >= 0.1 * 32767);
    }

    @Test
    public void tocarTocaPlimDepoisDeCarregarSoltaOPlayerNaTrilhaDeSonoridade() {
        AtomicReference<SoundPool.OnLoadCompleteListener> ouvinte = new AtomicReference<>();
        AtomicReference<AudioAttributes> atributos = new AtomicReference<>();
        try (MockedConstruction<SoundPool> constroi = Mockito.mockConstruction(SoundPool.class,
                (fake, construido) -> {
                    for (Object argumento : construido.arguments()) {
                        if (argumento instanceof AudioAttributes) {
                            atributos.set((AudioAttributes) argumento);
                        }
                    }
                    doAnswer(invocacao -> {
                        ouvinte.set(invocacao.getArgument(0));
                        return null;
                    }).when(fake).setOnLoadCompleteListener(any());
                })) {

            SomDoPareamento.tocar(RuntimeEnvironment.getApplication());

            assertEquals(1, constroi.constructed().size());
            SoundPool player = constroi.constructed().get(0);
            assertEquals("sai pela trilha de sonoridade: o silencioso do aparelho vale",
                    AudioAttributes.USAGE_NOTIFICATION, atributos.get().getUsage());
            assertEquals(AudioAttributes.CONTENT_TYPE_SONIFICATION, atributos.get().getContentType());
            assertNotNull("o player precisa avisar quando o som carregar", ouvinte.get());

            ouvinte.get().onLoadComplete(player, 7, 0);
            verify(player).play(7, 0.55f, 0.55f, 1, 0, 1f);
            verify(player, never()).release();

            shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
            verify(player).release();
        }
    }

    @Test
    public void tocarNaoTocaSeOFalharMasSoltaOPlayerIgualmente() {
        AtomicReference<SoundPool.OnLoadCompleteListener> ouvinte = new AtomicReference<>();
        try (MockedConstruction<SoundPool> constroi = Mockito.mockConstruction(SoundPool.class,
                (fake, construido) -> doAnswer(invocacao -> {
                    ouvinte.set(invocacao.getArgument(0));
                    return null;
                }).when(fake).setOnLoadCompleteListener(any()))) {

            SomDoPareamento.tocar(RuntimeEnvironment.getApplication());
            SoundPool player = constroi.constructed().get(0);

            ouvinte.get().onLoadComplete(player, 7, 1);
            verify(player, never()).play(Mockito.anyInt(), Mockito.anyFloat(), Mockito.anyFloat(),
                    Mockito.anyInt(), Mockito.anyInt(), Mockito.anyFloat());

            shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
            verify(player).release();
        }
    }

    /** Se o proprio carregamento lancou, ninguem vai avisar o fim: o catch tem de soltar o player. */
    @Test
    public void tocarSoltaOPlayerSeOCarregamentoLancaExcecao() {
        try (MockedConstruction<SoundPool> constroi = Mockito.mockConstruction(SoundPool.class,
                (fake, construido) -> doThrow(new IllegalStateException("arquivo ilegivel"))
                        .when(fake).load(any(Context.class), Mockito.anyInt(), Mockito.anyInt()))) {

            SomDoPareamento.tocar(RuntimeEnvironment.getApplication());

            assertEquals(1, constroi.constructed().size());
            SoundPool player = constroi.constructed().get(0);
            verify(player).release();
            verify(player, never()).play(Mockito.anyInt(), Mockito.anyFloat(), Mockito.anyFloat(),
                    Mockito.anyInt(), Mockito.anyInt(), Mockito.anyFloat());
        }
    }

    // ------------------------------------------------------------------ miudezas

    private static byte[] lerTudo(InputStream entrada) throws Exception {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] pedaco = new byte[4096];
        int lido;
        while ((lido = entrada.read(pedaco)) >= 0) {
            saida.write(pedaco, 0, lido);
        }
        entrada.close();
        return saida.toByteArray();
    }

    private static String texto(byte[] dados, int onde, int tamanho) {
        return new String(dados, onde, tamanho, StandardCharsets.US_ASCII);
    }

    private static int leIntPequeno(byte[] dados, int onde) {
        return (dados[onde] & 0xFF) | (dados[onde + 1] & 0xFF) << 8
                | (dados[onde + 2] & 0xFF) << 16 | (dados[onde + 3] & 0xFF) << 24;
    }

    private static int leShortPequeno(byte[] dados, int onde) {
        return (dados[onde] & 0xFF) | (dados[onde + 1] & 0xFF) << 8;
    }

    private static int amostraAssinada(byte[] corpo, int onde) {
        int valor = (corpo[onde] & 0xFF) | (corpo[onde + 1] & 0xFF) << 8;
        return valor > 32767 ? valor - 65536 : valor;
    }
}