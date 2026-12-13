// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * As chaves de pareamento que o celular guarda, uma por fala da loja.
 *
 * Cada pedido que entra por Wi-Fi ou por e-mail foi escrito com uma das chaves.
 * Para abrir, o celular tenta as chaves que tem: a que abre e o autor. O celular
 * e receptor agnostico: nao ha regras de produto aqui, so chaves. A chave que o
 * QR do Gaspar grava cobre a loja inteira, e uma fala que trouxer chave propria
 * passa a ter a sua.
 */
public final class PareamentoPorOrigem {

    public static final String PDV = "PDV";
    public static final String HUB = "HUB";

    /** Nomes de fala com chave propria no cofre; a chave do QR vale para todas. */
    public static final String[] ORIGENS = {PDV, HUB};

    /** Onde moram as chaves: em producao as preferencias do app, no teste um mapa. */
    public interface Fonte {
        /** A chave em base64 daquela origem, ou null quando aquela loja nao esta pareada. */
        String chaveDaOrigem(String origem);
    }

    /** Uma chave e os produtos que ela pode ter escrito. */
    public static final class Par {
        private final String chave;
        private final GatewayCrypto cifra;
        private final List<String> origens = new ArrayList<>();

        private Par(String chave, GatewayCrypto cifra) {
            this.chave = chave;
            this.cifra = cifra;
        }

        /** A origem deste pareamento: a primeira que usa esta chave. */
        public String origem() {
            return origens.get(0);
        }

        /** A chave desta loja foi registrada tambem para aquela fala. */
        public boolean cobre(String origem) {
            return origens.contains(origem);
        }

        /** Null quando o blob nao foi escrito com esta chave. */
        public byte[] abrir(byte[] blob) {
            if (blob == null) {
                return null;
            }
            try {
                return cifra.decrypt(blob);
            } catch (Exception naoAbriu) {
                return null;
            }
        }

        /** A resposta volta cifrada pela mesma chave que abriu o pedido. */
        public byte[] selar(byte[] claro) throws IOException {
            try {
                return cifra.encrypt(claro);
            } catch (Exception falhou) {
                throw new IOException("nao deu para cifrar a resposta");
            }
        }

        private boolean mesmaDe(String outraChave) {
            return chave.equals(outraChave);
        }
    }

    /** O blob aberto e quem o escreveu. */
    public static final class Aberto {
        public final Par par;
        public final byte[] claro;

        private Aberto(Par par, byte[] claro) {
            this.par = par;
            this.claro = claro;
        }

        public String texto() {
            return new String(claro, StandardCharsets.UTF_8);
        }
    }

    private final List<Par> pares = new ArrayList<>();

    public PareamentoPorOrigem(Fonte fonte, B64 base64) {
        montar(fonte, base64);
    }

    public boolean pareado() {
        return !pares.isEmpty();
    }

    /** O par registrado para aquela fala, ou null quando ela nao tem chave propria nem a da loja. */
    public Par daOrigem(String origem) {
        if (origem == null || origem.trim().isEmpty()) {
            return null;
        }
        String pedida = origem.trim();
        for (Par par : pares) {
            if (par.cobre(pedida)) {
                return par;
            }
        }
        return null;
    }

    /**
     * Abre o blob com a primeira chave que o abre e devolve junto quem abriu. Null
     * quando nenhuma chave da loja abre o recado: o conteudo nunca sai de uma chave
     * que nao e a de quem mandou. O rotulo declarado no comando nao porta trava.
     */
    public Aberto abrir(byte[] blob) {
        for (Par par : pares) {
            byte[] claro = par.abrir(blob);
            if (claro != null) {
                return new Aberto(par, claro);
            }
        }
        return null;
    }

    /** O que o painel mostra: as origens com chave, sem nunca mostrar a chave. */
    public String origensPareadas() {
        StringBuilder sb = new StringBuilder();
        for (String origem : ORIGENS) {
            if (daOrigem(origem) == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(origem);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ montagem

    private void montar(Fonte fonte, B64 base64) {
        for (String origem : ORIGENS) {
            String chave = chaveDe(fonte, origem);
            if (chave == null) {
                continue;
            }
            Par mesma = mesmaChave(chave);
            if (mesma != null) {
                // a chave da loja cobriria mais de uma fala: vira uma chave so, com todos os rotulos
                mesma.origens.add(origem);
                continue;
            }
            Par novo = abrirChave(chave, base64);
            if (novo == null) {
                continue;
            }
            novo.origens.add(origem);
            pares.add(novo);
        }
    }

    /** A chave daquela origem, com a reserva no pareamento unico de antes. */
    private static String chaveDe(Fonte fonte, String origem) {
        try {
            String chave = fonte.chaveDaOrigem(origem);
            if (chave == null) {
                return null;
            }
            String limpa = chave.trim();
            return limpa.isEmpty() ? null : limpa;
        } catch (RuntimeException quebrou) {
            return null;
        }
    }

    private Par mesmaChave(String chave) {
        for (Par par : pares) {
            if (par.mesmaDe(chave)) {
                return par;
            }
        }
        return null;
    }

    /** O que nao decodifica nao e pareamento: a loja fica de fora em vez de derrubar o servico. */
    private static Par abrirChave(String chave, B64 base64) {
        try {
            return new Par(chave, new GatewayCrypto(base64.decodificar(chave)));
        } catch (RuntimeException invalida) {
            return null;
        }
    }
}
