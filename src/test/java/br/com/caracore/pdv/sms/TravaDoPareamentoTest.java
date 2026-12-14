// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.util.Base64;
import android.widget.Button;
import android.widget.EditText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.security.SecureRandom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A trava de leitura das configurações enquanto o celular está ligado a um computador.
 *
 * O que se confere aqui é a regra do acoplamento: há chave de pareamento válida e a
 * tela é só para leitura; não há, e nada trava. E a saída existe e é limpa — desconectar
 * tira a chave da loja e a de cada fala, sem apagar licença, endereço, e-mail ou cota.
 *
 * A chave do aparelho só existe no celular: entra a cifra da banca, que é a mesma casa
 * de formato e guarda o segredo de verdade. Nada de rede, nada de celular.
 */
@RunWith(RobolectricTestRunner.class)
public class TravaDoPareamentoTest {

    private Context app;
    private SmsPreferences prefs;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        prefs = new SmsPreferences(app, new CifraDaBanca("chave-da-banca"));
    }

    @Test
    public void semChaveNinguemEstaLigadoENadaTrava() {
        assertFalse("celular novo nao tem com quem se ligar", TravaDoPareamento.pareado(prefs));
    }

    @Test
    public void aChaveDaLojaLigaOProdutoInteiroDeUmaVez() {
        prefs.setGatewaySharedSecret(chaveBase64());

        assertTrue("a chave do QR cobre o celular inteiro", TravaDoPareamento.pareado(prefs));
    }

    @Test
    public void umaChavePropriaDeUmaFalaTambemLigaOCelular() {
        prefs.setGatewaySecretFor(PareamentoPorOrigem.HUB, chaveBase64());

        assertTrue("fala com chave propria e ligacao tambem", TravaDoPareamento.pareado(prefs));
    }

    @Test
    public void chaveEmBrancoNaoContaComoLigacao() {
        prefs.setGatewaySharedSecret("   ");
        prefs.setGatewaySecretFor(PareamentoPorOrigem.PDV, "   ");

        assertFalse("o que vem vazio nao e pareamento", TravaDoPareamento.pareado(prefs));
        assertNull("e nao fica chave propria guardada", prefs.getGatewaySecretOf(PareamentoPorOrigem.PDV));
    }

    @Test
    public void campoTravadoNaoAceitaDedoNemCursor() {
        EditText campo = new EditText(app);
        campo.setText("o que o computador mandou");

        TravaDoPareamento.aplicar(true, campo);

        assertFalse("travado ninguem digita", campo.isEnabled());
        assertFalse("travado nao recebe foco", campo.isFocusable());
        assertFalse("travado nao recebe foco pelo toque", campo.isFocusableInTouchMode());
        assertFalse("travado nao acende o cursor", campo.isCursorVisible());
        assertEquals("o que la esta continua legivel", "o que o computador mandou", campo.getText().toString());
    }

    @Test
    public void campoDestravadoVoltaAAceberDedoENemCursor() {
        EditText campo = new EditText(app);

        TravaDoPareamento.aplicar(true, campo);
        TravaDoPareamento.aplicar(false, campo);

        assertTrue("destravado aceita dedo", campo.isEnabled());
        assertTrue("destravado recebe foco", campo.isFocusable());
        assertTrue("destravado recebe foco pelo toque", campo.isFocusableInTouchMode());
        assertTrue("destravado acende o cursor de novo", campo.isCursorVisible());
    }

    @Test
    public void botaoDeGravarTravaEVoltaALiberar() {
        Button botao = new Button(app);

        TravaDoPareamento.aplicar(true, botao);
        assertFalse("travado ninguem aperta", botao.isEnabled());

        TravaDoPareamento.aplicar(false, botao);
        assertTrue("destravado volta a aperta", botao.isEnabled());
    }

    @Test
    public void vistaQueFaltaNaFilaNaoDerrubaATrava() {
        Button botao = new Button(app);

        TravaDoPareamento.aplicar(true, null, botao);

        assertFalse("o que existe na fila trava igual", botao.isEnabled());
    }

    @Test
    public void desconectarTiraAChaveDaLojaEDeCadaFala() {
        prefs.setGatewaySharedSecret(chaveBase64());
        prefs.setGatewaySecretFor(PareamentoPorOrigem.PDV, chaveBase64());
        prefs.setGatewaySecretFor(PareamentoPorOrigem.HUB, chaveBase64());
        assertTrue("antes de sair esta ligado", TravaDoPareamento.pareado(prefs));

        prefs.esquecerPareamento();

        assertFalse("saiu a chave da loja", TravaDoPareamento.pareado(prefs));
        assertNull("saiu a chave do PDV", prefs.getGatewaySecretOf(PareamentoPorOrigem.PDV));
        assertNull("saiu a chave do HUB", prefs.getGatewaySecretOf(PareamentoPorOrigem.HUB));
        assertNull("saiu a chave da loja do cofre", prefs.getGatewaySharedSecret());
    }

    @Test
    public void desconectarNaoApagaNadaDaCasa() {
        prefs.setGatewaySharedSecret(chaveBase64());
        prefs.setChaveLicenca("CC-209912-abcd1234");
        prefs.setPdvBaseUrl("http://192.168.15.7:8766");
        prefs.setBackupToken("token-do-backup");
        prefs.setAtivo(false);
        prefs.setE2eKeys("privada-ficticia", "publica-ficticia", null, null);

        prefs.esquecerPareamento();

        assertEquals("a licencia digitada pela pessoa fica", "CC-209912-abcd1234", prefs.getChaveLicenca());
        assertEquals("o endereco do computador fica", "http://192.168.15.7:8766", prefs.getPdvBaseUrl());
        assertEquals("o token de backup fica", "token-do-backup", prefs.getBackupToken());
        assertFalse("a pausa do envio fica como a pessoa deixou", prefs.isAtivo());
        assertNotNull("o par de chaves do celular fica", prefs.getE2ePrivateKey());
    }

    @Test
    public void desconectarZeraAContagemDeQuemSaiu() {
        prefs.setGatewaySharedSecret(chaveBase64());
        prefs.rememberJobId(PareamentoPorOrigem.PDV, "pedido-1");
        prefs.setLastSequence(PareamentoPorOrigem.PDV, 42L);

        prefs.esquecerPareamento();

        assertFalse("chave nova comeca do zero: o pedido visto sai da lista",
                prefs.isKnownJobId(PareamentoPorOrigem.PDV, "pedido-1"));
        assertEquals("e a sequencia recomeca", 0L, prefs.getLastSequence(PareamentoPorOrigem.PDV));
    }

    /** Uma chave de pareamento de verdade: 32 bytes em base64, como o PDV manda. */
    private static String chaveBase64() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }
}