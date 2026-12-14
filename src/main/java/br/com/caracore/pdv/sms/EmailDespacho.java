// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;

/**
 * O pedido que chegou pela ponte de e-mail entra pelo mesmo portao do pedido que
 * chegou pelo Wi-Fi: mesma conferencia de repeticao, mesmo teto do dia da fala que
 * mandou e as mesmas permissoes do radio. A validade da licenca nao se consulta
 * neste portao. O que muda e so a marca na trilha: o receptor nao devolve aviso.
 */
public final class EmailDespacho implements EmailBridge.Despacho {

    private final Context context;
    private final ChaveValor store;

    public EmailDespacho(Context context, ChaveValor store) {
        this.context = context.getApplicationContext();
        this.store = store;
    }

    @Override
    public boolean executar(String origem, String referencia, String para, String texto, String destino) {
        SmsDispatch.Ack resultado = SmsDispatch.enviar(new SmsLocalState(context), new PhoneRadio(context),
                origem, referencia, 0L, para, texto);
        if (resultado.repetido()) {
            // a primeira passada ja fez o que tinha de fazer: o recado nao e novo
            return false;
        }
        if (!resultado.ok()) {
            // recusado pelo portao (licenca, cota, permissao): consumido assim mesmo,
            // porque reler a caixa nao vai destravar o envio
            return true;
        }
        new TrilhaDoPedido(store, CifraDoKeystore.doAparelho())
                .registrar(referencia, origem, TrilhaDoPedido.CANAL_EMAIL, para, destino);
        return true;
    }
}
