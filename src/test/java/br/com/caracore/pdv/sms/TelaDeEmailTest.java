// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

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
import org.robolectric.shadows.ShadowToast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.robolectric.Shadows.shadowOf;

/**
 * A tela da ponte de e-mail, lida do jeito que o lojista le: o que ja esta guardado
 * volta para a tela, a senha nunca volta, e a ponte so liga quando ha para onde ir e
 * com o que entrar.
 *
 * O que se confere aqui e a promessa desta tela: guardar os dados nao liga a ponte;
 * o essencial sao o endereco e a senha - servidor em branco segue o chute seguro do
 * endereco e caixa em branco e a caixa de entrada; o que nao se chuta ela pede em
 * vez de gravar meio ajuste; quando a senha nao pode ser cifrada ela diz por que;
 * desligar para o servico; e o botao de teste diz o que falta sem abrir caixa
 * nenhuma, para conferir a configuracao nunca disparar uma mensagem.
 *
 * O cofre do aparelho e da maquina de testes: nada de rede, nada de celular.
 */
@RunWith(RobolectricTestRunner.class)
public class TelaDeEmailTest {

    private Context app;
    private ActivityController<EmailActivity> controlador;
    private EmailActivity tela;
    private MockedStatic<EmailKeystore> cofre;
    private MockedStatic<CifraDoKeystore> cifra;
    /** O que o cofre responde quando perguntado se ha senha guardada. */
    private boolean senhaGuardada;
    /** Se o cofre consegue cifrar: no aparelho a chave sai do Keystore, aqui se escolhe. */
    private boolean cofreAceita;

    @Before
    public void liga() {
        app = RuntimeEnvironment.getApplication();
        // A chave do Android Keystore so existe no celular: entra a cifra da banca, no
        // mesmo formato, para a memoria da ponte poder ser lida e escrita na maquina.
        cifra = Mockito.mockStatic(CifraDoKeystore.class);
        cifra.when(CifraDoKeystore::doAparelho).thenReturn(new CifraDaBanca("chave-da-banca"));
        senhaGuardada = false;
        cofreAceita = true;
        cofre = Mockito.mockStatic(EmailKeystore.class);
        cofre.when(() -> EmailKeystore.temSenhaDeApp(any())).thenAnswer(chamada -> senhaGuardada);
        cofre.when(() -> EmailKeystore.guardarSenhaDeApp(any(), anyString())).thenAnswer(chamada -> {
            if (!cofreAceita) {
                return false;
            }
            senhaGuardada = true;
            return true;
        });
    }

    @After
    public void desliga() {
        cofre.close();
        cifra.close();
        if (controlador != null) {
            controlador.destroy();
        }
    }

    @Test
    public void telaNovaDizQueEstaDesligadaNaoTemSenhaENenhumAviso() {
        abre();

        assertEquals(tela.getString(R.string.email_senha_nenhuma), lido(texto(tela, R.id.textEmailSenha)));
        assertEquals(tela.getString(R.string.email_estado_off), lido(texto(tela, R.id.textEmailEstado)));
        assertEquals(tela.getString(R.string.email_fila_vazia), lido(texto(tela, R.id.textEmailFila)));
        assertEquals("tela nova nao tem endereco nenhum", "", valor(campo(tela, R.id.editEmailUsuario)));
        assertEquals("ninguem conferiu a caixa ainda", View.GONE, visibilidade(tela, R.id.textEmailTeste));
        assertFalse("a ponte comeca desligada", ajustes().estaAtiva());
        assertEquals(corApagada(), corDoEstado());
    }

    @Test
    public void telaTrazOQueJaEstaGuardadoEMaisNaoATenha() {
        guarda("imap.loja.com.br", "smtp.loja.com.br", "loja@loja.com.br", "INBOX");
        ajustes().setAtiva(true);

        abre();

        assertEquals("loja@loja.com.br", valor(campo(tela, R.id.editEmailUsuario)));
        assertEquals("imap.loja.com.br", valor(campo(tela, R.id.editEmailEntrada)));
        assertEquals("993", valor(campo(tela, R.id.editEmailEntradaPorta)));
        assertEquals("smtp.loja.com.br", valor(campo(tela, R.id.editEmailSaida)));
        assertEquals("465", valor(campo(tela, R.id.editEmailSaidaPorta)));
        assertEquals("INBOX", valor(campo(tela, R.id.editEmailCaixa)));
        assertEquals("a senha guardada nunca volta para a tela", "", valor(campo(tela, R.id.editEmailSenha)));
        assertTrue("o que estava ligado continua aparecendo ligado",
                interruptor().isChecked());
    }

    @Test
    public void salvarSemEnderecoAvisaENaoGravaNada() {
        abre();

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals(tela.getString(R.string.email_faltam_dados), ShadowToast.getTextOfLatestToast());
        assertEquals("faltando endereco nada pode ser guardado", "", ajustes().enderecoDaCaixa());
        assertEquals("a situcao continua a de antes", tela.getString(R.string.email_estado_off),
                lido(texto(tela, R.id.textEmailEstado)));
    }

    @Test
    public void salvarQuandoONaoConsegueCifrarASenhaDizPorQue() {
        cofreAceita = false;
        abre();
        preenche("loja@loja.com.br", "imap.loja.com.br", "smtp.loja.com.br", "senha-do-app");

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals(tela.getString(R.string.email_senha_nenhuma), ShadowToast.getTextOfLatestToast());
        assertEquals("sem senha guardada o resto nao entra", "", ajustes().enderecoDaCaixa());
    }

    @Test
    public void salvarGuardaOSemDeixarASenhaNaTelaENaoLigaAPonte() {
        abre();
        preenche("loja@loja.com.br", "imap.loja.com.br", "smtp.loja.com.br", "senha-do-app");

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals(tela.getString(R.string.email_salvo), ShadowToast.getTextOfLatestToast());
        assertEquals("a senha digitada nao pode ficar na tela depois de guardada",
                "", valor(campo(tela, R.id.editEmailSenha)));
        assertEquals("loja@loja.com.br", ajustes().usuario());
        assertEquals("imap.loja.com.br", ajustes().enderecoDaCaixa());
        assertEquals("smtp.loja.com.br", ajustes().enderecoDaSaida());
        assertEquals(tela.getString(R.string.email_senha_guardada), lido(texto(tela, R.id.textEmailSenha)));
        assertEquals("guardar os dados nao liga a ponte", tela.getString(R.string.email_estado_off),
                lido(texto(tela, R.id.textEmailEstado)));
        assertTrue("guardar nao pode subir servico nenhum",
                shadowOf(tela).getAllStartedServices().isEmpty());
    }

    @Test
    public void portaQueSeLeFicaEPortaQueNaoSeLeVoltaAoPadraoDaCasa() {
        abre();
        campo(tela, R.id.editEmailUsuario).setText("loja@loja.com.br");
        campo(tela, R.id.editEmailEntrada).setText("imap.loja.com.br");
        campo(tela, R.id.editEmailSaida).setText("smtp.loja.com.br");
        campo(tela, R.id.editEmailEntradaPorta).setText("1143");
        campo(tela, R.id.editEmailSaidaPorta).setText("587");

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals("a porta digitada tem de prevalecer", 1143, ajustes().configuracao().portaDaCaixa);
        assertEquals("a porta digitada tem de prevalecer", 587, ajustes().configuracao().portaDaSaida);

        campo(tela, R.id.editEmailEntradaPorta).setText("abc");
        campo(tela, R.id.editEmailSaidaPorta).setText("");
        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals("porta que nao se le volta a 993", 993, ajustes().configuracao().portaDaCaixa);
        assertEquals("porta vazia volta a 465", 465, ajustes().configuracao().portaDaSaida);

        campo(tela, R.id.editEmailEntradaPorta).setText("70000");
        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals("porta fora do intervalo volta ao padrao", 993, ajustes().configuracao().portaDaCaixa);
    }

    @Test
    public void ligarSemEstarProntoDesmarcaSozinhaEExplicaQueFaltaSenha() {
        abre();

        interruptor().setChecked(true);
        shadowOf(Looper.getMainLooper()).idle();

        assertFalse("a ponte nao pode ligar sem endereco e senha", ajustes().estaAtiva());
        assertFalse("o interruptor tem de voltar sozinho", interruptor().isChecked());
        assertEquals(tela.getString(R.string.email_sem_senha), ShadowToast.getTextOfLatestToast());
        assertTrue("nenhum servico pode subir", shadowOf(tela).getAllStartedServices().isEmpty());
    }

    @Test
    public void ligarComServidorDeSaidaEmBrancoSegueOCaminhoFeliz() {
        guarda("imap.loja.com.br", "", "loja@loja.com.br", "INBOX");
        senhaGuardada = true;

        abre();
        interruptor().setChecked(true);
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals("o servidor de saida em branco recebe o chute do endereco",
                "smtp.loja.com.br", ajustes().enderecoDaSaida());
        assertTrue("com servidor chutado a ponte pode ligar", ajustes().estaAtiva());
        assertTrue("o interruptor fica ligado", interruptor().isChecked());
        Intent ligado = shadowOf(tela).getNextStartedService();
        assertNotNull("a ponte tem de subir o servico", ligado);
        assertEquals(EmailPonteServico.class.getName(), ligado.getComponent().getClassName());
    }

    @Test
    public void salvarComServidoresEmBrancoInferirDoEnderecoEExplicarNoAviso() {
        abre();
        campo(tela, R.id.editEmailUsuario).setText("loja@gmail.com");
        campo(tela, R.id.editEmailSenha).setText("senha-do-app");

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals(tela.getString(R.string.email_padrao_aplicado), ShadowToast.getTextOfLatestToast());
        assertEquals("imap.gmail.com", ajustes().enderecoDaCaixa());
        assertEquals("smtp.gmail.com", ajustes().enderecoDaSaida());
        assertEquals(993, ajustes().configuracao().portaDaCaixa);
        assertEquals(465, ajustes().configuracao().portaDaSaida);
        assertEquals("caixa em branco continua significando a caixa de entrada",
                "", ajustes().caixa());

        interruptor().setChecked(true);
        shadowOf(Looper.getMainLooper()).idle();

        assertTrue("o caminho feliz liga a ponte sem nenhum campo tecnico", ajustes().estaAtiva());
        assertNotNull(shadowOf(tela).getNextStartedService());
    }

    @Test
    public void salvarComEnderecoSemChuteSeguroContinuaPedindoServidores() {
        abre();
        campo(tela, R.id.editEmailUsuario).setText("loja@semdominio");
        campo(tela, R.id.editEmailSenha).setText("senha-do-app");

        botao(tela, R.id.btnEmailSalvar).performClick();

        assertEquals("sem chute o aviso e o de sempre",
                tela.getString(R.string.email_salvo), ShadowToast.getTextOfLatestToast());
        assertEquals("", ajustes().enderecoDaCaixa());
        assertEquals("", ajustes().enderecoDaSaida());

        interruptor().setChecked(true);
        shadowOf(Looper.getMainLooper()).idle();

        assertFalse("a ponte nao liga com servidor que nao se chutou", ajustes().estaAtiva());
        assertEquals(tela.getString(R.string.email_sem_padrao), ShadowToast.getTextOfLatestToast());
        assertTrue("nenhum servico pode subir", shadowOf(tela).getAllStartedServices().isEmpty());
    }

    @Test
    public void desligarParaOServicoENaoFicaDePe() {
        guarda("imap.loja.com.br", "smtp.loja.com.br", "loja@loja.com.br", "INBOX");
        ajustes().setAtiva(true);
        senhaGuardada = true;

        abre();
        interruptor().setChecked(false);
        shadowOf(Looper.getMainLooper()).idle();

        assertFalse("desligar tem de valer no aparelho", ajustes().estaAtiva());
        Intent parado = shadowOf(tela).getNextStoppedService();
        assertNotNull("o servico da ponte tem de receber o parar", parado);
        assertEquals(EmailPonteServico.class.getName(), parado.getComponent().getClassName());
    }

    @Test
    public void maisOpcoesMostraEOcondeOServidores() {
        abre();
        View avancado = tela.findViewById(R.id.emailAvancado);
        assertNotNull("a tela tem de ter o painel de opcoes", avancado);
        assertEquals("os enderecos comecam escondidos", View.GONE, avancado.getVisibility());

        botao(tela, R.id.btnEmailAvancado).performClick();
        assertEquals(View.VISIBLE, avancado.getVisibility());

        botao(tela, R.id.btnEmailAvancado).performClick();
        assertEquals("o mesmo botao esconde de novo", View.GONE, avancado.getVisibility());
    }

    @Test
    public void voltarFechaATela() {
        abre();

        botao(tela, R.id.btnEmailVoltar).performClick();

        assertTrue("o botao de voltar tem de encerrar a tela", tela.isFinishing());
    }

    @Test
    public void testarSemConfiguracaoDizOFaltaENaoAbreCaixaNenhuma() {
        abre();

        botao(tela, R.id.btnEmailTestar).performClick();

        assertEquals("o que falta tem de aparecer na tela", View.VISIBLE, visibilidade(tela, R.id.textEmailTeste));
        assertEquals(tela.getString(R.string.email_teste_entrada_sem), lido(texto(tela, R.id.textEmailTeste)));
        assertTrue("o botao nao pode ficar desligado quando nada abriu: isso seria uma conversa de verdade",
                botao(tela, R.id.btnEmailTestar).isEnabled());
    }

    @Test
    public void estadoDizLigadoMasIncompletoQuandoFaltaEndereco() {
        guarda("imap.loja.com.br", "smtp.loja.com.br", "", "INBOX");
        ajustes().setAtiva(true);

        abre();

        assertEquals(tela.getString(R.string.email_estado_incompleto), lido(texto(tela, R.id.textEmailEstado)));
        assertEquals("situcao incompleta nao pode parecer pronta", corApagada(), corDoEstado());
    }

    @Test
    public void estadoDizLigadoQuandoTemEnderecoESenha() {
        guarda("imap.loja.com.br", "smtp.loja.com.br", "loja@loja.com.br", "INBOX");
        ajustes().setAtiva(true);
        senhaGuardada = true;

        abre();

        assertEquals(tela.getString(R.string.email_estado_on), lido(texto(tela, R.id.textEmailEstado)));
        assertEquals(ContextCompat.getColor(app, R.color.status_on), corDoEstado());
    }

    // ------------------------------------------------------------------ miudezas

    private EmailActivity abre() {
        controlador = Robolectric.buildActivity(EmailActivity.class);
        tela = controlador.setup().get();
        return tela;
    }

    private EmailPreferencias ajustes() {
        return new EmailPreferencias(app);
    }

    private void guarda(String entrada, String saida, String usuario, String caixa) {
        ajustes().salvarAjustes(entrada, 993, saida, 465, false, usuario, caixa, null);
    }

    private void preenche(String usuario, String entrada, String saida, String senha) {
        campo(tela, R.id.editEmailUsuario).setText(usuario);
        campo(tela, R.id.editEmailEntrada).setText(entrada);
        campo(tela, R.id.editEmailSaida).setText(saida);
        campo(tela, R.id.editEmailSenha).setText(senha);
    }

    private Switch interruptor() {
        Switch alvo = (Switch) tela.findViewById(R.id.switchEmailAtiva);
        assertNotNull("a tela nao tem o interruptor da ponte", alvo);
        return alvo;
    }

    private int corDoEstado() {
        return texto(tela, R.id.textEmailEstado).getCurrentTextColor();
    }

    private int corApagada() {
        return ContextCompat.getColor(app, R.color.status_off);
    }

    private static EditText campo(EmailActivity alvo, int id) {
        EditText campo = (EditText) alvo.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, campo);
        return campo;
    }

    private static Button botao(EmailActivity alvo, int id) {
        Button botao = (Button) alvo.findViewById(id);
        assertNotNull("a tela nao tem o botao " + id, botao);
        return botao;
    }

    private static TextView texto(EmailActivity alvo, int id) {
        TextView alvo2 = (TextView) alvo.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, alvo2);
        return alvo2;
    }

    private static int visibilidade(EmailActivity alvo, int id) {
        View campo = alvo.findViewById(id);
        assertNotNull("a tela nao tem o campo " + id, campo);
        return campo.getVisibility();
    }

    private static String valor(EditText campo) {
        CharSequence bruto = campo.getText();
        return bruto == null ? "" : bruto.toString();
    }

    private static String lido(TextView campo) {
        CharSequence bruto = campo.getText();
        return bruto == null ? "" : bruto.toString();
    }
}