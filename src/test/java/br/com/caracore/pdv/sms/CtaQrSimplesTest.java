package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * A tela principal do Gasparzinho e um caminho de ligacao, nao um painel tecnico.
 * Estes casos travam, por leitura do layout e da janela:
 *
 * 1. o CTA "Ler QR do Gaspar" e o botao solidario da primeira dobra, antes do
 *    interruptor de controle, e segue apontando para ScanSetupActivity;
 * 2. o pareamento manual e uma saida discreta atras de um botao, escondida por
 *    padrao;
 * 3. os campos tecnicos (token cru, chave do gateway, licenca, porta) moram so
 *    dentro do bloco "opcoes tecnicas", tambem escondido por padrao;
 * 4. desvincular limpa o segredo, para o servico de escuta e repinta o estado.
 */
public class CtaQrSimplesTest {

    private static final String LAYOUT = "src/main/res/layout/activity_config.xml";
    private static final String JANELA = "src/main/java/br/com/caracore/pdv/sms/ConfigActivity.java";

    @Test
    public void ctaQrEOPrimeiroBotaoSolidoDaTela() throws Exception {
        String layout = ler(LAYOUT);
        int qr = indice(layout, "@+id/btnSetupQr");
        int controle = indice(layout, "@+id/switchAtivo");
        int ajuda = indice(layout, "Precisa de ajuda");
        int token = indice(layout, "@+id/textBackupToken");
        int toggle = indice(layout, "@+id/btnOpcoesTecnicasToggle");
        int card = indice(layout, "@+id/cardTecnicas");
        assertTrue("o botao de QR continua na tela", qr > 0);
        assertTrue("o QR vem antes do interruptor de controle (primeira dobra)", qr < controle);
        assertTrue("o token cru do backup nao pode ficar antes da ajuda", token > ajuda);
        assertTrue("o botao visivel de opcoes tecnicas fica no fim da lista, atras da ajuda",
                layout.indexOf("@+id/btnOpcoesTecnicasToggleVisible") > ajuda);
        assertTrue("a ancora oculta existe para a gaveta", toggle > qr);
        assertTrue("as opcoes tecnicas nascem escondidas", card > toggle);
        String bloco = trechoAte(layout, qr, "/>", "</Button>");
        assertFalse("o CTA nao pode nascer escondido", bloco.contains("visibility=\"gone\""));
        assertFalse("o CTA nao pode virar botao de barra discreto",
                bloco.contains("buttonBarButtonStyle"));
    }

    @Test
    public void rotuloDoCtaEQRDoGaspar() throws Exception {
        String strings = ler("src/main/res/values/strings.xml");
        int inicio = strings.indexOf("<string name=\"config_setup_qr_btn\">");
        assertTrue(inicio >= 0);
        String valor = strings.substring(inicio + "<string name=\"config_setup_qr_btn\">".length(),
                strings.indexOf("</string>", inicio));
        assertEqualsSemEspacos("Ler QR do Gaspar", valor);
    }

    @Test
    public void gatilhoDoQrContinuaLigadoAoScan() throws Exception {
        String janela = ler(JANELA);
        assertTrue("o clique do CTA tem de abrir ScanSetupActivity",
                janela.contains("new Intent(ConfigActivity.this, ScanSetupActivity.class)"));
        assertTrue("a janela continua localizando o botao pelo id",
                janela.contains("R.id.btnSetupQr"));
    }

    @Test
    public void pareamentoManualFicaEscondidoPorPadrao() throws Exception {
        String layout = ler(LAYOUT);
        int card = indice(layout, "@+id/cardParearManual");
        assertTrue("existe a saida de pareamento manual", card > 0);
        String abertura = trechoAte(layout, card, ">");
        assertTrue("o pareamento manual nasce escondido", abertura.contains("visibility=\"gone\""));
        assertTrue("existe o botao discreto que abre o pareamento manual",
                layout.contains("@+id/btnParearManualToggle"));
        assertTrue("o rotulo do pareamento manual existe nas strings",
                ler("src/main/res/values/strings.xml").contains("Parear manualmente"));
    }

    @Test
    public void ruidoTecnicoFicaNasOpcoesTecnicas() throws Exception {
        String layout = ler(LAYOUT);
        int card = indice(layout, "@+id/cardTecnicas");
        assertTrue("existe o bloco de opcoes tecnicas", card > 0);
        String abertura = trechoAte(layout, card, ">");
        assertTrue("as opcoes tecnicas nascem escondidas", abertura.contains("visibility=\"gone\""));
        int ultimoAbre = layout.lastIndexOf("<LinearLayout");
        int fecha = ultimoAbre > card ? layout.indexOf("</LinearLayout>", ultimoAbre) : -1;
        assertTrue("o card tecnico tem de fechar", fecha > card);
        String[] idsTecnicos = {
            "@+id/textBackupToken", "@+id/btnCopiarToken",
            "@+id/editGatewaySecretTech", "@+id/cardStatusLicenca", "@+id/btnVerificarUsb"
        };
        for (String id : idsTecnicos) {
            int lugar = indice(layout, id);
            assertTrue(id + " continua existindo", lugar > card);
            assertTrue(id + " tem de morar dentro do bloco escondido (ate " + fecha + ")",
                    lugar < fecha);
        }
        int qr = indice(layout, "@+id/btnSetupQr");
        int token = indice(layout, "@+id/textBackupToken");
        assertTrue("o token cru do backup nao pode ficar na primeira dobra", token > qr);
    }

    @Test
    public void desvincularLimpaESomeAcao() throws Exception {
        String janela = ler(JANELA);
        int metodo = indice(janela, "private void desvincularComputador()");
        assertTrue("desvincular existe na janela", metodo > 0);
        String corpo = trechoAte(janela, metodo, "PdvSmsLogger");
        assertTrue("desvincular limpa o segredo", corpo.contains("setGatewaySharedSecret(null)"));
        assertTrue("desvincular para o servico de escuta",
                corpo.contains("stopService(new Intent(this, GatewayListenerService.class))"));
        assertTrue("desvincular repinta o estado do vinculo", corpo.contains("atualizarVinculo()"));
        assertTrue("a acao de desvincular e oferecida na tela",
                janela.contains("R.id.btnDesvincular"));
        assertTrue("o estado do vinculo e repintado ao voltar do scan",
                corpo.contains("atualizarVinculo") && janela.contains("onResume"));
    }

    @Test
    public void confirmacaoSimplesSubstituiPayloadsNaPrimeiraDobra() throws Exception {
        String strings = ler("src/main/res/values/strings.xml");
        assertTrue("ha frase simples de vinculo ativo",
                strings.contains("<string name=\"config_vinculo_ativo\">"));
        assertTrue("ha frase simples de vinculo ausente",
                strings.contains("<string name=\"config_vinculo_inativo\">"));
        assertTrue("a desvinculacao tem rotulo proprio",
                strings.contains("<string name=\"config_btn_desvincular\">"));
        String layout = ler(LAYOUT);
        int qr = indice(layout, "@+id/btnSetupQr");
        String primeiraDobra = layout.substring(0, qr);
        assertFalse("a primeira dobra nao expoe a chave Base64 crua",
                primeiraDobra.contains("config_gateway_hint"));
        assertFalse("a primeira dobra nao expoe o campo de segredo",
                primeiraDobra.contains("editGatewaySecret"));
    }

    private static void assertEqualsSemEspacos(String esperado, String achado) {
        String a = esperado.trim().replaceAll("\\s+", " ");
        String b = achado.trim().replaceAll("\\s+", " ");
        if (!a.equals(b)) {
            throw new AssertionError("esperado [" + a + "] achado [" + b + "]");
        }
    }

    private static int indice(String texto, String agulha) {
        return texto.indexOf(agulha);
    }

    private static String trechoAte(String texto, int inicio, String... marcadores) {
        int melhor = -1;
        for (String marcador : marcadores) {
            int fim = texto.indexOf(marcador, inicio);
            if (fim >= 0 && (melhor < 0 || fim < melhor)) {
                melhor = fim;
            }
        }
        return melhor < 0 ? texto.substring(inicio) : texto.substring(inicio, melhor);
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
