// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A ponte de e-mail do celular, conferida de ponta a ponta sem servidor nenhum:
 * o Gaspar escreve o pedido cifrado numa caixa falsa e o celular le e entrega ao
 * radio. O que se confere aqui e a fisionomia da conversa inteira, inclusive o que
 * nao pode acontecer: reler o mesmo recado, abrir o que nao tem a nossa chave e
 * escrever qualquer coisa na saida -- o receptor nao devolve aviso por e-mail nenhum.
 */
public class EmailBridgeTest {
    /** A cifra da maquina, no mesmo formato da do Keystore do celular. */
    private static final CifraDaBanca CIFRA = new CifraDaBanca("chave-do-aparelho");

    /** As mesmas chaves de teste dos vetores da cifra: nada aqui e segredo de producao. */
    private static final String CHAVE_PDV = "csQIe53lPqgTl+lCJvdRNPUUlSPRQR6Vi5a/w6EjR0w=";
    private static final String CHAVE_HUB = "l9ByRVNsUTEjYFvTzS0PlmdWV84CSB8kcWqeXyy6U0yXN2mwy2Yb7Y74V9Mui26m";
    private static final String CAIXA_DO_GASPAR = "gaspar@pdv.local";
    private static final String CELULAR_DA_LOJA = "celular@loja.local";
    private static final String NUMERO = "+5541999998888";
    private static final String TEXTO = "sua conta esta vencida";

    private final Bancada.B64DaMaquina base64 = new Bancada.B64DaMaquina();

    // ------------------------------------------------------------------ bancada

    private static final class MemoriaFalsa implements EmailBridge.Memoria {
        int ultimoUid;
        int uidPendente;
        boolean recuperacaoConcluida;
        final List<String> lidos = new ArrayList<>();

        @Override
        public int ultimoUid() {
            return ultimoUid;
        }

        @Override
        public void marcarUid(int uid) {
            ultimoUid = uid;
        }

        @Override
        public int uidPendente() {
            return uidPendente;
        }

        @Override
        public void marcarUidPendente(int uid) {
            if (uidPendente == 0 || uid < uidPendente) {
                uidPendente = uid;
            }
        }

        @Override
        public void limparUidPendente() {
            uidPendente = 0;
        }

        @Override
        public boolean precisaRecuperarHistorico() {
            return !recuperacaoConcluida;
        }

        @Override
        public void marcarRecuperacaoConcluida() {
            recuperacaoConcluida = true;
        }

        @Override
        public boolean jaLido(String mensagemId) {
            return lidos.contains(mensagemId);
        }

        @Override
        public void marcarLido(String mensagemId) {
            lidos.add(mensagemId);
        }
    }

    private static final class DespachoFalso implements EmailBridge.Despacho {
        final List<String> chamadas = new ArrayList<>();
        boolean aceita = true;

        @Override
        public boolean executar(String origem, String referencia, String para, String texto, String destino) {
            chamadas.add(origem + "|" + referencia + "|" + para + "|" + texto);
            return aceita;
        }
    }

    private static final class CredenciaisFalsas implements EmailBridge.Credenciais {
        final Map<String, String> chaves = new HashMap<>();
        String senha = "senha de app";

        @Override
        public String senhaDeApp() {
            return senha;
        }

        @Override
        public String chaveDaPonte(String origem) {
            return chaves.get(origem);
        }
    }

    private EmailBridge ponte(Bancada.CaixaFalsa caixa, Bancada.SaidaFalsa saida,
                              EmailBridge.Memoria memoria, EmailBridge.Despacho despacho,
                              EmailBridge.Credenciais credenciais) {
        EmailBridge.Configuracao ajustes = new EmailBridge.Configuracao();
        ajustes.hostDaCaixa = "imap.local";
        ajustes.portaDaCaixa = 993;
        ajustes.hostDaSaida = "smtp.local";
        ajustes.portaDaSaida = 465;
        ajustes.usuario = CELULAR_DA_LOJA;
        ajustes.remetente = CELULAR_DA_LOJA;
        ajustes.nomeDoAparelho = "SM-G991B";
        ajustes.tempoLimiteMs = Bancada.TEMPO_MS;
        EmailBridge.Fabricas fabricas = new EmailBridge.Fabricas() {
            @Override
            public ImapClient.Fabrica caixa() {
                return caixa.fabrica();
            }

            @Override
            public SmtpClient.Fabrica saida() {
                return saida.fabrica();
            }
        };
        return new EmailBridge(fabricas, ajustes, credenciais, base64, despacho, memoria);
    }

    /** O pedido cifrado que o Gaspar escreve na caixa, do jeito que ele escreve de verdade. */
    private byte[] pedidoDaPonte(String origemDoAssunto, String origemNoEnvelope,
                                 String referencia, String chave) throws Exception {
        JSONObject corpo = new JSONObject();
        corpo.put("v", EmailEnvelope.VERSAO);
        corpo.put("tipo", EmailEnvelope.TIPO_PEDIDO);
        corpo.put("referencia", referencia);
        corpo.put("origem", origemNoEnvelope);
        corpo.put("id_externo", "nota-17");
        corpo.put("para", NUMERO);
        corpo.put("texto", TEXTO);
        corpo.put("quando", 1760000000.0);
        byte[] selado = new GatewayCrypto(base64.decodificar(chave))
                .encrypt(corpo.toString().getBytes(StandardCharsets.UTF_8));
        return Bancada.recado(CAIXA_DO_GASPAR, "GASPAR " + origemDoAssunto + " " + referencia,
                referencia + "@" + EmailEnvelope.DOMINIO_MESSAGE_ID, base64.codificar(selado));
    }

    private static CredenciaisFalsas soPdv() {
        CredenciaisFalsas credenciais = new CredenciaisFalsas();
        credenciais.chaves.put("PDV", CHAVE_PDV);
        return credenciais;
    }

    // ------------------------------------------------------------------- testes

    @Test
    public void leOPedidoDaCaixaSemEscreverNaSaida() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("PDV", "PDV", "pdv-0001", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();

        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());
        assertEquals(1, ponte.umaVolta());

        assertEquals("o radio recebeu o pedido errado",
                java.util.Collections.singletonList("PDV|pdv-0001|" + NUMERO + "|" + TEXTO), despacho.chamadas);
        assertEquals(4, memoria.ultimoUid);
        assertTrue(memoria.lidos.toString(), memoria.lidos.contains("<pdv-0001@gaspar.local>"));
        assertEquals("", ponte.ultimoErro());

        caixa.esperar(1);
        assertTrue("o celular receptor nao fala com a saida SMTP", saida.falas.isEmpty());
    }

    @Test
    public void aSegundaVoltaProcuraDepoisDoUltimoUidLido() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("PDV", "PDV", "pdv-0001", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals(1, ponte.umaVolta());
        assertEquals(0, ponte.umaVolta());

        assertEquals(1, despacho.chamadas.size());
        assertTrue(caixa.falas.toString(), caixa.falas.contains("a3 UID SEARCH UID 1:*"));
        assertTrue(caixa.falas.toString(), caixa.falas.contains("a3 UID SEARCH UID 5:*"));
        caixa.esperar(2);
    }

    @Test
    public void origemSemPareamentoNaoChegaAoRadio() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(7, pedidoDaPonte("HUB", "HUB", "hub-0001", CHAVE_HUB))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();

        assertEquals(0, ponte(caixa, saida, memoria, despacho, soPdv()).lerCaixa());

        assertTrue("o Hub nao esta pareado neste celular", despacho.chamadas.isEmpty());
        assertEquals("o UID sem pareamento fica para depois", 0, memoria.ultimoUid);
        assertEquals(7, memoria.uidPendente);
        caixa.esperar(1);
    }

    @Test
    public void aChaveUnicaDaLojaAtendeQualquerFala() throws Exception {
        // o QR grava uma chave so para a loja inteira: o mesmo segredo atende o PDV
        // e o Hub, e a fala declarada e so o rotulo da fila
        CredenciaisFalsas credenciais = new CredenciaisFalsas();
        credenciais.chaves.put("PDV", CHAVE_PDV);
        credenciais.chaves.put("HUB", CHAVE_PDV);
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("HUB", "HUB", "hub-0001", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();

        assertEquals(1, ponte(caixa, saida, memoria, despacho, credenciais).lerCaixa());

        assertEquals(java.util.Collections.singletonList(
                "HUB|hub-0001|" + NUMERO + "|" + TEXTO), despacho.chamadas);
        assertEquals(4, memoria.ultimoUid);
        caixa.esperar(1);
    }

    @Test
    public void parearDepoisRecuperaEmailCujoUidJaTinhaAvancado() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(7, pedidoDaPonte("HUB", "HUB", "hub-0001", CHAVE_HUB))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        memoria.ultimoUid = 7;
        DespachoFalso despacho = new DespachoFalso();
        CredenciaisFalsas credenciais = soPdv();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, credenciais);

        assertEquals(0, ponte.lerCaixa());
        assertEquals(7, memoria.ultimoUid);
        assertEquals(7, memoria.uidPendente);
        credenciais.chaves.put("HUB", CHAVE_HUB);
        assertEquals(1, ponte.lerCaixa());
        assertEquals(java.util.Collections.singletonList(
                "HUB|hub-0001|" + NUMERO + "|" + TEXTO), despacho.chamadas);
        assertEquals(0, memoria.uidPendente);
        assertTrue(caixa.falas.contains("a3 UID SEARCH UID 1:*"));
        assertTrue(caixa.falas.contains("a3 UID SEARCH UID 7:*"));
        caixa.esperar(2);
    }

    @Test
    public void recadoInvalidoNaoImpedePedidoValidoSeguinte() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, Bancada.recado(CAIXA_DO_GASPAR, "GASPAR PDV falso",
                        "falso@gaspar.local", "corpo invalido!"))
                .adicionar(5, pedidoDaPonte("PDV", "PDV", "pdv-0005", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals(1, ponte.lerCaixa());
        assertEquals(1, ponte.corposSemAbertura());
        assertEquals(5, memoria.ultimoUid);
        assertEquals(1, despacho.chamadas.size());
        caixa.esperar(1);
    }

    @Test
    public void despachoQueRecusaNaoContaMasNaoFazReler() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("PDV", "PDV", "pdv-0004", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        despacho.aceita = false;
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals("recusado nao conta como pedido entregue", 0, ponte.lerCaixa());
        assertEquals(1, despacho.chamadas.size());
        assertEquals("o uid anda: reler a caixa nao vai destravar o portao", 4, memoria.ultimoUid);
        assertEquals("o carimbo fica, senao o mesmo recado vira pedido de novo", 0, ponte.lerCaixa());
        assertEquals(1, despacho.chamadas.size());
        caixa.esperar(2);
    }

    @Test
    public void envelopeComOrigemTrocadaNaoPassa() throws Exception {
        // escrito com a chave do PDV e anunciado como PDV, mas o envelope diz HUB
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("PDV", "HUB", "pdv-0002", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals(0, ponte.lerCaixa());

        assertTrue("a fala da fila nao pode ser inventada por quem escreve o envelope",
                despacho.chamadas.isEmpty());
        assertEquals(1, ponte.origensSemPareamento());
        caixa.esperar(1);
    }

    @Test
    public void marcaNossaQueNaoAbreContaComoFalsificacao() throws Exception {
        String corpoFalso = base64.codificar("nao somos nos".getBytes(StandardCharsets.UTF_8))
                + Bancada.repeat("AAAA", 20);
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, Bancada.recado(CAIXA_DO_GASPAR, "GASPAR PDV pdv-0003",
                        "pdv-0003@gaspar.local", corpoFalso))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals(0, ponte.lerCaixa());

        assertEquals(1, ponte.recadosDaPonte());
        assertEquals("a marca e nossa, o conteudo nao abriu: isso tem de aparecer no painel",
                1, ponte.corposSemAbertura());
        assertTrue(despacho.chamadas.isEmpty());
        assertEquals(4, memoria.ultimoUid);
        caixa.esperar(1);
    }

    @Test
    public void recadoDeForaDaPontePassaLongeDoRadio() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, Bancada.recado("promo@loja.local", "Oferta da semana",
                        "oferta-1@loja.local", "aGVsbG8="))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();
        EmailBridge ponte = ponte(caixa, saida, memoria, despacho, soPdv());

        assertEquals(0, ponte.lerCaixa());

        assertEquals(0, ponte.recadosDaPonte());
        assertEquals(0, ponte.corposSemAbertura());
        assertTrue(despacho.chamadas.isEmpty());
        caixa.esperar(1);
    }

    @Test
    public void mesmoCarimboDuasVezesSohUmPedido() throws Exception {
        byte[] pedido = pedidoDaPonte("PDV", "PDV", "pdv-0004", CHAVE_PDV);
        // a caixa devolve o mesmo recado sob dois UID diferentes: o carimbo e a prova de que ja lemos
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedido)
                .adicionar(5, pedido)
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        MemoriaFalsa memoria = new MemoriaFalsa();
        DespachoFalso despacho = new DespachoFalso();

        assertEquals(1, ponte(caixa, saida, memoria, despacho, soPdv()).lerCaixa());

        assertEquals(1, despacho.chamadas.size());
        assertEquals(5, memoria.ultimoUid);
        caixa.esperar(1);
    }

    @Test
    public void caixaPostalForaDoArNaoDerrubaServicoEhSoErroDaVolta() throws Exception {
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa().atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        EmailBridge ponte = ponte(caixa, saida, new MemoriaFalsa(), new DespachoFalso(),
                new EmailBridge.Credenciais() {
                    @Override
                    public String senhaDeApp() throws IOException {
                        throw new IOException("sem rede");
                    }

                    @Override
                    public String chaveDaPonte(String origem) {
                        return CHAVE_PDV;
                    }
                });

        try {
            ponte.lerCaixa();
            org.junit.Assert.fail("a caixa nao pode responder sem senha");
        } catch (IOException esperado) {
            assertEquals("sem rede", esperado.getMessage());
        }

        assertEquals("sem rede", ponte.ultimoErro());
        caixa.esperar(1);
    }

    @Test
    public void oReinicioDoServicoNaoReleONemEntregaDeNovo() throws Exception {
        final Map<String, String> guarda = new HashMap<>();
        ChaveValor store = new ChaveValor() {
            @Override
            public String texto(String chave) {
                return guarda.get(chave);
            }

            @Override
            public void gravarTexto(String chave, String valor) {
                if (valor == null) {
                    guarda.remove(chave);
                } else {
                    guarda.put(chave, valor);
                }
            }
        };

        // primeira volta: dois pedidos entram e saem pelo radio
        Bancada.CaixaFalsa caixa = new Bancada.CaixaFalsa()
                .adicionar(4, pedidoDaPonte("PDV", "PDV", "pdv-0001", CHAVE_PDV))
                .adicionar(5, pedidoDaPonte("PDV", "PDV", "pdv-0002", CHAVE_PDV))
                .atender();
        Bancada.SaidaFalsa saida = new Bancada.SaidaFalsa().atender();
        EmailMemoria memoria = new EmailMemoria(store, CIFRA);
        DespachoFalso despacho = new DespachoFalso();
        assertEquals(2, ponte(caixa, saida, memoria, despacho, soPdv()).umaVolta());
        caixa.esperar(1);

        // o android mata o servico e comeca tudo de novo, com a mesma guarda
        EmailMemoria depois = new EmailMemoria(store, CIFRA);
        Bancada.CaixaFalsa vazia = new Bancada.CaixaFalsa().atender();
        DespachoFalso outroDespacho = new DespachoFalso();

        assertEquals(0, ponte(vazia, new Bancada.SaidaFalsa(), depois,
                outroDespacho, soPdv()).lerCaixa());
        vazia.esperar(1);
        assertTrue("o recado ja aberto nao pode virar pedido duas vezes", outroDespacho.chamadas.isEmpty());
        assertTrue("o reinicio continua de onde parou na caixa",
                vazia.falas.contains("a3 UID SEARCH UID 6:*"));
        assertTrue("e sem saida SMTP no caminho", saida.falas.isEmpty());
    }
}
