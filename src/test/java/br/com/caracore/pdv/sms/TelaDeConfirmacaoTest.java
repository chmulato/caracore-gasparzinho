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
import org.robolectric.shadows.ShadowToast;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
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

    private Context app;
    private MockedStatic<DeviceAuth> autorizacao;
    private DeviceAuth.Callback capturada;
    private ActivityController<ConfirmationActivity> controlador;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        // A biometria e do aparelho: na maquina entra quem responde no lugar dela, e o
        // teste escolhe se o dono autoriza ou cancela.
        autorizacao = Mockito.mockStatic(DeviceAuth.class);
        autorizacao.when(() -> DeviceAuth.confirmar(any(FragmentActivity.class), anyString(), anyString(),
                any(DeviceAuth.Callback.class))).thenAnswer(chamada -> {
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
        assertEquals(tela.getString(R.string.confirm_negado_msg), shadowOf(caixa).getMessage().toString());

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
    public void pedidoQueVenceuAntesDeAbrirSaiDaFilaComoExpirado() throws Exception {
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
        esperarResultado(tela, tela.getString(R.string.confirm_guardado));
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