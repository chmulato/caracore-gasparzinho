package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * O menu gaveta da tela principal: entrada acessivel, rotas secundarias,
 * fechamento limpo e nenhum dado tecnico dentro do painel. A gaveta e a porta
 * das rotas secundarias; o CTA de QR continua o caminho visivel da primeira
 * dobra. Estas guardas leem layout, manifest e fontes (JUnit puro, como a
 * suite da base).
 */
public class MenuGavetaTest {

    private static final String LAYOUT = "src/main/res/layout/activity_config.xml";
    private static final String JANELA = "src/main/java/br/com/caracore/pdv/sms/ConfigActivity.java";
    private static final String HELPER = "src/main/java/br/com/caracore/pdv/sms/GavetaDragHelper.java";
    private static final String MANIFEST = "src/main/AndroidManifest.xml";
    private static final String[] LAYOUTS = {
        LAYOUT, "src/main/res/layout/activity_confirmation.xml", "src/main/res/layout/activity_wifi.xml"
    };

    @Test
    public void hamburguerTemEntradaAcessivel() throws Exception {
        String layout = ler(LAYOUT);
        int btn = indice(layout, "@+id/btnMenuToggle");
        assertTrue("a barra superior tem botao de menu", btn > 0);
        String bloco = trechoAte(layout, btn, "/>");
        assertTrue("o botao de menu descreve a acao para leitor de tela",
                bloco.contains("contentDescription=\"@string/menu_abrir\""));
        assertTrue("o alvo de toque tem ao menos 48dp", bloco.contains("minWidth=\"48dp\""));
        assertTrue("o icone do menu existe", caminho("src/main/res/drawable/ic_menu.xml").isFile());
        assertTrue("a janela trata o toque do menu", ler(JANELA).contains("R.id.btnMenuToggle"));
    }

    @Test
    public void gavetaNasceEscondidaEListaAsRotas() throws Exception {
        String layout = ler(LAYOUT);
        int panel = indice(layout, "@+id/drawerPanel");
        assertTrue("a gaveta existe", panel > 0);
        String abertura = layout.substring(panel, Math.min(layout.length(), panel + 400));
        assertTrue("a gaveta nasce escondida", abertura.contains("visibility=\"gone\""));
        assertFalse("a gaveta nao pode nascer com largura de tela cheia",
                abertura.contains("layout_width=\"match_parent\""));
        String[] rotas = {
            "@+id/menuItemVinculo", "@+id/menuItemParearManual",
            "@+id/menuItemDiagnostico", "@+id/menuItemOpcoesTecnicas", "@+id/menuItemAjuda"
        };
        for (String rota : rotas) {
            int lugar = indice(layout, rota);
            assertTrue(rota + " esta na gaveta", lugar > panel);
            assertTrue(rota + " esta depois do CTA (a primeira dobra nao e poluida)",
                    lugar > indice(layout, "@+id/btnSetupQr"));
        }
        assertTrue("a gaveta tem botao proprio de fechar", layout.contains("@+id/btnMenuClose"));
        assertTrue("a gaveta tem scrim que fecha ao toque lateral", layout.contains("@+id/drawerScrim"));
    }

    @Test
    public void gavetaNaoOCupaTelaInteira() throws Exception {
        String layout = ler(LAYOUT);
        int tag = indice(layout, "<br.com.caracore.pdv.sms.GavetaDragHelper");
        assertTrue("o painel e o proprio helper de arraste (camada drawer)", tag > 0);
        String abertura = layout.substring(tag, Math.min(layout.length(), tag + 400));
        assertTrue("a abertura do painel declara o id da gaveta", abertura.contains("drawerPanel"));
        assertFalse("a gaveta nao pode nascer com largura de tela cheia",
                abertura.contains("layout_width=\"match_parent\""));
        String fatiaScrim = trechoAte(layout, indice(layout, "@+id/drawerScrim"), ">");
        assertTrue("a camada scrim existe separada e clicavel",
                fatiaScrim.contains("clickable=\"true\""));
        assertTrue("o scrim nasce escondido (so o abrir do painel pode devolve-lo)",
                fatiaScrim.contains("visibility=\"gone\""));
        String janela = ler(JANELA);
        assertTrue("a janela limita a largura da gaveta em pixels",
                janela.contains("private void aplicarLimiteDeLarguraDaGaveta()"));
        String metodo = trechoAte(janela, indice(janela, "private void aplicarLimiteDeLarguraDaGaveta()"),
                "private void abrirGaveta()");
        assertTrue("o teto reserva uma faixa visivel de 56dp", metodo.contains("56f * densidade"));
        assertTrue("o teto usa a largura real da tela", metodo.contains("larguraTela - reservaBorda"));
        assertTrue("o teto fica na faixa de mercado 264-320dp",
                metodo.contains("320f * densidade") && metodo.contains("264f * densidade"));
        assertTrue("abrir aplica o teto antes de deslizar",
                trechoAte(janela, indice(janela, "private void abrirGaveta()"), "private void fecharGaveta()")
                        .contains("drawerPanel.abrir(1f"));
        assertTrue("o teto e aplicado na passada de layout anterior ao deslize",
                ler(HELPER).contains("antesDeDeslizar.run()"));
    }

    @Test
    public void fechamentoPorArrasteComSlop() throws Exception {
        String helper = ler(HELPER);
        assertTrue("o deslocamento e animado em translationX", helper.contains("translationX"));
        assertTrue("o scrim esmaece junto", helper.contains("alpha"));
        assertTrue("o arraste espera o touch slop antes de reclamar o gesto",
                helper.contains("getScaledTouchSlop"));
        assertTrue("o descanso usa velocidade ou metade da largura",
                helper.contains("getXVelocity") && helper.contains("larguraPx / 2f"));
        assertTrue("o arraste fecha pela acao da janela (esconde scrim e rotulos)",
                helper.contains("vinculos.aoFechar(true, ciclo)"));
        assertTrue("o fim do fechamento passa pela licenca de sessao, nao por token solto",
                helper.contains("withEndAction(") && helper.contains("esconderAgora("));
        assertTrue("GONE direto no painel aberto e recusado e trilhado",
                helper.contains("isAttachedToWindow() && !esconderAutorizado"));
        assertTrue("toda partida de animacao limpa o listener do ViewPropertyAnimator",
                helper.contains("setListener(null)"));
        assertTrue("cancelar limpa o listener preso (detach sem callback fantasma)",
                trechoAte(helper, indice(helper, "public void cancelarAnimacoes()"), "reposicionar")
                        .contains("animate().setListener(null)"));
        String janela = ler(JANELA);
        assertTrue("a janela vincula o scrim ao painel", janela.contains("vincularScrim("));
        assertTrue("a janela so esconde o painel pela licenca da sessao",
                janela.contains("esconderGaveta(long ciclo)")
                        && janela.contains("drawerPanel.esconderAgora("));
        int destroy = indice(janela, "protected void onDestroy()");
        assertTrue("a janela tem limpeza explicita em onDestroy", destroy > 0);
        String corpoDestroy = trechoAte(janela, destroy, "onRequestPermissionsResult");
        assertTrue("onDestroy cancela as animacoes da gaveta",
                corpoDestroy.contains("cancelarAnimacoes()"));
        assertTrue("onDestroy devolve o scrim ao estado de repouso",
                corpoDestroy.contains("setAlpha(1f)"));
        assertTrue("desanexar (rotacao/janela morrendo) cancela as animacoes",
                janela.contains("onViewDetachedFromWindow") && janela.contains("cancelarAnimacoes()"));
        assertTrue("a rotacao recomputa o teto sem deixar scrim travado",
                janela.contains("onConfigurationChanged") && janela.contains("reposicionarSeAberto()"));
    }

    @Test
    public void fechamentoLimpoPorVoltarEScrim() throws Exception {
        String janela = ler(JANELA);
        int back = indice(janela, "public void onBackPressed()");
        assertTrue("a janela intercepta o voltar", back > 0);
        String corpo = trechoAte(janela, back, "super.onBackPressed");
        assertTrue("voltar fecha a gaveta aberta em vez de sair", corpo.contains("fecharGaveta()"));
        assertTrue("voltar com a gaveta aberta nao sai da ConfigActivity",
                !corpo.contains("finish()"));
        int esconder = indice(janela, "private void esconderGaveta(long ciclo)");
        String corpoEsconder = trechoAte(janela, esconder, "rotuloGavetaFechada");
        assertTrue("esconder so toca o painel com licenca da sessao",
                corpoEsconder.contains("drawerPanel.esconderAgora("));
        assertTrue("esconder nao escreve GONE direto no painel",
                !corpoEsconder.contains("drawerPanel.setVisibility("));
        assertTrue("o scrim so e focavel com a gaveta aberta",
                janela.contains("drawerScrim.setFocusable(true)")
                        && janela.contains("drawerScrim.setFocusable(false)"));
        int fechar = indice(janela, "private void fecharGaveta()");
        String corpoFechar = trechoAte(janela, fechar, "private void esconderGaveta()");
        assertTrue("fechar delega ao painel (deslize) ou esconde na hora",
                corpoFechar.contains("drawerPanel.fechar()") && corpoFechar.contains("esconderGaveta()"));
        assertTrue("fechar devolve o rotulo do botao para abrir",
                ler(JANELA).contains("R.string.menu_abrir"));
    }

    @Test
    public void gavetaNaoExpoeDadoTecnico() throws Exception {
        String layout = ler(LAYOUT);
        int panel = indice(layout, "@+id/drawerPanel");
        int fim = layout.indexOf("</FrameLayout>", panel);
        String gaveta = layout.substring(panel, fim < 0 ? layout.length() : fim);
        String[] vetados = {
            "textBackupToken", "editGatewaySecret", "btnCopiarToken",
            "config_gateway_hint", "config_backup_token", "editChaveLicenca"
        };
        for (String dado : vetados) {
            assertFalse("a gaveta nao pode conter " + dado, gaveta.contains(dado));
        }
    }

    @Test
    public void nenhumaLarguraFixaDeTextoNosLayouts() throws Exception {
        for (String arquivo : LAYOUTS) {
            String[] linhas = ler(arquivo).split("\n");
            for (int n = 0; n < linhas.length; n++) {
                String ln = linhas[n].trim();
                if (ln.startsWith("android:layout_width=\"") && Character.isDigit(ln.charAt(23))) {
                    int abre = ultimoAbertura(linhas, n);
                    String tag = nomeDaTag(linhas[abre]);
                    assertTrue(arquivo + ":" + (n + 1) + " so imagem pode ter largura numerica ("
                            + tag + " " + ln + ")", ("ImageView".equals(tag) || "View".equals(tag)));
                }
            }
        }
    }

    @Test
    public void rotacaoPreservaAJanela() throws Exception {
        String manifest = ler(MANIFEST);
        int activity = indice(manifest, "android:name=\".ConfigActivity\"");
        assertTrue("a activity principal continua no manifest", activity > 0);
        String bloco = trechoAte(manifest, activity, ">");
        assertTrue("rotacao nao recria a janela (a gaveta sobrevive)",
                bloco.contains("android:configChanges="));
    }

    @Test
    public void criterioDeRepousoDoArraste() {
        // Metade da largura ou velocidade fecham; curso curto e toque voltam a abrir.
        assertTrue(GavetaDragHelper.repouso(-200f, 400, 0f, 40f));
        assertTrue(GavetaDragHelper.repouso(-60f, 400, -1200f, 40f));
        assertFalse(GavetaDragHelper.repouso(-30f, 400, 0f, 40f));
        assertFalse(GavetaDragHelper.repouso(-60f, 400, 400f, 40f));
        assertFalse(GavetaDragHelper.repouso(0f, 400, -1200f, 40f));
        assertFalse(GavetaDragHelper.repouso(-400f, 0, -1200f, 40f));
    }

    @Test
    public void ctaContinuaForaDaGaveta() throws Exception {
        String layout = ler(LAYOUT);
        int qr = indice(layout, "@+id/btnSetupQr");
        int panel = indice(layout, "@+id/drawerPanel");
        assertTrue("o CTA de QR esta na coluna, antes da gaveta", qr < panel);
        assertTrue("o titulo do CTA e o do menu convivem", layout.contains("@+id/btnMenuToggle"));
    }

    /**
     * Guarda comportamental do ciclo abrir - fechar animado - reabrir, uma rota
     * verdadeira por origem do fechamento. O modelo abaixo replica a semantica do
     * ViewPropertyAnimator (listener persiste entre corridas ate setListener(null);
     * withEndAction e substituido por corrida e roda mesmo quando a animacao e
     * cancelada) sobre as constantes e transicoes de estado do GavetaDragHelper,
     * que e uma View e nao pode nascer em teste JVM puro. O painel E o scrim sao
     * modelados a parte: um toque no scrim so chega a quem esta VISIBLE, e o
     * bloqueio provado pelo Validator em f24f71b foi justamente o abrir que tinha
     * perdido o setVisibility(VISIBLE) do scrim.
     */
    @Test
    public void rotaXFechaEabreSemReacenderFechamentoVelho() {
        // btnMenuClose mora dentro do painel: o toque so chega com o painel visivel.
        cicloDeRota("X", c -> {
            if (!c.visivel) {
                return false;
            }
            c.fechar();
            return true;
        });
    }

    @Test
    public void rotaScrimFechaEabreSemReacenderFechamentoVelho() {
        // Toque fora: o scrim e uma View separada; GONE nao recebe clique nem foco.
        cicloDeRota("scrim", c -> {
            if (!c.scrimVisivel || !c.scrimClicavel) {
                return false;
            }
            c.fechar();
            return true;
        });
    }

    @Test
    public void rotaArrasteFechaEabreSemReacenderFechamentoVelho() {
        // Drag-to-dismiss: curso de 80% da largura decidido pela repouso() real do helper.
        cicloDeRota("arraste", c -> c.visivel && c.arrastarEAfasta(-80f, -300f));
    }

    @Test
    public void rotaVoltarFechaEabreSemReacenderFechamentoVelho() {
        // onBackPressed consulta isGavetaAberta() (painel VISIBLE) antes de delegar.
        cicloDeRota("voltar", c -> {
            if (!c.visivel) {
                return false;
            }
            c.fechar();
            return true;
        });
    }

    @Test
    public void modeloFielAsConstantesEDefesasDoHelper() {
        // O contrato do modelo bate com o do helper real.
        assertEquals(GavetaDragHelper.ESTADO_FECHADA, CenarioGaveta.FECHADA);
        assertEquals(GavetaDragHelper.ESTADO_ANIMANDO_ABERTURA, CenarioGaveta.ANIMANDO_ABERTURA);
        assertEquals(GavetaDragHelper.ESTADO_ABERTA, CenarioGaveta.ABERTA);
        assertEquals(GavetaDragHelper.ESTADO_ANIMANDO_FECHAMENTO, CenarioGaveta.ANIMANDO_FECHAMENTO);
        // E o fonte do helper carrega a defesa que o modelo exige.
        try {
            String helper = ler(HELPER);
            assertTrue("fecho pela licenca da sessao real, nao por campo solto",
                    helper.contains("esconderAgora(") && helper.contains("sessao.podeEsconder("));
            assertTrue("listener limpo por corrida", helper.contains("setListener(null)"));
            String abrir = trechoAte(helper, indice(helper,
                    "public void abrir(final float alphaCheio, final Runnable antesDeDeslizar)"),
                    "public void fechar()");
            assertTrue("abrir devolve o scrim ao VISIVEL (toque fora vivo)",
                    abrir.contains("scrim.setVisibility(View.VISIBLE)"));
        } catch (Exception naoAlcancavel) {
            throw new AssertionError(naoAlcancavel);
        }
    }

    /**
     * Cobertura real do componente de sessao (sem replica): o contrato de licenca
     * de esconder e a maquina de estados da SessaoGaveta, que o painel e a janela
     * usam de verdade, sao exercitados aqui classe por classe.
     */
    @Test
    public void sessaoLiberaUmUnicoEsconderPorFechamento() {
        SessaoGaveta s = new SessaoGaveta();
        s.abrir();
        long ciclo = s.fecharInicio();
        assertTrue("o primeiro pedido do fechamento esconde", s.podeEsconder(ciclo, "endAction"));
        assertFalse("a reentrada no mesmo ciclo esta bloqueada",
                s.podeEsconder(ciclo, "esconderGaveta(janela)"));
        assertEquals(1, s.escondidasAplicadas());
        assertEquals(1, s.escondidasBloqueadas());
        assertEquals(SessaoGaveta.FECHADA, s.estado());
    }

    @Test
    public void sessaoInvalidaCallbackTardioDepoisDeReabrir() {
        SessaoGaveta s = new SessaoGaveta();
        s.abrir();
        long cicloVelho = s.fecharInicio();
        s.abrir();
        assertFalse("callback velho nao esconde a gaveta reaberta",
                s.podeEsconder(cicloVelho, "callback tardio"));
        long cicloNovo = s.fecharInicio();
        assertTrue("o fechamento da sessao nova tem licenca propria",
                s.podeEsconder(cicloNovo, "endAction"));
        assertEquals(1, s.escondidasAplicadas());
        assertEquals(1, s.escondidasBloqueadas());
        assertTrue("a trilha nomeia o autor bloqueado",
                trilhaTem(s, "GONE BLOQUEADO sessao=" + cicloVelho + " via callback tardio"));
    }

    @Test
    public void sessaoRecusaEscritaSemCicloEaTrilhaFicaEmAnel() {
        SessaoGaveta s = new SessaoGaveta();
        assertFalse("ciclo -1 (escrita direta) nunca esconde",
                s.podeEsconder(-1L, "escrita direta no painel"));
        s.abrir();
        for (int i = 0; i < SessaoGaveta.TRILHA_MAXIMA + 8; i++) {
            long ciclo = s.fecharInicio();
            assertTrue(s.podeEsconder(ciclo, "ciclo"));
            s.abrir();
        }
        assertEquals("a trilha e um anel limitado", SessaoGaveta.TRILHA_MAXIMA, s.trilha().size());
        assertEquals("os contadores, porem, somam tudo",
                SessaoGaveta.TRILHA_MAXIMA + 8, s.escondidasAplicadas());
        assertFalse("nada vaza segredo na trilha", trilhaContemPalavraProibida(s));
    }

    /** Um ciclo completo por rota: abrir, fechar pela origem, reabrir, interromper. */
    private static void cicloDeRota(String de, RotaDeFechamento rota) {
        CenarioGaveta c = new CenarioGaveta();
        assertFalse("a gaveta nasce escondida", c.visivel);
        assertFalse("o scrim nasce escondido (visibility=\"gone\" no layout)", c.scrimVisivel);
        c.abrir();
        c.terminarAnimacao();
        assertTrue(de + ": gaveta abriu", c.visivel && c.translationX == 0f);
        assertTrue(de + ": scrim visivel e focavel com a gaveta aberta",
                c.scrimVisivel && c.scrimClicavel && c.scrimFocavel);
        assertTrue(de + ": o gesto chegou ao alvo", rota.disparar(c));
        c.terminarAnimacao();
        assertTrue(de + ": fechamento animado escondeu painel e scrim",
                !c.visivel && !c.scrimVisivel && c.translationX == 0f);
        assertFalse(de + ": scrim nao segue focavel escondido", c.scrimFocavel);
        assertEquals(de + ": um fechamento aplicado por origem", 1, c.fechos());
        assertEquals(de + ": o ciclo aplicado ficou sem licenca de reentrada", 0,
                c.sessao.escondidasBloqueadas());
        c.abrir();
        c.terminarAnimacao();
        assertTrue(de + ": reabrir nao pode ser fechado por callback velho",
                c.visivel && c.translationX == 0f);
        assertTrue(de + ": reabrir devolveu o scrim", c.scrimVisivel && c.scrimFocavel);
        assertEquals(de + ": nenhum fecho extra de ciclo antigo", 1, c.fechos());
        c.fechar();
        c.abrir();
        c.terminarAnimacao();
        assertTrue(de + ": fechar no meio e reabrir termina aberta",
                c.visivel && c.translationX == 0f && c.scrimVisivel);
        assertEquals(de + ": fechar interrompido nao escondeu", 1, c.fechos());
        assertEquals(de + ": o callback do fechamento interrompido foi bloqueado na sessao",
                1, c.sessao.escondidasBloqueadas());
    }

    /** Origem real do fechamento; devolve true quando o evento alcanca o alvo. */
    private interface RotaDeFechamento {
        boolean disparar(CenarioGaveta gaveta);
    }

    /** Modelo JVM do animator: so a semantica do ViewPropertyAnimator; o estado e a SessaoGaveta real. */
    private static final class CenarioGaveta {

        static final int FECHADA = SessaoGaveta.FECHADA;
        static final int ANIMANDO_ABERTURA = SessaoGaveta.ANIMANDO_ABERTURA;
        static final int ABERTA = SessaoGaveta.ABERTA;
        static final int ANIMANDO_FECHAMENTO = SessaoGaveta.ANIMANDO_FECHAMENTO;

        final SessaoGaveta sessao = new SessaoGaveta();

        // "View" painel
        boolean visivel = false;
        float translationX = 0f;

        // "View" scrim: nasce gone e nao focavel no layout; clicavel sempre (a visibilidade decide).
        boolean scrimVisivel = false;
        boolean scrimFocavel = false;
        final boolean scrimClicavel = true;
        float scrimAlpha = 1f;

        // ViewPropertyAnimator: listener persiste entre corridas; endAction e por corrida.
        Runnable endAction = null;
        AnimatorFalso listener = null;
        boolean animando = false;
        boolean aberturaEmCurso = false;

        int fechos() {
            return sessao.escondidasAplicadas();
        }

        void abrir() {
            sessao.abrir();
            cancelar();
            visivel = true;
            // Callback da janela (aoAbrir): scrim focavel/acessivel com a gaveta aberta.
            scrimFocavel = true;
            postAbrir();
        }

        /** Espelho do post() do helper: scrim VISIBLE + alpha 0 antes do deslize. */
        private void postAbrir() {
            if (!sessao.emAbertura()) {
                return;
            }
            translationX = -100f;
            scrimVisivel = true;
            scrimAlpha = 0f;
            aberturaEmCurso = true;
            listener = null;
            endAction = null;
            animando = true;
        }

        void fechar() {
            if (sessao.estaAberta() || visivel) {
                fecharAnimado();
            } else {
                fecharNaHora();
            }
        }

        /** Arraste horizontal decidido pela funcao pura do produto, no mesmo caminho. */
        boolean arrastarEAfasta(float translacaoAte, float velocidadePxS) {
            float alvo = Math.min(0f, Math.max(-100f, translacaoAte));
            translationX = alvo;
            scrimAlpha = Math.max(0f, 1f * (1f + alvo / 100f));
            if (GavetaDragHelper.repouso(alvo, 100, velocidadePxS, 40f)) {
                fechar();
                return true;
            }
            translationX = 0f;
            scrimAlpha = 1f;
            return false;
        }

        private void fecharAnimado() {
            final long ciclo = sessao.fecharInicio();
            translationX = 0f;
            cancelar();
            translationX = -100f;
            final Runnable acao = new Runnable() {
                @Override
                public void run() {
                    // Licenca real da SessaoGaveta do produto: uma vez por ciclo.
                    if (!sessao.podeEsconder(ciclo, "modelo endAction")) {
                        return;
                    }
                    translationX = 0f;
                    visivel = false;
                    scrimVisivel = false;
                    scrimFocavel = false;
                    scrimAlpha = 1f;
                }
            };
            endAction = acao;
            listener = new AnimatorFalso() {
                @Override
                void onEnd() {
                    acao.run();
                }
            };
            animando = true;
        }

        private void fecharNaHora() {
            sessao.fecharSemAbertura();
            cancelar();
            translationX = 0f;
            visivel = false;
            scrimVisivel = false;
            scrimFocavel = false;
            scrimAlpha = 1f;
        }

        private void cancelar() {
            boolean rodava = animando;
            animando = false;
            aberturaEmCurso = false;
            if (rodava && listener != null) {
                listener.onEnd();   // cancel nao dispara onAnimationEnd; corrida nova limpa
            }
        }

        /** Chegada natural da animacao em curso (endAction vence o listener). */
        void terminarAnimacao() {
            if (!animando) {
                return;
            }
            animando = false;
            translationX = 0f;
            if (aberturaEmCurso) {
                aberturaEmCurso = false;
                scrimAlpha = 1f;   // o alpha do scrim esmaece na corrida da abertura
            }
            if (endAction != null) {
                endAction.run();
            } else if (listener != null) {
                listener.onEnd();
            }
        }
    }

    private abstract static class AnimatorFalso {
        abstract void onEnd();
    }

    private static boolean trilhaTem(SessaoGaveta s, String agulha) {
        for (String linha : s.trilha()) {
            if (linha.contains(agulha)) {
                return true;
            }
        }
        return false;
    }

    private static boolean trilhaContemPalavraProibida(SessaoGaveta s) {
        String[] vetadas = {"token", "secret", "senha", "chave", "porta"};
        for (String linha : s.trilha()) {
            for (String vedada : vetadas) {
                if (linha.contains(vedada)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int ultimoAbertura(String[] linhas, int n) {
        for (int k = n; k >= 0; k--) {
            String t = linhas[k].trim();
            if (t.startsWith("<") && !t.startsWith("</")) {
                return k;
            }
        }
        return 0;
    }

    private static String nomeDaTag(String linha) {
        String t = linha.trim();
        int fim = t.indexOf(' ');
        int corte = fim < 0 ? t.length() : fim;
        return t.substring(1, corte).replace("/", "");
    }

    private static int indice(String texto, String agulha) {
        return texto.indexOf(agulha);
    }

    private static String trechoAte(String texto, int inicio, String marcador) {
        int fim = texto.indexOf(marcador, inicio);
        return fim < 0 ? texto.substring(inicio) : texto.substring(inicio, fim);
    }

    private static String ler(String relativo) throws Exception {
        return new String(Files.readAllBytes(caminho(relativo).toPath()), StandardCharsets.UTF_8);
    }

    private static File caminho(String relativo) {
        return new File(raizDoProjeto(), relativo);
    }

    private static File raizDoProjeto() {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "src/main/res/values/strings.xml").isFile()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("nao encontrei a raiz do modulo a partir de " + new File("").getAbsolutePath());
    }
}
