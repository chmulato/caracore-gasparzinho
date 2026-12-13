// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowNotification;
import org.robolectric.shadows.ShadowService;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * O servico que roda a ponte de e-mail no celular, lido do jeito que o lojista o ve:
 * ele aparece na bandeja para nao ser morto pelo sistema, e ele so abre a caixa quando
 * o lojista ligou a ponte de verdade.
 *
 * O que se confere aqui e a promessa deste servico: sem ajustes ligados ele se desliga
 * na hora em vez de ficar batendo numa caixa fechada; a bandeja diz o que ele e; e ele
 * nao oferece ligacao direta para quem quer falar por fora.
 *
 * Nada de rede: a caixa de e-mail nunca e aberta neste teste.
 */
@RunWith(RobolectricTestRunner.class)
public class PonteDeEmailTest {

    private ServiceController<EmailPonteServico> controlador;

    @After
    public void desliga() {
        if (controlador != null) {
            controlador.destroy();
        }
    }

    @Test
    public void servicoAvisaNaBandejaComONomeQueOLojistaReconhece() {
        EmailPonteServico servico = cria();
        ShadowService sombra = shadowOf(servico);

        assertEquals("o aviso de primeiro plano tem de ficar preso na bandeja", 2,
                sombra.getLastForegroundNotificationId());
        Notification aviso = sombra.getLastForegroundNotification();
        assertNotNull("o servico tem de deixar um aviso na bandeja", aviso);
        assertEquals(servico.getString(R.string.email_notif_titulo),
                textoDe(shadowOf(aviso).getContentTitle()));
        assertEquals(servico.getString(R.string.email_notif_texto),
                textoDe(shadowOf(aviso).getContentText()));
        assertTrue("o lojista nao pode arrumar o aviso sem querer", shadowOf(aviso).isOngoing());
    }

    @Test
    public void servicoCriaOCanalDoAvisoComImportanciaBaixa() {
        EmailPonteServico servico = cria();

        NotificationChannel canal = canalDoAviso(servico, R.string.email_canal_nome);

        assertNotNull("sem canal o aviso nao tem onde aparecer no Android 8 em diante", canal);
        assertEquals(servico.getString(R.string.email_canal_desc), textoDe(canal.getDescription()));
        assertEquals("ponte de e-mail nao pode fazer o celular apitar",
                NotificationManager.IMPORTANCE_LOW, canal.getImportance());
    }

    @Test
    public void servicoSemAjustesLigadosDesligaSemAbrirCaixaNenhuma() {
        EmailPonteServico servico = cria();
        assertFalse("a ponte comeca desligada no aparelho",
                new EmailPreferencias(servico).estaAtiva());

        int retorno = servico.onStartCommand(new Intent(servico, EmailPonteServico.class), 0, 1);

        assertEquals("sem ajustes ligados o servico nao pode ficar de pe",
                Service.START_NOT_STICKY, retorno);
        assertTrue("ele tem de se desligar sozinho", shadowOf(servico).isStoppedBySelf());
        assertFalse("nenhuma volta da caixa pode ter comecado", haVoltaDaCaixa());
    }

    @Test
    public void servicoNaoOfereceLigacaoDireta() {
        EmailPonteServico servico = cria();

        assertNull("o servico da ponte nao tem porta de entrada para fora", servico.onBind(null));
    }

    // ------------------------------------------------------------------ miudezas

    private EmailPonteServico cria() {
        controlador = Robolectric.buildService(EmailPonteServico.class);
        return controlador.create().get();
    }

    /** A volta da caixa roda numa propria thread com nome proprio; e o que se procura. */
    private static boolean haVoltaDaCaixa() {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if ("gaspar-ponte-email".equals(thread.getName()) && thread.isAlive()) {
                return true;
            }
        }
        return false;
    }

    private static NotificationChannel canalDoAviso(EmailPonteServico servico, int nomeDoCanal) {
        NotificationManager gerente =
                (NotificationManager) servico.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull("o celular tem de ter gerenciador de avisos", gerente);
        List<NotificationChannel> canais = shadowOf(gerente).getNotificationChannels();
        for (NotificationChannel canal : canais) {
            if (servico.getString(nomeDoCanal).contentEquals(canal.getName())) {
                return canal;
            }
        }
        return null;
    }

    private static String textoDe(CharSequence bruto) {
        return bruto == null ? "" : bruto.toString();
    }
}