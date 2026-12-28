package br.com.caracore.pdv.sms;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Dono unico do estado, da geracao e da sessao de animacao da gaveta. O painel
 * (GavetaDragHelper) e a janela (ConfigActivity) pedem licenca a esta classe
 * antes de escrever GONE no painel: cada fechamento ganha o numero da sessao
 * corrente (ciclo) e so o primeiro pedido depois dele esconde. Callback tardio
 * do ViewPropertyAnimator, reentrada por aoFechar()/esconderGaveta() ou escrita
 * avulsa chegam com ciclo invalidado (o abrir() seguinte invalida) ou ja
 * consumido, sao recusados e entram na trilha com o nome de quem tentou.
 *
 * A trilha e um anel curto de eventos (sem dado tecnico algum) pensado para a
 * bancada: o diagnostico da gaveta mostra as ultimas linhas e o contador de
 * bloqueios, entao "quem escreveu GONE" se lee no aparelho sem depurador.
 *
 * Classe pura, sem import de android: a maquina de estados do ciclo
 * animacao-cancelamento e exercitada de verdade pelos testes, nao por replica.
 */
public final class SessaoGaveta {

    static final int FECHADA = 0;
    static final int ANIMANDO_ABERTURA = 1;
    static final int ABERTA = 2;
    static final int ANIMANDO_FECHAMENTO = 3;

    /** Linhas de trilha que sobrevivem ao anel (as mais novas no fim). */
    static final int TRILHA_MAXIMA = 24;

    private int estado = FECHADA;
    private long sessao = 0L;
    private long fechoSeq = 0L;
    private long fechoPendente = -1L;
    private int escondidasAplicadas = 0;
    private int escondidasBloqueadas = 0;
    private final Deque<String> trilha = new ArrayDeque<String>();

    /**
     * Abre uma sessao nova: qualquer fechamento pendente da sessao anterior
     * morre aqui (callback tardio nao tera mais licenca de esconder).
     */
    public long abrir() {
        sessao++;
        fechoPendente = -1L;
        estado = ANIMANDO_ABERTURA;
        registrar("abrir", sessao, null);
        return sessao;
    }

    /**
     * Comeca um fechamento (animado ou por acao do usuario): devolve o ciclo
     * unico que tera licenca de esconder o painel uma unica vez. Cada fecharInicio
     * novo ganha numero proprio, mesmo dentro da mesma sessao aberta.
     */
    public long fecharInicio() {
        estado = ANIMANDO_FECHAMENTO;
        fechoSeq++;
        fechoPendente = fechoSeq;
        registrar("fechar ciclo", fechoSeq, null);
        return fechoSeq;
    }

    /** Fechamento pedido com a gaveta ja escondida: nao ha ciclo a assentar. */
    public long fecharSemAbertura() {
        registrar("fechar sem abertura", sessao, null);
        return -1L;
    }

    /** Unica porta de saida para esconder o painel: true exatamente uma vez por ciclo. */
    public boolean podeEsconder(long ciclo, String via) {
        if (ciclo < 0L || ciclo != fechoPendente || estado != ANIMANDO_FECHAMENTO) {
            escondidasBloqueadas++;
            registrar("GONE BLOQUEADO", ciclo, via);
            return false;
        }
        fechoPendente = -1L;
        estado = FECHADA;
        escondidasAplicadas++;
        registrar("GONE aplicado", ciclo, via);
        return true;
    }

    public boolean emAbertura() {
        return estado == ANIMANDO_ABERTURA;
    }

    public boolean estaAberta() {
        return estado == ABERTA || estado == ANIMANDO_ABERTURA || estado == ANIMANDO_FECHAMENTO;
    }

    public int estado() {
        return estado;
    }

    public long sessaoAtual() {
        return sessao;
    }

    public long fechoPendente() {
        return fechoPendente;
    }

    /** Fim de animacao de abertura (ou rotacao com a gaveta de pe): assenta o aberto. */
    public void assentarAbertura() {
        if (estado == ANIMANDO_ABERTURA) {
            estado = ABERTA;
        }
    }

    /** Rotacao no meio de um fechamento com o painel ja em posicao aberta. */
    public void reassumirAberturaPosRotacao() {
        fechoPendente = -1L;
        estado = ABERTA;
    }

    public int escondidasAplicadas() {
        return escondidasAplicadas;
    }

    public int escondidasBloqueadas() {
        return escondidasBloqueadas;
    }

    /** Copia da trilha para o diagnostico; nunca contem segredo nem dado tecnico. */
    public List<String> trilha() {
        return new ArrayList<String>(trilha);
    }

    /** Anota um evento no anel; via nomeia o autor do pedido quando existe. */
    public void registrar(String evento, long ciclo, String via) {
        String linha = via == null
                ? evento + " sessao=" + ciclo
                : evento + " sessao=" + ciclo + " via " + via;
        if (trilha.size() >= TRILHA_MAXIMA) {
            trilha.removeFirst();
        }
        trilha.addLast(linha);
    }
}
