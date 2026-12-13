// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;
import org.mockito.MockedStatic;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mockStatic;

public class EmailPreferenciasTest {
    /** A cifra da maquina, no mesmo formato da do Keystore do celular. */
    private static final CifraDaBanca CASA = new CifraDaBanca("chave-do-aparelho");

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final EmailPreferencias prefs = new EmailPreferencias(guarda.contexto);

    @Test
    public void ponteIniciaDesligadaEAtivacaoPersiste() {
        assertFalse(prefs.estaAtiva());
        prefs.setAtiva(true);
        assertTrue(new EmailPreferencias(guarda.contexto).estaAtiva());
        prefs.setAtiva(false);
        assertFalse(prefs.estaAtiva());
    }

    @Test
    public void configuraEnderecosNormalizadosEPortasPadrao() {
        prefs.salvarAjustes(" imap.local ", 0, " smtp.local ", -1,
                true, " caixa@local ", " INBOX ", " ");
        EmailBridge.Configuracao config = prefs.configuracao();
        assertEquals("imap.local", config.hostDaCaixa);
        assertEquals(993, config.portaDaCaixa);
        assertEquals("smtp.local", config.hostDaSaida);
        assertEquals(465, config.portaDaSaida);
        assertTrue(config.starttls);
        assertEquals("caixa@local", config.usuario);
        assertEquals("INBOX", config.caixa);
        assertEquals("caixa@local", config.remetente);
        assertEquals("imap.local", prefs.enderecoDaCaixa());
        assertEquals("smtp.local", prefs.enderecoDaSaida());
        assertEquals("caixa@local", prefs.usuario());
        assertEquals("INBOX", prefs.caixa());
    }

    @Test
    public void portasEContaDeRemetenteInformadasSaoPreservadas() {
        prefs.salvarAjustes("imap", 1993, "smtp", 587,
                false, "usuario", null, " remetente ");
        EmailBridge.Configuracao config = prefs.configuracao();
        assertEquals(1993, config.portaDaCaixa);
        assertEquals(587, config.portaDaSaida);
        assertFalse(config.starttls);
        assertEquals("", config.caixa);
        assertEquals("remetente", config.remetente);
    }

    @Test
    public void configuracaoExigeHostsUsuarioESenhaDisponivel() {
        try (MockedStatic<EmailKeystore> cofre = mockStatic(EmailKeystore.class)) {
            cofre.when(() -> EmailKeystore.temSenhaDeApp(guarda.contexto)).thenReturn(true);
            assertFalse(prefs.estaConfigurada());
            prefs.salvarAjustes("imap", 993, null, 465, false, "usuario", null, null);
            assertFalse(prefs.estaConfigurada());
            prefs.salvarAjustes("imap", 993, "smtp", 465, false, " ", null, null);
            assertFalse(prefs.estaConfigurada());
            prefs.salvarAjustes("imap", 993, "smtp", 465, false, "usuario", null, null);
            assertTrue(prefs.estaConfigurada());
            cofre.when(() -> EmailKeystore.temSenhaDeApp(guarda.contexto)).thenReturn(false);
            assertFalse(prefs.estaConfigurada());
        }
    }

    @Test
    public void senhaAusenteFalhaEChaveDaPonteUsaOrigem() throws Exception {
        try (MockedStatic<EmailKeystore> cofre = mockStatic(EmailKeystore.class)) {
            assertThrows(IOException.class, prefs::senhaDeApp);
            cofre.when(() -> EmailKeystore.senhaDeApp(guarda.contexto)).thenReturn("senha-ficticia");
            assertEquals("senha-ficticia", prefs.senhaDeApp());
        }
        SmsPreferences sms = new SmsPreferences(guarda.contexto, CASA);
        sms.setGatewaySharedSecret("chave-da-loja");
        sms.setGatewaySecretFor("PDV", "pareamento-pdv");
        // a leitura sai por uma preferencia construida pela propria ponte, com a cifra do
        // aparelho: sem celular no meio, entra aqui a cifra da maquina.
        try (MockedStatic<CifraDoKeystore> cifra = mockStatic(CifraDoKeystore.class)) {
            cifra.when(() -> CifraDoKeystore.doAparelho()).thenReturn(CASA);
            assertEquals("pareamento-pdv", prefs.chaveDaPonte("PDV"));
            assertEquals("chave-da-loja", prefs.chaveDaPonte("HUB"));
        }
    }

    @Test
    public void servidoresEmBrancoSeguemOChuteSeguroDoEndereco() {
        prefs.salvarAjustes(null, 0, "  ", -1, false, " loja@GMAIL.com ", null, null);
        EmailBridge.Configuracao config = prefs.configuracao();
        assertEquals("imap.gmail.com", config.hostDaCaixa);
        assertEquals("smtp.gmail.com", config.hostDaSaida);
        assertEquals("porta em branco volta ao par da casa", 993, config.portaDaCaixa);
        assertEquals(465, config.portaDaSaida);
        assertEquals("o endereco guardado e o digitado, sem trocar caixa",
                "loja@GMAIL.com", config.usuario);

        prefs.salvarAjustes("", 993, null, 465, false, "loja@loja.com.br", null, null);
        config = prefs.configuracao();
        assertEquals("dominio proprio cai no padrao imap./smtp.", "imap.loja.com.br", config.hostDaCaixa);
        assertEquals("smtp.loja.com.br", config.hostDaSaida);
    }

    @Test
    public void enderecoSemChuteNaoInventaServidorENaoCompletaAConfiguracao() {
        try (MockedStatic<EmailKeystore> cofre = mockStatic(EmailKeystore.class)) {
            cofre.when(() -> EmailKeystore.temSenhaDeApp(guarda.contexto)).thenReturn(true);
            prefs.salvarAjustes(" ", 0, "", 0, false, "loja@semdominio", null, null);
            EmailBridge.Configuracao config = prefs.configuracao();
            assertEquals("", config.hostDaCaixa);
            assertEquals("", config.hostDaSaida);
            assertFalse("sem servidor que se chuta a configuracao fica incompleta",
                    prefs.estaConfigurada());
        }
    }
}
