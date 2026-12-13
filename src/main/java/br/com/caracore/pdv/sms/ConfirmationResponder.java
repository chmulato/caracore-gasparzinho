// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Devolve ao Gaspar a decisão tomada no celular, cifrada com a chave do pareamento.
 *
 * A decisão nunca se perde em silêncio: fica guardada neste celular e é reenviada
 * enquanto o pedido tem validade. O que decide aqui é o resultado da volta, medido
 * na porta do computador (gaspar/sms/server.py), que atende receipt, key e
 * diagnostic:
 *
 * - chegou: o computador leu a decisão e ela sai da fila de reenvio;
 * - tentar depois: o computador está desligado ou ocupado, e a fila continua dele;
 * - sem porta: o computador respondeu que esta rota não existe, e insistir não muda
 *   nada — a decisão fica marcada com o motivo e sai da fila sem ser apagada.
 *
 * A volta é só pelo Wi-Fi: a ponte de e-mail leva estado do rádio e resposta do
 * cliente, nunca decisão de confirmação (EmailEnvelope não tem este tipo). Por isso o
 * reenvio acontece na subida do serviço e sempre que o computador dá sinal de vida no
 * soquete, e o que não coube no prazo sai da fila com o motivo no histórico.
 */
public final class ConfirmationResponder {

    /** A decisão chegou ao computador. */
    static final int CHEGOU = 0;
    /** O computador não atendeu agora; a fila para neste item e tenta na próxima vez. */
    static final int TENTA_DEPOIS = 1;
    /** O computador não tem esta porta: insistir no mesmo endereço não faz a decisão chegar. */
    static final int SEM_PORTA = 2;

    private ConfirmationResponder() {
    }

    public static boolean enviar(Context context, ConfirmationRequest pedido, String status, String metodo) {
        return entregar(context, pedido, status, metodo) == CHEGOU;
    }

    static int entregar(Context context, ConfirmationRequest pedido, String status, String metodo) {
        try {
            if (pedido.ehTeste()) {
                return CHEGOU;
            }
            SmsPreferences prefs = new SmsPreferences(context);
            String baseUrl = prefs.getPdvBaseUrl();
            String secret = prefs.getGatewaySharedSecret();
            if (baseUrl == null || baseUrl.isEmpty() || secret == null || secret.isEmpty()) {
                return TENTA_DEPOIS;
            }
            GatewayCrypto crypto = GatewayCrypto.fromBase64(secret);
            if (crypto == null) {
                return TENTA_DEPOIS;
            }
            String endpoint = baseUrl.replaceAll("/+$", "") + "/api/mobile/confirmacao";
            int resposta = post(endpoint, crypto, pedido.id, status, metodo);
            if (resposta >= 200 && resposta < 300) {
                ConfirmationStore.marcarEnviado(context, pedido.id);
                return CHEGOU;
            }
            if (resposta == 404 || resposta == 405) {
                ConfirmationStore.marcarDescarte(context, pedido.id,
                        "o computador não recebe decisões por esta porta");
                return SEM_PORTA;
            }
            return TENTA_DEPOIS;
        } catch (Exception falha) {
            // sem keystore ou sem memoria a decisao continua no celular: tentar depois
            PdvSmsLogger.w("ConfirmationSender", "falha inesperada na volta da decisao " + pedido.id, falha);
            return TENTA_DEPOIS;
        }
    }

    public static void reenviarPendentes(Context context) {
        try {
            long agora = System.currentTimeMillis();
            for (ConfirmationStore.Envio envio : ConfirmationStore.filaDeEnvio(context)) {
                if (envio.pedido.expirado(agora)) {
                    ConfirmationStore.marcarDescarte(context, envio.pedido.id, "o prazo do pedido venceu");
                    continue;
                }
                if (entregar(context, envio.pedido, envio.status, envio.metodo) == TENTA_DEPOIS) {
                    break;
                }
            }
        } catch (Exception falha) {
            // o dreno nunca derruba quem o chama: a fila tenta de novo na proxima subida
            PdvSmsLogger.w("ConfirmationSender", "falha ao reenviar decisoes pendentes", falha);
        }
    }

    /** O código HTTP da volta, ou -1 quando a conversa nem chegou ao computador. */
    private static int post(String endpoint, GatewayCrypto crypto, String id, String status, String metodo) {
        HttpURLConnection conn = null;
        try {
            JSONObject payload = new JSONObject();
            payload.put("id", id);
            payload.put("status", status);
            payload.put("metodo", metodo == null ? "" : metodo);
            payload.put("ts", System.currentTimeMillis() / 1000L);
            byte[] blob = crypto.encrypt(payload.toString().getBytes(StandardCharsets.UTF_8));

            JSONObject body = new JSONObject();
            body.put("blob", Base64.encodeToString(blob, Base64.NO_WRAP));
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);

            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            return conn.getResponseCode();
        } catch (Exception e) {
            PdvSmsLogger.i("ConfirmationSender", "decisao: " + e.getMessage());
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
