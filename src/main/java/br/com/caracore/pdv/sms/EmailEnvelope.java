// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * O que circula pela ponte de e-mail: um JSON pequeno, cifrado com a chave do
 * pareamento e escrito em base64 dentro do corpo de um recado de texto.
 *
 * As regras de leitura sao as mesmas do Gaspar no computador: sem espacos no corpo,
 * versao 1 e tipo pedido, ou nada entra. O celular e receptor: nada aqui fabrica ou
 * sela recado de saida. Esta classe nao toca em API do Android, para dar para
 * conferir as regras sem celular.
 */
public final class EmailEnvelope {

    public static final String ASSUNTO_PREFIXO = "GASPAR";
    public static final int VERSAO = 1;
    public static final String DOMINIO_MESSAGE_ID = "gaspar.local";

    public static final String TIPO_PEDIDO = "pedido";

    /** IV (12) + etiqueta GCM (16): menos que isso nao pode ser envelope. */
    private static final int BLOB_MINIMO = 28;

    private static final Pattern BASE64_COMPACTO = Pattern.compile("^[A-Za-z0-9+/]+={0,2}$");
    // Sem bandeira interna: o motor ICU do Android rejeita (?U) e o app cai ao carregar a classe.
    private static final Pattern TODA_LACUNA = Pattern.compile("\\s");

    /** O recado nao e da ponte. O motivo vai para o painel, nunca o conteudo. */
    public static final class Recusa extends Exception {
        private static final long serialVersionUID = 1L;

        Recusa(String motivo) {
            super(motivo);
        }
    }

    private EmailEnvelope() {
    }

    /**
     * O servidor de e-mail quebra o corpo em colunas e pode acrescentar quebras.
     * Junta tudo antes de decodificar, do mesmo jeito que o computador faz.
     */
    public static String corpoLimpo(String texto) throws Recusa {
        String compacto = texto == null ? "" : TODA_LACUNA.matcher(texto).replaceAll("");
        if (compacto.isEmpty()) {
            throw new Recusa("corpo de e-mail vazio");
        }
        if (!BASE64_COMPACTO.matcher(compacto).matches()) {
            throw new Recusa("corpo de e-mail nao e base64");
        }
        return compacto;
    }

    /** Abre o envelope cifrado. So passa o que foi escrito com esta chave e na versao certa. */
    public static JSONObject abrir(GatewayCrypto cifra, byte[] blob) throws Recusa {
        if (blob == null || blob.length < BLOB_MINIMO) {
            throw new Recusa("corpo de e-mail curto demais");
        }
        JSONObject dados;
        try {
            dados = new JSONObject(new String(cifra.decrypt(blob), StandardCharsets.UTF_8));
        } catch (Exception falha) {
            throw new Recusa("envelope nao abre com esta chave");
        }
        if (dados.optInt("v", 0) != VERSAO) {
            throw new Recusa("versao de envelope desconhecida");
        }
        if (!TIPO_PEDIDO.equals(dados.optString("tipo", ""))) {
            throw new Recusa("tipo de envelope desconhecido");
        }
        return dados;
    }

    public static boolean ehDaPonte(String assunto) {
        return assunto != null && assunto.startsWith(ASSUNTO_PREFIXO);
    }

    /** A origem declarada no assunto: GASPAR PDV abc -> PDV. */
    public static String origemNoAssunto(String assunto) {
        if (!ehDaPonte(assunto)) {
            return "";
        }
        String pedaco = assunto.substring(ASSUNTO_PREFIXO.length()).trim();
        int espaco = pedaco.indexOf(' ');
        return espaco < 0 ? pedaco : pedaco.substring(0, espaco);
    }

    public static String texto(JSONObject dados, String campo) {
        if (dados == null || dados.isNull(campo)) {
            return "";
        }
        return dados.optString(campo, "");
    }
}
