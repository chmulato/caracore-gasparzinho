// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import java.util.ArrayList;
import java.util.List;

/**
 * O que a ponte aprendeu entre uma volta e outra, guardado em texto sobre
 * {@link ChaveValor}. Guarda o cursor da caixa, o UID que espera pareamento, se a
 * recuperacao inicial terminou e quais recados ja abriram.
 *
 * Os tetos e a ordem de descarte sao os mesmos do Gaspar no computador
 * (gaspar/messaging/transports/smtp_email.py): os mais velhos saem primeiro. Uma
 * linha que nao abre nao derruba a volta: o resto segue, e a linha ruim sai na
 * proxima escrita.
 *
 * A guarda e escrita por mais de uma mao no celular, entao cada leitura e cada
 * mudanca voltam na guarda antes de mexer: sem isto uma mao reescreveria o estado
 * da outra do jeito que o viu.
 */
public final class EmailMemoria implements EmailBridge.Memoria {

    /** Carimbos de recado ja aberto: os mais velhos caem depois deste tanto. */
    static final int LIMITE_CARIMBOS = EmailBridge.LIMITE_RELEITURA_UIDS;
    private static final String CHAVE_UID = "gaspar.email.uid";
    private static final String CHAVE_UID_PENDENTE = "gaspar.email.uid_pendente";
    private static final String CHAVE_RECUPERACAO = "gaspar.email.recuperacao_concluida";
    private static final String CHAVE_CARIMBOS = "gaspar.email.carimbos";

    private final ChaveValor store;
    private final CarimboDeFormato.Cifra cifra;
    private final List<String> carimbos = new ArrayList<>();
    private int uidLido;
    private int uidPendente;
    private boolean recuperacaoConcluida;

    /**
     * @param store a guarda de texto das preferencias da ponte
     * @param cifra a cifra do numero de telefone: em producao a do Keystore, no teste a da maquina
     */
    public EmailMemoria(ChaveValor store, CarimboDeFormato.Cifra cifra) {
        this.store = store;
        this.cifra = cifra;
        recarregar();
    }

    // ------------------------------------------------------------------ caixa

    @Override
    public int ultimoUid() {
        recarregar();
        return uidLido;
    }

    @Override
    public void marcarUid(int uid) {
        recarregar();
        if (uid > uidLido) {
            uidLido = uid;
            store.gravarTexto(CHAVE_UID, String.valueOf(uid));
        }
    }

    @Override
    public int uidPendente() {
        recarregar();
        return uidPendente;
    }

    @Override
    public void marcarUidPendente(int uid) {
        recarregar();
        if (uid > 0 && (uidPendente == 0 || uid < uidPendente)) {
            uidPendente = uid;
            store.gravarTexto(CHAVE_UID_PENDENTE, String.valueOf(uid));
        }
    }

    @Override
    public void limparUidPendente() {
        recarregar();
        if (uidPendente > 0) {
            uidPendente = 0;
            store.gravarTexto(CHAVE_UID_PENDENTE, null);
        }
    }

    @Override
    public boolean precisaRecuperarHistorico() {
        recarregar();
        return !recuperacaoConcluida;
    }

    @Override
    public void marcarRecuperacaoConcluida() {
        recarregar();
        if (!recuperacaoConcluida) {
            recuperacaoConcluida = true;
            store.gravarTexto(CHAVE_RECUPERACAO, "1");
        }
    }

    @Override
    public boolean jaLido(String mensagemId) {
        recarregar();
        return mensagemId != null && carimbos.contains(GuardaDeLinhas.limpar(mensagemId));
    }

    @Override
    public void marcarLido(String mensagemId) {
        recarregar();
        String carimbo = GuardaDeLinhas.limpar(mensagemId);
        if (carimbo.isEmpty() || carimbos.contains(carimbo)) {
            return;
        }
        carimbos.add(carimbo);
        GuardaDeLinhas.aparar(carimbos, LIMITE_CARIMBOS);
        store.gravarTexto(CHAVE_CARIMBOS, GuardaDeLinhas.escrever(carimbos));
    }

    // ------------------------------------------------------------------ painel

    /** Quantos carimbos a ponte lembra. */
    public int carimbosGuardados() {
        recarregar();
        return carimbos.size();
    }

    // ------------------------------------------------------------------ miudezas

    private void recarregar() {
        uidLido = inteiro(store.texto(CHAVE_UID));
        uidPendente = inteiro(store.texto(CHAVE_UID_PENDENTE));
        recuperacaoConcluida = "1".equals(store.texto(CHAVE_RECUPERACAO));
        carimbos.clear();
        carimbos.addAll(GuardaDeLinhas.ler(store.texto(CHAVE_CARIMBOS)));
        GuardaDeLinhas.aparar(carimbos, LIMITE_CARIMBOS);
    }

    private static int inteiro(String texto) {
        try {
            return Math.max(0, Integer.parseInt(texto.trim()));
        } catch (RuntimeException invalido) {
            return 0;
        }
    }
}
