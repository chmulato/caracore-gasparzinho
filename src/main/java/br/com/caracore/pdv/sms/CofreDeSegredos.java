// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

/**
 * Os segredos do app guardados cifrados, com o carimbo e a sonda de formato que a casa
 * ja usa em {@link WifiCredentialStore} e {@link EmailKeystore}.
 *
 * Cada segredo tem nome e mora num arquivo so dele, ao lado das preferencias normais. O
 * que uma versao anterior gravou em claro no arquivo de antes migra na primeira leitura:
 * o valor entra no cofre e a chave velha sai do lugar, sem obrigar a loja a parear de novo
 * depois da atualizacao.
 *
 * Nada aqui mostra conteudo. Quando nao abre, o que se registra e o estado, e o nome do
 * segredo: numero de telefone e chave de pareamento nao vao para o log.
 */
final class CofreDeSegredos {

    /** O prefixo que separa o cofre das chaves normais do mesmo arquivo. */
    private static final String PREFIXO = "seg_";

    private final ChaveValor guarda;
    private final ChaveValor legado;
    private final CarimboDeFormato.Cifra cifra;

    /**
     * @param guarda onde o cofre escreve (arquivo proprio)
     * @param legado o arquivo de antes, de onde o segredo em claro migra uma so vez
     * @param cifra  a cifra do aparelho em producao, a da maquina nos testes
     */
    CofreDeSegredos(ChaveValor guarda, ChaveValor legado, CarimboDeFormato.Cifra cifra) {
        this.guarda = guarda;
        this.legado = legado;
        this.cifra = cifra;
    }

    /** false quando nao deu para cifrar: sem chave o segredo nao entra em claro no cofre. */
    boolean guardar(String nome, String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            esquecer(nome);
            return false;
        }
        String chave = PREFIXO + nome;
        try {
            String blob = cifra.cifrar(valor.trim());
            guarda.gravarTexto(chave, blob);
            guarda.gravarTexto(CarimboDeFormato.chaveCarimbo(chave), CarimboDeFormato.NOSSO);
            guarda.gravarTexto(CarimboDeFormato.chaveSonda(chave), CarimboDeFormato.selar(cifra));
            legado.gravarTexto(nome, null);
            return true;
        } catch (Exception naoFoi) {
            PdvSmsLogger.i("Cofre", "nao foi possivel guardar " + nome + ": "
                    + naoFoi.getClass().getSimpleName());
            return false;
        }
    }

    /** Null quando nao ha segredo guardado ou quando a chave deste aparelho nao abre mais. */
    String abrir(String nome) {
        String chave = PREFIXO + nome;
        String blob = guarda.texto(chave);
        if (blob == null || blob.trim().isEmpty()) {
            return migrar(nome);
        }
        CarimboDeFormato.Abertura tentativa = CarimboDeFormato.tentar(
                blob,
                guarda.texto(CarimboDeFormato.chaveCarimbo(chave)),
                guarda.texto(CarimboDeFormato.chaveSonda(chave)),
                cifra);
        if (!tentativa.abriu()) {
            PdvSmsLogger.i("Cofre", nome + " indisponivel: " + tentativa.estado);
            return null;
        }
        return tentativa.texto;
    }

    /** Apaga o cofre e o que ainda estiver em claro no arquivo de antes. */
    void esquecer(String nome) {
        String chave = PREFIXO + nome;
        guarda.gravarTexto(chave, null);
        guarda.gravarTexto(CarimboDeFormato.chaveCarimbo(chave), null);
        guarda.gravarTexto(CarimboDeFormato.chaveSonda(chave), null);
        legado.gravarTexto(nome, null);
    }

    /**
     * O segredo que uma versao anterior deixou em claro entra no cofre agora, sem
     * regravar nada. Se cifrar falha, o valor de antes devolve como esta: ele ja estava
     * em claro, e perder o pareamento por falha de cofre seria pior que a loja continuar.
     */
    private String migrar(String nome) {
        String claro = legado.texto(nome);
        if (claro == null || (claro = claro.trim()).isEmpty()) {
            return null;
        }
        guardar(nome, claro);
        return claro;
    }
}
