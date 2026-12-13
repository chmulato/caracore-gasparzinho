// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import java.util.Locale;

/**
 * O chute seguro dos servidores a partir do endereco de e-mail da loja: quando o
 * campo fica em branco, a ponte segue este padrao em vez de travar a configuracao.
 *
 * O chute e conservador: so enderecos com dominio (pelo menos um ponto) ganham
 * padrao. Os provedores conhecidos caem no servidor oficial deles; os demais
 * dominios caem no padrao da casa, imap.<dominio> e smtp.<dominio>. Endereco que
 * nao permite chute seguro devolve null, e a tela pede os servidores em vez de
 * inventar.
 *
 * Porta e TLS nao se chutam aqui: o par 993/465 da casa e TLS implicito, o unico
 * modo que os soquetes da ponte sabem abrir ({@link TlsDaPonte}).
 */
public final class PadraoDoEndereco {

    public final String hostDaCaixa;
    public final String hostDaSaida;

    private PadraoDoEndereco(String hostDaCaixa, String hostDaSaida) {
        this.hostDaCaixa = hostDaCaixa;
        this.hostDaSaida = hostDaSaida;
    }

    /** O padrao do endereco, ou null quando o endereco nao permite um chute seguro. */
    public static PadraoDoEndereco para(String endereco) {
        String limpo = endereco == null ? "" : endereco.trim().toLowerCase(Locale.ROOT);
        int arroba = limpo.indexOf('@');
        if (arroba <= 0 || arroba != limpo.lastIndexOf('@')) {
            return null;
        }
        String dominio = limpo.substring(arroba + 1);
        if (!dominio.contains(".") || dominio.startsWith(".") || dominio.endsWith(".")) {
            return null;
        }
        switch (dominio) {
            case "gmail.com":
            case "googlemail.com":
                return new PadraoDoEndereco("imap.gmail.com", "smtp.gmail.com");
            case "outlook.com":
            case "hotmail.com":
            case "live.com":
            case "windowslive.com":
                return new PadraoDoEndereco("outlook.office365.com", "smtp.office365.com");
            case "yahoo.com":
            case "ymail.com":
            case "rocketmail.com":
                return new PadraoDoEndereco("imap.mail.yahoo.com", "smtp.mail.yahoo.com");
            case "uol.com.br":
                return new PadraoDoEndereco("imap.uol.com.br", "smtp.uol.com.br");
            case "terra.com.br":
                return new PadraoDoEndereco("imap.terra.com.br", "smtp.terra.com.br");
            case "bol.com.br":
                return new PadraoDoEndereco("imap.bol.com.br", "smtp.bol.com.br");
            default:
                return new PadraoDoEndereco("imap." + dominio, "smtp." + dominio);
        }
    }
}
