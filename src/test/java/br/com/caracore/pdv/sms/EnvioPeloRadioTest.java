// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.telephony.SmsManager;

import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O radio do celular, conferido sem aparelho. O receptor nao devolve aviso por canal
 * nenhum, entao o que se cobra aqui e o contrario do que se cobrava antes: a mensagem
 * sai sem nenhuma intencao de volta armada. Parte corta como o Android corta, e o
 * pedido simples nao passa pelo canal de partes.
 */
public class EnvioPeloRadioTest {

    private static final String NUMERO = "+5541999998888";
    private static final String PEDIDO = "gaspar-42";

    private final SmsManager radio = mock(SmsManager.class);
    private final Context contexto = mock(Context.class);

    private void mandar(final String texto, final int partesDesejadas) {
        when(contexto.getApplicationContext()).thenReturn(contexto);
        when(radio.divideMessage(anyString())).thenAnswer(chamada -> {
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
        try (MockedStatic<SmsManager> estatico = Mockito.mockStatic(SmsManager.class)) {
            estatico.when(SmsManager::getDefault).thenReturn(radio);
            new PhoneRadio(contexto).enviar(NUMERO, texto, PEDIDO);
        }
    }

    @Test
    public void mensagemCurtaSaiPorInteiroSemArmarAvisoDeVolta() {
        String texto = "sua conta esta vencida";
        mandar(texto, 1);

        verify(radio).sendTextMessage(eq(NUMERO), isNull(String.class), eq(texto),
                isNull(), isNull());
        verify(radio, never()).sendMultipartTextMessage(anyString(), any(String.class),
                any(ArrayList.class), any(ArrayList.class), any(ArrayList.class));
    }

    @Test
    public void mensagemLongaSaiPeloCanalDePartesSemArmarAvisoDeVolta() {
        String texto = Bancada.repeat("a", 200);
        mandar(texto, 2);

        ArgumentCaptor<ArrayList> partes = ArgumentCaptor.forClass(ArrayList.class);
        verify(radio).sendMultipartTextMessage(eq(NUMERO), isNull(), partes.capture(),
                isNull(), isNull());
        verify(radio, never()).sendTextMessage(anyString(), any(String.class), anyString(),
                any(), any());
        assertEquals("as partes sao as do proprio Android, na ordem",
                Arrays.asList(texto.substring(0, 100), texto.substring(100)), partes.getValue());
    }
}
