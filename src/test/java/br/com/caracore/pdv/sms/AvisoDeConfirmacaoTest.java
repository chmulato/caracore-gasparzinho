// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowNotificationManager;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * O aviso que leva o dono do celular ate a decisao. Sem canal alto o pedido de desconto
 * espera em silencio ate o prazo vencer; sem seguranca na trava da tela o valor apareceria
 * na tela bloqueada do celular, que esta na rua com o dono ausente.
 */
@RunWith(RobolectricTestRunner.class)
public class AvisoDeConfirmacaoTest {

    private Context contexto;
    private ShadowNotificationManager bancada;

    @Before
    public void liga() {
        contexto = RuntimeEnvironment.getApplication();
        bancada = shadowOf((NotificationManager) contexto.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @Test
    public void canalDaConfirmacaoAvisaAltoESeguraOConteudoNaTrava() {
        ConfirmationNotifier.criarCanal(contexto);

        NotificationChannel canal = canal(ConfirmationNotifier.CHANNEL_ID);
        assertNotNull("sem canal o aviso nao sobe nos Android novos", canal);
        assertEquals("pedido sensivel tem de acordar o celular",
                NotificationManager.IMPORTANCE_HIGH, canal.getImportance());
        assertEquals("na trava da tela o valor nao pode aparecer",
                Notification.VISIBILITY_PRIVATE, canal.getLockscreenVisibility());
        assertNotNull(canal.getName());
        assertFalse("canal sem nome nao diz o que e", canal.getName().isEmpty());
    }

    @Test
    public void avisoDizOTipoEOReferenciaEDevegaODonoParaATelaDoPedido() {
        ConfirmationRequest pedido = pedido("confirmar-1");

        ConfirmationNotifier.notificar(contexto, pedido);

        assertEquals(1, bancada.size());
        Notification aviso = bancada.getNotification(pedido.id.hashCode());
        assertNotNull("o aviso sai com o numero do pedido, para poder ser cancelado depois", aviso);

        String titulo = texto(aviso.extras.getCharSequence(Notification.EXTRA_TITLE));
        assertTrue("o tipo tem de aparecer no aviso: " + titulo, titulo.contains("desconto"));
        assertTrue("o aviso tem de dizer que e dinheiro: " + titulo, titulo.contains("R$"));

        String corpo = texto(aviso.extras.getCharSequence(Notification.EXTRA_TEXT));
        assertTrue("a venda tem de aparecer no aviso: " + corpo, corpo.contains("Venda 4711"));

        assertNotNull("sem toque o dono nao chega na decisao", aviso.contentIntent);
        assertTrue("aviso que se apaga sozinho some antes da decisao",
                (aviso.flags & Notification.FLAG_AUTO_CANCEL) != 0);
        assertTrue("o aviso precisa continuar aceso ate o dono decidir",
                (aviso.flags & Notification.FLAG_ONGOING_EVENT) != 0);
    }

    @Test
    public void avisoDizDeQuemEOPedidoQuandoVEioDoHub() {
        ConfirmationRequest hub = new ConfirmationRequest("confirmar-hub", ConfirmationRequest.TIPO_DESCONTO,
                "Venda 4711", 1500L, "cliente pediu desconto",
                System.currentTimeMillis() + 120_000L, System.currentTimeMillis(), "HUB");

        ConfirmationNotifier.notificar(contexto, hub);

        String corpo = texto(bancada.getNotification(hub.id.hashCode())
                .extras.getCharSequence(Notification.EXTRA_TEXT));
        assertTrue("o aviso tem de dizer quem pediu: " + corpo, corpo.contains("CaraCore Hub"));
        assertFalse("pedido do Hub nao pode dizer PDV: " + corpo, corpo.contains("PDV"));
    }

    @Test
    public void cancelarTiraOAvisoDepoisDaDecisao() {
        ConfirmationRequest pedido = pedido("confirmar-2");
        ConfirmationNotifier.notificar(contexto, pedido);

        ConfirmationNotifier.cancelar(contexto, pedido.id);

        assertEquals("a decisao ja foi tomada: o aviso nao pode continuar aceso", 0, bancada.size());
    }

    @Test
    public void cancelarSemIdentificadorNaoApagaAvisoDeOutro() {
        ConfirmationRequest pedido = pedido("confirmar-3");
        ConfirmationNotifier.notificar(contexto, pedido);

        ConfirmationNotifier.cancelar(contexto, null);

        assertEquals(1, bancada.size());
    }

    // ------------------------------------------------------------------ miudezas

    private NotificationChannel canal(String id) {
        List<NotificationChannel> canais = bancada.getNotificationChannels();
        for (NotificationChannel um : canais) {
            if (id.equals(um.getId())) {
                return um;
            }
        }
        return null;
    }

    private static String texto(CharSequence bruto) {
        return bruto == null ? "" : bruto.toString();
    }

    private static ConfirmationRequest pedido(String id) {
        long agora = System.currentTimeMillis();
        return new ConfirmationRequest(id, ConfirmationRequest.TIPO_DESCONTO, "Venda 4711",
                1500L, "cliente pediu desconto", agora + 120_000L, agora, "PDV");
    }
}