// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.view.View;
import android.widget.EditText;

/**
 * A trava de leitura das configurações enquanto o celular está ligado a um computador.
 *
 * Quem está pareado recebeu a configuração do Gaspar no acoplamento: mexer nela à mão
 * cria duas verdades sobre a mesma loja, e o computador não sabe da segunda. Então a
 * tela fica só para leitura e a saída é desconectar ({@link SmsPreferences#esquecerPareamento()}).
 * Sem pareamento nada aqui trava: o celular pode ser ajustado à mão antes da primeira
 * ligação, que é quando o QR ainda nem foi lido.
 *
 * A trava alcança os controles que escrevem configuração. O que só lê ou que protege o
 * dono fica de fora de propósito: a pausa do envio, o QR de ligar de novo, os testes de
 * ligação e a cópia do token.
 */
public final class TravaDoPareamento {

    private TravaDoPareamento() {
    }

    /** O celular está ligado a um computador quando há chave de pareamento válida no cofre. */
    public static boolean pareado(SmsPreferences prefs) {
        return new PareamentoPorOrigem(prefs::getGatewaySecretFor, new B64DoAparelho()).pareado();
    }

    /**
     * Trava ou destrava os controles que escrevem configuração. Um campo travado não
     * aceita dedo nem cursor: desligado, sem foco e sem o cursor aceso.
     */
    public static void aplicar(boolean travado, View... controles) {
        for (View controle : controles) {
            if (controle == null) {
                continue;
            }
            controle.setEnabled(!travado);
            if (controle instanceof EditText) {
                EditText campo = (EditText) controle;
                campo.setFocusable(!travado);
                campo.setFocusableInTouchMode(!travado);
                campo.setCursorVisible(!travado);
            }
        }
    }
}
