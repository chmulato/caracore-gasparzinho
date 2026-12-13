// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * A cifra dos segredos deste app: AES/GCM com uma chave do Android Keystore que nao sai
 * do aparelho, na mesma forma de {@link WifiCredentialStore} e {@link EmailKeystore}
 * (IV de 12 bytes na frente do blob, tag de 128 bits no fim, base64 de uma linha so).
 *
 * O alias e proprio porque a casa usa uma chave por uso: mexer na chave da rede da loja
 * ou na da ponte de e-mail nao pode deixar de abrir o pareamento nem os numeros guardados.
 *
 * Aqui so tem a cifra, sem arquivo nem carimbo: quem decide onde o blob mora e quem o
 * chama, e nos testes entra uma cifra da maquina no lugar desta.
 */
public final class CifraDoKeystore implements CarimboDeFormato.Cifra {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "gaspar_sms_key";
    private static final String ALG = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;
    private static final int GCM_TAG = 128;

    private static final CifraDoKeystore APARELHO = new CifraDoKeystore();

    /**
     * A cifra de producao: a chave e do aparelho, entao uma instancia serve para todas as
     * casas. Entra por metodo, e nao por campo, para que um teste sem celular possa trocar
     * a cifra do Keystore por uma da maquina: as classes que constroem as preferencias
     * sozinhas (receptores, servicos, ponte) nao tem outra porta de entrada.
     */
    static CarimboDeFormato.Cifra doAparelho() {
        return APARELHO;
    }

    private CifraDoKeystore() {
    }

    @Override
    public String cifrar(String texto) throws Exception {
        Cipher c = Cipher.getInstance(ALG);
        c.init(Cipher.ENCRYPT_MODE, chave());
        byte[] iv = c.getIV();
        byte[] dados = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        ByteBuffer out = ByteBuffer.allocate(iv.length + dados.length);
        out.put(iv);
        out.put(dados);
        return Base64.encodeToString(out.array(), Base64.NO_WRAP);
    }

    @Override
    public String decifrar(String blob) throws Exception {
        byte[] bruto = Base64.decode(blob.trim(), Base64.NO_WRAP);
        ByteBuffer buf = ByteBuffer.wrap(bruto);
        byte[] iv = new byte[IV_LEN];
        buf.get(iv);
        byte[] dados = new byte[buf.remaining()];
        buf.get(dados);
        Cipher c = Cipher.getInstance(ALG);
        c.init(Cipher.DECRYPT_MODE, chave(), new GCMParameterSpec(GCM_TAG, iv));
        return new String(c.doFinal(dados), StandardCharsets.UTF_8);
    }

    private static SecretKey chave() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            KeyStore.Entry entrada = ks.getEntry(ALIAS, null);
            if (entrada instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entrada).getSecretKey();
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }
}
