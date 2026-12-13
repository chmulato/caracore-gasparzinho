// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * As duas memorias de texto da ponte e do canal: cada uma no seu arquivo, o valor volta
 * igual, e apagar e gravar null (nao gravar a palavra "null"). Se uma memoria escrever no
 * arquivo da outra, a ponte perde a fila ou o canal esquece o envelope conferido.
 */
public class MemoriaDeTextoTest {

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();

    private static PreferenciasDeTeste arquivoDe(String nome) {
        PreferenciasDeTeste cenario = new PreferenciasDeTeste();
        when(cenario.contexto.getSharedPreferences(eq(nome), anyInt()))
                .thenReturn(cenario.preferencias);
        return cenario;
    }

    @Test
    public void aPonteEscreveNoSeuArquivoELeDeVolta() {
        PreferenciasDeTeste cenario = arquivoDe("gaspar_email_bridge");
        ChaveValor store = new PreferenciasChaveValor(cenario.contexto);
        verify(cenario.contexto).getSharedPreferences("gaspar_email_bridge", Context.MODE_PRIVATE);

        store.gravarTexto("gaspar.email.fila", "um;dos");
        assertEquals("um;dos", store.texto("gaspar.email.fila"));
        assertNull("chave que ninguem escreveu nao existe", store.texto("gaspar.email.uid"));
    }

    @Test
    public void nullNaPonteApagaAChaveEmVezDeGravarNull() {
        ChaveValor store = new PreferenciasChaveValor(guarda.contexto);
        store.gravarTexto("gaspar.email.uid", "4711");
        assertEquals("4711", store.texto("gaspar.email.uid"));
        store.gravarTexto("gaspar.email.uid", null);
        assertNull(store.texto("gaspar.email.uid"));
        assertEquals("a barra vaza nao pode guardar a palavra null", 0, guarda.valores.size());
    }

    @Test
    public void oCanalEscreveNoSeuArquivoELeDeVolta() {
        PreferenciasDeTeste cenario = arquivoDe("gaspar_canal");
        ChaveValor store = new PreferenciasDoCanal(cenario.contexto);
        verify(cenario.contexto).getSharedPreferences("gaspar_canal", Context.MODE_PRIVATE);

        store.gravarTexto("canal.envelope", "{\"v\":1}");
        assertEquals("{\"v\":1}", store.texto("canal.envelope"));
        store.gravarTexto("canal.envelope", null);
        assertNull(store.texto("canal.envelope"));
    }

    @Test
    public void canalEPonteNaoSeMisturam() {
        SharedPreferences ponte = mock(SharedPreferences.class);
        SharedPreferences canal = mock(SharedPreferences.class);
        SharedPreferences.Editor daPonte = mock(SharedPreferences.Editor.class);
        SharedPreferences.Editor doCanal = mock(SharedPreferences.Editor.class);
        when(ponte.edit()).thenReturn(daPonte);
        when(canal.edit()).thenReturn(doCanal);
        when(daPonte.putString(anyString(), nullable(String.class))).thenReturn(daPonte);
        when(doCanal.putString(anyString(), nullable(String.class))).thenReturn(doCanal);
        Context alvo = mock(Context.class);
        when(alvo.getApplicationContext()).thenReturn(alvo);
        when(alvo.getSharedPreferences("gaspar_email_bridge", Context.MODE_PRIVATE)).thenReturn(ponte);
        when(alvo.getSharedPreferences("gaspar_canal", Context.MODE_PRIVATE)).thenReturn(canal);

        new PreferenciasChaveValor(alvo).gravarTexto("gaspar.email.uid", "1");
        new PreferenciasDoCanal(alvo).gravarTexto("canal.ultima_consulta", "2");

        verify(daPonte).putString("gaspar.email.uid", "1");
        verify(doCanal).putString("canal.ultima_consulta", "2");
        verify(daPonte, never()).putString(eq("canal.ultima_consulta"), nullable(String.class));
        verify(doCanal, never()).putString(eq("gaspar.email.uid"), nullable(String.class));
    }
}
