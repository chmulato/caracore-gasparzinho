// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.util.Log;

import org.junit.Test;
import org.mockito.MockedStatic;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.mockStatic;

/**
 * A linha de log e o que o suporte ve quando a loja esta do outro lado do telefone: o
 * formato (contexto, nivel, mensagem, userMessage) e o contrato, e a causa raiz tem de
 * aparecer separada para nao culpar o radio por um soquete fechado.
 *
 * O que se confere aqui e a frase escrita na tag PdvSms, nunca o conteudo de pedido
 * nenhum: nada destes testes pode dar ao log um numero de telefone ou um texto de nota.
 */
public class RegistroDeLogTest {

    private static final String TAG = "PdvSms";

    @Test
    public void excecaoNulaNaoEscreveNada() {
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.e("Envio", null);
            log.verifyNoInteractions();
        }
    }

    @Test
    public void erroRecebeContextoTipoMensagemEAvisoDoUsuario() {
        SmsSendException e = new SmsSendException("soquete fechado");
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.e("Envio", e);
            log.verify(() -> Log.e(eq(TAG),
                    eq("[Envio] ERRO: SmsSendException: soquete fechado | userMessage=Falha ao enviar SMS. Tente novamente."),
                    eq(e)));
        }
    }

    @Test
    public void causaRaizSaiNaLinhaSeguinteSemSumirNaPilha() {
        IllegalStateException raiz = new IllegalStateException("chip sem credito");
        SmsSendException e = new SmsSendException("envio recusado", raiz);
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.e("Envio", e);
            log.verify(() -> Log.e(eq(TAG), anyString(), eq(e)));
            log.verify(() -> Log.e(eq(TAG), eq("[Envio] Causa raiz: IllegalStateException: chip sem credito"), eq(raiz)));
            log.verify(() -> Log.e(eq(TAG), anyString(), any(Throwable.class)), times(2));
        }
    }

    @Test
    public void excecaoSemMensagemNaoDeixaLinhaMuda() {
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.e("Ponte", new IllegalStateException());
            log.verify(() -> Log.e(eq(TAG),
                    eq("[Ponte] ERRO: IllegalStateException: (sem mensagem técnica) | userMessage=Erro inesperado. Tente novamente."),
                    any(IllegalStateException.class)));
        }
    }

    @Test
    public void causaSemMensagemNaoEscreveNull() {
        RuntimeException e = new RuntimeException("falhou", new IllegalStateException());
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.e("Radio", e);
            log.verify(() -> Log.e(eq(TAG), eq("[Radio] Causa raiz: IllegalStateException: "),
                    any(IllegalStateException.class)));
        }
    }

    @Test
    public void avisoEFalaGuardamOCampoContexto() {
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.w("Canal", "a loja esta na rua");
            log.verify(() -> Log.w(TAG, "[Canal] a loja esta na rua"));

            IllegalStateException e = new IllegalStateException("sem wi-fi");
            PdvSmsLogger.w("Canal", "tentando mais tarde", e);
            log.verify(() -> Log.w(TAG, "[Canal] tentando mais tarde", e));

            PdvSmsLogger.i("Envio", "SMS aceito pelo radio");
            log.verify(() -> Log.i(TAG, "[Envio] SMS aceito pelo radio"));
        }
    }

    @Test
    public void aTagDaCasaNaoMuda() {
        try (MockedStatic<Log> log = mockStatic(Log.class)) {
            PdvSmsLogger.i("Envio", "ok");
            log.verify(() -> Log.i(eq("PdvSms"), anyString()));
        }
        assertTrue("a tag escrita e a da casa: " + PdvSmsLogger.TAG, "PdvSms".equals(PdvSmsLogger.TAG));
    }
}
