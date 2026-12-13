// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * O caminho por onde cada pedido entrou, lembrado no proprio celular.
 *
 * A volta de comprovante saiu do app: a unica resposta ao computador e o ack do pedido
 * que ele acabou de mandar. A trilha continua aqui porque a loja precisa saber, dias
 * depois, por onde cada recado passou - e porque o numero de telefone nunca pode morar
 * em claro nesse arquivo.
 *
 * O numero entra cifrado pela chave do aparelho ({@link TelefoneGuardado}) e so esta
 * memoria o reler: nunca sai para o log nem para o computador. O identificador, a
 * origem e o canal continuam legiveis, porque nao escondem segredo nenhum.
 */
public final class TrilhaDoPedido {

    public static final String CANAL_WIFI = "wifi";
    public static final String CANAL_EMAIL = "email";

    /** Pedidos acompanhados: os mais velhos caem, como na guarda da ponte. */
    static final int LIMITE = 300;

    private static final String CHAVE = "gaspar.pedido.trilha";

    /** O que o celular lembra de um pedido que ele mesmo atendeu. */
    public static final class Registro {
        public final String jobId;
        public final String origem;
        public final String canal;
        public final String para;
        /** A caixa de quem escreveu, vazia no Wi-Fi: fica guardada, nenhuma resposta sai por ela. */
        public final String destino;

        Registro(String jobId, String origem, String canal, String para, String destino) {
            this.jobId = jobId;
            this.origem = origem;
            this.canal = canal;
            this.para = para;
            this.destino = destino;
        }

        public boolean porEmail() {
            return CANAL_EMAIL.equals(canal);
        }
    }

    private final ChaveValor store;
    private final CarimboDeFormato.Cifra cifra;
    private final List<Registro> trilhas = new ArrayList<>();

    /**
     * @param store a guarda de texto das preferencias do app
     * @param cifra a cifra do numero de telefone: em producao a do Keystore, no teste a da maquina
     */
    public TrilhaDoPedido(ChaveValor store, CarimboDeFormato.Cifra cifra) {
        this.store = store;
        this.cifra = cifra;
        recarregar();
    }

    /** Registra o caminho do pedido. Chamar de novo com o mesmo identifica atualiza. */
    public void registrar(String jobId, String origem, String canal, String para, String destino) {
        String id = GuardaDeLinhas.limpar(jobId);
        if (id.isEmpty() || canal == null) {
            return;
        }
        recarregar();
        remover(id);
        trilhas.add(new Registro(id, GuardaDeLinhas.limpar(origem), canal,
                GuardaDeLinhas.limpar(para), GuardaDeLinhas.limpar(destino)));
        GuardaDeLinhas.aparar(trilhas, LIMITE);
        guardar();
    }

    /** Null quando o pedido nao passou por aqui: vale o caminho de sempre. */
    public Registro de(String jobId) {
        recarregar();
        String id = GuardaDeLinhas.limpar(jobId);
        for (Registro registro : trilhas) {
            if (registro.jobId.equals(id)) {
                return registro;
            }
        }
        return null;
    }

    /** Quantos caminhos a barra lembra. */
    public int tamanho() {
        recarregar();
        return trilhas.size();
    }

    // ------------------------------------------------------------------ miudezas

    private void recarregar() {
        trilhas.clear();
        for (String linha : GuardaDeLinhas.ler(store.texto(CHAVE))) {
            Registro registro = paraLinha(linha);
            if (registro != null) {
                trilhas.add(registro);
            }
        }
        GuardaDeLinhas.aparar(trilhas, LIMITE);
    }

    private void guardar() {
        List<String> linhas = new ArrayList<>();
        for (Registro registro : trilhas) {
            linhas.add(linhaDe(registro));
        }
        store.gravarTexto(CHAVE, GuardaDeLinhas.escrever(linhas));
    }

    private void remover(String jobId) {
        for (int i = trilhas.size() - 1; i >= 0; i--) {
            if (trilhas.get(i).jobId.equals(jobId)) {
                trilhas.remove(i);
            }
        }
    }

    private String linhaDe(Registro r) {
        JSONObject corpo = new JSONObject();
        try {
            corpo.put("i", r.jobId);
            corpo.put("o", r.origem);
            corpo.put("c", r.canal);
            corpo.put("n", TelefoneGuardado.selar(cifra, r.para));
            corpo.put("d", r.destino);
        } catch (org.json.JSONException nuncaAcontece) {
            return "{}";
        }
        return corpo.toString();
    }

    /** Null quando a linha nao e uma trilha: fica de fora sem travar a volta. */
    private Registro paraLinha(String linha) {
        try {
            JSONObject corpo = new JSONObject(linha);
            String id = corpo.optString("i", "");
            String canal = corpo.optString("c", "");
            if (id.isEmpty() || canal.isEmpty()) {
                return null;
            }
            return new Registro(id, corpo.optString("o", ""), canal,
                    TelefoneGuardado.abrir(cifra, corpo.optString("n", "")), corpo.optString("d", ""));
        } catch (Exception naoAbriu) {
            return null;
        }
    }
}
