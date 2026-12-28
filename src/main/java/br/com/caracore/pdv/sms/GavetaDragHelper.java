package br.com.caracore.pdv.sms;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;

/**
 * Painel da gaveta lateral da tela principal: um LinearLayout que desliza e
 * aceita arraste horizontal (drag-to-dismiss) por cima dos proprios botoes.
 *
 * Abrir anima translationX de -largura ate 0 enquanto o scrim sobe de alpha 0
 * ate alphaCheio; o arraste segue o dedo a partir do touch slop e descansa
 * pela metade da largura ou pela velocidade (funcao pura repouso(), testavel
 * sem android). Nenhum dado tecnico passa por aqui: a classe move views e
 * avisa a janela quando a gaveta fecha.
 *
 * O ViewPropertyAnimator de um View guarda o listener registrado entre animacoes:
 * um AnimatorListener velho dispara no fim da proxima. Por isso cada ciclo registra
 * setListener(null) explicitamente e o fim do fechamento usa withEndAction(). A
 * licenca de esconder, porem, nao fica mais na confianca do token interno: ela mora
 * na SessaoGaveta, compartilha com a janela e vale uma unica vez por fechamento.
 * setVisibility(GONE) sem licenca de sessao e recusado e registrado na trilha.
 */
public final class GavetaDragHelper extends LinearLayout {

    /** Velocidade minima (px/s) de fling para a esquerda que dispensa a metade. */
    public static final float VELOCIDADE_FECHAR_POR_PX_S = 800f;

    static final int ESTADO_FECHADA = SessaoGaveta.FECHADA;
    static final int ESTADO_ANIMANDO_ABERTURA = SessaoGaveta.ANIMANDO_ABERTURA;
    static final int ESTADO_ABERTA = SessaoGaveta.ABERTA;
    static final int ESTADO_ANIMANDO_FECHAMENTO = SessaoGaveta.ANIMANDO_FECHAMENTO;

    /** Callbacks que pertencem a janela: rotulos, acessibilidade do scrim, esconder. */
    public interface Vinculos {
        /** A gaveta ficou visivel: acender scrim acessivel e rotulo "fechar". */
        void aoAbrir();

        /**
         * Ciclo de fechamento concluido.
         *
         * @param porAnimacao true quando o painel desabou animado (arraste, X, scrim,
         *                    voltar); false quando fechar() foi chamado com a gaveta
         *                    ja escondida (callback imediato, sem listener preso).
         * @param ciclo       sessao do fechamento concluido; -1 quando nao houve ciclo.
         */
        void aoFechar(boolean porAnimacao, long ciclo);
    }

    private View scrim;
    private Vinculos vinculos;
    private float alphaAlvo = 1f;

    /** Estado, geracao e licenca de esconder moram na sessao; o painel obedece a ela. */
    private final SessaoGaveta sessao = new SessaoGaveta();
    private boolean esconderAutorizado = false;

    private final int touchSlop;
    private final float fechamentoMinimoPx;

    private float inicioX = 0f;
    private float inicioY = 0f;
    private float translacaoInicio = 0f;
    private long inicioNanosegundos = 0L;
    private boolean reivindicado = false;

    private VelocityTracker rastreador = null;

    public GavetaDragHelper(Context context) {
        this(context, null);
    }

    public GavetaDragHelper(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GavetaDragHelper(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        ViewConfiguration config = ViewConfiguration.get(context);
        this.touchSlop = config.getScaledTouchSlop();
        this.fechamentoMinimoPx = this.touchSlop * 4f;
    }

    /**
     * Decide o descanso de um arraste horizontal da gaveta.
     *
     * @param translacaoX      deslocamento do painel (0 = aberto, negativo = fechado)
     * @param larguraPx        largura do painel em pixels
     * @param velocidadePxS    velocidade horizontal no levantamento (negativa = esquerda)
     * @param fechamentoMinimoPx curso abaixo do qual o arraste e ruido de toque
     * @return true quando a gaveta deve ser fechada
     */
    public static boolean repouso(float translacaoX, int larguraPx, float velocidadePxS,
            float fechamentoMinimoPx) {
        if (larguraPx <= 0 || translacaoX >= 0f) {
            return false;
        }
        if (translacaoX > -fechamentoMinimoPx) {
            return false;
        }
        if (velocidadePxS <= -VELOCIDADE_FECHAR_POR_PX_S) {
            return true;
        }
        return translacaoX <= -((float) larguraPx / 2f);
    }

    /** Liga o scrim que esmaece junto e os callbacks da janela. */
    public void vincularScrim(View scrimView, Vinculos v) {
        this.scrim = scrimView;
        this.vinculos = v;
    }

    /** Estado logico atual (para as guardas de teste do ciclo abrir-fecha-reabre). */
    public int estadoDaGaveta() {
        return sessao.estado();
    }

    /** A sessao compartilhada com a janela: licenca de esconder, geracao e trilha. */
    public SessaoGaveta sessaoDaGaveta() {
        return sessao;
    }

    /**
     * Ciclo que a janela usa para esconder por acao do usuario: se a gaveta esta
     * aberta, abre um fechamento novo; se ja esta escondida, devolve -1.
     */
    public long cicloUsuario() {
        boolean aberta = sessao.estaAberta() || getVisibility() == View.VISIBLE;
        return aberta ? sessao.fecharInicio() : sessao.fecharSemAbertura();
    }

    /**
     * Unica porta para esconder o painel: a sessao libera uma vez por fechamento.
     * Devolve true quando a escrita aconteceu; recusa tardia fica na trilha.
     */
    public boolean esconderAgora(String via, long ciclo) {
        if (getVisibility() != View.VISIBLE) {
            sessao.registrar("GONE redundante", ciclo, via);
            return false;
        }
        if (!sessao.podeEsconder(ciclo, via)) {
            return false;
        }
        esconderAutorizado = true;
        setVisibility(View.GONE);
        setTranslationX(0f);
        return true;
    }

    @Override
    public void setVisibility(int visibility) {
        if (visibility != View.VISIBLE && getVisibility() == View.VISIBLE
                && isAttachedToWindow() && !esconderAutorizado) {
            // Pegada de ladrao: GONE sem licenca de sessao nunca toca o painel aberto.
            sessao.podeEsconder(-1L, "escrita direta no painel");
            return;
        }
        esconderAutorizado = false;
        super.setVisibility(visibility);
    }

    /** Desliza o painel de -largura ate 0 e o scrim de 0 ate alphaCheio. */
    public void abrir(final float alphaCheio) {
        abrir(alphaCheio, null);
    }

    /**
     * Variante com um ajuste de layout (ex.: teto de largura da janela) aplicado na
     * passagem de layout anterior ao deslize, para o -largura sair do tamanho certo.
     */
    public void abrir(final float alphaCheio, final Runnable antesDeDeslizar) {
        this.alphaAlvo = alphaCheio;
        sessao.abrir();            // invalida qualquer "esconder" de sessao antiga
        cancelarAnimacoes();
        setVisibility(View.VISIBLE);
        if (vinculos != null) {
            vinculos.aoAbrir();
        }
        post(new Runnable() {
            @Override
            public void run() {
                if (!sessao.emAbertura()) {
                    return;   // um fechar() mais novo ja assumiu o painel
                }
                if (antesDeDeslizar != null) {
                    antesDeDeslizar.run();
                }
                setTranslationX(-(float) Math.max(getWidth(), 1));
                if (scrim != null) {
                    scrim.animate().cancel();
                    // Sem VISIBLE o scrim e morto: nao recebe toque nem foco, e o
                    // fechamento por toque fora e a acessibilidade caem juntos.
                    scrim.setVisibility(View.VISIBLE);
                    scrim.setAlpha(0f);
                    scrim.animate().alpha(alphaCheio).setDuration(240L)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
                animate().translationX(0f).setDuration(240L)
                        .setListener(null)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        });
    }

    /**
     * Desliza o painel de volta a -largura e esconde as camadas no fim. Chamado com a
     * gaveta ja escondida, avisa a janela na hora e nao deixa listener preso.
     */
    public void fechar() {
        boolean aberta = sessao.estaAberta() || getVisibility() == View.VISIBLE;
        if (!aberta) {
            sessao.fecharSemAbertura();
            cancelarAnimacoes();
            setTranslationX(0f);
            setVisibility(View.GONE);
            if (vinculos != null) {
                vinculos.aoFechar(false, -1L);
            }
            return;
        }
        final long ciclo = sessao.fecharInicio();
        setTranslationX(0f);
        cancelarAnimacoes();
        setTranslationX(-(float) Math.max(getWidth(), 1));
        final float alvo = -(float) Math.max(getWidth(), 1);
        if (scrim != null) {
            scrim.animate().cancel();
            scrim.animate().alpha(0f).setDuration(200L).start();
        }
        animate().translationX(alvo).setDuration(200L)
                .setListener(null)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        // Licenca de sessao: vale uma vez e o abrir() seguinte invalida.
                        // Callback tardio ou reentrada morrem aqui, registrados na trilha.
                        if (!esconderAgora("endAction do fechamento", ciclo)) {
                            return;
                        }
                        if (scrim != null) {
                            scrim.setVisibility(View.GONE);
                        }
                        if (vinculos != null) {
                            vinculos.aoFechar(true, ciclo);
                        }
                    }
                })
                .start();
    }

    /** Cancela animacao em voo e limpa o listener preso do ViewPropertyAnimator. */
    public void cancelarAnimacoes() {
        animate().cancel();
        animate().setListener(null);
        if (scrim != null) {
            scrim.animate().cancel();
            scrim.animate().setListener(null);
        }
    }

    /** Pos-rotacao: recompoe o assentamento sem deixar scrim travado nem estado pendurado. */
    public void reposicionarSeAberto() {
        cancelarAnimacoes();
        int assento = sessao.estado();
        if (assento == SessaoGaveta.ANIMANDO_ABERTURA || assento == SessaoGaveta.ABERTA) {
            sessao.assentarAbertura();
            setTranslationX(0f);
            if (scrim != null) {
                scrim.setAlpha(alphaAlvo);
            }
        } else if (assento == SessaoGaveta.ANIMANDO_FECHAMENTO) {
            if (getTranslationX() < 0f) {
                // O deslize de volta a -largura ja esta assentado; so fecha na hora.
                long ciclo = sessao.fechoPendente();
                if (esconderAgora("reposicionar pos-rotacao", ciclo)) {
                    if (scrim != null) {
                        scrim.setVisibility(View.GONE);
                    }
                    if (vinculos != null) {
                        vinculos.aoFechar(true, ciclo);
                    }
                }
            } else {
                sessao.reassumirAberturaPosRotacao();
                if (scrim != null) {
                    scrim.setAlpha(alphaAlvo);
                }
            }
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int acao = ev.getActionMasked();
        if (acao == MotionEvent.ACTION_DOWN) {
            inicioX = ev.getRawX();
            inicioY = ev.getRawY();
            translacaoInicio = getTranslationX();
            inicioNanosegundos = ev.getEventTime();
            reivindicado = false;
            criarRastreador(ev);
            return false;
        }
        if (acao == MotionEvent.ACTION_MOVE && getVisibility() == View.VISIBLE) {
            adicionarAoRastreador(ev);
            float dx = ev.getRawX() - inicioX;
            float dy = ev.getRawY() - inicioY;
            if (!reivindicado && dx < -touchSlop && Math.abs(dx) > Math.abs(dy)) {
                reivindicado = true;
                moverPara(translacaoInicio + dx);
            } else if (reivindicado) {
                moverPara(translacaoInicio + dx);
            }
            return reivindicado;
        }
        if (acao == MotionEvent.ACTION_UP || acao == MotionEvent.ACTION_CANCEL) {
            if (reivindicado) {
                repousar(ev);
            }
            reivindicado = false;
            liberarRastreador();
            return false;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int acao = ev.getActionMasked();
        if (!reivindicado && acao != MotionEvent.ACTION_DOWN) {
            return super.onTouchEvent(ev);
        }
        switch (acao) {
            case MotionEvent.ACTION_DOWN:
                inicioX = ev.getRawX();
                inicioY = ev.getRawY();
                translacaoInicio = getTranslationX();
                inicioNanosegundos = ev.getEventTime();
                reivindicado = false;
                criarRastreador(ev);
                return true;
            case MotionEvent.ACTION_MOVE:
                adicionarAoRastreador(ev);
                float dx = ev.getRawX() - inicioX;
                if (!reivindicado && dx < -touchSlop && Math.abs(dx) > Math.abs(ev.getRawY() - inicioY)) {
                    reivindicado = true;
                }
                if (reivindicado) {
                    moverPara(translacaoInicio + dx);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (reivindicado) {
                    adicionarAoRastreador(ev);
                    repousar(ev);
                }
                reivindicado = false;
                liberarRastreador();
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    private void moverPara(float desejado) {
        float largura = Math.max(getWidth(), 1);
        float alvo = Math.min(0f, Math.max(-largura, desejado));
        setTranslationX(alvo);
        if (scrim != null) {
            scrim.setAlpha(Math.max(0f, alphaAlvo * (1f + alvo / largura)));
        }
    }

    private void repousar(MotionEvent up) {
        float velocidade = 0f;
        if (rastreador != null) {
            rastreador.computeCurrentVelocity(1000);
            velocidade = rastreador.getXVelocity();
        }
        if (velocidade == 0f) {
            float dt = Math.max(1L, up.getEventTime() - inicioNanosegundos) / 1000f;
            velocidade = (up.getRawX() - inicioX) / dt;
        }
        if (repouso(getTranslationX(), getWidth(), velocidade, fechamentoMinimoPx)) {
            fechar();
        } else {
            setTranslationX(0f);
            animate().translationX(0f).setDuration(180L)
                    .setInterpolator(new DecelerateInterpolator()).start();
            if (scrim != null) {
                scrim.animate().alpha(alphaAlvo).setDuration(180L).start();
            }
        }
    }

    private void criarRastreador(MotionEvent ev) {
        liberarRastreador();
        rastreador = VelocityTracker.obtain();
        rastreador.addMovement(ev);
    }

    private void adicionarAoRastreador(MotionEvent ev) {
        if (rastreador != null) {
            rastreador.addMovement(ev);
        }
    }

    private void liberarRastreador() {
        if (rastreador != null) {
            rastreador.recycle();
            rastreador = null;
        }
    }
}
