// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A perna do celular da criptografia de ponta a ponta. O recado chega fechado pelo PDV com
 * uma chave efemera (ECDH P-256 + HKDF-SHA256 + AES-256-GCM) e o identificador do pedido
 * como texto associado: trocar o identificador, o corpo ou a chave do aparelho tem de fechar
 * a porta, nunca abrir um texto torto. O envio e escrito aqui do lado do computador, com os
 * parametros do contrato em literal, para o teste nao repetir o codigo do celular.
 */
public class PontaCelularE2ETest {

    private static final String CURVA = "secp256r1";
    private static final byte[] SALT = "gaspar-sms-e2e-v1".getBytes(StandardCharsets.UTF_8);
    private static final byte[] INFO = "pdv-phone".getBytes(StandardCharsets.UTF_8);

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private MockedStatic<KeyStore> cofreEstatico;
    private MockedStatic<KeyGenerator> geradorEstatico;
    private MockedStatic<android.util.Base64> base64Estatico;
    private MockedStatic<PdvSmsLogger> logEstatico;
    private SecretKey chaveDoAparelho;

    @Before
    public void ligaBancada() throws Exception {
        chaveDoAparelho = novaChaveDoAparelho();
        cofreEstatico = mockStatic(KeyStore.class);
        KeyStore cofre = mock(KeyStore.class);
        when(cofre.containsAlias(anyString())).thenReturn(true);
        when(cofre.getEntry(anyString(), org.mockito.ArgumentMatchers.isNull()))
                .thenAnswer(c -> new KeyStore.SecretKeyEntry(chaveDoAparelho));
        when(cofre.getKey(anyString(), isNull())).thenAnswer(c -> chaveDoAparelho);
        cofreEstatico.when(() -> KeyStore.getInstance(anyString())).thenReturn(cofre);
        geradorEstatico = mockStatic(KeyGenerator.class);
        KeyGenerator gerador = mock(KeyGenerator.class);
        when(gerador.generateKey()).thenAnswer(c -> chaveDoAparelho);
        geradorEstatico.when(() -> KeyGenerator.getInstance(anyString(), anyString())).thenReturn(gerador);
        geradorEstatico.when(() -> KeyGenerator.getInstance(anyString())).thenCallRealMethod();
        base64Estatico = mockStatic(android.util.Base64.class);
        base64Estatico.when(() -> android.util.Base64.encodeToString(org.mockito.ArgumentMatchers.any(byte[].class),
                org.mockito.ArgumentMatchers.anyInt()))
                .thenAnswer(c -> java.util.Base64.getEncoder().encodeToString(c.getArgument(0)));
        base64Estatico.when(() -> android.util.Base64.decode(anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenAnswer(c -> java.util.Base64.getDecoder().decode((String) c.getArgument(0)));
        logEstatico = mockStatic(PdvSmsLogger.class);
    }

    @After
    public void desligaBancada() {
        logEstatico.close();
        base64Estatico.close();
        geradorEstatico.close();
        cofreEstatico.close();
    }

    private static SecretKey novaChaveDoAparelho() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SecretKeySpec(bytes, "AES");
    }

    /** O par efemero do computador: a chave publica do celular vira o segredo compartilhado. */
    private static KeyPair parDoComputador() throws Exception {
        KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
        gerador.initialize(new ECGenParameterSpec(CURVA));
        return gerador.generateKeyPair();
    }

    private static ECPoint pontoDe(byte[] bruto) {
        assertEquals("ponto nao comprimido de 65 bytes", 65, bruto.length);
        assertEquals("o ponto comeca com 0x04", 0x04, bruto[0]);
        return new ECPoint(new BigInteger(1, Arrays.copyOfRange(bruto, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(bruto, 33, 65)));
    }

    private static byte[] hkdf(byte[] compartilhado) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SALT, "HmacSHA256"));
        byte[] prk = mac.doFinal(compartilhado);
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        mac.update(INFO);
        mac.update((byte) 1);
        return mac.doFinal();
    }

    /** Fecha um pedido como o PDV o fecha: 0x04|X|Y|IV|texto cifrado+tag. */
    private static byte[] envelope(KeyPair efemero, byte[] pontoDoCelular, byte[] aad, String texto)
            throws Exception {
        AlgorithmParameters parametros = AlgorithmParameters.getInstance("EC");
        parametros.init(new ECGenParameterSpec(CURVA));
        ECParameterSpec curva = parametros.getParameterSpec(ECParameterSpec.class);
        ECPublicKey destino = (ECPublicKey) KeyFactory.getInstance("EC")
                .generatePublic(new ECPublicKeySpec(pontoDe(pontoDoCelular), curva));
        javax.crypto.KeyAgreement acordo = javax.crypto.KeyAgreement.getInstance("ECDH");
        acordo.init(efemero.getPrivate());
        acordo.doPhase(destino, true);
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(acordo.generateSecret()), "AES"),
                new GCMParameterSpec(128, iv));
        cifra.updateAAD(aad);
        byte[] corpo = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        ECPoint w = ((ECPublicKey) efemero.getPublic()).getW();
        byte[] saida = new byte[1 + 32 + 32 + iv.length + corpo.length];
        saida[0] = 0x04;
        System.arraycopy(fixo(w.getAffineX()), 0, saida, 1, 32);
        System.arraycopy(fixo(w.getAffineY()), 0, saida, 33, 32);
        System.arraycopy(iv, 0, saida, 65, iv.length);
        System.arraycopy(corpo, 0, saida, 65 + iv.length, corpo.length);
        return saida;
    }

    private static byte[] fixo(BigInteger valor) {
        byte[] bruto = valor.toByteArray();
        byte[] out = new byte[32];
        if (bruto.length >= 32) {
            System.arraycopy(bruto, bruto.length - 32, out, 0, 32);
        } else {
            System.arraycopy(bruto, 0, out, 32 - bruto.length, bruto.length);
        }
        return out;
    }

    @Test
    public void celularSemNadaGuardadoDizQueNaoHaProtecao() {
        assertEquals(CarimboDeFormato.Estado.NENHUM, E2ECrypto.estado(guarda.contexto));
        assertEquals("", E2ECrypto.getPublicKeyBase64(guarda.contexto));
    }

    @Test
    public void oparNasceUmaSoVezEaChaveFicaProtegida() throws Exception {
        String publica = E2ECrypto.ensureKeyPair(guarda.contexto);
        assertEquals(65, java.util.Base64.getDecoder().decode(publica).length);
        assertEquals(publica, E2ECrypto.getPublicKeyBase64(guarda.contexto));
        assertEquals(CarimboDeFormato.Estado.ABRE, E2ECrypto.estado(guarda.contexto));
        assertEquals("repetir nao refaz o par: ", publica, E2ECrypto.ensureKeyPair(guarda.contexto));
        assertFalse("a chave privada nunca sai em claro: " + guarda.valores,
                String.valueOf(guarda.valores.get("e2e_private")).contains("ECPrivateKey"));
        assertFalse("nem o ponto publico do par e gravado cru: ",
                String.valueOf(guarda.valores.get("e2e_private")).contains(publica));
        new SmsPreferences(guarda.contexto).esquecerE2e();
        assertEquals(CarimboDeFormato.Estado.NENHUM, E2ECrypto.estado(guarda.contexto));
    }

    @Test
    public void pedidoDoComputadorAbreNoCelular() throws Exception {
        String publica = E2ECrypto.ensureKeyPair(guarda.contexto);
        byte[] aad = "pdv-42".getBytes(StandardCharsets.UTF_8);
        String envelope = java.util.Base64.getEncoder().encodeToString(
                envelope(parDoComputador(), java.util.Base64.getDecoder().decode(publica), aad,
                        "{\"total\":1990}"));
        assertEquals("{\"total\":1990}",
                new String(E2ECrypto.open(guarda.contexto, envelope, aad), StandardCharsets.UTF_8));
    }

    @Test
    public void outroPedidoNaoAbreOMesmoEnvelope() throws Exception {
        String publica = E2ECrypto.ensureKeyPair(guarda.contexto);
        byte[] aad = "pdv-42".getBytes(StandardCharsets.UTF_8);
        String envelope = java.util.Base64.getEncoder().encodeToString(
                envelope(parDoComputador(), java.util.Base64.getDecoder().decode(publica), aad, "oi"));
        assertNotEquals(envelope, java.util.Base64.getEncoder().encodeToString(
                envelope(parDoComputador(), java.util.Base64.getDecoder().decode(publica), aad, "oi")));
        try {
            E2ECrypto.open(guarda.contexto, envelope, "pdv-43".getBytes(StandardCharsets.UTF_8));
            fail("o identificador faz parte da conta");
        } catch (javax.crypto.AEADBadTagException esperado) {
            assertTrue(true);
        }
    }

    @Test
    public void envelopeTortoRecusadoAntesDeQualquerConta() throws Exception {
        String publica = E2ECrypto.ensureKeyPair(guarda.contexto);
        byte[] bom = envelope(parDoComputador(), java.util.Base64.getDecoder().decode(publica),
                "pdv-1".getBytes(StandardCharsets.UTF_8), "oi");
        String[] tortos = {
                java.util.Base64.getEncoder().encodeToString(Arrays.copyOf(bom, bom.length - 20)),
                java.util.Base64.getEncoder().encodeToString(
                        comecaCom(bom, 0x02)),
        };
        try {
            E2ECrypto.open(guarda.contexto, null, "pdv-1".getBytes(StandardCharsets.UTF_8));
            fail("envelope ausente");
        } catch (IllegalArgumentException esperado) {
            assertEquals("envelope ausente", esperado.getMessage());
        }
        try {
            E2ECrypto.open(guarda.contexto, "", "pdv-1".getBytes(StandardCharsets.UTF_8));
            fail("envelope vazio");
        } catch (IllegalArgumentException esperado) {
            assertEquals("envelope ausente", esperado.getMessage());
        }
        for (String torto : tortos) {
            try {
                E2ECrypto.open(guarda.contexto, torto, "pdv-1".getBytes(StandardCharsets.UTF_8));
                fail("era para recusar o envelope: " + torto);
            } catch (IllegalArgumentException esperado) {
                assertEquals("envelope invalido", esperado.getMessage());
            }
        }
    }

    @Test
    public void celularSemChaveAvisaQueNaoHaCriptografia() throws Exception {
        byte[] formato = new byte[1 + 32 + 32 + 12 + 16];
        formato[0] = 0x04;
        try {
            E2ECrypto.open(guarda.contexto, java.util.Base64.getEncoder().encodeToString(formato),
                    "pdv-1".getBytes(StandardCharsets.UTF_8));
            fail("sem par no celular nao ha o que abrir");
        } catch (IllegalStateException esperado) {
            assertEquals("celular sem chave de criptografia", esperado.getMessage());
        }
    }

    @Test
    public void apkAssinadoDeNovoRefazOParEAvisaONodo() throws Exception {
        String antiga = E2ECrypto.ensureKeyPair(guarda.contexto);
        chaveDoAparelho = novaChaveDoAparelho();
        assertEquals(CarimboDeFormato.Estado.CHAVE_TROCADA, E2ECrypto.estado(guarda.contexto));
        String nova = E2ECrypto.ensureKeyPair(guarda.contexto);
        assertNotEquals("o computador recebe o par deste aparelho: ", antiga, nova);
        assertEquals(CarimboDeFormato.Estado.ABRE, E2ECrypto.estado(guarda.contexto));
        assertNull("sem aviso pendente: ", new SmsPreferences(guarda.contexto).getE2eAviso());
        byte[] aad = "pdv-7".getBytes(StandardCharsets.UTF_8);
        String envelope = java.util.Base64.getEncoder().encodeToString(
                envelope(parDoComputador(), java.util.Base64.getDecoder().decode(nova), aad, "ok"));
        assertEquals("ok", new String(E2ECrypto.open(guarda.contexto, envelope, aad), StandardCharsets.UTF_8));
    }

    @Test
    public void blobGravadoPorAppMaisNovoNaoEApagado() throws Exception {
        E2ECrypto.ensureKeyPair(guarda.contexto);
        chaveDoAparelho = novaChaveDoAparelho();
        guarda.valores.put("e2e_private.carimbo", "gk2");
        assertEquals(CarimboDeFormato.Estado.FORMATO_MAIS_NOVO, E2ECrypto.estado(guarda.contexto));
        try {
            E2ECrypto.ensureKeyPair(guarda.contexto);
            fail("esta versao nao deita fora o pareamento de um app mais novo");
        } catch (PdvSmsException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().toLowerCase().contains("mais novo"));
        }
        assertEquals("FORMATO_MAIS_NOVO", new SmsPreferences(guarda.contexto).getE2eAviso());
    }

    @Test
    public void cifraQueNaoAbreONomeDoEstadoVaiNAExcecao() throws Exception {
        E2ECrypto.ensureKeyPair(guarda.contexto);
        chaveDoAparelho = novaChaveDoAparelho();
        String publica = E2ECrypto.getPublicKeyBase64(guarda.contexto);
        byte[] aad = "pdv-9".getBytes(StandardCharsets.UTF_8);
        String envelope = java.util.Base64.getEncoder().encodeToString(
                envelope(parDoComputador(), java.util.Base64.getDecoder().decode(publica), aad, "oi"));
        try {
            E2ECrypto.open(guarda.contexto, envelope, aad);
            fail("com a chave trocada nada abre");
        } catch (IllegalStateException esperado) {
            assertTrue(esperado.getMessage(), esperado.getMessage().contains("CHAVE_TROCADA"));
        }
    }

    private static byte[] comecaCom(byte[] bruto, int primeiro) {
        byte[] copia = bruto.clone();
        copia[0] = (byte) primeiro;
        return copia;
    }
}
