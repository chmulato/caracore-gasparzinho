// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;
import org.mockito.MockedStatic;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

public class SmsPreferencesTest {

    private static final CifraDaBanca CASA = new CifraDaBanca("chave-do-aparelho");

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final SmsPreferences prefs = new SmsPreferences(guarda.contexto, CASA);

    @Test
    public void ativacaoEConfirmacaoComecamLigadasEPodemSerPausadas() {
        assertTrue(prefs.isAtivo());
        assertTrue(prefs.isConfirmacaoAtiva());
        prefs.setAtivo(false);
        prefs.setConfirmacaoAtiva(false);
        SmsPreferences depois = new SmsPreferences(guarda.contexto, CASA);
        assertFalse(depois.isAtivo());
        assertFalse(depois.isConfirmacaoAtiva());
    }

    @Test
    public void cotaDiariaAceitaTrezentosPedidosERecusaOProximo() {
        for (int i = 0; i < 300; i++) {
            assertTrue("pedido " + (i + 1), prefs.consumeSmsQuota());
        }
        assertFalse(prefs.consumeSmsQuota());
        assertFalse(new SmsPreferences(guarda.contexto, CASA).consumeSmsQuota());
    }

    @Test
    public void cotaDeOutroDiaNaoBloqueiaOPrimeiroPedidoDeHoje() {
        Calendar ontem = Calendar.getInstance();
        ontem.add(Calendar.DAY_OF_YEAR, -1);
        guarda.valores.put("quota_day", ontem.get(Calendar.YEAR) * 1000 + ontem.get(Calendar.DAY_OF_YEAR));
        guarda.valores.put("quota_count", 300);
        assertTrue(prefs.consumeSmsQuota());
        for (int i = 1; i < 300; i++) {
            assertTrue(prefs.consumeSmsQuota());
        }
        assertFalse(prefs.consumeSmsQuota());
    }

    @Test
    public void licencaDoMesAtualOuFuturoEValidaMasVencidaNao() {
        Calendar mes = Calendar.getInstance();
        prefs.setChaveLicenca(chave(mes));
        assertTrue(prefs.isLicencaValida());
        mes.add(Calendar.MONTH, 1);
        prefs.setChaveLicenca(chave(mes));
        assertTrue(prefs.isLicencaValida());
        mes.add(Calendar.MONTH, -2);
        prefs.setChaveLicenca(chave(mes));
        assertFalse(prefs.isLicencaValida());
    }

    @Test
    public void licencaAusenteOuComMesInvalidoNaoAtiva() {
        assertFalse(prefs.isLicencaValida());
        prefs.setChaveLicenca("CC-999900-deadbeef");
        assertFalse(prefs.isLicencaValida());
        prefs.setChaveLicenca("CC-999913-deadbeef");
        assertFalse(prefs.isLicencaValida());
        prefs.setChaveLicenca("licenca invalida");
        assertFalse(prefs.isLicencaValida());
    }

    @Test
    public void alterarPareamentoLimpaSequenciaEIdsMasRepetirNaoLimpa() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            prefs.setGatewaySharedSecret(" chave ");
            prefs.setLastSequence(null, 10);
            prefs.rememberJobId(null, " pedido-1 ");
            assertTrue(prefs.isKnownJobId(null, "pedido-1"));

            prefs.setGatewaySharedSecret("chave");
            assertEquals(10L, prefs.getLastSequence(null));
            assertTrue(prefs.isKnownJobId(null, "pedido-1"));

            prefs.setGatewaySharedSecret("outra");
            assertEquals(0L, prefs.getLastSequence(null));
            assertFalse(prefs.isKnownJobId(null, "pedido-1"));
        }
    }

    @Test
    public void pareamentoPorOrigemSobrescreveLegadoESoLimpaARepeticaoDaPropriaOrigem() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            prefs.setGatewaySharedSecret("legado");
            prefs.setGatewaySecretFor(" pdv ", " loja ");
            assertEquals("loja", prefs.getGatewaySecretFor("PDV"));
            assertEquals("legado", prefs.getGatewaySecretFor("HUB"));
            assertNull(prefs.getGatewaySecretOf("desconhecida"));

            prefs.setLastSequence("PDV", 5);
            prefs.setLastSequence("HUB", 8);
            prefs.rememberJobId("PDV", "pdv-1");
            prefs.rememberJobId("HUB", "hub-1");

            prefs.setGatewaySecretFor("PDV", " loja ");
            assertEquals(5L, prefs.getLastSequence("PDV"));
            assertTrue(prefs.isKnownJobId("PDV", "pdv-1"));

            prefs.setGatewaySecretFor("PDV", " ");
            assertEquals(0L, prefs.getLastSequence("PDV"));
            assertFalse(prefs.isKnownJobId("PDV", "pdv-1"));
            assertEquals("legado", prefs.getGatewaySecretFor("PDV"));
            // a fala do Hub e do Hub: re-parear o PDV nao apaga nada dela
            assertEquals(8L, prefs.getLastSequence("HUB"));
            assertTrue(prefs.isKnownJobId("HUB", "hub-1"));

            prefs.setGatewaySecretFor("invalida", "ignorada");
            assertNull(prefs.getGatewaySecretOf(null));
        }
    }

    @Test
    public void sequenciaNaoAceitaValoresNaoPositivos() {
        prefs.setLastSequence(null, 7);
        prefs.setLastSequence(null, 0);
        prefs.setLastSequence(null, -1);
        assertEquals(7L, prefs.getLastSequence(null));
    }

    @Test
    public void historicoDeIdsLimitaCemEAtualizaARecenciaDoDuplicado() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            for (int i = 0; i < 100; i++) {
                prefs.rememberJobId(null, "id-" + i);
            }
            prefs.rememberJobId(null, "id-0");
            prefs.rememberJobId(null, "id-100");
            assertTrue(prefs.isKnownJobId(null, "id-0"));
            assertFalse(prefs.isKnownJobId(null, "id-1"));
            assertTrue(prefs.isKnownJobId(null, "id-100"));
            prefs.rememberJobId(null, null);
            assertFalse(prefs.isKnownJobId(null, " "));
        }
    }

    @Test
    public void cotaDoDiaUmaOrigemNaoEsgotaAOutra() {
        for (int i = 0; i < 300; i++) {
            assertTrue("pedido pdv " + (i + 1), prefs.consumeSmsQuota("PDV"));
        }
        assertFalse("o teto do dia e da origem que mandou", prefs.consumeSmsQuota("PDV"));
        assertTrue("o hub nao paga pelos pedidos do pdv", prefs.consumeSmsQuota("HUB"));
    }

    @Test
    public void origemQueAindaNaoContouHerdaAContaDaLojaInteira() {
        for (int i = 0; i < 300; i++) {
            assertTrue(prefs.consumeSmsQuota());
        }
        // a isolacao nao pode devolver cota a uma loja que ja gastou o dia todo
        assertFalse(prefs.consumeSmsQuota("PDV"));
        assertFalse(prefs.consumeSmsQuota("HUB"));
    }

    @Test
    public void pedidoVistoPorUmaOrigemNaoEContadoComoNovoParaAOutra() {
        try (MockedStatic<TextUtils> texto = simularJoin()) {
            prefs.rememberJobId("PDV", "id-1");
            assertTrue(prefs.isKnownJobId("PDV", "id-1"));
            assertFalse("cada origem tem a sua lista de ja vistos", prefs.isKnownJobId("HUB", "id-1"));
            prefs.setLastSequence("PDV", 12);
            assertEquals(12L, prefs.getLastSequence("PDV"));
            assertEquals(0L, prefs.getLastSequence("HUB"));
        }
    }

    @Test
    public void segredosNaoFicamEmClaroNasPreferencias() {
        prefs.setGatewaySharedSecret("chave-de-pareamento");
        prefs.setGatewaySecretFor("PDV", "chave-pdv");
        prefs.setBackupToken("token-do-backup");
        assertNull("a chave da loja inteira nao fica em claro", guarda.valores.get("gateway_shared_secret"));
        assertNull("a chave do pdv nao fica em claro", guarda.valores.get("gateway_shared_secret_pdv"));
        assertNull("o token do backup nao fica em claro", guarda.valores.get("backup_token"));
        assertFalse("nenhum segredo aparece em texto nas preferencias",
                guarda.valores.toString().contains("chave-de-pareamento")
                        || guarda.valores.toString().contains("token-do-backup"));
        assertEquals("chave-de-pareamento", prefs.getGatewaySharedSecret());
        assertEquals("chave-pdv", prefs.getGatewaySecretOf("PDV"));
        assertEquals("token-do-backup", new SmsPreferences(guarda.contexto, CASA).getBackupToken());
    }

    @Test
    public void segredoEmClaroDeVersaoAnteriorMigraParaOCofre() {
        // o que a instalacao antiga gravou em claro: o pareamento nao se perde na atualizacao
        guarda.valores.put("gateway_shared_secret", "legado-em-claro");
        guarda.valores.put("backup_token", "token-em-claro");
        assertEquals("legado-em-claro", prefs.getGatewaySharedSecret());
        assertEquals("token-em-claro", prefs.getBackupToken());
        assertFalse("a copia em claro sai do arquivo de antes",
                guarda.valores.toString().contains("legado-em-claro")
                        || guarda.valores.toString().contains("token-em-claro"));
        assertEquals("legado-em-claro", new SmsPreferences(guarda.contexto, CASA).getGatewaySharedSecret());
    }

    @Test
    public void chaveTrocadaNaoDevolveSegredoEMasNaoGravaOutroNoLugar() {
        prefs.setGatewaySharedSecret("de-antes");
        try (MockedStatic<PdvSmsLogger> logs = mockStatic(PdvSmsLogger.class)) {
            SmsPreferences depois = new SmsPreferences(guarda.contexto, new CifraDaBanca("outra-chave-agora"));
            assertNull("com a chave do aparelho trocada o segredo nao se inventa",
                    depois.getGatewaySharedSecret());
            logs.verify(() -> PdvSmsLogger.i(anyString(), contains("de-antes")), never());
        }
    }

    @Test
    public void backupEEnderecoSaoNormalizadosAoSalvar() {
        prefs.setLastBackupTimestamp(" 2026_01_01_10_00_00 ");
        prefs.setLastBackupStatus(" ERRO ");
        prefs.setPdvBaseUrl(" http://localhost:8080/ ");
        assertEquals("2026_01_01_10_00_00", prefs.getLastBackupTimestamp());
        assertEquals("ERRO", prefs.getLastBackupStatus());
        assertEquals("http://localhost:8080/", prefs.getPdvBaseUrl());
        prefs.setLastBackupTimestamp(null);
        prefs.setLastBackupStatus(null);
        prefs.setPdvBaseUrl(null);
        assertNull(prefs.getLastBackupTimestamp());
        assertNull(prefs.getLastBackupStatus());
        assertNull(prefs.getPdvBaseUrl());
    }

    @Test
    public void esquecerParRemoveChavesECarimbosSemApagarAviso() {
        prefs.setE2eKeys("privada", "publica", "formato", "sonda");
        prefs.setE2eAviso("aviso");
        assertEquals("privada", prefs.getE2ePrivateKey());
        assertEquals("publica", prefs.getE2ePublicKey());
        assertEquals("formato", prefs.getE2eCarimbo());
        assertEquals("sonda", prefs.getE2eSonda());
        prefs.esquecerE2e();
        assertNull(prefs.getE2ePrivateKey());
        assertNull(prefs.getE2ePublicKey());
        assertNull(prefs.getE2eCarimbo());
        assertNull(prefs.getE2eSonda());
        assertEquals("aviso", prefs.getE2eAviso());
        prefs.setE2eAviso(null);
        assertNull(prefs.getE2eAviso());
    }

    private static MockedStatic<TextUtils> simularJoin() {
        MockedStatic<TextUtils> texto = mockStatic(TextUtils.class);
        texto.when(() -> TextUtils.join(anyString(), any(Iterable.class)))
                .thenAnswer(chamada -> {
                    ArrayList<String> itens = new ArrayList<>();
                    for (Object item : (Iterable<?>) chamada.getArgument(1)) {
                        itens.add(item.toString());
                    }
                    return String.join(chamada.getArgument(0), itens);
                });
        return texto;
    }

    private static String chave(Calendar mes) {
        return String.format(Locale.ROOT, "CC-%04d%02d-deadbeef",
                mes.get(Calendar.YEAR), mes.get(Calendar.MONTH) + 1);
    }
}
