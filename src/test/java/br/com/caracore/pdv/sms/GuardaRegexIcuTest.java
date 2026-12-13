// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A bandeira (?U) e a flag UNICODE_CHARACTER_CLASS dentro de Pattern.compile
 * derrubam o motor ICU do Android no carregamento da classe (o app fecha antes
 * de qualquer tela). A JVM aceita as duas e nunca reproduz o defeito, entao a
 * guarda le os arquivos fonte, retira comentarios e recusa qualquer ocorrencia
 * no codigo. Os tokens proibidos ficam fragmentados aqui para nao contaminar a
 * propria varredura; a prova de que ela pega um arquivo plantado esta no terceiro
 * teste.
 */
public class GuardaRegexIcuTest {

    private static final String BANDEIRA_UNICODE = "(?" + "U)";
    private static final String FLAG_IGUAL = "UNICODE_" + "CHARACTER_CLASS";

    @Test
    public void nenhumCodigoFonteCarregaAsBandirasQueQuebramOIcu() throws IOException {
        List<Path> fontes = fontesJava();
        assertTrue("a varredura nao achou fontes: a guarda parou de valer", fontes.size() > 1);
        boolean achouOAlvo = false;
        List<String> ofensores = new ArrayList<>();
        for (Path arquivo : fontes) {
            if (arquivo.getFileName().toString().equals("EmailEnvelope.java")) {
                achouOAlvo = true;
            }
            List<String> achados = varredura(arquivo);
            ofensores.addAll(achados);
        }
        assertTrue("o arquivo que motivou a guarda sumiu da varredura", achouOAlvo);
        assertTrue("bandeira que o ICU do Android rejeita no codigo: " + ofensores,
                ofensores.isEmpty());
    }

    /** Prova de mutacao: a guarda reprova o que ela promete reprovar e limpa comentario. */
    @Test
    public void aVarreduraReprovaUmArquivoPlantadoELimpaComentario() throws IOException {
        Path planta = Files.createTempFile("guarda-icu", ".java");
        try {
            gravar(planta, "class Planta {\r\n"
                    + "    java.util.regex.Pattern p = java.util.regex.Pattern.compile(\""
                    + BANDEIRA_UNICODE + "x\");\r\n}\r\n");
            assertFalse("a bandeira plantada no codigo passou", varredura(planta).isEmpty());

            gravar(planta, "class Planta {\r\n"
                    + "    int f = java.util.regex.Pattern." + FLAG_IGUAL + ";\r\n}\r\n");
            assertFalse("a flag plantada no codigo passou", varredura(planta).isEmpty());

            gravar(planta, "// apenas um comentario citando " + BANDEIRA_UNICODE + " e " + FLAG_IGUAL + "\r\n"
                    + "class Limpa {\r\n"
                    + "    /* tambem " + BANDEIRA_UNICODE + " */\r\n"
                    + "    java.util.regex.Pattern p = java.util.regex.Pattern.compile(\"\\\\s\");\r\n}\r\n");
            assertTrue("comentario virou ofensor: " + varredura(planta),
                    varredura(planta).isEmpty());
        } finally {
            Files.deleteIfExists(planta);
        }
    }

    /** A guarda so vale se enxerga o padrao que causou o crash no aparelho. */
    @Test
    public void aGuardaLeAPadraoRealDoEmailEnvelopeSemBandeiraInterna() throws Exception {
        java.lang.reflect.Field campo = EmailEnvelope.class.getDeclaredField("TODA_LACUNA");
        campo.setAccessible(true);
        String fonte = ((java.util.regex.Pattern) campo.get(null)).pattern();
        assertFalse("bandeira interna em regex derruba o motor ICU do Android: " + fonte,
                fonte.contains(BANDEIRA_UNICODE));
    }

    // ------------------------------------------------------------------ miudezas

    private static void gravar(Path arquivo, String texto) throws IOException {
        Files.write(arquivo, texto.getBytes(StandardCharsets.US_ASCII));
    }

    private static List<Path> fontesJava() throws IOException {
        List<Path> arquivos = new ArrayList<>();
        Path raiz = Paths.get("src");
        Path principal = raiz.resolve(Paths.get("main", "java"));
        Path teste = raiz.resolve(Paths.get("test", "java"));
        try (Stream<Path> fluxo = Files.walk(raiz)) {
            fluxo.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> p.startsWith(principal) || p.startsWith(teste))
                    .sorted()
                    .forEach(arquivos::add);
        }
        return arquivos;
    }

    /** As ocorrencias proibidas do codigo do arquivo, sem comentarios nem literals de texto solto. */
    private static List<String> varredura(Path arquivo) throws IOException {
        String codigo = semComentarios(new String(Files.readAllBytes(arquivo), StandardCharsets.UTF_8));
        List<String> ofensores = new ArrayList<>();
        if (codigo.contains(BANDEIRA_UNICODE)) {
            ofensores.add(arquivo + ": tem " + BANDEIRA_UNICODE + " no codigo");
        }
        if (codigo.contains(FLAG_IGUAL)) {
            ofensores.add(arquivo + ": tem " + FLAG_IGUAL + " no codigo");
        }
        return ofensores;
    }

    /**
     * Retira comentario de linha e de bloco sem tocar em string nem em char: o
     * que sobra e o codigo de verdade, e um "?U" dentro de literal continua valendo.
     */
    private static String semComentarios(String fonte) {
        StringBuilder saida = new StringBuilder();
        boolean emString = false;
        boolean emChar = false;
        boolean emLinha = false;
        boolean emBloco = false;
        for (int i = 0; i < fonte.length(); i++) {
            char c = fonte.charAt(i);
            char prox = i + 1 < fonte.length() ? fonte.charAt(i + 1) : '\0';
            if (emLinha) {
                if (c == '\n') {
                    emLinha = false;
                    saida.append(c);
                }
                continue;
            }
            if (emBloco) {
                if (c == '*' && prox == '/') {
                    emBloco = false;
                    i++;
                }
                continue;
            }
            if (emString) {
                saida.append(c);
                if (c == '\\' && prox != '\0') {
                    saida.append(prox);
                    i++;
                } else if (c == '"') {
                    emString = false;
                }
                continue;
            }
            if (emChar) {
                if (c == '\\' && prox != '\0') {
                    i++;
                } else if (c == '\'') {
                    emChar = false;
                }
                continue;
            }
            if (c == '"') {
                emString = true;
                saida.append(c);
            } else if (c == '\'') {
                emChar = true;
            } else if (c == '/' && prox == '/') {
                emLinha = true;
                i++;
            } else if (c == '/' && prox == '*') {
                emBloco = true;
                i++;
            } else {
                saida.append(c);
            }
        }
        return saida.toString();
    }
}