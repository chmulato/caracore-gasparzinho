package br.com.caracore.pdv.sms;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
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
 * avisa a janela quando a gaveta sumiu por arraste.
 */
public final class GavetaDragHelper extends LinearLayout {

    /** Velocidade minima (px/s) de fling para a esquerda que dispensa a metade. */
    public static final float VELOCIDADE_FECHAR_POR_PX_S = 800f;

    private View scrim;
    private Runnable aoFecharPorArraste;
    private float alphaAlvo = 1f;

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

    /** Liga o scrim que esmaece junto e a acao que esconde as camadas ao fechar. */
    public void vincularScrim(View scrimView, Runnable fechar) {
        this.scrim = scrimView;
        this.aoFecharPorArraste = fechar;
    }

    /** Desliza o painel de -largura ate 0 e o scrim de 0 ate alphaCheio. */
    public void abrir(final float alphaCheio) {
        this.alphaAlvo = alphaCheio;
        post(new Runnable() {
            @Override
            public void run() {
                setTranslationX(-(float) Math.max(getWidth(), 1));
                if (scrim != null) {
                    scrim.animate().cancel();
                    scrim.setAlpha(0f);
                    scrim.animate().alpha(alphaCheio).setDuration(240L)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
                animate().cancel();
                animate().translationX(0f).setDuration(240L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        });
    }

    /** Desliza o painel de volta a -largura; ao terminar, esconde as duas camadas. */
    public void fechar() {
        cancelarAnimacoes();
        final float alvo = -(float) Math.max(getWidth(), 1);
        if (scrim != null) {
            scrim.animate().alpha(0f).setDuration(200L).start();
        }
        animate().translationX(alvo).setDuration(200L)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        setTranslationX(0f);
                        setVisibility(View.GONE);
                        if (scrim != null) {
                            scrim.setVisibility(View.GONE);
                        }
                        if (aoFecharPorArraste != null) {
                            aoFecharPorArraste.run();
                        }
                    }
                })
                .start();
    }

    /** Cancela qualquer animacao em voo sem esconder nada (rotacao, desanexo). */
    public void cancelarAnimacoes() {
        animate().cancel();
        if (scrim != null) {
            scrim.animate().cancel();
        }
    }

    /** After a rotation the stored width may exceed the new screen: settle clean. */
    public void reposicionarSeAberto() {
        if (getVisibility() == View.VISIBLE && getTranslationX() < 0f) {
            cancelarAnimacoes();
            setTranslationX(0f);
            if (scrim != null) {
                scrim.setAlpha(alphaAlvo);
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
