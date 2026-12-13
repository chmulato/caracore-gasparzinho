// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A porta da biometria do celular, conferida sem dedo: a janela so abre quando o aparelho
 * diz que ha como se autenticar, o dono pode fechar a janela no meio do caminho, e a forma
 * como ele entrou e o que vai escrito no comprovante da decisao. O ramo que separa PIN de
 * biometria so existe do Android 11 para cima; na maquina de teste o numero da versao vale
 * zero, entao esse ramo fica de fora daqui e e conferido na bancada com aparelho.
 */
public class ConfirmacaoBiometricaTest {

    /** O que a janela devolveu para quem perguntou. */
    private static final class Registro implements DeviceAuth.Callback {
        final List<String> metodos = new ArrayList<>();
        int cancelamentos;

        @Override
        public void onSuccess(String metodo) {
            metodos.add(metodo);
        }

        @Override
        public void onCancelado() {
            cancelamentos++;
        }
    }

    private BiometricPrompt.AuthenticationCallback callback;
    private BiometricPrompt prompt;
    private BiometricPrompt.PromptInfo.Builder construtor;
    private BiometricPrompt.PromptInfo info;

    /**
     * Abre a janela de verdade, com o aparelho dizendo o que tem disponivel. O prompt e o
     * construtor do cartaz sao fingidos: o que se confere e o combinado entre o codigo e o
     * Android, nao a cara da janela.
     */
    private int abrirJanela(final int disponivel, final DeviceAuth.Callback registro) {
        FragmentActivity activity = mock(FragmentActivity.class);
        BiometricManager gerenciador = mock(BiometricManager.class);
        when(gerenciador.canAuthenticate(anyInt())).thenReturn(disponivel);
        info = mock(BiometricPrompt.PromptInfo.class);
        Executor executor = mock(Executor.class);
        try (MockedStatic<BiometricManager> estatico = Mockito.mockStatic(BiometricManager.class);
             MockedStatic<ContextCompat> nucleo = Mockito.mockStatic(ContextCompat.class);
             MockedConstruction<BiometricPrompt> prompts = mockConstruction(BiometricPrompt.class,
                     (janela, contexto) -> {
                         prompt = janela;
                         callback = (BiometricPrompt.AuthenticationCallback) contexto.arguments().get(2);
                     });
             MockedConstruction<BiometricPrompt.PromptInfo.Builder> construtoresDeInfo =
                     mockConstruction(BiometricPrompt.PromptInfo.Builder.class, (quem, contexto) -> {
                         construtor = quem;
                         when(quem.setTitle(any(CharSequence.class))).thenReturn(quem);
                         when(quem.setSubtitle(any(CharSequence.class))).thenReturn(quem);
                         when(quem.setAllowedAuthenticators(anyInt())).thenReturn(quem);
                         when(quem.build()).thenReturn(info);
                     })) {
            estatico.when(() -> BiometricManager.from(any())).thenReturn(gerenciador);
            nucleo.when(() -> ContextCompat.getMainExecutor(any())).thenReturn(executor);

            DeviceAuth.confirmar(activity, "Confirmar", "toque no sensor", registro);
            return prompts.constructed().size();
        }
    }

    @Test
    public void semMeioDeAutenticarNaoAbreJanelaEOTudoContaComoCancelado() {
        Registro registro = new Registro();

        assertEquals(0, abrirJanela(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED, registro));
        assertEquals(1, registro.cancelamentos);
        assertEquals(0, registro.metodos.size());
    }

    @Test
    public void aJanelaAbreComOTituloEOPedidoQueVieramDoPedido() {
        Registro registro = new Registro();

        assertEquals(1, abrirJanela(BiometricManager.BIOMETRIC_SUCCESS, registro));

        verify(construtor).setTitle("Confirmar");
        verify(construtor).setSubtitle("toque no sensor");
        verify(construtor).setAllowedAuthenticators(anyInt());
        verify(prompt).authenticate(info);
        assertEquals("abrir a janela nao decide nada ainda", 0, registro.cancelamentos);
        assertEquals(0, registro.metodos.size());
    }

    @Test
    public void dedoNoSensorDevolveBiometriaComoMetodo() {
        Registro registro = new Registro();
        abrirJanela(BiometricManager.BIOMETRIC_SUCCESS, registro);

        callback.onAuthenticationSucceeded(mock(BiometricPrompt.AuthenticationResult.class));

        assertEquals(Arrays.asList("biometria"), registro.metodos);
        assertEquals(0, registro.cancelamentos);
    }

    @Test
    public void erroNaLeituraContaComoCancelamento() {
        Registro registro = new Registro();
        abrirJanela(BiometricManager.BIOMETRIC_SUCCESS, registro);

        callback.onAuthenticationError(BiometricPrompt.ERROR_USER_CANCELED, "voce cancelou");

        assertEquals(1, registro.cancelamentos);
        assertEquals("nada foi aprovado", 0, registro.metodos.size());
    }

    @Test
    public void duasJanelasNaoDividemAaMesmaResposta() {
        Registro primeiro = new Registro();
        abrirJanela(BiometricManager.BIOMETRIC_SUCCESS, primeiro);
        BiometricPrompt.AuthenticationCallback um = callback;
        Registro segundo = new Registro();
        abrirJanela(BiometricManager.BIOMETRIC_SUCCESS, segundo);

        assertNotSame("duas janelas nao podem dividir a mesma resposta", um, callback);
        callback.onAuthenticationError(BiometricPrompt.ERROR_TIMEOUT, "tempo esgotado");
        assertEquals(1, segundo.cancelamentos);
        assertEquals("a janela anterior nao recebe resposta emprestada", 0, primeiro.cancelamentos);
    }
}
