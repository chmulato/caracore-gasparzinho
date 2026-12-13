// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

/**
 * Lançada quando o envio de SMS é solicitado com o app desativado pelo painel de configuração.
 */
public class SmsDisabledException extends PdvSmsException {

    public SmsDisabledException() {
        super("App desativado nas configurações", "App desativado. Ative em Configurações.");
    }
}
