// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A guarda da ponte de e-mail, conferida sobre um mapa na memoria. O que importa
 * aqui e o que o celular nao pode perder quando o android mata o servico: ate onde
 * a caixa foi lido, qual recado espera pareamento e quais carimbos ja abriram.
 * E o que nao pode acontecer: a guarda cheia deitar fora o pedido mais novo, ou uma
 * linha estragada travar a volta inteira.
 */
public class EmailMemoriaTest {
    /** A cifra da maquina, no mesmo formato da do Keystore do celular. */
    private static final CifraDaBanca CIFRA = new CifraDaBanca("chave-do-aparelho");

    /** O mesmo contrato do SharedPreferences, so que na maquina de testes. */
    private static final class Guarda implements ChaveValor {
        final Map<String, String> valores = new HashMap<>();
        int escritas;

        @Override
        public String texto(String chave) {
            return valores.get(chave);
        }

        @Override
        public void gravarTexto(String chave, String valor) {
            escritas++;
            if (valor == null) {
                valores.remove(chave);
            } else {
                valores.put(chave, valor);
            }
        }
    }

    @Test
    public void comecaSemNadaLido() {
        EmailMemoria guarda = new EmailMemoria(new Guarda(), CIFRA);
        assertEquals(0, guarda.ultimoUid());
        assertEquals(0, guarda.uidPendente());
        assertTrue(guarda.precisaRecuperarHistorico());
        assertFalse(guarda.jaLido("<pdv-0001@gaspar.local>"));
    }

    @Test
    public void soOUidMaisAltoFicaMarcado() {
        Guarda store = new Guarda();
        EmailMemoria guarda = new EmailMemoria(store, CIFRA);
        int escritas = store.escritas;
        guarda.marcarUid(7);
        guarda.marcarUid(3);
        assertEquals(7, guarda.ultimoUid());
        assertEquals("a caixa passa a procurar depois do ultimo lido", "7", store.texto("gaspar.email.uid"));
        assertEquals("o uid mais baixo nao reescreve nada", escritas + 1, store.escritas);
        assertEquals("o reinicio lee o mesmo numero", 7, new EmailMemoria(store, CIFRA).ultimoUid());
    }

    @Test
    public void uidSemPareamentoEARecuperacaoSobrevivemAoReinicio() {
        Guarda store = new Guarda();
        EmailMemoria memoria = new EmailMemoria(store, CIFRA);
        memoria.marcarUid(7);
        memoria.marcarUidPendente(7);
        EmailMemoria depois = new EmailMemoria(store, CIFRA);

        assertEquals(7, depois.ultimoUid());
        assertEquals(7, depois.uidPendente());
        assertTrue(depois.precisaRecuperarHistorico());
        depois.marcarRecuperacaoConcluida();
        depois.limparUidPendente();

        EmailMemoria recuperada = new EmailMemoria(store, CIFRA);
        assertFalse(recuperada.precisaRecuperarHistorico());
        assertEquals(0, recuperada.uidPendente());
    }

    @Test
    public void oCarimboSobreviveAoReinicioDoServico() {
        Guarda store = new Guarda();
        new EmailMemoria(store, CIFRA).marcarLido("<pdv-0001@gaspar.local>");
        EmailMemoria depois = new EmailMemoria(store, CIFRA);
        assertTrue("o recado aberto nao pode virar pedido duas vezes",
                depois.jaLido("<pdv-0001@gaspar.local>"));
        assertFalse(depois.jaLido("<pdv-0002@gaspar.local>"));
    }

    @Test
    public void carimboRepetidoNaoDobraAGuarda() {
        EmailMemoria guarda = new EmailMemoria(new Guarda(), CIFRA);
        guarda.marcarLido("<pdv-0001@gaspar.local>");
        guarda.marcarLido("<pdv-0001@gaspar.local>");
        assertEquals(1, guarda.carimbosGuardados());
    }

    @Test
    public void carimboVazioONaoAberto() {
        EmailMemoria guarda = new EmailMemoria(new Guarda(), CIFRA);
        guarda.marcarLido(null);
        guarda.marcarLido("   ");
        guarda.marcarLido("<pdv-\n0001@gaspar.local>");
        assertEquals("o separador da guarda nao pode entrar no carimbo", 1, guarda.carimbosGuardados());
        assertTrue(guarda.jaLido("<pdv- 0001@gaspar.local>"));
    }

    @Test
    public void osCarimbosMaisVelhosSaoOsPrimeirosACairem() {
        EmailMemoria guarda = new EmailMemoria(new Guarda(), CIFRA);
        for (int i = 0; i <= EmailMemoria.LIMITE_CARIMBOS; i++) {
            guarda.marcarLido("<pdv-" + i + "@gaspar.local>");
        }
        assertEquals(EmailMemoria.LIMITE_CARIMBOS, guarda.carimbosGuardados());
        assertFalse("o mais velho saiu", guarda.jaLido("<pdv-0@gaspar.local>"));
        assertTrue("o mais novo ficou",
                guarda.jaLido("<pdv-" + EmailMemoria.LIMITE_CARIMBOS + "@gaspar.local>"));
    }

    @Test
    public void linhasVaziasNaoContamComoCarimbo() {
        Guarda store = new Guarda();
        store.valores.put("gaspar.email.carimbos", "\n\n<pdv-0001@gaspar.local>\n\n");
        EmailMemoria depois = new EmailMemoria(store, CIFRA);
        assertEquals("a linha em branco nao vira carimbo", 1, depois.carimbosGuardados());
        assertTrue(depois.jaLido("<pdv-0001@gaspar.local>"));
        depois.marcarLido("<pdv-0002@gaspar.local>");
        assertEquals("a escrita reordena a guarda sem lacunas",
                "<pdv-0001@gaspar.local>\n<pdv-0002@gaspar.local>", store.texto("gaspar.email.carimbos"));
    }
}
