package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * O QR de pareamento e gratuito por decisao de produto: quem controla assinatura
 * e o PDV, nunca o celular. Estes casos travam tres coisas:
 *
 * 1. o payload de setup e lido SEM licenca (5 campos ou 6 com o ultimo vazio),
 *    entao um QR gerado por qualquer Gaspar pareia o celular na mesma;
 * 2. a rota do scan nao consulta estado de licenca (nem hoje, nem se alguem
 *    reintroduzir a trava no fonte);
 * 3. o rotulo do botao nao anuncia barra premium.
 */
public class QrSetupLivreTest {

    @Test
    public void payloadDeCincoCamposSemLicencaEValido() {
        SetupPayload p = SetupPayload.parse("CARACORE-SETUP|192.168.15.22|8766|Q2hhdg==|tok-123");
        assertNotNull("QR sem licenca tem de ser aceito", p);
        assertEquals("192.168.15.22", p.ip);
        assertEquals(8766, p.port);
        assertEquals("Q2hhdg==", p.keyBase64);
        assertEquals("tok-123", p.setupToken);
        assertNull("sem sexto campo nao ha licencia", p.licenseToken);
    }

    @Test
    public void payloadComLicencaVaziaContinuaLendoOsQuatroPrimeros() {
        SetupPayload p = SetupPayload.parse("CARACORE-SETUP|10.0.0.9|8080|a2V5|tk|");
        assertNotNull(p);
        assertEquals("http://10.0.0.9:8080", p.baseUrl());
        assertNull("licenca vazia vira null, nao bloqueio", p.licenseToken);
    }

    @Test
    public void payloadComLicencaPreenchidaEAplicadaComoExtra() {
        SetupPayload p = SetupPayload.parse("CARACORE-SETUP|10.0.0.9|8080|a2V5|tk|CC-202612-abcd1234");
        assertNotNull(p);
        assertEquals("CC-202612-abcd1234", p.licenseToken);
    }

    @Test
    public void rotaDoScanNaoConsultaLicenca() throws Exception {
        String fonte = ler("src/main/java/br/com/caracore/pdv/sms/ScanSetupActivity.java");
        assertFalse("o scan de QR nao pode depender de estado de licencia",
                fonte.contains("isLicencaValida"));
        assertFalse("o caminho do QR nao pode exigir chave digitada",
                fonte.contains("getChaveLicenca"));
    }

    @Test
    public void rotuloDoBotaoQrNaoAnunciaPremium() throws Exception {
        String strings = ler("src/main/res/values/strings.xml");
        int inicio = strings.indexOf("<string name=\"config_setup_qr_btn\">");
        assertTrue("o botao de QR continua na tela", inicio >= 0);
        int fim = strings.indexOf("</string>", inicio);
        String valor = strings.substring(inicio + "<string name=\"config_setup_qr_btn\">".length(), fim);
        assertFalse("a entrada do QR nao pode ter barra premium: " + valor, valor.contains("Premium"));
        assertTrue("o botao ainda diz que e por QR Code: " + valor, valor.contains("QR Code"));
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
