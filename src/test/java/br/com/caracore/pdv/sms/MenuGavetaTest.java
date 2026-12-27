package br.com.caracore.pdv.sms;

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
        assertTrue("a camada scrim existe separada, clicavel e escondida por padrao",
                trechoAte(layout, indice(layout, "@+id/drawerScrim"), ">").contains("clickable=\"true\""));
        String janela = ler(JANELA);
        assertTrue("a janela limita a largura da gaveta em pixels",
                janela.contains("private void aplicarLimiteDeLarguraDaGaveta()"));
        String metodo = trechoAte(janela, indice(janela, "private void aplicarLimiteDeLarguraDaGaveta()"),
                "private void abrirGaveta()");
        assertTrue("o teto reserva uma faixa visivel de 56dp", metodo.contains("56f * densidade"));
        assertTrue("o teto usa a largura real da tela", metodo.contains("larguraTela - reservaBorda"));
        assertTrue("o teto fica na faixa de mercado 264-320dp",
                metodo.contains("320f * densidade") && metodo.contains("264f * densidade"));
        assertTrue("abrir aplica o teto antes de animar",
                trechoAte(janela, indice(janela, "private void abrirGaveta()"), "private void fecharGaveta()")
                        .contains("aplicarLimiteDeLarguraDaGaveta()"));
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
                helper.contains("aoFecharPorArraste.run()"));
        String janela = ler(JANELA);
        assertTrue("a janela vincula o scrim ao painel", janela.contains("vincularScrim("));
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
        int esconder = indice(janela, "private void esconderGaveta()");
        String corpoEsconder = trechoAte(janela, esconder, "rotuloGavetaFechada");
        assertTrue("esconder poe o painel em GONE",
                corpoEsconder.contains("drawerPanel.setVisibility(View.GONE)"));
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
