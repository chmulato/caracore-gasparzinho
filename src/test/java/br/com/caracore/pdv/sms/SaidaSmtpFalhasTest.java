// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * As quedas da saida SMTP: a etapa e que diz ao computador se ele pode tentar de novo.
 * Caiu antes de empurrar o corpo, e recusa; caiu com o corpo la dentro, e duvida e nao
 * se reenvia. Se este mapa errar, a loja recebe dois recados do mesmo numero ou fica sem
 * nenhum, por isso cada conversa falsa cai num ponto diferente da fila.
 */
public class SaidaSmtpFalhasTest {

    private static final Bancada.B64DaMaquina B64 = new Bancada.B64DaMaquina();

    /** Um trecho da conversa que pode cair. */
    interface Passo {
        void executa() throws Exception;
    }

    /** Executa esperando uma Queda da etapa dita e devolve a queda. */
    private static SmtpClient.Queda caiEm(Passo comSaida, String etapaEsperada) {
        try {
            comSaida.executa();
        } catch (SmtpClient.Queda recusou) {
            assertEquals("a etapa errada diria se pode reenviar: " + recusou.getMessage(),
                    etapaEsperada, recusou.etapa());
            return recusou;
        } catch (Exception outra) {
            Throwable caiu = outra;
            while (caiu != null && !(caiu instanceof SmtpClient.Queda)) {
                caiu = caiu.getCause();
            }
            if (caiu != null) {
                SmtpClient.Queda recusou = (SmtpClient.Queda) caiu;
                assertEquals("a etapa errada diria se pode reenviar: " + recusou.getMessage(),
                        etapaEsperada, recusou.etapa());
                return recusou;
            }
            throw new AssertionError("nao foi a Queda esperada: " + outra, outra);
        }
        fail("era para ter caido");
        return null;
    }

    @Test
    public void semServidorONaoAbreEAEtapaDizConexao() {
        SmtpClient saida = new SmtpClient(B64);
        try {
            saida.conectar((host, porta) -> {
                throw new IOException("conn refused");
            }, "smtp.local", 465, false, "celular.loja");
            fail("era para ter caido");
        } catch (IOException caiu) {
            assertTrue(caiu instanceof SmtpClient.Queda);
            assertEquals(SmtpClient.ETAPA_CONEXAO, ((SmtpClient.Queda) caiu).etapa());
            assertEquals("nao deu para falar com o servidor de saida: conn refused", caiu.getMessage());
        }
    }

    @Test
    public void quedaSemMotivoNaoEscreveNull() {
        SmtpClient saida = new SmtpClient(B64);
        try {
            saida.conectar((host, porta) -> {
                throw new IOException();
            }, "smtp.local", 465, false, "celular.loja");
            fail("era para ter caido");
        } catch (IOException caiu) {
            assertEquals("nao deu para falar com o servidor de saida: IOException", caiu.getMessage());
        }
    }

    @Test
    public void respostaSemCodigoInterrompeAConversa() throws Exception {
        final Bancada.Servidor banca = new Bancada.Servidor(cliente -> {
            OutputStream saida = cliente.getOutputStream();
            saida.write("NAO SOU SMTP\r\n".getBytes(StandardCharsets.US_ASCII));
            saida.flush();
        });
        final SmtpClient saida = new SmtpClient(B64);
        try {
            SmtpClient.Queda caiu = caiEm(
                    () -> saida.conectar(banca, "smtp.local", 587, false, "celular.loja"),
                    SmtpClient.ETAPA_CONEXAO);
            assertTrue("diz o que o servidor falou: " + caiu.getMessage(),
                    caiu.getMessage().startsWith("resposta inesperada do servidor de saida: "));
        } finally {
            saida.sair();
            banca.esperarConversas(1);
        }
    }

    @Test
    public void servidorQueFechaSemFalarNaoDeixaPassar() throws Exception {
        final Bancada.Servidor banca = new Bancada.Servidor(cliente -> cliente.close());
        final SmtpClient saida = new SmtpClient(B64);
        try {
            SmtpClient.Queda caiu = caiEm(
                    () -> saida.conectar(banca, "smtp.local", 587, false, "celular.loja"),
                    SmtpClient.ETAPA_CONEXAO);
            assertTrue("o resumo do que ele chegou a dizer aparece: " + caiu.getMessage(),
                    caiu.getMessage().startsWith("o servidor de saida fechou a conversa: "));
        } finally {
            saida.sair();
            banca.esperarConversas(1);
        }
    }

    @Test
    public void cairDepoisDoCorpoEFDuvidaENaoRecusa() throws Exception {
        final Bancada.Servidor banca = new Bancada.Servidor(cliente -> {
            OutputStream saida = cliente.getOutputStream();
            InputStream entrada = cliente.getInputStream();
            Bancada.escrever(saida, "220 fake ESMTP\r\n");
            int faltaNoLogin = 0;
            String linha;
            while ((linha = Bancada.leLinha(entrada)) != null) {
                if (linha.startsWith("EHLO")) {
                    Bancada.escrever(saida, "250 fake\r\n");
                } else if (linha.startsWith("AUTH LOGIN")) {
                    Bancada.escrever(saida, "334 U2Vy\r\n");
                    faltaNoLogin = 2;
                } else if (linha.startsWith("MAIL FROM") || linha.startsWith("RCPT TO")) {
                    Bancada.escrever(saida, "250 2.1.0 Ok\r\n");
                } else if (linha.startsWith("DATA")) {
                    Bancada.escrever(saida, "354 Manda ai\r\n");
                    cliente.close();
                    return;
                } else if (faltaNoLogin > 0) {
                    faltaNoLogin--;
                    Bancada.escrever(saida, faltaNoLogin == 1 ? "334 U2VuaGE=\r\n" : "235 2.7.0 Aceito\r\n");
                }
            }
        });
        SmtpClient.Queda caiu = caiEm(() -> {
            SmtpClient saida = new SmtpClient(B64);
            try {
                saida.conectar(banca, "smtp.local", 587, false, "celular.loja");
                saida.entrar("loja@pdv.local", "senha de app");
                saida.entregar("loja@pdv.local", "gaspar@pdv.local", "aG9z\r\n");
            } finally {
                saida.sair();
            }
        }, SmtpClient.ETAPA_ENTREGA);
        banca.esperarConversas(1);
        String frase = caiu.getMessage();
        assertTrue("o corpo saiu, entao a frase e de duvida: " + frase,
                frase.startsWith("a entrega do pedido nao deu para confirmar: ")
                        || frase.startsWith("o servidor de saida fechou a conversa"));
        assertFalse("duvida nunca vira recusa: " + frase, frase.contains("recusou"));
    }

    @Test
    public void canalFechadoAntesDoComandoEFRecusaEOMandoPerdido() throws Exception {
        Bancada.SaidaFalsa banca = new Bancada.SaidaFalsa().atender();
        final SmtpClient saida = new SmtpClient(B64);
        saida.conectar(banca.fabrica(), "smtp.local", 587, false, "celular.loja");
        saida.entrar("loja@pdv.local", "senha de app");
        // a conversa cai entre o login e o primeiro comando: nada entrou no servidor
        saida.sair();
        try {
            caiEm(() -> saida.entregar("loja@pdv.local", "gaspar@pdv.local", "aG9z\r\n"),
                    SmtpClient.ETAPA_RECUSA);
        } finally {
            banca.esperar(1);
        }
    }

    @Test
    public void sairSemNuncaTerConectadoNaoDaErro() throws IOException {
        new SmtpClient(B64).sair();
    }

    @Test
    public void pontoNoInicioDaLinhaDeixaDeSerFimDeCorpo() throws Exception {
        Bancada.SaidaFalsa banca = new Bancada.SaidaFalsa().atender();
        SmtpClient saida = new SmtpClient(B64);
        try {
            saida.conectar(banca.fabrica(), "smtp.local", 587, false, "celular.loja");
            saida.entrar("loja@pdv.local", "senha de app");
            saida.entregar("loja@pdv.local", "gaspar@pdv.local", "primeira\r\n.ponto\r\nfim\r\n");
        } finally {
            saida.sair();
            banca.esperar(1);
        }
        String corpo = banca.ultimoCorpo();
        assertTrue("o ponto da primeira coluna e dobrado: " + corpo, corpo.contains("\n..ponto\n"));
        assertTrue(corpo, corpo.contains("primeira"));
    }

    @Test
    public void starttlsQueNaoSobeEFQuedaDeConexao() throws Exception {
        // um servidor que diz sim ao STARTTLS e continua em claro: a senha nao pode sair dele
        final List<String> falas = Collections.synchronizedList(new ArrayList<String>());
        final Bancada.Servidor banca = new Bancada.Servidor(cliente -> {
            OutputStream saida = cliente.getOutputStream();
            InputStream entrada = cliente.getInputStream();
            Bancada.escrever(saida, "220 fake ESMTP\r\n");
            String linha;
            while ((linha = Bancada.leLinha(entrada)) != null) {
                falas.add(linha);
                if (linha.startsWith("EHLO")) {
                    Bancada.escrever(saida, "250 fake\r\n");
                } else if (linha.startsWith("STARTTLS")) {
                    Bancada.escrever(saida, "220 2.0.0 Manda o TLS\r\n");
                    Bancada.escrever(saida, "isso nao e tls nenhum\r\n");
                    return;
                }
            }
        });
        final SmtpClient saida = new SmtpClient(B64);
        try {
            SmtpClient.Queda caiu = caiEm(
                    () -> saida.conectar(banca, "smtp.local", 587, true, "celular.loja"),
                    SmtpClient.ETAPA_CONEXAO);
            assertTrue("nenhuma credencial saiu com o TLS caido: " + falas,
                    !falas.toString().contains("AUTH LOGIN"));
        } finally {
            saida.sair();
            banca.esperarConversas(1);
        }
    }
    @Test
    public void servidorQueRecusaOLoginParaNaCredencial() throws Exception {
        final Bancada.Servidor banca = new Bancada.Servidor(cliente -> {
            OutputStream saida = cliente.getOutputStream();
            InputStream entrada = cliente.getInputStream();
            Bancada.escrever(saida, "220 fake ESMTP\r\n");
            String linha;
            while ((linha = Bancada.leLinha(entrada)) != null) {
                if (linha.startsWith("EHLO")) {
                    Bancada.escrever(saida, "250 fake\r\n");
                } else if (linha.startsWith("AUTH LOGIN")) {
                    Bancada.escrever(saida, "504 5.7.0 Nao tem esse jeito aqui\r\n");
                    return;
                }
            }
        });
        final SmtpClient saida = new SmtpClient(B64);
        try {
            saida.conectar(banca, "smtp.local", 587, false, "celular.loja");
            SmtpClient.Queda caiu = caiEm(() -> saida.entrar("loja@pdv.local", "senha de app"),
                    SmtpClient.ETAPA_LOGIN);
            assertTrue("aparece o codigo do servidor: " + caiu.getMessage(),
                    caiu.getMessage().startsWith("o servidor de saida respondeu 504: "));
        } finally {
            saida.sair();
            banca.esperarConversas(1);
        }
    }

    @Test
    public void destinatarioRecusadoEFRecusaComOCodigoDoServidor() throws Exception {
        Bancada.SaidaFalsa banca = new Bancada.SaidaFalsa().atender();
        banca.respostaDoDestinatario = "550 5.1.1 No such user";
        SmtpClient saida = new SmtpClient(B64);
        try {
            saida.conectar(banca.fabrica(), "smtp.local", 587, false, "celular.loja");
            saida.entrar("loja@pdv.local", "senha de app");
            SmtpClient.Queda caiu = caiEm(
                    () -> saida.entregar("loja@pdv.local", "gaspar@pdv.local", "aG9z\r\n"),
                    SmtpClient.ETAPA_RECUSA);
            assertTrue("o motivo do servidor vai junto: " + caiu.getMessage(),
                    caiu.getMessage().contains("No such user"));
        } finally {
            saida.sair();
            banca.esperar(1);
        }
    }

    @Test
    public void recadoMontadoCabeNumaLinhaPorCampo() {
        String recado = SmtpClient.montar("a@b.c", "c@d.e", "Gaspar", "id-1", "{\"a\":1}");
        assertTrue(recado, recado.contains("From: a@b.c\r\n"));
        assertTrue(recado, recado.contains("Message-ID: <id-1>\r\n"));
        assertTrue(recado, recado.endsWith("\r\n\r\n{\"a\":1}\r\n"));
    }
}
