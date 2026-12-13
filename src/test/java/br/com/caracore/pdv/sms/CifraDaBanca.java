// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * A cifra da maquina de testes, no mesmo formato da do aparelho: IV de 12 bytes na
 * frente do blob, GCM de 128 bits no fim, base64 de uma linha so.
 *
 * O Keystore de verdade so existe no celular, entao o que confere aqui e a guarda do
 * segredo, nao a chave: o que entra em claro sai cifrado, uma chave trocada nao abre o
 * blob de antes e o que nao abre e nomeado em vez de regravado.
 */
final class CifraDaBanca implements CarimboDeFormato.Cifra {

    private final SecretKeySpec chave;

    CifraDaBanca(String segredo) {
        byte[] bruto = segredo.getBytes(StandardCharsets.UTF_8);
        byte[] dezesseis = new byte[16];
        System.arraycopy(bruto, 0, dezesseis, 0, Math.min(bruto.length, 16));
        this.chave = new SecretKeySpec(dezesseis, "AES");
    }

    @Override
    public String cifrar(String texto) throws Exception {
        byte[] iv = new byte[12];
        iv[11] = 7;
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(128, iv));
        byte[] dados = cifra.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        byte[] saida = new byte[iv.length + dados.length];
        System.arraycopy(iv, 0, saida, 0, iv.length);
        System.arraycopy(dados, 0, saida, iv.length, dados.length);
        return java.util.Base64.getEncoder().encodeToString(saida);
    }

    @Override
    public String decifrar(String blob) throws Exception {
        byte[] bruto = java.util.Base64.getDecoder().decode(blob);
        ByteBuffer buf = ByteBuffer.wrap(bruto);
        byte[] iv = new byte[12];
        buf.get(iv);
        byte[] dados = new byte[buf.remaining()];
        buf.get(dados);
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(128, iv));
        return new String(cifra.doFinal(dados), StandardCharsets.UTF_8);
    }
}
