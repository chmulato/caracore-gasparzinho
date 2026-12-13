// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * A conversa da ponte de e-mail, do mesmo jeito que o Gaspar no computador a conversa.
 *
 * Cada volta le a caixa depois do ultimo UID, segura o primeiro recado sem
 * pareamento para tentar de novo e entrega o pedido ao radio. Na primeira volta
 * apos uma instalacao, tambem confere os UIDs recentes que podem ter passado sem
 * chave. O celular e receptor: nenhuma resposta sai pela saida SMTP; o que ele
 * sabe do pedido fica na trilha local.
 *
 * Nada aqui toca em API do Android. As pecas de fora (soquetes, segredos por fala,
 * memoria e despacho) entram por interfaces, para dar para conferir a conversa inteira
 * com servidores falsos na maquina de testes.
 */
public final class EmailBridge {

    /** A volta de compatibilidade cabe na guarda de carimbos usada para idempotencia. */
    static final int LIMITE_RELEITURA_UIDS = 400;

    /** Onde fica cada servidor e quem assina os recados. Nenhum segredo aqui. */
    public static final class Configuracao {
        public String hostDaCaixa = "";
        public int portaDaCaixa = 993;
        public String hostDaSaida = "";
        public int portaDaSaida = 465;
        /** true = porta 587 com STARTTLS; false = porta 465 ja cifrada. */
        public boolean starttls = false;
        public String usuario = "";
        /** Vazio significa a caixa de entrada. */
        public String caixa = "";
        public String remetente = "";
        public String dominioDoCarimbo = EmailEnvelope.DOMINIO_MESSAGE_ID;
        public String nomeDoAparelho = "celular";
        public int tempoLimiteMs = 30000;
    }

    /** Como abrir o soquete de cada lado. Em producao e TLS; no teste e o servidor local. */
    public interface Fabricas {
        ImapClient.Fabrica caixa();

        SmtpClient.Fabrica saida();
    }

    /** Os segredos da ponte. A senha de app vem do Keystore; a chave, do pareamento de cada origem. */
    public interface Credenciais {
        String senhaDeApp() throws IOException;

        /** A chave em base64 do pareamento daquela origem, ou null quando aquela origem nao foi pareada. */
        String chaveDaPonte(String origem);
    }

    /**
     * Entrega o pedido que abriu. Repetido e recusa de gate ficam na conta de quem
     * atendeu; o que entrou na trilha do aparelho conta como recado consumido.
     */
    public interface Despacho {
        boolean executar(String origem, String referencia, String para, String texto, String destino);
    }

    /** O que a ponte aprendeu entre uma volta e outra. */
    public interface Memoria {
        int ultimoUid();

        void marcarUid(int uid);

        int uidPendente();

        void marcarUidPendente(int uid);

        void limparUidPendente();

        boolean precisaRecuperarHistorico();

        void marcarRecuperacaoConcluida();

        boolean jaLido(String mensagemId);

        void marcarLido(String mensagemId);
    }

    private final Fabricas fabricas;
    private final Configuracao ajustes;
    private final Credenciais credenciais;
    private final B64 base64;
    private final Despacho despacho;
    private final Memoria memoria;

    /** Recados com a nossa marca que nao abriram: alguem escrevendo no nosso formato sem a nossa chave. */
    private int corposSemAbertura;
    private int recadosDaPonte;
    private int origensSemPareamento;
    private String ultimoErro = "";

    public EmailBridge(Fabricas fabricas, Configuracao ajustes, Credenciais credenciais,
                       B64 base64, Despacho despacho, Memoria memoria) {
        this.fabricas = fabricas;
        this.ajustes = ajustes;
        this.credenciais = credenciais;
        this.base64 = base64;
        this.despacho = despacho;
        this.memoria = memoria;
    }

    public int corposSemAbertura() {
        return corposSemAbertura;
    }

    public int recadosDaPonte() {
        return recadosDaPonte;
    }

    public int origensSemPareamento() {
        return origensSemPareamento;
    }

    public String ultimoErro() {
        return ultimoErro;
    }

    /** Uma volta completa: ler a caixa. Devolve quantos pedidos entraram. */
    public int umaVolta() throws IOException {
        return lerCaixa();
    }

    /** Le a caixa, recupera UIDs recentes e segura o que espera pareamento. */
    public int lerCaixa() throws IOException {
        int tratados = 0;
        int cursor = memoria.ultimoUid();
        boolean recuperarHistorico = memoria.precisaRecuperarHistorico();
        int pendente = memoria.uidPendente();
        int desde = recuperarHistorico
                ? Math.max(1, cursor - LIMITE_RELEITURA_UIDS + 1)
                : cursor + 1;
        if (pendente > 0) {
            desde = Math.min(desde, pendente);
        }
        ImapClient caixa = new ImapClient(fabricas.caixa(), ajustes.hostDaCaixa,
                ajustes.portaDaCaixa, ajustes.tempoLimiteMs);
        try {
            caixa.login(ajustes.usuario, credenciais.senhaDeApp());
            caixa.selecionar(ajustes.caixa);
            List<Integer> uids = caixa.buscarUid(desde);
            Collections.sort(uids);
            if (pendente > 0 && !uids.contains(pendente)) {
                memoria.limparUidPendente();
            }
            for (Integer uid : uids) {
                if (uid == null || uid <= 0) {
                    continue;
                }
                byte[] bruto = caixa.corpoDoUid(uid);
                ResultadoRecado resultado = tratar(bruto);
                if (resultado == ResultadoRecado.SEM_PAREAMENTO) {
                    memoria.marcarUidPendente(uid);
                    break;
                }
                if (uid == memoria.uidPendente()) {
                    memoria.limparUidPendente();
                }
                if (uid > memoria.ultimoUid()) {
                    memoria.marcarUid(uid);
                }
                if (resultado == ResultadoRecado.CONSUMIDO) {
                    tratados++;
                }
            }
            if (recuperarHistorico) {
                memoria.marcarRecuperacaoConcluida();
            }
            ultimoErro = "";
        } catch (IOException caiu) {
            ultimoErro = resumo(caiu);
            throw caiu;
        } finally {
            caixa.sair();
        }
        return tratados;
    }

    // ------------------------------------------------------------------ leitura

    /** Diz se o recado foi entregue, ignorado com seguranca ou espera uma chave de pareamento. */
    private ResultadoRecado tratar(byte[] bruto) {
        EmailRecado recado = EmailRecado.ler(bruto);
        String assunto = recado.assunto();
        if (!EmailEnvelope.ehDaPonte(assunto)) {
            return ResultadoRecado.IGNORADO;
        }
        recadosDaPonte++;
        if (memoria.jaLido(recado.mensagemId())) {
            return ResultadoRecado.IGNORADO;
        }
        String origem = EmailEnvelope.origemNoAssunto(assunto);
        GatewayCrypto cifra = cifrarDe(origem);
        if (cifra == null) {
            origensSemPareamento++;
            return ResultadoRecado.SEM_PAREAMENTO;
        }
        JSONObject corpo;
        try {
            corpo = EmailEnvelope.abrir(cifra, base64.decodificar(EmailEnvelope.corpoLimpo(recado.corpo())));
        } catch (EmailEnvelope.Recusa | RuntimeException recusou) {
            // a marca e nossa e o conteudo nao abriu: alguem escrevendo no nosso formato
            corposSemAbertura++;
            return ResultadoRecado.IGNORADO;
        }
        memoria.marcarLido(recado.mensagemId());
        if (!EmailEnvelope.TIPO_PEDIDO.equals(EmailEnvelope.texto(corpo, "tipo"))) {
            return ResultadoRecado.IGNORADO;
        }
        String referencia = EmailEnvelope.texto(corpo, "referencia");
        if (referencia.isEmpty()) {
            return ResultadoRecado.IGNORADO;
        }
        // a origem do envelope tem de bater com a do assunto: senao um pedido do Hub entraria pela fila do PDV
        String origemDoEnvelope = EmailEnvelope.texto(corpo, "origem");
        if (!origemDoEnvelope.isEmpty() && !origemDoEnvelope.equals(origem)) {
            origensSemPareamento++;
            return ResultadoRecado.IGNORADO;
        }
        String para = EmailEnvelope.texto(corpo, "para");
        boolean consumido = despacho.executar(origem, referencia, para, EmailEnvelope.texto(corpo, "texto"),
                recado.enderecoDe());
        return consumido ? ResultadoRecado.CONSUMIDO : ResultadoRecado.IGNORADO;
    }

    private enum ResultadoRecado {
        CONSUMIDO,
        IGNORADO,
        SEM_PAREAMENTO
    }

    /** A chave do pareamento, aberta pelo mesmo base64 do resto da ponte; o que nao decodifica nao esta pareado. */
    private GatewayCrypto cifrarDe(String origem) {
        String chave = credenciais.chaveDaPonte(origem);
        if (chave == null) {
            return null;
        }
        try {
            return new GatewayCrypto(base64.decodificar(chave.trim()));
        } catch (RuntimeException invalida) {
            return null;
        }
    }

    /** Resumo sem quebra que caiba no log: o conteudo do recado nunca aparece aqui. */
    private static String resumo(String texto) {
        if (texto == null || texto.isEmpty()) {
            return "sem motivo";
        }
        String limpa = texto.replace('\r', ' ').replace('\n', ' ');
        return limpa.length() <= 160 ? limpa : limpa.substring(0, 160);
    }

    private static String resumo(Throwable causa) {
        String motivo = causa == null ? null : causa.getMessage();
        return resumo(motivo == null || motivo.isEmpty()
                ? (causa == null ? "sem motivo" : causa.getClass().getSimpleName()) : motivo);
    }
}
