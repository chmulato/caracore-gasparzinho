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
        String abertura = trechoAte(layout, panel, ">");
        assertTrue("a gaveta nasce escondida", abertura.contains("visibility=\"gone\""));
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
    public void fechamentoLimpoPorVoltarEScrim() throws Exception {
        String janela = ler(JANELA);
        int back = indice(janela, "public void onBackPressed()");
        assertTrue("a janela intercepta o voltar", back > 0);
        String corpo = trechoAte(janela, back, "super.onBackPressed");
        assertTrue("voltar fecha a gaveta aberta em vez de sair", corpo.contains("fecharGaveta()"));
        int fechar = indice(janela, "private void fecharGaveta()");
        String corpoFechar = trechoAte(janela, fechar, "onBackPressed");
        assertTrue("fechar esconde o painel", corpoFechar.contains("View.GONE"));
        assertTrue("fechar devolve o rotulo do botao para abrir",
                corpoFechar.contains("R.string.menu_abrir"));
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
