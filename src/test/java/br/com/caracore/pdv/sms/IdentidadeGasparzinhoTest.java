package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

/**
 * Guarda visual do corte 1.8: a identidade do Gasparzinho (rotulos, cor de fundo
 * do icone e artes pinadas por SHA-256) nao pode regredir para a arte antiga do
 * Gaspar sem que alguem perceba. O teste le os arquivos tal como estao no repositorio,
 * entao ele pega troca de string, troca de cor, sumico de arte e volta da arte verde.
 *
 * Os hash abaixo sao os ativos validados no corte (mismos bytes do pacote 2.0).
 */
public class IdentidadeGasparzinhoTest {

    private static final String HASH_MASCOTE =
            "7dc2ca81ffa2cc5ccba30f464b02d6a8df6afcc6cca5744c7548d4ab4cc1a8b3";

    /** Arte de launcher pinada: caminho relativo -> SHA-256 esperado. */
    private static Map<String, String> artesPinadas() {
        Map<String, String> pin = new LinkedHashMap<String, String>();
        pin.put("src/main/res/mipmap-hdpi/ic_launcher.png",
                "f725889088131d44a9eb9d14b778c6f468591f8772453eac1522ba1341694df1");
        pin.put("src/main/res/mipmap-hdpi/ic_launcher_foreground.png",
                "514a7db79858d794bdc01837191ac00f91f96073b28adf6a856d9c28ed2046b0");
        pin.put("src/main/res/mipmap-hdpi/ic_launcher_round.png",
                "5ac6cce1c6e085cfa701576abe2526454e97eb2fa646509fd485d73bbb9662e7");
        pin.put("src/main/res/mipmap-mdpi/ic_launcher.png",
                "f39a528483ad5e0a0be6dd16ad74d5c7900a5c82d01098a11a41311dc304bea8");
        pin.put("src/main/res/mipmap-mdpi/ic_launcher_foreground.png",
                "feab1c62e528e8e7d86e957214018e1e63ebdf604f7938491f340ad9458896f3");
        pin.put("src/main/res/mipmap-mdpi/ic_launcher_round.png",
                "ca344f9e9677c4af23a3b300acd272dd1c4b74469e559702ba470351d6c21baf");
        pin.put("src/main/res/mipmap-xhdpi/ic_launcher.png",
                "8236e21f77932a87af3123a9669b3783d1b8ea89fd99a2ac3e6cce71abcfc23d");
        pin.put("src/main/res/mipmap-xhdpi/ic_launcher_foreground.png",
                "22775da36c7490ba8779013f9ee74c124486a72c0aeffbefbc637a7c32802e28");
        pin.put("src/main/res/mipmap-xhdpi/ic_launcher_round.png",
                "f1fd7e9cdf38051557ea7c228f6e965277fa8025bd03769a652300a2cd3240d7");
        pin.put("src/main/res/mipmap-xxhdpi/ic_launcher.png",
                "93fc8c32bf72118d93b82c07affb4c97e5d93f14540f21e42f3d414b74946a29");
        pin.put("src/main/res/mipmap-xxhdpi/ic_launcher_foreground.png",
                "91cea4c2e4bc5aa30193b3fd2987bd140e50495a225c258ceb60968fc8542e8e");
        pin.put("src/main/res/mipmap-xxhdpi/ic_launcher_round.png",
                "9eeabaac4be253cf8b3e1ebd72469e0ac0b5d7c36781092c96ee6d2387a2377f");
        pin.put("src/main/res/mipmap-xxxhdpi/ic_launcher.png",
                "decfda1bb46e76fcd77295c322804d7100900712eb6dd5fa8ffbe7a865163b03");
        pin.put("src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png",
                "f27e5e00b5047a156fda0f36e8fdd98ac8ee140c5e3b42051c599a19a978a8b0");
        pin.put("src/main/res/mipmap-xxxhdpi/ic_launcher_round.png",
                "341d37b09fca1a4d46ce52f89f36194b4ae5583c3449a5e56bac74641f69084b");
        pin.put("src/main/res/drawable-nodpi/gasparzinho_mascote.png", HASH_MASCOTE);
        return pin;
    }

    @Test
    public void rotulosDizemGasparzinho() throws Exception {
        String strings = ler("src/main/res/values/strings.xml");
        assertTrue("o nome do app tem de ser Gasparzinho",
                strings.contains("<string name=\"app_name\">Gasparzinho</string>"));
        assertTrue("o titulo da marca na tela tem de ser Gasparzinho",
                strings.contains("<string name=\"config_marca_titulo\">Gasparzinho</string>"));
    }

    @Test
    public void fundoDoIconeEhGrafiteDoGasparzinho() throws Exception {
        String colors = ler("src/main/res/values/colors.xml");
        assertTrue("o fundo do icone adaptativo e grafite profundo, nao branco",
                colors.contains("<color name=\"ic_launcher_background\">#1E293B</color>"));
    }

    @Test
    public void artesDoGasparzinhoEstaoNoLugar() throws Exception {
        for (Map.Entry<String, String> arte : artesPinadas().entrySet()) {
            File arquivo = caminho(arte.getKey());
            assertTrue("a arte sumiu do corte: " + arte.getKey(), arquivo.isFile());
            assertEquals("a arte nao e a do Gasparzinho validado no corte: " + arte.getKey(),
                    arte.getValue(), sha256(arquivo));
        }
    }

    @Test
    public void xmlAdaptativoDoIconeContinuaPresente() throws Exception {
        assertTrue("falta o icone adaptativo", caminho("src/main/res/mipmap-anydpi-v26/ic_launcher.xml").isFile());
        assertTrue("falta o icone adaptativo redondo",
                caminho("src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml").isFile());
    }

    @Test
    public void duplicidadeResidualDeMascoteFoiRemovida() throws Exception {
        assertFalse("gaspar_mascote.png voltou e a tela ja aponta para o nome novo",
                caminho("src/main/res/drawable-nodpi/gaspar_mascote.png").isFile());
        String config = ler("src/main/res/layout/activity_config.xml");
        String confirmacao = ler("src/main/res/layout/activity_confirmation.xml");
        String wifi = ler("src/main/res/layout/activity_wifi.xml");
        for (String layout : new String[] {config, confirmacao, wifi}) {
            assertFalse("layout ainda aponta para a mascote antiga",
                    layout.contains("@drawable/gaspar_mascote"));
            assertTrue("layout tem de apontar explicitamente para a mascote nova",
                    layout.contains("@drawable/gasparzinho_mascote"));
        }
    }

    private static File caminho(String relativo) {
        return new File(raizDoProjeto(), relativo);
    }

    private static String ler(String relativo) throws Exception {
        return new String(Files.readAllBytes(caminho(relativo).toPath()), StandardCharsets.UTF_8);
    }

    /** Sobe a partir do diretorio de execucao ate achar src/main/res, pois o Gradle
     *  pode rodar o teste de fora da raiz do modulo. */
    private static File raizDoProjeto() {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            if (new File(dir, "src/main/res/values/colors.xml").isFile()) {
                return dir;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("nao encontrei a raiz do modulo a partir de " + new File("").getAbsolutePath());
    }

    private static String sha256(File arquivo) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hex = digest.digest(Files.readAllBytes(arquivo.toPath()));
        StringBuilder sb = new StringBuilder(hex.length * 2);
        for (byte b : hex) {
            String par = Integer.toHexString(b & 0xFF);
            if (par.length() == 1) {
                sb.append('0');
            }
            sb.append(par);
        }
        return sb.toString();
    }
}
