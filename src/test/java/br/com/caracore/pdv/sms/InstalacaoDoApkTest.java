// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A entrega do APK conferido ao Android, conferida sem toque na tela. O que nao pode
 * falhar de jeito nenhum: o arquivo e re-conferido no ultimo instante antes de o Android
 * abrir o pacote (entre o baixar e o tocar ele pode ter mudado de disco), o que nao confere
 * e apagado em vez de instalado, e a intent nunca leva caminho puro: so URI do FileProvider
 * com leitura concedida para esta entrega.
 */
public class InstalacaoDoApkTest {

    private final Context contexto = mock(Context.class);
    private File pastaRaiz;

    @Before
    public void pastaDaMaquina() throws Exception {
        pastaRaiz = Files.createTempDirectory("gaspar-instala").toFile();
    }

    private File apkCom(byte[] conteudo) throws Exception {
        File arquivo = new File(pastaRaiz, "gaspar.apk");
        OutputStream saida = new FileOutputStream(arquivo);
        try {
            saida.write(conteudo);
        } finally {
            saida.close();
        }
        return arquivo;
    }

    private static String sha256De(byte[] conteudo) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        StringBuilder texto = new StringBuilder();
        for (byte valor : digest.digest(conteudo)) {
            texto.append(String.format("%02x", valor));
        }
        return texto.toString();
    }

    @Test
    public void oApkMoraNaPastaDoCacheQueOManifestoDeclarou() throws Exception {
        File cache = pastaRaiz;
        when(contexto.getCacheDir()).thenReturn(cache);

        File destino = InstaladorDoApk.diretorioDoApk(contexto);

        assertEquals(cache.getCanonicalPath(), destino.getParentFile().getCanonicalPath());
        assertEquals(InstaladorDoApk.PASTA_NO_CACHE, destino.getName());
        assertEquals("canal", destino.getName());
    }

    @Test
    public void antesDoApi26OCelularNaoTemOQuePerguntar() {
        // na maquina de teste o numero da versao vale zero, que e menos que 26: o Android
        // decide sozinho no momento em que a intent abre, e nada aqui pode travar a entrega.
        assertTrue(InstaladorDoApk.podePedirInstalacao(contexto));
    }

    @Test
    public void aTelaQueLiberaInstalacaoLevaONomeDoPacote() throws Exception {
        when(contexto.getApplicationContext()).thenReturn(contexto);
        when(contexto.getPackageName()).thenReturn("br.com.caracore.pdv.sms");
        Uri pacote = mock(Uri.class);
        final List<Object[]> argumentos = new java.util.ArrayList<>();
        try (MockedStatic<Uri> enderecos = Mockito.mockStatic(Uri.class);
             MockedConstruction<Intent> intents = mockConstruction(Intent.class,
                     (quem, contextoDoIntent) -> argumentos.add(contextoDoIntent.arguments().toArray()))) {
            enderecos.when(() -> Uri.parse(anyString())).thenReturn(pacote);

            Intent tela = InstaladorDoApk.telaParaLiberalInstalacao(contexto);

            assertEquals(1, intents.constructed().size());
            assertSame(tela, intents.constructed().get(0));
            enderecos.verify(() -> Uri.parse("package:br.com.caracore.pdv.sms"));
            assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    argumentos.get(0)[0]);
            assertSame("a tela so abre para este pacote", pacote, argumentos.get(0)[1]);
        }
    }

    @Test
    public void oArquivoQueConfereEEntregueSemMudarDeLugar() throws Exception {
        byte[] conteudo = "pacote assinado".getBytes("UTF-8");
        File arquivo = apkCom(conteudo);

        assertSame(arquivo, InstaladorDoApk.paraInstalar(contexto, arquivo, sha256De(conteudo)));
        assertTrue("entregar nao apaga o que confere", arquivo.isFile());
    }

    @Test
    public void oArquivoQueSumiuDoDiscoNaoEOferecido() throws Exception {
        File sumido = new File(pastaRaiz, "nao-existe.apk");

        try {
            InstaladorDoApk.paraInstalar(contexto, sumido,
                    sha256De("qualquer coisa".getBytes("UTF-8")));
            fail("arquivo ausente nao pode virar instalacao");
        } catch (InstaladorDoApk.Falha semArquivo) {
            assertEquals("o arquivo baixado nao esta mais no celular", semArquivo.getMessage());
        }

        try {
            InstaladorDoApk.paraInstalar(contexto, null,
                    sha256De("qualquer coisa".getBytes("UTF-8")));
            fail("sem arquivo nao ha o que instalar");
        } catch (InstaladorDoApk.Falha nulo) {
            assertEquals("o arquivo baixado nao esta mais no celular", nulo.getMessage());
        }
    }

    @Test
    public void oArquivoQueMudouDeDiscoEApagadoEmVezDeInstalado() throws Exception {
        File arquivo = apkCom("o que baixou".getBytes("UTF-8"));

        try {
            InstaladorDoApk.paraInstalar(contexto, arquivo, sha256De("outra coisa".getBytes("UTF-8")));
            fail("pacote adulterado nao pode ser oferecido ao Android");
        } catch (InstaladorDoApk.Falha mudou) {
            assertEquals("o arquivo baixado nao confere com o do manifesto", mudou.getMessage());
        }
        assertFalse("o que nao confere nao fica no celular esperando o proximo toque", arquivo.isFile());
    }

    @Test
    public void aEntregaPedLeituraSomenteParaEstaIntent() throws Exception {
        File arquivo = apkCom("pacote".getBytes("UTF-8"));
        Uri uri = mock(Uri.class);
        try (MockedStatic<FileProvider> provedor = Mockito.mockStatic(FileProvider.class);
             MockedConstruction<Intent> intents = mockConstruction(Intent.class)) {
            provedor.when(() -> FileProvider.getUriForFile(eq(contexto),
                    eq(InstaladorDoApk.AUTORIDADE), eq(arquivo))).thenReturn(uri);

            Intent entrega = InstaladorDoApk.intentDeInstalacao(contexto, arquivo);

            provedor.verify(() -> FileProvider.getUriForFile(contexto,
                    InstaladorDoApk.AUTORIDADE, arquivo));
            verify(intents.constructed().get(0)).setDataAndType(eq(uri),
                    eq("application/vnd.android.package-archive"));
            verify(intents.constructed().get(0)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            verify(intents.constructed().get(0)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            assertSame(intents.constructed().get(0), entrega);
            assertEquals(1, intents.constructed().size());
        }
    }

    @Test
    public void aAutoridadeDaEntregaEADeclaradaNoManifesto() {
        assertEquals("br.com.caracore.pdv.sms.canal.fileprovider", InstaladorDoApk.AUTORIDADE);
        assertNotEquals("nunca um caminho puro", "file://", InstaladorDoApk.AUTORIDADE);
    }
}
