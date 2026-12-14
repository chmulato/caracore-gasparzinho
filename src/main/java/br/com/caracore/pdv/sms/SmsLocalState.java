// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;

/**
 * O estado real do celular atras dos portoes de {@link SmsDispatch}: ativacao, pedidos
 * ja vistos, sequencia, permissoes do radio e a cota do dia. Licenca nao se consulta.
 */
public final class SmsLocalState implements SmsDispatch.Estado {

    private final Context context;
    private final SmsPreferences prefs;

    public SmsLocalState(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = new SmsPreferences(this.context);
    }

    @Override
    public boolean ativo() {
        return prefs.isAtivo();
    }

    @Override
    public boolean jaConhecido(String origem, String jobId) {
        return prefs.isKnownJobId(origem, jobId);
    }

    @Override
    public long ultimaSequencia(String origem) {
        return prefs.getLastSequence(origem);
    }

    @Override
    public boolean consumirCota(String origem) {
        return prefs.consumeSmsQuota(origem);
    }

    @Override
    public boolean podeEnviarSms() {
        return SetupDiagnosticHelper.checkSmsPermissions(context);
    }

    @Override
    public void registrar(String origem, String jobId, long sequencia) {
        prefs.rememberJobId(origem, jobId);
        if (sequencia > 0) {
            prefs.setLastSequence(origem, sequencia);
        }
    }
}
