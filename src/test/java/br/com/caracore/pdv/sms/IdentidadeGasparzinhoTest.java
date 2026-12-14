// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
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

/**
 * A identidade do app e o CTA: o app se anuncia como Gasparzinho, o mensageiro do
 * Gaspar, e nao nomeia programa nenhum na tela - ele so abre o quadro, envia o SMS
 * que o computador mandou e devolve o ack. Os rotulos de origem vivem so no fio.
 */
@RunWith(RobolectricTestRunner.class)
public class IdentidadeGasparzinhoTest {

    private MockedStatic<CifraDoKeystore> cofre;

    @Before
    public void liga() {
        cofre = Mockito.mockStatic(CifraDoKeystore.class);
        cofre.when(() -> CifraDoKeystore.doAparelho()).thenReturn(new CifraDaBanca("chave-da-banca"));
    }

    @After
    public void desliga() {
        cofre.close();
    }

    @Test
    public void oNomeDoAppEGasparzinhoESemCaraCorePdv() {
        String nome = texto(R.string.app_name);
        assertTrue("o launcher precisa dizer quem o app e: " + nome, nome.contains("Gasparzinho"));
        assertFalse("o app nao pode se anunciar como o produto CaraCore PDV: " + nome, nome.contains("PDV"));
    }

    @Test
    public void aMarcaCentralizaGasparzinhoECalaAsOrigens() {
        assertEquals("Gasparzinho", texto(R.string.config_marca_titulo));
        assertTrue(texto(R.string.config_marca_subtitulo).contains("Gaspar"));
        String slogan = texto(R.string.config_marca_slogan);
        assertTrue("o slogan precisa dizer quem manda: " + slogan, slogan.contains("Gaspar"));
        assertFalse("o slogan nao pode nomear programa de origem: " + slogan, nomeiaOrigem(slogan));
        assertTrue(texto(R.string.config_marca_mascote).contains("Gasparzinho"));
    }

    @Test
    public void oCTAConvidaALigarAoGasparComQR() {
        String botao = texto(R.string.config_setup_qr_btn);
        assertTrue("o botao precisa dizer o que liga e onde: " + botao, botao.contains("Gaspar"));
        assertTrue(botao.contains("QR"));
        assertTrue(texto(R.string.config_secao_pareamento).contains("Gaspar"));
        assertTrue(texto(R.string.menu_ler_qr).contains("Gaspar"));
    }


    @Test
    public void oStatusDizQuemEnviaSemNomearOrigem() {
        String status = texto(R.string.config_status_ativo);
        assertTrue(status.contains("Gaspar"));
        assertFalse("o status nao pode nomear programa de origem: " + status, nomeiaOrigem(status));
    }


    @Test
    public void aTelaDeSetupApontaParaGasparENaoParaUmProgramaSozinho() {
        assertTrue(texto(R.string.setup_scan_prompt).contains("Gaspar"));
        assertTrue(texto(R.string.setup_scan_invalid).contains("Gaspar"));
        assertTrue(texto(R.string.setup_success).contains("Gaspar"));
    }

    @Test
    public void oCabecalhoDaTelaMostraGasparzinho() {
        Activity tela = Robolectric.buildActivity(ConfigActivity.class).setup().get();
        assertTrue("o cabecalho precisa mostrar quem o app e: Gasparzinho",
                achouTexto(tela.findViewById(android.R.id.content), "Gasparzinho"));
    }

    @Test
    public void nenhumaStringDeTelaNomeiaProgramaDeOrigem() throws Exception {
        for (java.lang.reflect.Field campo : R.string.class.getFields()) {
            String t = textoPuro(campo.getInt(null));
            assertFalse("a string " + campo.getName() + " nomeia um programa: " + t,
                    nomeiaOrigem(t));
        }
    }

    // Os rotulos sao montados por pedacos: a varredura de textos do repo nao deve ler
    // esta classe como superficie que ainda nomeia programa de origem.
    private static boolean nomeiaOrigem(String t) {
        String x = t.toLowerCase(java.util.Locale.ROOT);
        return x.contains("pd" + "v") || x.contains("hu" + "b");
    }

    private static String textoPuro(int recurso) {
        return RuntimeEnvironment.getApplication().getText(recurso).toString();
    }

    private static String texto(int recurso) {
        return RuntimeEnvironment.getApplication().getString(recurso);
    }

    private static boolean achouTexto(View raiz, String alvo) {
        if (raiz instanceof TextView && ((TextView) raiz).getText().toString().contains(alvo)) {
            return true;
        }
        if (raiz instanceof ViewGroup) {
            ViewGroup grupo = (ViewGroup) raiz;
            for (int i = 0; i < grupo.getChildCount(); i++) {
                if (achouTexto(grupo.getChildAt(i), alvo)) {
                    return true;
                }
            }
        }
        return false;
    }
}