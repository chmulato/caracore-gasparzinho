// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A ordem dos portoes e o contrato dos dois canais: o que o PC (motorista android_lan)
 * e o que a ponte de e-mail esperam ler como recusa. Mudar a ordem muda o veredito
 * do lado de la, entao cada portao tem seu teste e cada recusa early tem de provar
 * que nao consumiu cota nem mexeu no radio.
 */
public class SmsDispatchTest {

    private static final String ID = "pdv-0001";
    private static final String ORIGEM = "PDV";
    private static final String NUMERO = "+55 (41) 99999-8888";
    // O celular so tira espaco, parenteses e traco: o sinal de mais do codigo do pais fica.
    private static final String NUMERO_LIMPO = "+5541999998888";
    private static final String TEXTO = "Sua nota fiscal 77 esta pronta.";
    /** Um emoji escrito como par surrogate: dois caracteres UTF-16, um so para a barra. */
    private static final String EMOJI = "\uD83D\uDE00";

    private static final class Fila implements SmsDispatch.Estado {
        boolean ativo = true;
        boolean conhecido = false;
        long ultimaSequencia = 0L;
        boolean cotaLibera = true;
        boolean permissao = true;

        int cotasConsumidas = 0;
        final List<String> registrados = new ArrayList<>();
        final Set<String> idsConhecidos = new HashSet<>();
        /** As origens que passaram pelos portoes, na ordem, para conferir o isolamento. */
        final List<String> origens = new ArrayList<>();

        @Override
        public boolean ativo() {
            return ativo;
        }

        @Override
        public boolean jaConhecido(String origem, String jobId) {
            return conhecido || idsConhecidos.contains(jobId);
        }

        @Override
        public long ultimaSequencia(String origem) {
            return ultimaSequencia;
        }

        @Override
        public boolean consumirCota(String origem) {
            origens.add("cota:" + origem);
            cotasConsumidas++;
            return cotaLibera;
        }

        @Override
        public boolean podeEnviarSms() {
            return permissao;
        }

        @Override
        public void registrar(String origem, String jobId, long sequencia) {
            registrados.add(jobId + "@" + sequencia);
            origens.add("reg:" + origem);
            idsConhecidos.add(jobId);
            if (sequencia > 0) {
                ultimaSequencia = sequencia;
            }
        }
    }

    private static final class Radio implements SmsDispatch.Radio {
        final List<String> enviadas = new ArrayList<>();
        Exception quebra;

        @Override
        public void enviar(String numero, String texto, String jobId) throws Exception {
            if (quebra != null) {
                throw quebra;
            }
            enviadas.add(numero + "|" + texto + "|" + jobId);
        }
    }

    private final Fila fila = new Fila();
    private final Radio radio = new Radio();

    private SmsDispatch.Ack enviar(String id, long sequencia, String numero, String texto) {
        return SmsDispatch.enviar(fila, radio, ORIGEM, id, sequencia, numero, texto);
    }

    @Test
    public void aceitaPedidoValidoEPassaORadioLimpo() {
        SmsDispatch.Ack ack = enviar(ID, 7L, NUMERO, TEXTO);
        assertTrue(ack.ok());
        assertEquals("aceito", ack.status());
        assertNull(ack.erro());
        assertEquals(1, radio.enviadas.size());
        assertEquals(NUMERO_LIMPO + "|" + TEXTO + "|" + ID, radio.enviadas.get(0));
        assertEquals(1, fila.cotasConsumidas);
        assertEquals(java.util.Arrays.asList(ID + "@7"), fila.registrados);
    }

    @Test
    public void origemChegaAosPortoesDeCotaERegistro() {
        SmsDispatch.Ack ack = enviar(ID, 3L, NUMERO, TEXTO);
        assertTrue(ack.ok());
        assertTrue("a cota contada e a da origem que mandou: " + fila.origens,
                fila.origens.contains("cota:" + ORIGEM));
        assertTrue("o pedido entra na lista da origem que mandou: " + fila.origens,
                fila.origens.contains("reg:" + ORIGEM));
    }

    @Test
    public void barraDeTextoContaCaracteresNaoUnidadesUtf16() {
        StringBuilder emojis = new StringBuilder();
        StringBuilder letras = new StringBuilder();
        for (int i = 0; i < 240; i++) {
            emojis.append(EMOJI);
            letras.append('a');
        }
        String noLimite = emojis + letras.toString();
        assertEquals("480 caracteres medem 720 em UTF-16", 720, noLimite.length());
        assertTrue("a barra e de 480 caracteres, nao de 480 unidades",
                enviar("pdv-limite", 0L, NUMERO, noLimite).ok());
        assertEquals("mensagem acima de 480 caracteres",
                enviar("pdv-passo", 0L, NUMERO, noLimite + "a").erro());
    }

    @Test
    public void recusaPedidoSemIdentificador() {
        SmsDispatch.Ack ack = enviar("   ", 0L, NUMERO, TEXTO);
        assertFalse(ack.ok());
        assertEquals("pedido sem identificador", ack.erro());
        assertEquals(0, fila.cotasConsumidas);
        assertTrue(radio.enviadas.isEmpty());
    }

    @Test
    public void recusaComAppInativo() {
        fila.ativo = false;
        assertEquals("app inativo", enviar(ID, 0L, NUMERO, TEXTO).erro());
        assertEquals(0, fila.cotasConsumidas);
    }

    @Test
    public void recusaPedidoIncompleto() {
        assertEquals("pedido incompleto", enviar(ID, 0L, null, TEXTO).erro());
        assertEquals("pedido incompleto", enviar(ID, 0L, "  ", TEXTO).erro());
        assertEquals("pedido incompleto", enviar(ID, 0L, NUMERO, null).erro());
    }

    @Test
    public void recusaTextoVazioSemCotarNemAcionarRadio() {
        SmsDispatch.Ack ack = enviar(ID, 0L, NUMERO, "");
        assertFalse(ack.ok());
        assertEquals("pedido incompleto", ack.erro());
        assertEquals("a cota do dia nao se toca com texto sem conteudo",
                0, fila.cotasConsumidas);
        assertTrue("o radio do celular nao dispara", radio.enviadas.isEmpty());
        assertTrue("o pedido nem entra na trilha", fila.registrados.isEmpty());
    }

    @Test
    public void recusaTextoSoDeEspacosSemCotarNemAcionarRadio() {
        assertEquals("pedido incompleto", enviar(ID, 0L, NUMERO, "   ").erro());
        assertEquals("pedido incompleto", enviar(ID, 0L, NUMERO, "\t\n ").erro());
        assertEquals(0, fila.cotasConsumidas);
        assertTrue(radio.enviadas.isEmpty());
        assertTrue(fila.registrados.isEmpty());
    }

    @Test
    public void pedidoBomDepoisDeTextoVazioRecusadoSaiNormal() {
        assertEquals("pedido incompleto", enviar("pdv-vazio", 0L, NUMERO, "").erro());
        assertTrue(enviar("pdv-cheio", 1L, NUMERO, TEXTO).ok());
        assertEquals("a recusa nao come a cota do pedido que vem depois",
                1, fila.cotasConsumidas);
        assertEquals(1, radio.enviadas.size());
        assertEquals(java.util.Arrays.asList("pdv-cheio@1"), fila.registrados);
    }

    @Test
    public void recusaNumeroForaDaFaixaOuSemDigito() {
        assertEquals("numero invalido", enviar(ID, 0L, "+55 (41)", TEXTO).erro());
        assertEquals("numero invalido", enviar(ID, 0L, "+5541999998888777", TEXTO).erro());
        assertEquals("numero invalido", enviar(ID, 0L, "ramal", TEXTO).erro());
        assertEquals(0, fila.cotasConsumidas);
    }

    @Test
    public void recusaTextoAcimaDoLimite() {
        StringBuilder longo = new StringBuilder();
        for (int i = 0; i <= SmsDispatch.TEXTO_MAXIMO; i++) {
            longo.append('x');
        }
        assertEquals("mensagem acima de 480 caracteres", enviar(ID, 0L, NUMERO, longo.toString()).erro());
        assertEquals(0, fila.cotasConsumidas);
    }

    @Test
    public void aceitaLimitesDeNumeroETexto() {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < 480; i++) {
            texto.append('x');
        }
        assertTrue(enviar("minimo", 1L, "1234567890", texto.toString()).ok());
        assertTrue(enviar("maximo", 2L, "123456789012345", TEXTO).ok());
        assertEquals(2, radio.enviadas.size());
        assertEquals(2, fila.cotasConsumidas);
    }

    @Test
    public void reenviarPedidoAceitoNaoConsomeNovaCotaNemAcionaRadio() {
        assertTrue(enviar(" pedido-1 ", 10L, NUMERO, TEXTO).ok());
        SmsDispatch.Ack repetido = enviar("pedido-1", 10L, NUMERO, TEXTO);
        assertTrue(repetido.repetido());
        assertEquals(1, radio.enviadas.size());
        assertEquals(1, fila.cotasConsumidas);
        assertEquals(1, fila.registrados.size());
    }

    @Test
    public void oMesmoPedidoQueChegaPorWifiEDepoisPorEmailDisparaUmaVez() {
        SmsDispatch.Ack wifi = enviar("pedido-multicanal", 0L, NUMERO, TEXTO);
        SmsDispatch.Ack email = enviar("pedido-multicanal", 0L, NUMERO, TEXTO);

        assertTrue(wifi.ok());
        assertTrue(email.ok());
        assertTrue(email.repetido());
        assertEquals(1, radio.enviadas.size());
        assertEquals(1, fila.cotasConsumidas);
    }

    @Test
    public void pedidosSimultaneosPelosDoisCanaisNaoDisparamDuasVezes() throws Exception {
        CountDownLatch radioAcionado = new CountDownLatch(1);
        CountDownLatch liberarRadio = new CountDownLatch(1);
        SmsDispatch.Radio radioLento = new SmsDispatch.Radio() {
            @Override
            public void enviar(String numero, String texto, String jobId) throws Exception {
                radio.enviar(numero, texto, jobId);
                radioAcionado.countDown();
                if (!liberarRadio.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("o teste nao liberou o radio");
                }
            }
        };
        ExecutorService canais = Executors.newFixedThreadPool(2);
        try {
            Future<SmsDispatch.Ack> wifi = canais.submit(
                    () -> SmsDispatch.enviar(fila, radioLento, ORIGEM, "pedido-concorrente", 0L, NUMERO, TEXTO));
            assertTrue("o primeiro canal chegou ao radio", radioAcionado.await(5, TimeUnit.SECONDS));
            Future<SmsDispatch.Ack> email = canais.submit(
                    () -> SmsDispatch.enviar(fila, radioLento, ORIGEM, "pedido-concorrente", 0L, NUMERO, TEXTO));
            liberarRadio.countDown();

            assertTrue(wifi.get(5, TimeUnit.SECONDS).ok());
            SmsDispatch.Ack repetido = email.get(5, TimeUnit.SECONDS);
            assertTrue(repetido.ok());
            assertTrue(repetido.repetido());
            assertEquals(1, radio.enviadas.size());
            assertEquals(1, fila.cotasConsumidas);
        } finally {
            liberarRadio.countDown();
            canais.shutdownNow();
        }
    }

    @Test
    public void sequenciaAntigaDeOutroPedidoNaoDisparaSms() {
        assertTrue(enviar("primeiro", 10L, NUMERO, TEXTO).ok());
        assertEquals("pedido repetido", enviar("outro", 9L, NUMERO, TEXTO).erro());
        assertEquals(1, radio.enviadas.size());
        assertEquals(1, fila.cotasConsumidas);
        assertEquals(1, fila.registrados.size());
    }

    @Test
    public void pedidoJaConhecidoNaoSaiDuasVezes() {
        fila.conhecido = true;
        SmsDispatch.Ack ack = enviar(ID, 9L, NUMERO, TEXTO);
        assertTrue(ack.ok());
        assertTrue(ack.repetido());
        assertEquals("repetido", ack.status());
        assertTrue(radio.enviadas.isEmpty());
        assertEquals(0, fila.cotasConsumidas);
        assertTrue(fila.registrados.isEmpty());
    }

    @Test
    public void recusaSequenciaRepisada() {
        fila.ultimaSequencia = 10L;
        SmsDispatch.Ack ack = enviar(ID, 10L, NUMERO, TEXTO);
        assertFalse(ack.ok());
        assertEquals("pedido repetido", ack.erro());
        assertEquals(0, fila.cotasConsumidas);
    }

    @Test
    public void duplicataTemVozAntesDaSequencia() {
        fila.conhecido = true;
        fila.ultimaSequencia = 10L;
        SmsDispatch.Ack ack = enviar(ID, 3L, NUMERO, TEXTO);
        assertTrue(ack.ok());
        assertEquals("repetido", ack.status());
    }

    @Test
    public void pedidoSemSequenciaNaoTropecaNaTrava() {
        fila.ultimaSequencia = 50L;
        assertTrue(enviar(ID, 0L, NUMERO, TEXTO).ok());
    }

    @Test
    public void recusaSemPermissaoDeSms() {
        fila.permissao = false;
        assertEquals("permissao de SMS negada", enviar(ID, 0L, NUMERO, TEXTO).erro());
        assertEquals(0, fila.cotasConsumidas);
        assertTrue(radio.enviadas.isEmpty());
    }

    @Test
    public void recusaQuandoOAparelhoJaUsouOCotaDoDia() {
        fila.cotaLibera = false;
        assertEquals("limite diario do celular atingido", enviar(ID, 0L, NUMERO, TEXTO).erro());
        assertEquals(1, fila.cotasConsumidas);
        assertTrue(radio.enviadas.isEmpty());
        assertTrue(fila.registrados.isEmpty());
    }

    @Test
    public void radioQuebradoNaoRegistraOPedido() {
        radio.quebra = new IllegalStateException("radio ocupado");
        SmsDispatch.Ack ack = enviar(ID, 4L, NUMERO, TEXTO);
        assertFalse(ack.ok());
        assertEquals("falha ao processar o pedido", ack.erro());
        assertEquals(1, fila.cotasConsumidas);
        assertTrue(fila.registrados.isEmpty());
    }

    @Test
    public void depoisDeFalhaNoRadioMesmoPedidoPodeSerTentadoNovamente() {
        radio.quebra = new IllegalStateException("radio ocupado");
        assertFalse(enviar(ID, 4L, NUMERO, TEXTO).ok());
        radio.quebra = null;
        assertTrue(enviar(ID, 4L, NUMERO, TEXTO).ok());
        assertEquals(2, fila.cotasConsumidas);
        assertEquals(1, radio.enviadas.size());
        assertEquals(1, fila.registrados.size());
    }
}
