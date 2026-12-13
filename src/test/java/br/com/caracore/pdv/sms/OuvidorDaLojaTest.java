// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Service;
import android.content.Context;
import android.content.Intent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.JSONObject;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowLog;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * O ouvidor da loja atendendo de verdade: aqui o servico sobe pareado e o computador
 * da loja fala com ele por soquete de verdade, so no aparelho local (127.0.0.1). Nada
 * de rede externa e nada de aparelho fisico.
 *
 * O que se confere e o que o escuta da rede da loja promete e nao entrega quando so se
 * le o codigo: quem escreveu o pedido e dono da fila dele quando o comando nao diz a
 * origem; a descoberta responde so a quem fala a lingua da casa; um quadro TCP fora do
 * teto, pelo menos ou mudo e descartado sem despachar comando nenhum.
 *
 * As chaves abaixo sao as mesmas dos vetores da cifra: chaves de teste, nunca de producao.
 */
@RunWith(RobolectricTestRunner.class)
public class OuvidorDaLojaTest {

    private static final int PORTA_COMANDO = 49998;
    private static final int PORTA_DESCOBERTA = 49999;
    private static final int TETO_DO_QUADRO = 65536;
    /** A cifra acrescenta doze bytes de vetores e dezesseis de autenticacao ao claro. */
    private static final int SOBRECARGA_DA_CIFRA = 28;
    private static final String LINGUA_DA_CASA = "CARACORE-PDV-DISCOVER";
    private static final String CARIMBO_DA_CASA = "CARACORE-APK|";

    private static final String CHAVE_PDV = "csQIe53lPqgTl+lCJvdRNPUUlSPRQR6Vi5a/w6EjR0w=";
    private static final String CHAVE_HUB = "l9ByRVNsUTEjYFvTzS0PlmdWV84CSB8kcWqeXyy6U0yXN2mwy2Yb7Y74V9Mui26m";

    private Context contexto;
    private ServiceController<GatewayListenerService> controlador;

    @Before
    public void pegaOContexto() {
        contexto = RuntimeEnvironment.getApplication();
    }

    @After
    public void desligaOOuvidor() {
        if (controlador != null) {
            controlador.destroy();
            controlador = null;
        }
    }

    // ------------------------------------------------------------------ RN-07b

    @Test
    public void pedidoSemOrigemFicaComQuemEscreveuAChave() throws Exception {
        pareia(PareamentoPorOrigem.HUB, CHAVE_HUB);
        sobeOOuvidor();

        String id = "confirmacao-sem-origem";
        try (Socket cliente = clienteDeComando()) {
            mandaQuadro(cliente, selar(CHAVE_HUB, pedidoDeConfirmacao(id, null)));
            JSONObject resposta = leResposta(cliente, CHAVE_HUB, 8000);
            assertNotNull("o pedido de confirmacao tem de ter resposta", resposta);
            assertEquals(id, resposta.optString("id"));
            assertEquals("aguardando", resposta.optString("status"));
        }

        ConfirmationRequest guardado = ConfirmationStore.pendente(contexto, id);
        assertNotNull("o pedido tem de entrar na fila do celular", guardado);
        assertEquals("sem origem declarada a fila e de quem escreveu a chave",
                PareamentoPorOrigem.HUB, guardado.origem);
    }

    @Test
    public void pedidoComOrigemVaziaTambemFicaComQuemEscreveuAChave() throws Exception {
        pareia(PareamentoPorOrigem.HUB, CHAVE_HUB);
        sobeOOuvidor();

        String id = "confirmacao-origem-vazia";
        try (Socket cliente = clienteDeComando()) {
            mandaQuadro(cliente, selar(CHAVE_HUB, pedidoDeConfirmacao(id, "")));
            JSONObject resposta = leResposta(cliente, CHAVE_HUB, 8000);
            assertNotNull(resposta);
            assertEquals("aguardando", resposta.optString("status"));
        }

        assertEquals("origem vazia e o Gaspar 1.7.4 que nao declara origem",
                PareamentoPorOrigem.HUB, ConfirmationStore.pendente(contexto, id).origem);
    }

    @Test
    public void pedidoComOrigemDeOutraLojaNaoEntraNaFila() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        pareia(PareamentoPorOrigem.HUB, CHAVE_HUB);
        sobeOOuvidor();

        try (Socket cliente = clienteDeComando()) {
            mandaQuadro(cliente,
                    selar(CHAVE_HUB, pedidoDeConfirmacao("confirmacao-trocada", PareamentoPorOrigem.PDV)));
            JSONObject resposta = leResposta(cliente, CHAVE_HUB, 8000);
            assertNotNull("a recusa tambem e uma resposta", resposta);
            assertEquals("a origem declarada nao bate com a chave que abriu",
                    "a origem declarada nao bate com o pareamento deste celular",
                    resposta.optString("error"));
        }

        assertTrue("a fila do celular fica vazia quando a origem e trocada",
                ConfirmationStore.pendentesIds(contexto).isEmpty());
    }

    // ------------------------------------------------------------------ RN-08

    @Test
    public void descobertaReconhecidaRecebeQuemEAPortaDaLoja() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        try (DatagramSocket cliente = new DatagramSocket()) {
            cliente.setSoTimeout(2500);
            String dito = perguntaAteOuvidorResponder(cliente);
            assertNotNull("o celular respondeu a descoberta da loja", dito);
            assertTrue("a resposta comeca com o carimbo da casa: " + dito,
                    dito.startsWith(CARIMBO_DA_CASA));
            assertTrue("a resposta diz a porta de comando: " + dito,
                    dito.endsWith("|" + PORTA_COMANDO));
        }
    }

    @Test
    public void descobertaAlheiaNaoRecebeResposta() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        try (DatagramSocket cliente = new DatagramSocket()) {
            cliente.setSoTimeout(2500);
            // primeiro a prova de que a porta esta no ar: sem ela o silencio abaixo tambem
            // seria o que se espera de uma porta fechada, e a recusa nao provaria nada
            String dito = perguntaAteOuvidorResponder(cliente);
            assertNotNull("a porta de descoberta tem de estar no ar para a recusa valer", dito);
            assertTrue("quem responde e a lingua da casa: " + dito, dito.startsWith(CARIMBO_DA_CASA));

            String alheia = pergunta(cliente, "CARACORE-PDV-OUTRA-COSA");
            assertNull("mensagem que nao e a da descoberta nao pode receber resposta: " + alheia, alheia);
        }
    }

    // ------------------------------------------------------------------ RN-09a

    @Test
    public void quadroNoTetoExatoAindaEAtendido() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        String id = "quadro-no-teto";
        byte[] quadro = selar(CHAVE_PDV, pedidoNoTamanho(TETO_DO_QUADRO - SOBRECARGA_DA_CIFRA, id));
        assertEquals("o teto do quadro e de 65536 bytes cifrados", TETO_DO_QUADRO, quadro.length);

        try (Socket cliente = clienteDeComando()) {
            mandaQuadro(cliente, quadro);
            JSONObject resposta = leResposta(cliente, CHAVE_PDV, 8000);
            assertNotNull("o quadro no teto exato nao pode ser descartado", resposta);
            assertEquals(id, resposta.optString("id"));
            assertEquals("acao desconhecida", resposta.optString("error"));
        }
    }

    @Test
    public void quadroUmaNotaAcimaDoTetoEIgnorado() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        try (Socket cliente = clienteDeComando()) {
            // so o cabecalho e preciso: o servico recusa pelo tamanho antes de esperar o corpo
            cliente.getOutputStream().write(ByteBuffer.allocate(4).putInt(TETO_DO_QUADRO + 1).array());
            cliente.getOutputStream().flush();
            assertNull("acima do teto nao ha resposta", leResposta(cliente, CHAVE_PDV, 3000));
        }
    }

    @Test
    public void tamanhoZeroONegativoNoCabecalhoNaoAbreNada() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        for (int tamanhoInvalido : new int[] {0, -1}) {
            try (Socket cliente = clienteDeComando()) {
                cliente.getOutputStream().write(ByteBuffer.allocate(4).putInt(tamanhoInvalido).array());
                cliente.getOutputStream().flush();
                assertNull("tamanho " + tamanhoInvalido + " nao abre atendimento",
                        leResposta(cliente, CHAVE_PDV, 3000));
            }
        }
    }

    // ------------------------------------------------------------------ RN-09b

    @Test
    public void cabecalhoIncompletoEncerraSemResponder() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        try (Socket cliente = clienteDeComando()) {
            OutputStream saida = cliente.getOutputStream();
            saida.write(new byte[] {0x00, 0x00});
            saida.flush();
            cliente.shutdownOutput();
            assertNull("sem os quatro bytes de tamanho nao ha o que atender",
                    leResposta(cliente, CHAVE_PDV, 3000));
        }
    }

    @Test
    public void corpoIncompletoEncerraSemResponder() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        byte[] quadro = selar(CHAVE_PDV, "{\"id\":\"corpo-pela-metade\",\"action\":\"send_sms\"}");
        try (Socket cliente = clienteDeComando()) {
            OutputStream saida = cliente.getOutputStream();
            saida.write(ByteBuffer.allocate(4).putInt(quadro.length).array());
            saida.write(quadro, 0, quadro.length - 5);
            saida.flush();
            cliente.shutdownOutput();
            assertNull("comando pela metade nao pode ser despachado",
                    leResposta(cliente, CHAVE_PDV, 3000));
        }
    }

    @Test
    public void ligacaoMudaEEncerradaPeloCelular() throws Exception {
        pareia(PareamentoPorOrigem.PDV, CHAVE_PDV);
        sobeOOuvidor();

        try (Socket cliente = clienteDeComando()) {
            // o servico espera quinze segundos na leitura e fecha sozinho: ninguem fica
            // preso numa ligacao muda, e nenhum comando e despachado
            assertNull("a ligacao muda tem de ser encerrada pelo celular",
                    leResposta(cliente, CHAVE_PDV, 20000));
        }
    }

    // ------------------------------------------------------------------ M-1' dreno

    @Test
    public void drenoDasDecisoesGuardadasTerminaSemComputadorESoltaATrava() throws Exception {
        pareia(PareamentoPorOrigem.HUB, CHAVE_HUB);
        // porta fechada de verdade: o dreno bate, ouve o silencio e devolve a decisao a fila
        SmsPreferences prefs = new SmsPreferences(contexto);
        prefs.setPdvBaseUrl("http://127.0.0.1:1");
        // sem keystore no robolectric o cofre nao cifra: a chave entra em claro no
        // arquivo de antes e o cofre a migra na primeira leitura, igual ao pareia()
        contexto.getSharedPreferences("pdv_sms_prefs", Context.MODE_PRIVATE).edit()
                .putString("gateway_shared_secret", "Z2FzcGFyLXBvbnRlLWN1cnRh").apply();
        ConfirmationRequest pedido = new ConfirmationRequest("dreno-1", "desconto", "venda-1",
                100, "", System.currentTimeMillis() + 120_000L, System.currentTimeMillis(), "HUB");
        assertTrue(ConfirmationStore.enfileirar(contexto, pedido));
        ConfirmationStore.decidir(contexto, pedido.id, "negado", "manual");
        assertTrue("tem de haver decisao guardada para o dreno comer",
                ConfirmationStore.haDecisoesGuardadas(contexto));

        sobeOOuvidor();

        assertTrue("o dreno bate na porta fechada e diz o que houve",
                aguardarLog("[ConfirmationSender] decisao:", 10_000L));
        long prazo = System.currentTimeMillis() + 10_000L;
        while (drenoAindaRoda() && System.currentTimeMillis() < prazo) {
            esperarUmPouco();
        }
        assertFalse("a linha do dreno termina sozinha sem computador", drenoAindaRoda());
        assertTrue("a decisao fica guardada, nao some nem finge entrega",
                ConfirmationStore.haDecisoesGuardadas(contexto));
        assertFalse("o que nao chegou nao pode ser marcado como enviado",
                ConfirmationStore.marcadoEnviado(contexto, pedido.id));
    }

    /** Espera o trecho aparecer no log da casa sem correr para sempre. */
    private static boolean aguardarLog(String trecho, long esperaMs) {
        long inicio = System.currentTimeMillis();
        while (System.currentTimeMillis() < inicio + esperaMs) {
            for (ShadowLog.LogItem item : ShadowLog.getLogsForTag(PdvSmsLogger.TAG)) {
                if (item.msg != null && item.msg.contains(trecho)) {
                    return true;
                }
            }
            esperarUmPouco();
        }
        return false;
    }

    /** A linha do dreno existe enquanto come a fila; o nome e o do proprio servico. */
    private static boolean drenoAindaRoda() {
        for (Thread linha : Thread.getAllStackTraces().keySet()) {
            if ("gaspar-confirm-reenvio".equals(linha.getName()) && linha.isAlive()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ miudezas

    /** Sobe o servico pareado e espera as duas portas estarem de fato no ar. */
    private void sobeOOuvidor() {
        // esperar antes de subir: quem liga primeiro fica com a porta, e um servico anterior
        // ainda solto faria o novo perder a ligacao sem dizer o motivo
        aguardarPortasLivres();
        controlador = Robolectric.buildService(GatewayListenerService.class);
        GatewayListenerService servico = controlador.create().get();
        int retorno = servico.onStartCommand(new Intent(servico, GatewayListenerService.class), 0, 1);
        assertEquals("pareado, o servico tem de ficar de pe", Service.START_STICKY, retorno);
        aguardarOuvidorNoAr();
    }

    /**
     * O pareamento como ele chega de uma versao anterior: o segredo em claro no arquivo de
     * antes, que o cofre migra na primeira leitura. Em maquina o cofre nao tem a chave do
     * aparelho, entao o caminho do legado e o que o servico le de fato.
     */
    private void pareia(String origem, String chave) {
        contexto.getSharedPreferences("pdv_sms_prefs", Context.MODE_PRIVATE).edit()
                .putString("gateway_shared_secret_" + origem.toLowerCase(Locale.US), chave)
                .apply();
        assertEquals("a chave gravada tem de ser a que o servico le",
                chave, new SmsPreferences(contexto).getGatewaySecretFor(origem));
    }

    private static Socket clienteDeComando() throws IOException {
        Socket cliente = new Socket();
        cliente.connect(new InetSocketAddress("127.0.0.1", PORTA_COMANDO), 3000);
        return cliente;
    }

    private static void mandaQuadro(Socket cliente, byte[] quadro) throws IOException {
        OutputStream saida = cliente.getOutputStream();
        saida.write(ByteBuffer.allocate(4).putInt(quadro.length).array());
        saida.write(quadro);
        saida.flush();
    }

    /** O que volta cifrado, ou null quando o celular fecha sem responder. */
    private static JSONObject leResposta(Socket cliente, String chave, int esperaMs) throws Exception {
        cliente.setSoTimeout(esperaMs);
        byte[] cabecalho = new byte[4];
        if (lerExato(cliente.getInputStream(), cabecalho) != 4) {
            return null;
        }
        int tamanho = ByteBuffer.wrap(cabecalho).getInt();
        if (tamanho <= 0 || tamanho > TETO_DO_QUADRO) {
            return null;
        }
        byte[] blob = new byte[tamanho];
        if (lerExato(cliente.getInputStream(), blob) != tamanho) {
            return null;
        }
        GatewayCrypto cifra = GatewayCrypto.fromBase64(chave);
        assertNotNull("a chave de teste tem de abrir a cifra", cifra);
        return new JSONObject(new String(cifra.decrypt(blob), StandardCharsets.UTF_8));
    }

    private static int lerExato(InputStream entrada, byte[] alvo) throws IOException {
        int total = 0;
        while (total < alvo.length) {
            int lido = entrada.read(alvo, total, alvo.length - total);
            if (lido <= 0) {
                break;
            }
            total += lido;
        }
        return total;
    }

    private static byte[] selar(String chave, String claro) throws Exception {
        GatewayCrypto cifra = GatewayCrypto.fromBase64(chave);
        assertNotNull("a chave de teste tem de abrir a cifra", cifra);
        return cifra.encrypt(claro.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * O claro do tamanho pedido: a cifra acrescenta vinte e oito bytes, entao o quadro
     * fecha no teto quando o claro tem o teto menos a sobrecarga. O recheio e um campo
     * sem significado; o que se confere e o tamanho do quadro, nao o conteudo.
     */
    private static String pedidoNoTamanho(int bytesNoClaro, String id) {
        String anterior = "{\"id\":\"" + id + "\",\"action\":\"acao-que-nao-existe\",\"preencher\":\"";
        StringBuilder recheio = new StringBuilder();
        while (recheio.length() < bytesNoClaro - anterior.length() - 2) {
            recheio.append('A');
        }
        return anterior + recheio + "\"}";
    }

    private static String pedidoDeConfirmacao(String id, String origem) {
        StringBuilder pedido = new StringBuilder();
        pedido.append("{\"id\":\"").append(id).append("\",\"action\":\"confirmar_operacao\",")
                .append("\"tipo\":\"desconto\",\"referencia\":\"venda-1\",\"valor\":1500,")
                .append("\"motivo\":\"desconto do dia\",\"prazo\":120");
        if (origem != null) {
            pedido.append(",\"origem\":\"").append(origem).append("\"");
        }
        return pedido.append('}').toString();
    }

    private static void aguardarOuvidorNoAr() {
        long inicio = System.currentTimeMillis();
        while (System.currentTimeMillis() < inicio + 20000L) {
            if (comandoAtende()) {
                return;
            }
            esperarUmPouco();
        }
        fail("a porta de comando nao abriu em " + (System.currentTimeMillis() - inicio)
                + " ms; o servico disse: " + ditoDoServico());
    }

    /**
     * Espera as duas portas ficarem livres antes de subir o servico novo. Conferir por bind
     * roubaria a porta do servico que esta nascendo, entao a pergunta se faz a quem ja esta
     * no ar: quem contesta esta ocupada, quem cala esta livre.
     */
    private static void aguardarPortasLivres() {
        long inicio = System.currentTimeMillis();
        while (System.currentTimeMillis() < inicio + 15000L) {
            if (!comandoAtende() && !descobertaAtende()) {
                return;
            }
            esperarUmPouco();
        }
        fail("as portas da loja continuam atendidas "
                + (System.currentTimeMillis() - inicio) + " ms depois de desligar o servico");
    }

    /** true quando alguem aceita ligacao na porta de comando. Conectar nao rouba a porta. */
    private static boolean comandoAtende() {
        try (Socket cliente = new Socket()) {
            cliente.connect(new InetSocketAddress("127.0.0.1", PORTA_COMANDO), 250);
            return true;
        } catch (IOException naoAtende) {
            return false;
        }
    }

    /** true quando alguem na porta de descoberta responde na lingua da casa. */
    private static boolean descobertaAtende() {
        try (DatagramSocket cliente = new DatagramSocket()) {
            cliente.setSoTimeout(400);
            String dito = pergunta(cliente, LINGUA_DA_CASA);
            return dito != null && dito.startsWith(CARIMBO_DA_CASA);
        } catch (IOException semResposta) {
            return false;
        }
    }

    /** O que o proprio servico disse: e aqui que a causa de uma porta que nao abre aparece. */
    private static String ditoDoServico() {
        List<String> linhas = new ArrayList<>();
        for (ShadowLog.LogItem item : ShadowLog.getLogsForTag(PdvSmsLogger.TAG)) {
            String msg = item.msg;
            if (msg == null || !msg.startsWith("[GatewayListener]")) {
                continue;
            }
            if (msg.startsWith("[GatewayListener] UDP: null")) {
                continue; // o silencio que o servico marca a cada dois segundos
            }
            linhas.add(msg);
        }
        int primeiro = Math.max(0, linhas.size() - 10);
        return linhas.subList(primeiro, linhas.size()).toString();
    }

    /** Pergunta na lingua da casa ate a porta de descoberta responder; o recado pode se perder. */
    private static String perguntaAteOuvidorResponder(DatagramSocket cliente) throws IOException {
        for (int tentativa = 0; tentativa < 3; tentativa++) {
            String dito = pergunta(cliente, LINGUA_DA_CASA);
            if (dito != null) {
                return dito;
            }
        }
        return null;
    }

    /** Manda uma linha pela porta de descoberta e devolve o que voltou, ou null no silencio. */
    private static String pergunta(DatagramSocket cliente, String linha) throws IOException {
        byte[] pedido = linha.getBytes(StandardCharsets.UTF_8);
        cliente.send(new DatagramPacket(pedido, pedido.length,
                InetAddress.getByName("127.0.0.1"), PORTA_DESCOBERTA));
        try {
            DatagramPacket resposta = new DatagramPacket(new byte[256], 256);
            cliente.receive(resposta);
            return new String(resposta.getData(), 0, resposta.getLength(), StandardCharsets.UTF_8);
        } catch (SocketTimeoutException semResposta) {
            return null;
        }
    }

    private static void esperarUmPouco() {
        try {
            Thread.sleep(50L);
        } catch (InterruptedException interrompeu) {
            Thread.currentThread().interrupt();
        }
    }
}