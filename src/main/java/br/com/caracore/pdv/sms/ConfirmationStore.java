// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Fila dos pedidos de confirmação e histórico das decisões.
 * Fica no próprio celular: nada depende de internet para decidir.
 */
public final class ConfirmationStore {

    private static final String PREFS = "pdv_confirm_prefs";
    private static final String KEY_PENDENTES = "pendentes";
    private static final String KEY_HISTORICO = "historico";
    private static final int MAX_PENDENTES = 20;
    private static final int MAX_HISTORICO = 100;

    private ConfirmationStore() {
    }

    private static synchronized SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static JSONArray lerArray(SharedPreferences p, String chave) {
        try {
            return new JSONArray(p.getString(chave, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public static synchronized boolean conhecido(Context context, String id) {
        return buscar(prefs(context), id) != null;
    }

    private static JSONObject buscar(SharedPreferences p, String id) {
        JSONArray pendentes = lerArray(p, KEY_PENDENTES);
        for (int i = 0; i < pendentes.length(); i++) {
            JSONObject o = pendentes.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        JSONArray historico = lerArray(p, KEY_HISTORICO);
        for (int i = 0; i < historico.length(); i++) {
            JSONObject o = historico.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    private static JSONObject paraJson(ConfirmationRequest r) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", r.id);
            o.put("tipo", r.tipo);
            o.put("referencia", r.referencia);
            o.put("valor", r.valorCentavos);
            o.put("motivo", r.motivo);
            o.put("expira", r.expiraEmMillis);
            o.put("recebido", r.recebidoEmMillis);
            o.put("origem", r.origem);
            o.put("enviado", false);
        } catch (JSONException ignored) {
        }
        return o;
    }

    private static ConfirmationRequest paraPedido(JSONObject o) {
        return new ConfirmationRequest(
                o.optString("id"),
                o.optString("tipo"),
                o.optString("referencia"),
                o.optLong("valor"),
                o.optString("motivo"),
                o.optLong("expira"),
                o.optLong("recebido"),
                o.optString("origem"));
    }

    /** Guarda o pedido; devolve false se o mesmo identificador já foi visto. */
    public static synchronized boolean enfileirar(Context context, ConfirmationRequest pedido) {
        try {
            SharedPreferences p = prefs(context);
            if (conhecido(context, pedido.id)) return false;
            JSONArray pendentes = lerArray(p, KEY_PENDENTES);
            JSONArray novo = new JSONArray();
            novo.put(paraJson(pedido));
            int limite = Math.min(pendentes.length(), MAX_PENDENTES - 1);
            for (int i = 0; i < limite; i++) {
                JSONObject o = pendentes.optJSONObject(i);
                if (o != null) novo.put(o);
            }
            p.edit().putString(KEY_PENDENTES, novo.toString()).apply();
            return true;
        } catch (Exception falha) {
            // sem preferencias nao ha fila: o pedido nao entra e o chamador segue vivo
            PdvSmsLogger.w("ConfirmationStore", "falha ao enfileirar pedido " + pedido.id, falha);
            return false;
        }
    }

    public static synchronized ConfirmationRequest pendente(Context context, String id) {
        try {
            JSONObject o = buscar(prefs(context), id);
            if (o == null) return null;
            return paraPedido(o);
        } catch (Exception falha) {
            // leitura quebrada nao derruba quem pergunta: sem pedido legivel a tela fecha
            PdvSmsLogger.w("ConfirmationStore", "falha ao ler o pedido " + id, falha);
            return null;
        }
    }

    /** true quando o pedido já foi decidido: o registro dele está no histórico. */
    public static synchronized boolean decidido(Context context, String id) {
        try {
            JSONArray historico = lerArray(prefs(context), KEY_HISTORICO);
            for (int i = 0; i < historico.length(); i++) {
                JSONObject o = historico.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))) return true;
            }
            return false;
        } catch (Exception falha) {
            // leitura quebrada vale como "nao decidido": pendente tambem vem null e a tela fecha
            PdvSmsLogger.w("ConfirmationStore", "falha ao consultar a decisao de " + id, falha);
            return false;
        }
    }

    public static synchronized List<String> pendentesIds(Context context) {
        try {
            JSONArray pendentes = lerArray(prefs(context), KEY_PENDENTES);
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < pendentes.length(); i++) {
                JSONObject o = pendentes.optJSONObject(i);
                if (o != null) ids.add(o.optString("id"));
            }
            return ids;
        } catch (Exception falha) {
            // fila ilegivel vale como vazia: a pergunta nao pode derrubar quem consulta
            PdvSmsLogger.w("ConfirmationStore", "falha ao ler a fila de pendentes", falha);
            return new ArrayList<>();
        }
    }

    public static synchronized boolean marcadoEnviado(Context context, String id) {
        try {
            JSONObject o = buscar(prefs(context), id);
            return o != null && o.optBoolean("enviado");
        } catch (Exception falha) {
            // sem leitura nao ha como afirmar envio: vale como "nao enviado", com log
            PdvSmsLogger.w("ConfirmationStore", "falha ao consultar o envio de " + id, falha);
            return false;
        }
    }

    public static synchronized void marcarEnviado(Context context, String id) {
        try {
            marcar(context, id, "enviado", true);
        } catch (Exception falha) {
            PdvSmsLogger.w("ConfirmationStore", "falha ao marcar envio de " + id, falha);
        }
    }

    /**
     * Tira a decisão da fila de reenvio dizendo por que ela não vai chegar: o prazo do
     * pedido venceu ou o computador não tem a porta. A decisão continua no histórico,
     * com o motivo, e nunca é apagada nem fingida como entregue.
     */
    public static synchronized void marcarDescarte(Context context, String id, String motivo) {
        try {
            marcar(context, id, "descarte", motivo);
        } catch (Exception falha) {
            PdvSmsLogger.w("ConfirmationStore", "falha ao registrar descarte de " + id, falha);
        }
    }

    private static synchronized void marcar(Context context, String id, String campo, Object valor) {
        SharedPreferences p = prefs(context);
        JSONArray pendentes = lerArray(p, KEY_PENDENTES);
        JSONArray historico = lerArray(p, KEY_HISTORICO);
        escrever(pendentes, id, campo, valor);
        escrever(historico, id, campo, valor);
        p.edit()
                .putString(KEY_PENDENTES, pendentes.toString())
                .putString(KEY_HISTORICO, historico.toString())
                .apply();
    }

    private static void escrever(JSONArray lista, String id, String campo, Object valor) {
        for (int i = 0; i < lista.length(); i++) {
            JSONObject o = lista.optJSONObject(i);
            if (o == null || !id.equals(o.optString("id"))) {
                continue;
            }
            try {
                o.put(campo, valor);
            } catch (JSONException ignored) {
            }
        }
    }

    /**
     * true quando existe decisao guardada a espera do computador. O descarte limpo nao
     * conta: o que ja tem porta fechada ou prazo vencido ficou no historico e nao volta
     * a bater.
     */
    public static synchronized boolean haDecisoesGuardadas(Context context) {
        return !filaDeEnvio(context).isEmpty();
    }

    /** Decisão decidida que ainda não chegou ao computador. */
    public static final class Envio {
        public final ConfirmationRequest pedido;
        public final String status;
        public final String metodo;

        Envio(ConfirmationRequest pedido, String status, String metodo) {
            this.pedido = pedido;
            this.status = status;
            this.metodo = metodo;
        }
    }

    public static synchronized List<Envio> filaDeEnvio(Context context) {
        try {
            JSONArray historico = lerArray(prefs(context), KEY_HISTORICO);
            List<Envio> fila = new ArrayList<>();
            for (int i = 0; i < historico.length(); i++) {
                JSONObject o = historico.optJSONObject(i);
                if (o == null || o.optBoolean("enviado")) continue;
                if (!o.optString("descarte").isEmpty()) continue;
                if ("teste".equals(o.optString("origem"))) continue;
                fila.add(new Envio(paraPedido(o), o.optString("status"), o.optString("metodo")));
            }
            return fila;
        } catch (Exception falha) {
            // fila ilegivel nao pode derrubar quem pergunta: vale como vazia, com log
            PdvSmsLogger.w("ConfirmationStore", "falha ao ler a fila de envio", falha);
            return new ArrayList<>();
        }
    }

    /** Fecha o pedido: sai da fila e entra no histórico com a decisão. */
    public static synchronized void decidir(Context context, String id, String status, String metodo) {
        SharedPreferences p = prefs(context);
        JSONArray pendentes = lerArray(p, KEY_PENDENTES);
        JSONObject alvo = null;
        JSONArray restantes = new JSONArray();
        for (int i = 0; i < pendentes.length(); i++) {
            JSONObject o = pendentes.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) {
                alvo = o;
            } else if (o != null) {
                restantes.put(o);
            }
        }
        if (alvo == null) return;
        try {
            alvo.put("status", status);
            alvo.put("metodo", metodo);
            alvo.put("decididoEm", System.currentTimeMillis());
        } catch (JSONException ignored) {
        }
        JSONArray historico = lerArray(p, KEY_HISTORICO);
        JSONArray novoHistorico = new JSONArray();
        novoHistorico.put(alvo);
        int limite = Math.min(historico.length(), MAX_HISTORICO - 1);
        for (int i = 0; i < limite; i++) {
            JSONObject o = historico.optJSONObject(i);
            if (o != null) novoHistorico.put(o);
        }
        p.edit()
                .putString(KEY_PENDENTES, restantes.toString())
                .putString(KEY_HISTORICO, novoHistorico.toString())
                .apply();
    }

    /** Linhas prontas para a tela de histórico, da mais recente para a mais antiga. */
    public static synchronized List<String> historicoFormatado(Context context) {
        try {
            JSONArray historico = lerArray(prefs(context), KEY_HISTORICO);
            List<String> linhas = new ArrayList<>();
            for (int i = 0; i < historico.length(); i++) {
                JSONObject o = historico.optJSONObject(i);
                if (o == null) continue;
                ConfirmationRequest pedido = paraPedido(o);
                String status = o.optString("status", "?");
                String metodo = o.optString("metodo", "");
                String quando = android.text.format.DateFormat.format("dd/MM HH:mm",
                        new java.util.Date(o.optLong("decididoEm", System.currentTimeMillis()))).toString();
                String descarte = o.optString("descarte", "");
                linhas.add(quando + " — " + pedido.tituloTipo() + " " + pedido.valorFormatado()
                        + " (" + pedido.referencia + "): " + status
                        + (metodo.isEmpty() ? "" : " via " + metodo)
                        + (descarte.isEmpty() ? "" : " — não chegou: " + descarte));
            }
            return linhas;
        } catch (Exception falha) {
            // historico ilegivel vale como vazio: a tela diz "nenhuma decisao" em vez de cair
            PdvSmsLogger.w("ConfirmationStore", "falha ao ler o historico", falha);
            return new ArrayList<>();
        }
    }
}
