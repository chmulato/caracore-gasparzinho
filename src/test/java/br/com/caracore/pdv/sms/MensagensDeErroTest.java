// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Activity;
import android.widget.Toast;

import org.junit.Test;
import org.mockito.MockedStatic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O aviso que a pessoa le nao pode depender do texto tecnico: cada excecao da casa traz
 * a sua frase, e o que nao e da casa vira "Erro: ..." sem vazar o que a library falou.
 * Estes casos seguram a promessa feita nas telas de falha de envio, de permissao e de
 * argumento, e o caminho do log quando nao ha tela nenhuma para mostrar o aviso.
 */
public class MensagensDeErroTest {

    @Test
    public void construtorSoComTextoTecnicoRepeteOFalaNoAviso() {
        PdvSmsException soTecnica = new PdvSmsException("soquete caiu");
        assertEquals("soquete caiu", soTecnica.getMessage());
        assertEquals("soquete caiu", soTecnica.getUserMessage());
    }

    @Test
    public void construtorComCausaNaoPerdeORastro() {
        IllegalStateException raiz = new IllegalStateException("mao fechada");
        PdvSmsException comCausa = new PdvSmsException("nao deu para falar", raiz);
        assertSame(raiz, comCausa.getCause());
        assertEquals("nao deu para falar", comCausa.getMessage());
        assertEquals("nao deu para falar", comCausa.getUserMessage());
    }

    @Test
    public void avisoDedicadoMandaNaTelaEONomeDaFalhaFicaNoLog() {
        PdvSmsException separada = new PdvSmsException("licenca vencida", "Renove a licenca no Gaspar.");
        assertEquals("licenca vencida", separada.getMessage());
        assertEquals("Renove a licenca no Gaspar.", separada.getUserMessage());
    }

    @Test
    public void avisoAusenteCaiNoTextoTecnicoSemMostrarNulo() {
        PdvSmsException semAviso = new PdvSmsException("ponte sem resposta", (String) null);
        assertEquals("ponte sem resposta", semAviso.getUserMessage());
    }

    @Test
    public void avisoComCausaMantemAsTresPontas() {
        IllegalStateException raiz = new IllegalStateException("sem rede");
        PdvSmsException completa = new PdvSmsException("falha no envio", "Tente de novo.", raiz);
        assertEquals("falha no envio", completa.getMessage());
        assertEquals("Tente de novo.", completa.getUserMessage());
        assertSame(raiz, completa.getCause());
    }

    @Test
    public void falhaDeEnvioPrometeOTesteDeNovoEMantemOAutorDaFalha() {
        assertEquals("motivo tecnico", new SmsSendException("motivo tecnico").getMessage());
        assertEquals("Falha ao enviar SMS. Tente novamente.",
                new SmsSendException("motivo tecnico").getUserMessage());

        IllegalStateException raiz = new IllegalStateException("radio ocupado");
        SmsSendException comCausa = new SmsSendException("envio recusado", raiz);
        assertSame(raiz, comCausa.getCause());
        assertEquals("Falha ao enviar SMS. Tente novamente.", comCausa.getUserMessage());
    }

    @Test
    public void falhaDeEnvioSemTextoProprioUsaOAvisoDaCausa() {
        SmsSendException soCausa = new SmsSendException(new IllegalStateException("chip sem sinal"));
        assertEquals("chip sem sinal", soCausa.getMessage());
        assertEquals("Falha ao enviar SMS. Tente novamente.", soCausa.getUserMessage());

        SmsSendException causaNula = new SmsSendException((Throwable) null);
        assertEquals("Erro desconhecido", causaNula.getMessage());
        assertNull(causaNula.getCause());
    }

    @Test
    public void permissaoNegadaDevolveORoteiroDeAtivacao() {
        assertEquals("Permissão SEND_SMS negada", new SmsPermissionException().getMessage());
        assertEquals("Permissão Enviar e receber SMS negada. Ative em Configurações do app.",
                new SmsPermissionException().getUserMessage());

        SecurityException raiz = new SecurityException("negada pelo sistema");
        SmsPermissionException comCausa = new SmsPermissionException(raiz);
        assertSame(raiz, comCausa.getCause());
        assertEquals("Permissão Enviar e receber SMS negada.", comCausa.getUserMessage());
    }

    @Test
    public void argumentoInvalidoMostraOFalaQueOHomemPodeConsertar() {
        SmsValidationException soTexto = new SmsValidationException("numero vazio");
        assertEquals("numero vazio", soTexto.getMessage());
        assertEquals("numero vazio", soTexto.getUserMessage());

        SmsValidationException separada = new SmsValidationException("body ausente",
                "Escreva a mensagem antes de enviar.");
        assertEquals("body ausente", separada.getMessage());
        assertEquals("Escreva a mensagem antes de enviar.", separada.getUserMessage());
    }

    @Test
    public void avisoAoUsuarioVemDoContratoEUNaoDoTextoDaLibrary() {
        assertEquals("Renove a licenca no Gaspar.",
                ErrorReporter.getUserMessage(new PdvSmsException("licenca vencida", "Renove a licenca no Gaspar.")));
        assertEquals("Erro: connection reset",
                ErrorReporter.getUserMessage(new IllegalStateException("connection reset")));
        assertEquals("Erro inesperado. Tente novamente.",
                ErrorReporter.getUserMessage(new IllegalStateException()));
        assertEquals("Erro inesperado. Tente novamente.",
                ErrorReporter.getUserMessage(new IllegalStateException("")));
        assertEquals("Erro inesperado. Tente novamente.", ErrorReporter.getUserMessage(null));
    }

    @Test
    public void semTelaOFalhaVaiSoParaOLog() {
        IllegalStateException e = new IllegalStateException("caiu");
        try (MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            ErrorReporter.show((Activity) null, "Envio", e);
            log.verify(() -> PdvSmsLogger.e("Envio", e));
        }
        try (MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            ErrorReporter.show((Activity) null, e);
            log.verify(() -> PdvSmsLogger.e("App", e));
        }
        try (MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            ErrorReporter.log(e);
            log.verify(() -> PdvSmsLogger.e("App", e));
        }
        try (MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            ErrorReporter.log("Ponte", e);
            log.verify(() -> PdvSmsLogger.e("Ponte", e));
        }
    }

    @Test
    public void comTelaVivaOFalhaApareceEmUmAvisoCurto() {
        Activity tela = mock(Activity.class);
        when(tela.isFinishing()).thenReturn(false);
        Toast aviso = mock(Toast.class);
        IllegalStateException e = new IllegalStateException("radio ocupado");
        try (MockedStatic<Toast> tls = mockStatic(Toast.class);
             MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            tls.when(() -> Toast.makeText(any(Activity.class), anyString(), anyInt())).thenReturn(aviso);
            ErrorReporter.show(tela, "Envio", e);
            tls.verify(() -> Toast.makeText(tela, "Erro: radio ocupado", Toast.LENGTH_LONG));
            verify(aviso).show();
        }
    }

    @Test
    public void telaQueJaEstaFechandoNaoRecebeAviso() {
        Activity tela = mock(Activity.class);
        when(tela.isFinishing()).thenReturn(true);
        try (MockedStatic<Toast> tls = mockStatic(Toast.class);
             MockedStatic<PdvSmsLogger> log = mockStatic(PdvSmsLogger.class)) {
            ErrorReporter.show(tela, "Envio", new IllegalStateException("radio ocupado"));
            tls.verifyNoInteractions();
        }
    }

    @Test
    public void falhaSemDonoPassaParaQuemVinhaAntes() {
        final Thread.UncaughtExceptionHandler antes = mock(Thread.UncaughtExceptionHandler.class);
        final RuntimeException e = new RuntimeException("nenhuem pegou");
        try (MockedStatic<android.util.Log> log = mockStatic(android.util.Log.class)) {
            new AppExceptionHandler(antes).uncaughtException(Thread.currentThread(), e);
        }
        verify(antes).uncaughtException(any(Thread.class), same(e));
    }

    @Test
    public void rastroViraTextoParaOLogDeSuporte() {
        assertEquals("", AppExceptionHandler.stackTraceToString(null));
        String rastro = AppExceptionHandler.stackTraceToString(
                new IllegalStateException("chip sem credito"));
        assertTrue("o rastro tem de dizer onde caiu: " + rastro,
                rastro.contains("java.lang.IllegalStateException: chip sem credito"));
    }
}
