// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * O chute seguro dos servidores: o caminho feliz de quem deixa o campo em branco.
 * Provedores conhecidos caem no servidor oficial, dominio proprio cai no padrao
 * da casa, e endereco que nao permite chute devolve null para a tela pedir o
 * resto em vez de inventar.
 */
public class PadraoDoEnderecoTest {

    @Test
    public void provedoresConhecidosUsamOServidorOficial() {
        chute("loja@gmail.com", "imap.gmail.com", "smtp.gmail.com");
        chute("loja@GOOGLEMAIL.com", "imap.gmail.com", "smtp.gmail.com");
        chute("loja@outlook.com", "outlook.office365.com", "smtp.office365.com");
        chute("loja@hotmail.com", "outlook.office365.com", "smtp.office365.com");
        chute("loja@live.com", "outlook.office365.com", "smtp.office365.com");
        chute("loja@windowslive.com", "outlook.office365.com", "smtp.office365.com");
        chute("loja@yahoo.com", "imap.mail.yahoo.com", "smtp.mail.yahoo.com");
        chute("loja@ymail.com", "imap.mail.yahoo.com", "smtp.mail.yahoo.com");
        chute("loja@rocketmail.com", "imap.mail.yahoo.com", "smtp.mail.yahoo.com");
        chute("loja@uol.com.br", "imap.uol.com.br", "smtp.uol.com.br");
        chute("loja@terra.com.br", "imap.terra.com.br", "smtp.terra.com.br");
        chute("loja@bol.com.br", "imap.bol.com.br", "smtp.bol.com.br");
    }

    @Test
    public void dominioProprioUsaOPadraoDaCasa() {
        chute("loja@loja.com.br", "imap.loja.com.br", "smtp.loja.com.br");
        chute("loja@sub.dominio.co.uk", "imap.sub.dominio.co.uk", "smtp.sub.dominio.co.uk");
    }

    @Test
    public void espacosENivelMaisculasNaoMudamOChute() {
        chute("  Loja@Gmail.COM  ", "imap.gmail.com", "smtp.gmail.com");
    }

    @Test
    public void enderecoSemChuteSeguroDevolveNull() {
        assertNull(PadraoDoEndereco.para(null));
        assertNull(PadraoDoEndereco.para(""));
        assertNull(PadraoDoEndereco.para("   "));
        assertNull("sem arroba nao ha dominio", PadraoDoEndereco.para("loja.com.br"));
        assertNull("parte local vazia", PadraoDoEndereco.para("@loja.com.br"));
        assertNull("parte de dominio vazia", PadraoDoEndereco.para("loja@"));
        assertNull("dominio sem ponto nao se chuta", PadraoDoEndereco.para("loja@semdominio"));
        assertNull("arroba dupla nao se chuta", PadraoDoEndereco.para("loja@@loja.com.br"));
        assertNull("dominio com ponto no fim nao se chuta", PadraoDoEndereco.para("loja@dominio."));
        assertNull("dominio com ponto comecando nao se chuta", PadraoDoEndereco.para("loja@.dominio.com"));
    }

    private static void chute(String endereco, String caixa, String saida) {
        PadraoDoEndereco padrao = PadraoDoEndereco.para(endereco);
        assertEquals("caixa para " + endereco, caixa, padrao == null ? null : padrao.hostDaCaixa);
        assertEquals("saida para " + endereco, saida, padrao == null ? null : padrao.hostDaSaida);
    }
}
