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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * O servico que faz o celular escutar o computador na rede da loja.
 *
 * O que se confere aqui e a promessa deste servico: sem pareamento ele nao abre porta
 * nenhuma e se desliga na hora, porque um celular que escuta sem saber quem pode falar
 * e uma porta aberta na loja; o aviso na bandeja diz o que ele esta fazendo; e ele nao
 * oferece ligacao direta para fora.
 *
 * Nenhuma porta e aberta neste teste: o servico nunca chega a parear.
 */
@RunWith(RobolectricTestRunner.class)
public class EscutaDoPdvTest {

    private ServiceController<GatewayListenerService> controlador;

    @After
    public void desliga() {
        if (controlador != null) {
            controlador.destroy();
        }
    }

    @Test
    public void servicoAvisaNaBandejaQueEstaEscutandoOComputador() {
        GatewayListenerService servico = cria();
        ShadowService sombra = shadowOf(servico);

        assertEquals("o aviso de primeiro plano tem de ficar preso na bandeja", 1,
                sombra.getLastForegroundNotificationId());
        Notification aviso = sombra.getLastForegroundNotification();
        assertNotNull("o servico tem de deixar um aviso na bandeja", aviso);
        assertEquals(servico.getString(R.string.gateway_notif_titulo),
                textoDe(shadowOf(aviso).getContentTitle()));
        assertEquals(servico.getString(R.string.gateway_notif_texto),
                textoDe(shadowOf(aviso).getContentText()));
        assertTrue("o lojista nao pode arrumar o aviso sem querer", shadowOf(aviso).isOngoing());
    }

    @Test
    public void servicoCriaOCanalDaRedeDaLojaComImportanciaBaixa() {
        GatewayListenerService servico = cria();

        NotificationChannel canal = canalDoAviso(servico, R.string.gateway_canal_nome);

        assertNotNull("sem canal o aviso nao tem onde aparecer no Android 8 em diante", canal);
        assertEquals(servico.getString(R.string.gateway_canal_desc), textoDe(canal.getDescription()));
        assertEquals("escuta da loja nao pode fazer o celular apitar",
                NotificationManager.IMPORTANCE_LOW, canal.getImportance());
    }

    @Test
    public void servicoSemPareamentoDesligaSemFicarEscutando() {
        GatewayListenerService servico = cria();

        int retorno = servico.onStartCommand(new Intent(servico, GatewayListenerService.class), 0, 1);

        assertEquals("sem pareamento o servico nao pode ficar de pe",
                Service.START_NOT_STICKY, retorno);
        assertTrue("ele tem de se desligar sozinho", shadowOf(servico).isStoppedBySelf());
    }

    @Test
    public void servicoNaoOfereceLigacaoDireta() {
        GatewayListenerService servico = cria();

        assertNull("a escuta da loja nao tem porta de entrada para fora", servico.onBind(null));
    }

    // ------------------------------------------------------------------ miudezas

    private GatewayListenerService cria() {
        controlador = Robolectric.buildService(GatewayListenerService.class);
        return controlador.create().get();
    }

    private static NotificationChannel canalDoAviso(GatewayListenerService servico, int nomeDoCanal) {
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