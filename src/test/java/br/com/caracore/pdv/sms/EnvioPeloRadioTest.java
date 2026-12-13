// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telephony.SmsManager;

import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O radio do celular, conferido sem aparelho. O que se cobra aqui e o contrato de que o
 * Gaspar do computador depende para saber o que aconteceu de cada pedido: toda parte da
 * mensagem sai com dois comprovantes armados (o do envio e o da entrega), cada um levando
 * o identificador do pedido dentro do intent, e nenhum dos dois pode usar o mesmo numero
 * de pedido -- e por esse numero que o Android devolve o resultado, e numero repetido
 * significa resposta perdida.
 */
public class EnvioPeloRadioTest {

    private static final String NUMERO = "+5541999998888";
    private static final String PEDIDO = "gaspar-42";

    /** O que o radio de mentira realmente recebeu. */
    private static final class Feito {
        final SmsManager radio = mock(SmsManager.class);
        final List<Integer> pedidos = new ArrayList<>();
        final List<Integer> bandeiras = new ArrayList<>();
        final List<Intent> intents = new ArrayList<>();
        final List<Class<?>> destinos = new ArrayList<>();
        final List<String> acoes = new ArrayList<>();
        final List<String> ids = new ArrayList<>();
    }

    private final Feito feito = new Feito();
    private final Context contexto = mock(Context.class);

    /**
     * Manda pelo radio fingido. As partes sao cortadas ao meio, do jeito que o Android faz
     * com mensagem longa, e cada parte ganha um comprovante dos dois lados.
     */
    private void mandar(final String texto, final int partesDesejadas) {
        when(contexto.getApplicationContext()).thenReturn(contexto);
        when(feito.radio.divideMessage(anyString())).thenAnswer(chamada -> {
            String corpo = chamada.getArgument(0);
            ArrayList<String> partes = new ArrayList<>();
            if (partesDesejadas <= 1) {
                partes.add(corpo);
            } else {
                int meio = corpo.length() / 2;
                partes.add(corpo.substring(0, meio));
                partes.add(corpo.substring(meio));
            }
            return partes;
        });
        final PendingIntent comprovante = mock(PendingIntent.class);
        try (MockedStatic<SmsManager> estatico = Mockito.mockStatic(SmsManager.class);
             MockedStatic<PendingIntent> pendentes = Mockito.mockStatic(PendingIntent.class);
             MockedConstruction<Intent> construidos = mockConstruction(Intent.class,
                     (simulado, contextoDoIntent) -> feito.destinos.add(
                             (Class<?>) contextoDoIntent.arguments().get(1)))) {
            estatico.when(SmsManager::getDefault).thenReturn(feito.radio);
            pendentes.when(() -> PendingIntent.getBroadcast(any(Context.class), anyInt(),
                    any(Intent.class), anyInt())).thenReturn(comprovante);

            new PhoneRadio(contexto).enviar(NUMERO, texto, PEDIDO);

            ArgumentCaptor<Integer> numeros = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<Integer> flags = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<Intent> alvos = ArgumentCaptor.forClass(Intent.class);
            pendentes.verify(() -> PendingIntent.getBroadcast(eq(contexto), numeros.capture(),
                    alvos.capture(), flags.capture()), times(partesDesejadas * 2));
            feito.pedidos.addAll(numeros.getAllValues());
            feito.bandeiras.addAll(flags.getAllValues());
            feito.intents.addAll(alvos.getAllValues());
            for (Intent intent : feito.intents) {
                ArgumentCaptor<String> action = ArgumentCaptor.forClass(String.class);
                ArgumentCaptor<String> chave = ArgumentCaptor.forClass(String.class);
                ArgumentCaptor<String> valor = ArgumentCaptor.forClass(String.class);
                verify(intent).setAction(action.capture());
                verify(intent).putExtra(chave.capture(), valor.capture());
                feito.acoes.add(action.getValue());
                feito.ids.add(chave.getValue() + "=" + valor.getValue());
                assertEquals(SmsStatusReceiver.EXTRA_ID, chave.getValue());
                assertEquals(PEDIDO, valor.getValue());
            }
        }
    }

    @Test
    public void mensagemCurtaSaiPorInteiroComOsDoisComprovantes() {
        String texto = "sua conta esta vencida";
        mandar(texto, 1);

        verify(feito.radio).sendTextMessage(eq(NUMERO), isNull(String.class), eq(texto),
                any(PendingIntent.class), any(PendingIntent.class));
        verify(feito.radio, never()).sendMultipartTextMessage(anyString(), any(String.class),
                any(ArrayList.class), any(ArrayList.class), any(ArrayList.class));
        assertEquals(Arrays.asList(SmsStatusReceiver.ACTION_SENT, SmsStatusReceiver.ACTION_DELIVERED),
                feito.acoes);
        assertEquals(2, feito.pedidos.size());
    }

    @Test
    public void parteEntregaSempreFicaLogoDepoisDoEnvioDaMesmaParte() {
        mandar("uma mensagem bem maior do que o espaco de um sms sozinho, entao o radio "
                + "precisa partir ao meio e mandar as duas partes juntas", 2);

        int envioDaParteUm = feito.pedidos.get(0);
        assertEquals("a entrega da mesma parte e o numero seguinte ao do envio",
                envioDaParteUm + 1, (int) feito.pedidos.get(1));
        assertEquals("a parte dois pula de dois em dois",
                envioDaParteUm + 2, (int) feito.pedidos.get(2));
        assertEquals(feito.pedidos.get(2) + 1, (int) feito.pedidos.get(3));
        assertEquals(Arrays.asList(SmsStatusReceiver.ACTION_SENT, SmsStatusReceiver.ACTION_DELIVERED,
                SmsStatusReceiver.ACTION_SENT, SmsStatusReceiver.ACTION_DELIVERED), feito.acoes);
    }

    @Test
    public void nenhumNumeroDePedidoSeRepete() {
        mandar(Bancada.repeat("mensagem longa ", 30), 2);

        Set<Integer> unicos = new HashSet<>(feito.pedidos);
        assertEquals("comprovante com numero repetido engole a resposta do anterior",
                feito.pedidos.size(), unicos.size());
        assertEquals(4, unicos.size());
    }

    @Test
    public void mensagemLongaSaiPeloCanalDePartesEAsPartesSaoAsDoRadio() {
        String texto = Bancada.repeat("a", 200);
        mandar(texto, 2);

        ArgumentCaptor<ArrayList> partes = ArgumentCaptor.forClass(ArrayList.class);
        ArgumentCaptor<ArrayList> enviados = ArgumentCaptor.forClass(ArrayList.class);
        ArgumentCaptor<ArrayList> entregues = ArgumentCaptor.forClass(ArrayList.class);
        verify(feito.radio).sendMultipartTextMessage(eq(NUMERO), isNull(), partes.capture(),
                enviados.capture(), entregues.capture());
        verify(feito.radio, never()).sendTextMessage(anyString(), any(String.class), anyString(),
                any(PendingIntent.class), any(PendingIntent.class));
        assertEquals(Arrays.asList(texto.substring(0, 100), texto.substring(100)), partes.getValue());
        assertEquals("cada parte sai com o comprovante do envio", 2, enviados.getValue().size());
        assertEquals("cada parte sai com o comprovante da entrega", 2, entregues.getValue().size());
    }

    @Test
    public void comprovanteNaoPodeSerMudadoPorQuemRecebe() {
        mandar("sua conta esta vencida", 1);

        for (int flags : feito.bandeiras) {
            assertTrue("pending intent mutavel deixa o receptor reescrever o pedido: " + flags,
                    (flags & PendingIntent.FLAG_IMMUTABLE) != 0);
        }
        assertEquals(2, feito.bandeiras.size());
    }

    @Test
    public void osDoisLadosApontamParaORecebedorDeStatus() {
        mandar("sua conta esta vencida", 1);

        for (Class<?> destino : feito.destinos) {
            assertEquals("comprovante sem receptor cai no vazio e o pedido nunca volta",
                    SmsStatusReceiver.class, destino);
        }
        assertEquals(2, feito.destinos.size());
        assertTrue(feito.acoes.contains(SmsStatusReceiver.ACTION_SENT));
        assertTrue(feito.acoes.contains(SmsStatusReceiver.ACTION_DELIVERED));
    }
}
