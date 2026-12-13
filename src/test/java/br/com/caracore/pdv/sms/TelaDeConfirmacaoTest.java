// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLog;
import org.robolectric.shadows.ShadowToast;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.robolectric.Shadows.shadowOf;

/**
 * A tela onde o dono do celular aprova ou nega o que o computador pediu. Aqui o que se
 * confere e a promessa desta tela: sem pedido na fila ela nao abre; com pedido ela mostra
 * o que esta em jogo; a decisao sai da fila com o status e o metodo certos; e sem o
 * computador pareado a decisao fica guardada em vez de se perder em silencio.
 *
 * O computador falso e a propria maquina: nada de rede, nada de aparelho.
 */
@RunWith(RobolectricTestRunner.class)
public class TelaDeConfirmacaoTest {

    private static final String SEGREDO_DA_CASA = "Z2FzcGFyLXBvbnRlLWN1cnRh";

    private Context app;
    private MockedStatic<DeviceAuth> autorizacao;
    private DeviceAuth.Callback capturada;
    private String subCapturada;
    private ActivityController<ConfirmationActivity> controlador;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        // A biometria e do aparelho: na maquina entra quem responde no lugar dela, e o
        // teste escolhe se o dono autoriza ou cancela.
        autorizacao = Mockito.mockStatic(DeviceAuth.class);
        autorizacao.when(() -> DeviceAuth.confirmar(any(FragmentActivity.class), anyString(), anyString(),
                any(DeviceAuth.Callback.class))).thenAnswer(chamada -> {
            subCapturada = chamada.getArgument(2);
            capturada = chamada.getArgument(3);
            return null;
        });
    }

    @After
    public void desliga() {
        autorizacao.close();
    }

    @Test
    public void semIdentificadorADizQueOPedidoNaoExisteEFecha() {
        ConfirmationActivity tela = abreSemIdentificador();

        assertTrue("tela sem pedido nao pode ficar aberta", tela.isFinishing());
        assertEquals(tela.getString(R.string.confirm_pedido_inexistente), ShadowToast.getTextOfLatestToast());
        assertEquals("", texto(tela, R.id.textConfirmTipo));
        assertEquals(View.GONE, visibilidade(tela, R.id.textConfirmResultado));
    }

    @Test
    public void identificadorQueNaoEstaNaFilaFechaATela() {
        controlador = abree("pedido-que-nunca-entrou");
        ConfirmationActivity tela = controlador.setup().get();

        assertTrue("id que nao esta na fila nem no historico nao abre a decisao", tela.isFinishing());
        assertEquals(tela.getString(R.string.confirm_pedido_inexistente), ShadowToast.getTextOfLatestToast());
        assertNull(ConfirmationStore.pendente(app, "pedido-que-nunca-entrou"));
    }

    @Test
    public void pedidoJaDecididoNaoAbreParaDecidirDeNovo() {
        ConfirmationRequest p = pedido("pedido-decidido", "PDV", 120_000L);
        assertTrue(ConfirmationStore.enfileirar(app, p));
        ConfirmationStore.decidir(app, p.id, "aprovado", "biometria");

        ConfirmationActivity tela = abreEConfigura(p.id);

        assertTrue("pedido ja decidido nao pode abrir para decidir de novo", tela.isFinishing());
        assertEquals(tela.getString(R.string.confirm_pedido_inexistente), ShadowToast.getTextOfLatestToast());
        assertEquals("a tela nao chega a preencher o tipo: ", "", texto(tela, R.id.textConfirmTipo));
        assertFalse("o registro sai da fila de pendentes", ConfirmationStore.pendentesIds(app).contains(p.id));
        assertEquals("a decisao registrada segue na fila de reenvio",
                1, ConfirmationStore.filaDeEnvio(app).size());
    }

    @Test
    public void telaAbertaMostraOTipoOValorEReferenciaEOMotivo() {
        ConfirmationRequest pedido = pedido("pedido-1", "PDV", 120_000L);
        assertTrue(ConfirmationStore.enfileirar(app, pedido));

        ConfirmationActivity tela = abreEConfigura("pedido-1");

        assertFalse("pedido na fila tem de abrir a tela", tela.isFinishing());
        assertEquals("Confirmar desconto", texto(tela, R.id.textConfirmTipo));
        String detalhes = texto(tela, R.id.textConfirmDetalhes);
        assertTrue("a venda tem de aparecer: " + detalhes, detalhes.contains("Venda 4711"));
        assertTrue("o valor tem de aparecer: " + detalhes, detalhes.contains("R$ 15,00"));
        assertTrue("o motivo tem de aparecer: " + detalhes, detalhes.contains("cliente pediu desconto"));
        assertEquals("pedido de verdade nao pode usar o selo de teste",
                View.GONE, visibilidade(tela, R.id.textConfirmTeste));
        assertEquals(tela.getString(R.string.confirm_prazo, "2:00"), texto(tela, R.id.textConfirmPrazo));
        assertTrue("o dono tem de poder aprovar", botao(tela, R.id.btnConfirmAprovar).isEnabled());
        assertTrue("o dono tem de poder negar", botao(tela, R.id.btnConfirmNegar).isEnabled());
        assertEquals(View.GONE, visibilidade(tela, R.id.textConfirmResultado));
        assertEquals(View.GONE, visibilidade(tela, R.id.btnConfirmFechar));
    }

    @Test
    public void pedidoDeTesteMostraOSeloeRegistraSoNoCelular() {
        ConfirmationRequest pedido = pedido("pedido-teste", "teste", 120_000L);
        ConfirmationStore.enfileirar(app, pedido);

        ConfirmationActivity tela = abreEConfigura("pedido-teste");

        assertEquals("o selo e a unica coisa que diz que nao foi dinheiro de verdade",
                View.VISIBLE, visibilidade(tela, R.id.textConfirmTeste));

        botao(tela, R.id.btnConfirmAprovar).performClick();
        assertNotNull("o dono tem de ser perguntado antes de registrar", capturada);
        capturada.onSuccess("biometria");

        assertEquals(tela.getString(R.string.confirm_teste_resultado),
                texto(tela, R.id.textConfirmResultado));
        assertEquals("pedido de teste nao entra na fila de reenvio ao computador",
                0, ConfirmationStore.filaDeEnvio(app).size());
        List<String> historico = ConfirmationStore.historicoFormatado(app);
        assertEquals(1, historico.size());
        assertTrue("o historico tem de dizer o que foi decidido: " + historico,
                historico.get(0).contains("aprovado"));
    }

    @Test
    public void aprovarComBiometriaTiraOPedidoDaFilaComOStatusCerto() throws Exception {
        ConfirmationStore.enfileirar(app, pedido("pedido-2", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-2");

        botao(tela, R.id.btnConfirmAprovar).performClick();
        assertNotNull(capturada);
        capturada.onSuccess("biometria");

        List<ConfirmationStore.Envio> fila = ConfirmationStore.filaDeEnvio(app);
        assertEquals(1, fila.size());
        assertEquals("aprovado", fila.get(0).status);
        assertEquals("biometria", fila.get(0).metodo);
        assertFalse("o pedido nao pode continuar na fila depois da decisao", naFila("pedido-2"));
        assertFalse("depois da decisao ninguem aprova de novo",
                botao(tela, R.id.btnConfirmAprovar).isEnabled());
        assertEquals(View.GONE, visibilidade(tela, R.id.btnConfirmAprovar));
        assertEquals(View.GONE, visibilidade(tela, R.id.btnConfirmNegar));
        assertEquals(View.GONE, visibilidade(tela, R.id.textConfirmPrazo));

        esperarResultado(tela, tela.getString(R.string.confirm_guardado));
    }

    @Test
    public void aprovarCanceladoNaoRegistraNadaEMantemOPedidoNaFila() {
        ConfirmationStore.enfileirar(app, pedido("pedido-3", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-3");

        botao(tela, R.id.btnConfirmAprovar).performClick();
        assertNotNull(capturada);
        capturada.onCancelado();

        assertEquals(tela.getString(R.string.wifi_autorizacao_cancelada), ShadowToast.getTextOfLatestToast());
        assertTrue("cancelar nao pode decidir pelo dono", naFila("pedido-3"));
        assertEquals(0, ConfirmationStore.filaDeEnvio(app).size());
        assertTrue(botao(tela, R.id.btnConfirmAprovar).isEnabled());
        assertEquals(View.GONE, visibilidade(tela, R.id.textConfirmResultado));
    }

    @Test
    public void negarPerguntaNaTelaEGravaQuemRespondeu() {
        ConfirmationStore.enfileirar(app, pedido("pedido-4", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-4");

        botao(tela, R.id.btnConfirmNegar).performClick();
        AlertDialog caixa = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("negar tem de pedir confirmacao", caixa);
        assertEquals(tela.getString(R.string.confirm_negado_titulo), shadowOf(caixa).getTitle().toString());
        assertEquals(tela.getString(R.string.confirm_negado_msg, "CaraCore PDV"),
                shadowOf(caixa).getMessage().toString());

        caixa.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        // a caixa manda a resposta pelo handler dela na fila do main: sem destravar a fila
        // a decisao fica escrita e nunca chega em finalizar
        shadowOf(Looper.getMainLooper()).idle();

        List<ConfirmationStore.Envio> fila = ConfirmationStore.filaDeEnvio(app);
        assertEquals(1, fila.size());
        assertEquals("negado", fila.get(0).status);
        assertEquals("usuario", fila.get(0).metodo);
    }

    @Test
    public void negarPodeDesistirSemRegistrarDecisao() {
        ConfirmationStore.enfileirar(app, pedido("pedido-5", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-5");

        botao(tela, R.id.btnConfirmNegar).performClick();
        AlertDialog caixa = ShadowAlertDialog.getLatestAlertDialog();
        caixa.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();

        assertTrue("desistir da resposta nao pode virar decisao", naFila("pedido-5"));
        assertEquals(0, ConfirmationStore.filaDeEnvio(app).size());
        assertTrue(botao(tela, R.id.btnConfirmNegar).isEnabled());
    }

    @Test
    public void pedidoQueVenceuAntesDeAbrirSaiDaFilaComoExpirado() {
        ConfirmationRequest vencido = new ConfirmationRequest("pedido-6", ConfirmationRequest.TIPO_SANGRIA,
                "Caixa 2", 5000L, "sangria de teste", System.currentTimeMillis() - 1000L,
                System.currentTimeMillis() - 60_000L, "PDV");
        ConfirmationStore.enfileirar(app, vencido);

        ConfirmationActivity tela = abreEConfigura("pedido-6");

        assertFalse("prazo vencido nao pode continuar na fila", naFila("pedido-6"));
        List<ConfirmationStore.Envio> fila = ConfirmationStore.filaDeEnvio(app);
        assertEquals(1, fila.size());
        assertEquals("expirado", fila.get(0).status);
        assertEquals("prazo", fila.get(0).metodo);
        assertFalse(botao(tela, R.id.btnConfirmAprovar).isEnabled());
        assertEquals(tela.getString(R.string.confirm_expirado, "CaraCore PDV"),
                texto(tela, R.id.textConfirmResultado));
        shadowOf(Looper.getMainLooper()).idleFor(3, TimeUnit.SECONDS);
        assertEquals("a mensagem de prazo vencido e final: a tela nao promete entrega futura",
                tela.getString(R.string.confirm_expirado, "CaraCore PDV"),
                texto(tela, R.id.textConfirmResultado));
    }

    @Test
    public void relogioDaTelaContaOQueFaltaEExpiraSozinho() throws Exception {
        ConfirmationStore.enfileirar(app, pedido("pedido-7", "PDV", 1500L));
        ConfirmationActivity tela = abreEConfigura("pedido-7");

        assertEquals("o prazo tem de aparecer em minutos e segundos",
                tela.getString(R.string.confirm_prazo, "0:02"), texto(tela, R.id.textConfirmPrazo));

        // o relogio da tela marca 1 segundo por vez; sem o tempo correr de verdade o
        // pedido nao vence e a decisao nao sai da fila
        Thread.sleep(1600L);
        shadowOf(Looper.getMainLooper()).idleFor(3, TimeUnit.SECONDS);

        List<ConfirmationStore.Envio> fila = ConfirmationStore.filaDeEnvio(app);
        assertEquals("quando o prazo vence a decisao e 'expirado' sem ninguem tocar", 1, fila.size());
        assertEquals("expirado", fila.get(0).status);
        assertFalse(botao(tela, R.id.btnConfirmNegar).isEnabled());
    }

    @Test
    public void fecharATelaTiraOQueEstavaAgendado() {
        ConfirmationStore.enfileirar(app, pedido("pedido-8", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-8");

        botao(tela, R.id.btnConfirmFechar).performClick();
        controlador.destroy();

        assertTrue("o botao de fechar tem de encerrar a tela", tela.isFinishing());
        assertTrue("fechar nao decide pelo dono", naFila("pedido-8"));
    }

    @Test
    public void aprovarPerguntaComONomeDeQuemPediuQuandoVEioDoHub() {
        ConfirmationStore.enfileirar(app, pedido("pedido-hub", "HUB", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-hub");

        botao(tela, R.id.btnConfirmAprovar).performClick();

        assertNotNull("o dono tem de ser perguntado antes de registrar", capturada);
        assertTrue("a pergunta tem de dizer quem pediu: " + subCapturada,
                subCapturada.contains("CaraCore Hub"));
        assertFalse("pedido do Hub nao pode dizer PDV: " + subCapturada,
                subCapturada.contains("PDV"));
    }

    @Test
    public void negarDizQueNAoAplicaNoHubQuandoEhPedidoDoHub() {
        ConfirmationStore.enfileirar(app, pedido("pedido-hub-negar", "HUB", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-hub-negar");

        botao(tela, R.id.btnConfirmNegar).performClick();

        AlertDialog caixa = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("negar tem de pedir confirmacao", caixa);
        String mensagem = shadowOf(caixa).getMessage().toString();
        assertTrue("a caixa tem de dizer quem pediu: " + mensagem, mensagem.contains("CaraCore Hub"));
        assertFalse("e nao pode dizer PDV: " + mensagem, mensagem.contains("PDV"));
    }

    @Test
    public void pedidoExpiradoMostraQueNadaFoiAplicadoEmQuemPediu() throws Exception {
        ConfirmationRequest vencido = new ConfirmationRequest("pedido-expirado", ConfirmationRequest.TIPO_SANGRIA,
                "Caixa 2", 5000L, "sangria de teste", System.currentTimeMillis() - 1000L,
                System.currentTimeMillis() - 60_000L, "HUB");
        ConfirmationStore.enfileirar(app, vencido);
        // computador falso no endereco e com chave: se a tela fosse procurar o
        // computador com um pedido vencido, a conexao apareceria no probe abaixo
        try (ServerSocket escuta = new ServerSocket(0)) {
            SmsPreferences prefs = new SmsPreferences(app);
            prefs.setPdvBaseUrl("http://127.0.0.1:" + escuta.getLocalPort());
            // sem keystore no robolectric o cofre nao cifra: a chave entra em claro
            // no arquivo de antes, como no pareamento velho, e o cofre a migra na
            // primeira leitura
            app.getSharedPreferences("pdv_sms_prefs", Context.MODE_PRIVATE).edit()
                    .putString("gateway_shared_secret", SEGREDO_DA_CASA).apply();
            ConfirmationActivity tela = abreEConfigura("pedido-expirado");

            String mensagem = texto(tela, R.id.textConfirmResultado);
            assertEquals(tela.getString(R.string.confirm_expirado, "CaraCore Hub"), mensagem);
            assertTrue("a mensagem tem de dizer quem pediu: " + mensagem, mensagem.contains("CaraCore Hub"));
            assertFalse("pedido do Hub nao pode dizer PDV: " + mensagem, mensagem.contains("PDV"));
            assertEquals("a tela continua de pe para o dono fechar",
                    View.VISIBLE, visibilidade(tela, R.id.btnConfirmFechar));
            shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
            assertEquals("a mensagem de prazo vencido e final",
                    tela.getString(R.string.confirm_expirado, "CaraCore Hub"),
                    texto(tela, R.id.textConfirmResultado));
            escuta.setSoTimeout(500);
            try {
                escuta.accept();
                fail("pedido expirado nao pode procurar o computador depois da decisao");
            } catch (SocketTimeoutException naoChamou) {
                // o computador nao foi procurado: vencido nao tem mais para onde voltar
            }
        }
    }

    @Test
    public void decisaoQueNaoGravaViraLogENaoQuebraATela() throws Exception {
        ConfirmationStore.enfileirar(app, pedido("pedido-quebra", "PDV", 120_000L));
        ConfirmationActivity tela = abreEConfigura("pedido-quebra");
        try (MockedStatic<ConfirmationStore> loja =
                     Mockito.mockStatic(ConfirmationStore.class, Mockito.CALLS_REAL_METHODS)) {
            loja.when(() -> ConfirmationStore.decidir(any(), any(), any(), any()))
                    .thenThrow(new IllegalStateException("preferencias no chao"));

            botao(tela, R.id.btnConfirmAprovar).performClick();
            assertNotNull("o dono tem de ser perguntado antes de registrar", capturada);
            capturada.onSuccess("biometria");

            assertTrue("a falha ao gravar tem de virar log, nao queda da tela",
                    logApareceu("[Confirmacao] falha ao registrar a decisao pedido-quebra"));
            assertTrue("a decisao que nao gravou continua na fila",
                    naFila("pedido-quebra"));
            // a tela segue de pe e mostra que a decisao ficou guardada no celular
            esperarResultado(tela, tela.getString(R.string.confirm_guardado));
        }
    }

    @Test
    public void semPortaDizQueFicouGuardadaSemPrometerReenvio() throws Exception {
        ConfirmationStore.enfileirar(app, pedido("pedido-sem-porta", "PDV", 120_000L));
        try (ServerSocket escuta = new ServerSocket(0)) {
            SmsPreferences prefs = new SmsPreferences(app);
            prefs.setPdvBaseUrl("http://127.0.0.1:" + escuta.getLocalPort());
            // sem keystore no robolectric o cofre nao cifra: a chave entra em claro
            // no arquivo de antes e o cofre a migra na primeira leitura
            app.getSharedPreferences("pdv_sms_prefs", Context.MODE_PRIVATE).edit()
                    .putString("gateway_shared_secret", SEGREDO_DA_CASA).apply();
            // computador falso que responde 404: a rota da decisao nao existe e
            // insistir no mesmo endereco nao muda nada - a casa descarta com motivo
            Thread computador = new Thread(() -> responder404(escuta), "computador-404-de-teste");
            computador.setDaemon(true);
            computador.start();

            ConfirmationActivity tela = abreEConfigura("pedido-sem-porta");
            botao(tela, R.id.btnConfirmAprovar).performClick();
            assertNotNull(capturada);
            capturada.onSuccess("biometria");

            esperarResultado(tela, tela.getString(R.string.confirm_sem_porta));
            assertFalse("a mensagem nao pode prometer reenvio quando o computador voltar",
                    texto(tela, R.id.textConfirmResultado).contains("quando voltar"));
            assertTrue("a decisao sai da fila de reenvio",
                    ConfirmationStore.filaDeEnvio(app).isEmpty());
            assertTrue("e continua no historico com o motivo do descarte",
                    ConfirmationStore.conhecido(app, "pedido-sem-porta"));
            List<String> historico = ConfirmationStore.historicoFormatado(app);
            assertEquals(1, historico.size());
            assertTrue("o historico tem de dizer por que nao chegou: " + historico,
                    historico.get(0).contains("não chegou"));
            computador.join(2000);
        }
    }

    /** Um POST aceito, lido ate o fim do corpo e respondido 404: a rota nao existe. */
    private void responder404(ServerSocket escuta) {
        try (Socket cliente = escuta.accept()) {
            cliente.setSoTimeout(5000);
            BufferedInputStream entrada = new BufferedInputStream(cliente.getInputStream());
            Bancada.leLinha(entrada);
            String cabecalho;
            int tamanho = -1;
            while ((cabecalho = Bancada.leLinha(entrada)) != null && !cabecalho.isEmpty()) {
                if (cabecalho.toLowerCase(Locale.ROOT).startsWith("content-length:")) {
                    tamanho = Integer.parseInt(cabecalho.substring(cabecalho.indexOf(':') + 1).trim());
                }
            }
            ByteArrayOutputStream corpo = new ByteArrayOutputStream();
            for (int i = 0; i < tamanho; i++) {
                corpo.write(entrada.read());
            }
            Bancada.escrever(cliente.getOutputStream(),
                    "HTTP/1.1 404 Teste\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
        } catch (Exception fim) {
            // quando o teste fecha o socket a linha apenas termina
        }
    }

    // ------------------------------------------------------------------ miudezas

    private ActivityController<ConfirmationActivity> abree(String id) {
        Intent intent = new Intent(app, ConfirmationActivity.class);
        intent.putExtra(ConfirmationActivity.EXTRA_ID, id);
        return Robolectric.buildActivity(ConfirmationActivity.class, intent);
    }

    private ConfirmationActivity abreSemIdentificador() {
        controlador = Robolectric.buildActivity(ConfirmationActivity.class);
        return controlador.setup().get();
    }

    private ConfirmationActivity abreEConfigura(String id) {
        controlador = abree(id);
        return controlador.setup().get();
    }

    /** O pedido continua na fila de pendentes, e nao apenas no historico. */
    private boolean naFila(String id) {
        return ConfirmationStore.pendentesIds(app).contains(id);
    }

    /** Espera a volta do computador chegar na tela sem depender de tempo de parede. */
    private void esperarResultado(ConfirmationActivity tela, String trecho) throws InterruptedException {
        TextView alvo = (TextView) tela.findViewById(R.id.textConfirmResultado);
        long prazo = System.currentTimeMillis() + 15_000L;
        while (!textoDe(alvo).contains(trecho) && System.currentTimeMillis() < prazo) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(20L);
        }
        assertTrue("a tela nao chegou no resultado esperado: " + trecho, textoDe(alvo).contains(trecho));
    }

    /** O log que a propria tela escreveu na hora da falha: ja esta la quando se pergunta. */
    private boolean logApareceu(String trecho) {
        for (ShadowLog.LogItem item : ShadowLog.getLogsForTag(PdvSmsLogger.TAG)) {
            if (item.msg != null && item.msg.contains(trecho)) {
                return true;
            }
        }
        return false;
    }

    private static ConfirmationRequest pedido(String id, String origem, long prazoMs) {
        long agora = System.currentTimeMillis();
        return new ConfirmationRequest(id, ConfirmationRequest.TIPO_DESCONTO, "Venda 4711",
                1500L, "cliente pediu desconto", agora + prazoMs, agora, origem);
    }

    private static Button botao(ConfirmationActivity tela, int id) {
        Button alvo = (Button) tela.findViewById(id);
        assertNotNull("a tela nao tem o botao " + id, alvo);
        return alvo;
    }

    private static int visibilidade(ConfirmationActivity tela, int id) {
        View alvo = tela.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, alvo);
        return alvo.getVisibility();
    }

    private static String texto(ConfirmationActivity tela, int id) {
        TextView alvo = (TextView) tela.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, alvo);
        return textoDe(alvo);
    }

    private static String textoDe(TextView alvo) {
        CharSequence bruto = alvo.getText();
        return bruto == null ? "" : bruto.toString();
    }
}