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
 * Gaspar, e o PDV e o CaraCore Hub aparecem como origens atendidas - nunca como o
 * produto principal. O seletor de programa da chave manual continua nomeando os dois.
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
    public void aMarcaCentralizaGasparzinhoENomeiaAsOrigens() {
        assertEquals("Gasparzinho", texto(R.string.config_marca_titulo));
        assertTrue(texto(R.string.config_marca_subtitulo).contains("Gaspar"));
        String slogan = texto(R.string.config_marca_slogan);
        assertTrue("o slogan precisa nomear as origens atendidas: " + slogan, slogan.contains("PDV"));
        assertTrue(slogan.contains("CaraCore Hub"));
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
    public void oQueFazApresentaGasparzinhoComoCompanheiroDoGaspar() {
        String desc = texto(R.string.config_o_que_faz_desc);
        assertTrue(desc.contains("Gasparzinho"));
        assertTrue(desc.contains("Gaspar"));
        assertTrue("o PDV precisa aparecer como origem: " + desc, desc.contains("PDV"));
        assertTrue("o CaraCore Hub precisa aparecer como origem: " + desc, desc.contains("CaraCore Hub"));
    }

    @Test
    public void oStatusDizQuemEnviaEQuemEhAtendido() {
        String status = texto(R.string.config_status_ativo);
        assertTrue(status.contains("Gaspar"));
        assertTrue(status.contains("PDV"));
        assertTrue(status.contains("CaraCore Hub"));
    }

    @Test
    public void osProgramasSeguemSendoAsOrigensDaChaveManual() {
        assertEquals("CaraCore PDV", texto(R.string.config_gateway_origem_pdv));
        assertEquals("CaraCore Hub", texto(R.string.config_gateway_origem_hub));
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