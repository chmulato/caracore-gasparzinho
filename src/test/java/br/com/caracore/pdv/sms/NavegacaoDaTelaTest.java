// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;

import java.util.concurrent.TimeUnit;

import androidx.drawerlayout.widget.DrawerLayout;

/**
 * A navegacao nova da tela principal: os tres riscos abrem a gaveta lateral, cada item
 * leva aonde o dono quer ir sem rede e sem celular, o botao de fechar recolhe a gaveta
 * com um toque e o botao do QR Code nasce a vista, nao escondido atras de "Mais opcoes".
 */
@RunWith(RobolectricTestRunner.class)
public class NavegacaoDaTelaTest {

    private MockedStatic<CifraDoKeystore> cofre;
    private ActivityController<ConfigActivity> controlador;
    private ConfigActivity tela;

    @Before
    public void liga() {
        cofre = Mockito.mockStatic(CifraDoKeystore.class);
        cofre.when(() -> CifraDoKeystore.doAparelho()).thenReturn(new CifraDaBanca("chave-da-banca"));
        controlador = Robolectric.buildActivity(ConfigActivity.class);
    }

    @After
    public void desliga() {
        cofre.close();
    }

    @Test
    public void botaoDeTresRiscosAbreAGavetaLateral() {
        tela = controlador.setup().get();
        laysOut();

        abreGaveta();

        assertTrue("o botao de tres riscos tem de abrir a gaveta",
                gaveta().isDrawerOpen(Gravity.START));
    }

    @Test
    public void itemInicioDaGavetaFechaSemAbrirTelaNova() {
        tela = controlador.setup().get();
        laysOut();
        shadowOf(tela).getNextStartedActivity(); // consome o pedido de permissao do onCreate
        abreGaveta();

        tela.findViewById(R.id.menuInicio).performClick();
        assentaGaveta();

        assertFalse("Início volta para a tela principal e fecha a gaveta",
                gaveta().isDrawerOpen(Gravity.START));
        assertNull("ficar na tela principal nao abre nada", shadowOf(tela).getNextStartedActivity());
    }

    @Test
    public void itemLerQrCodeDaGavetaAbreALeitura() {
        tela = controlador.setup().get();

        tela.findViewById(R.id.menuLerQr).performClick();
        espera();

        assertEquals(ScanSetupActivity.class.getName(), componenteDoProximoIntent());
    }

    @Test
    public void itemsWifiEEmailDaGavetaAbremCadaPainel() {
        tela = controlador.setup().get();

        tela.findViewById(R.id.menuWifi).performClick();
        assertEquals(WifiActivity.class.getName(), componenteDoProximoIntent());

        tela.findViewById(R.id.menuEmail).performClick();
        assertEquals(EmailActivity.class.getName(), componenteDoProximoIntent());
    }

    @Test
    public void botaoDoQrCodeNasceAVisivelSemMaisOpcoes() {
        tela = controlador.setup().get();
        View qr = tela.findViewById(R.id.btnSetupQr);
        View extras = tela.findViewById(R.id.maisOpcoes);

        assertNotNull("o botao do QR Code tem de existir na tela principal", qr);
        assertEquals("o QR Code nao pode nascer escondido atras de Mais opcoes",
                View.VISIBLE, qr.getVisibility());
        assertEquals("o cartao de extras nasce fechado", View.GONE, extras.getVisibility());

        qr.performClick();
        assertEquals(ScanSetupActivity.class.getName(), componenteDoProximoIntent());
    }

    @Test
    public void menuAjudaFechaAGavetaESobrevive() {
        tela = controlador.setup().get();
        laysOut();
        abreGaveta();

        tela.findViewById(R.id.menuAjuda).performClick();
        assentaGaveta();

        assertFalse("Ajuda fecha a gaveta", gaveta().isDrawerOpen(Gravity.START));
        assertFalse("Ajuda nao mata a tela", tela.isFinishing());
    }

    @Test
    public void gavetaSaiDaBordaEsquerdaComCabecalhoEItens() {
        tela = controlador.setup().get();
        DrawerLayout gaveta = gaveta();
        View painel = tela.findViewById(R.id.drawerLateral);

        assertNotNull("a tela principal precisa da gaveta", gaveta);
        assertNotNull("a gaveta precisa do painel lateral", painel);
        assertEquals("o painel lateral sai da borda esquerda",
                Gravity.START, ((DrawerLayout.LayoutParams) painel.getLayoutParams()).gravity);
        assertNotNull("o cabecalho da gaveta mostra o Gasparzinho", tela.findViewById(R.id.mascoteMenu));
        assertNotNull(tela.findViewById(R.id.menuInicio));
        assertNotNull(tela.findViewById(R.id.menuLerQr));
        assertNotNull(tela.findViewById(R.id.menuWifi));
        assertNotNull(tela.findViewById(R.id.menuEmail));
        assertNotNull(tela.findViewById(R.id.menuAjuda));
    }

    @Test
    public void gasparzinhoFicaADireitaDoCabecalho() {
        tela = controlador.setup().get();
        laysOut();
        View mascote = tela.findViewById(R.id.mascoteCabecalho);
        View menu = tela.findViewById(R.id.btnMenu);

        assertNotNull("o cabecalho precisa do Gasparzinho", mascote);
        assertTrue("o Gasparzinho fica na metade direita do cabecalho", mascote.getX() > 540);
        assertTrue("o menu de tres riscos fica a esquerda", menu.getX() < 100);
    }

    @Test
    public void botaoDeFecharRecolheAGavetaSemAbrirNada() {
        tela = controlador.setup().get();
        laysOut();
        shadowOf(tela).getNextStartedActivity(); // consome o pedido de permissao do onCreate
        abreGaveta();
        assertTrue("a gaveta abre antes de fechar", gaveta().isDrawerOpen(Gravity.START));

        tela.findViewById(R.id.btnFecharGaveta).performClick();
        assentaGaveta();

        assertFalse("o botao de fechar recolhe a gaveta", gaveta().isDrawerOpen(Gravity.START));
        assertNull("fechar o menu nao abre tela nenhuma", shadowOf(tela).getNextStartedActivity());
        assertEquals("o gesto de recuar continua valendo (gaveta destravada)",
                DrawerLayout.LOCK_MODE_UNLOCKED, gaveta().getDrawerLockMode(Gravity.START));
    }

    @Test
    public void botaoDeFecharTemRotuloDeAcessibilidadeEAreaDeToque() {
        tela = controlador.setup().get();
        laysOut();
        View botao = tela.findViewById(R.id.btnFecharGaveta);
        View mascote = tela.findViewById(R.id.mascoteMenu);

        assertNotNull("o cabecalho da gaveta precisa do botao de fechar", botao);
        assertEquals("o rotulo de acessibilidade descreve a acao",
                tela.getString(R.string.config_menu_fechar), botao.getContentDescription());
        int lado = Math.round(48 * tela.getResources().getDisplayMetrics().density);
        assertEquals("a area de toque tem 48dp de lado", lado, botao.getWidth());
        assertEquals("a area de toque tem 48dp de lado", lado, botao.getHeight());
        assertTrue("o botao de fechar fica a direita do Gasparzinho", botao.getX() > mascote.getX());
    }

    // ------------------------------------------------------------------ miudezas

    private DrawerLayout gaveta() {
        return tela.findViewById(R.id.drawerRoot);
    }

    /** Da medida a arvore para os testes de posicao poderem ler getX/getWidth. */
    private void laysOut() {
        View raiz = tela.findViewById(R.id.drawerRoot);
        int largura = 1080;
        int altura = 1920;
        raiz.measure(View.MeasureSpec.makeMeasureSpec(largura, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(altura, View.MeasureSpec.EXACTLY));
        raiz.layout(0, 0, largura, altura);
    }

    private void espera() {
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
    }

    /** Sob o Robolectric ninguem desenha quadros; computeScroll e publico no DrawerLayout
     * e faz o papel do frame que empurra e assenta a gaveta (openState=1 so vem do settle). */
    private void assentaGaveta() {
        gaveta().computeScroll();
        espera();
        gaveta().computeScroll();
        espera();
    }

    private void abreGaveta() {
        tela.findViewById(R.id.btnMenu).performClick();
        espera();
        assentaGaveta();
    }

    private String componenteDoProximoIntent() {
        Intent intent = shadowOf(tela).getNextStartedActivity();
        assertNotNull("o item tem de abrir alguma tela", intent);
        assertNotNull("a tela aberta tem de ser do proprio app", intent.getComponent());
        return intent.getComponent().getClassName();
    }
}