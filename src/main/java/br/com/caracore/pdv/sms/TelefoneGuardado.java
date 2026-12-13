// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

/**
 * O numero de telefone que nao dorme em claro na barra de pedidos nem na fila de
 * comprovantes: entra cifrado pela chave do aparelho e sai do mesmo jeito que entrou.
 *
 * A marca na frente do blob diz o que esta guardado, para que uma linha escrita antes
 * desta versao continue lendo sem perder a entrega que esta em voo. Um numero que nao
 * abre devolve vazio: numero nao se inventa, e um comprovante sem numero cai no mesmo
 * lugar em que cai um comprovante sem trilha.
 */
final class TelefoneGuardado {

    private static final String MARCA = "t1:";

    private TelefoneGuardado() {
    }

    /** O cifrado do numero. Vazio continua vazio, e o que nao abriu nao vira texto em claro. */
    static String selar(CarimboDeFormato.Cifra cifra, String numero) {
        if (numero == null || numero.trim().isEmpty()) {
            return "";
        }
        try {
            return MARCA + cifra.cifrar(numero.trim());
        } catch (Exception naoFoi) {
            PdvSmsLogger.i("TelefoneGuardado", "numero sem cifra: " + naoFoi.getClass().getSimpleName());
            return "";
        }
    }

    /** O numero de volta, ou vazio quando nao ha nada ou quando a chave do aparelho e outra. */
    static String abrir(CarimboDeFormato.Cifra cifra, String guardado) {
        if (guardado == null) {
            return "";
        }
        String texto = guardado.trim();
        if (texto.isEmpty()) {
            return "";
        }
        if (!texto.startsWith(MARCA)) {
            return texto;
        }
        try {
            return cifra.decifrar(texto.substring(MARCA.length()));
        } catch (Exception naoAbre) {
            PdvSmsLogger.i("TelefoneGuardado", "numero indisponivel: " + naoAbre.getClass().getSimpleName());
            return "";
        }
    }
}
