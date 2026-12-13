// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.telephony.SmsManager;

import java.util.ArrayList;

/**
 * O radio do celular. A mensagem sai partida como o operadora pede e o celular
 * lembra do pedido na sua trilha local: o receptor nao devolve aviso de entrega
 * por canal nenhum.
 */
public final class PhoneRadio implements SmsDispatch.Radio {

    private final Context context;

    public PhoneRadio(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void enviar(String numero, String texto, String jobId) {
        SmsManager sms = SmsManager.getDefault();
        ArrayList<String> partes = sms.divideMessage(texto);
        if (partes.size() == 1) {
            sms.sendTextMessage(numero, null, partes.get(0), null, null);
        } else {
            sms.sendMultipartTextMessage(numero, null, partes, null, null);
        }
    }
}
