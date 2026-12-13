// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

/**
 * Servico em primeiro plano que escuta o computador da loja na rede Wi-Fi
 * (Soberania Digital). O celular e receptor: quem manda pede, quem recebe faz.
 * UDP 49999: responde a CARACORE-PDV-DISCOVER com CARACORE-APK|ip|49998.
 * TCP 49998: recebe comando JSON criptografado (AES), ex.: {"action":"send_sms","number":"...","message":"..."}
 * ou {"action":"configurar_email","usuario":"...","host_caixa":"...","senha":"..."}: a caixa de
 * e-mail do Gaspar chega pelo canal ja pareado, sem tela nem segredo no log.
 */
public class GatewayListenerService extends Service {

    private static final String DISCOVER_MAGIC = "CARACORE-PDV-DISCOVER";
    private static final String RESPONSE_PREFIX = "CARACORE-APK|";
    private static final int DISCOVER_PORT = 49999;
    private static final int COMMAND_PORT = 49998;
    private static final String CHANNEL_ID = "pdv_gateway_channel";

    private volatile boolean running = true;
    private Thread udpThread;
    private Thread tcpThread;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(1, createNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        SmsPreferences prefs = new SmsPreferences(this);
        final PareamentoPorOrigem pareamentos =
                new PareamentoPorOrigem(prefs::getGatewaySecretFor, new B64DoAparelho());
        if (!pareamentos.pareado()) {
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            // o que nao abrir fica dito na tela: ensureKeyPair grava o aviso do estado que achou
            E2ECrypto.ensureKeyPair(this);
        } catch (Exception e) {
            PdvSmsLogger.i("GatewayListener", "chave de ponta a ponta: " + e.getMessage());
        }
        new Thread(() -> {
            try {
                E2EKeySender.send(this);
            } catch (Exception falha) {
                PdvSmsLogger.w("GatewayListener", "falha ao enviar a chave de ponta a ponta", falha);
            }
        }).start();

        if (udpThread == null || !udpThread.isAlive()) {
            udpThread = new Thread(() -> runUdpDiscovery());
            udpThread.start();
        }
        if (tcpThread == null || !tcpThread.isAlive()) {
            tcpThread = new Thread(() -> runTcpServer(pareamentos));
            tcpThread.start();
        }
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }

    private void runUdpDiscovery() {
        try (DatagramSocket socket = new DatagramSocket(DISCOVER_PORT)) {
            socket.setBroadcast(true);
            byte[] buf = new byte[256];
            DatagramPacket packet = new DatagramPacket(buf, buf.length);
            while (running) {
                try {
                    socket.setSoTimeout(2000);
                    socket.receive(packet);
                    String received = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                    if (DISCOVER_MAGIC.equals(received)) {
                        String localIp = getLocalIpAddress();
                        if (localIp != null) {
                            String response = RESPONSE_PREFIX + localIp + "|" + COMMAND_PORT;
                            byte[] out = response.getBytes(StandardCharsets.UTF_8);
                            DatagramPacket reply = new DatagramPacket(out, out.length, packet.getAddress(), packet.getPort());
                            socket.send(reply);
                            PdvSmsLogger.i("GatewayListener", "Discovery response sent to " + packet.getAddress());
                        }
                    }
                } catch (Exception e) {
                    if (running) PdvSmsLogger.i("GatewayListener", "UDP: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            PdvSmsLogger.i("GatewayListener", "UDP socket: " + e.getMessage());
        }
    }

    private void runTcpServer(PareamentoPorOrigem pareamentos) {
        try (ServerSocket server = new ServerSocket(COMMAND_PORT)) {
            server.setSoTimeout(3000);
            while (running) {
                try {
                    Socket client = server.accept();
                    new Thread(() -> handleClient(client, pareamentos)).start();
                } catch (Exception e) {
                    if (!running) break;
                }
            }
        } catch (Exception e) {
            PdvSmsLogger.i("GatewayListener", "TCP server: " + e.getMessage());
        }
    }

    private void handleClient(Socket client, PareamentoPorOrigem pareamentos) {
        try {
            client.setSoTimeout(15000);
            byte[] lenBuf = new byte[4];
            int read = readFully(client.getInputStream(), lenBuf);
            if (read != 4) return;
            int len = ByteBuffer.wrap(lenBuf).getInt();
            if (len <= 0 || len > 65536) return;
            byte[] encrypted = new byte[len];
            read = readFully(client.getInputStream(), encrypted);
            if (read != len) return;
            PareamentoPorOrigem.Aberto aberto = pareamentos.abrir(encrypted);
            if (aberto == null) {
                // nao foi escrito com uma chave desta loja: nao ha para quem responder
                PdvSmsLogger.i("GatewayListener", "comando de fora do pareamento: ignorado");
                return;
            }
            writeAck(client, aberto.par, dispatchCommand(aberto));
        } catch (Exception e) {
            PdvSmsLogger.i("GatewayListener", "handleClient: " + e.getMessage());
        } finally {
            try {
                client.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static int readFully(java.io.InputStream in, byte[] buf) throws java.io.IOException {
        int total = 0;
        while (total < buf.length) {
            int n = in.read(buf, total, buf.length - total);
            if (n <= 0) break;
            total += n;
        }
        return total;
    }

    private JSONObject dispatchCommand(PareamentoPorOrigem.Aberto aberto) {
        JSONObject ack = new JSONObject();
        try {
            ack.put("ok", false);
            JSONObject entrada = new JSONObject(aberto.texto());
            String origem = texto(entrada, "origem");
            // o celular nao conhece produtos: a chave que abre e da loja, e o que a fala declarar
            // e so o rotulo da fila. Sem portao de origem, o pedido de quem ja pareado nunca fica mudo.
            String productora = origem == null || origem.trim().isEmpty() ? aberto.par.origem() : origem.trim();
            String action = texto(entrada, "action");
            String number = texto(entrada, "number");
            String message = texto(entrada, "message");
            String id = texto(entrada, "id");
            String base = texto(entrada, "base");
            String envelope = texto(entrada, "envelope");
            long seq = entrada.optLong("seq", 0L);
            if (id == null || id.trim().isEmpty()) {
                ack.put("error", "pedido sem identificador");
                return ack;
            }
            String jobId = id.trim();
            ack.put("id", jobId);
            SmsPreferences prefs = new SmsPreferences(this);
            // anunciar uma chave que este celular nao abre e o que deixa o pedido descer
            // em claro sem ninguem ver: so se oferece a ponta a ponta que funciona de fato
            CarimboDeFormato.Estado cifra = E2ECrypto.estado(this);
            if (cifra == CarimboDeFormato.Estado.NENHUM) {
                try {
                    ack.put("key", E2ECrypto.ensureKeyPair(this));
                    cifra = E2ECrypto.estado(this);
                } catch (Exception naoTemChave) {
                    PdvSmsLogger.i("GatewayListener", "chave de ponta a ponta: " + naoTemChave.getMessage());
                }
            }
            if (cifra == CarimboDeFormato.Estado.ABRE) {
                if (!ack.has("key")) {
                    ack.put("key", E2ECrypto.getPublicKeyBase64(this));
                }
                prefs.setE2eAviso(null);
            } else {
                prefs.setE2eAviso(cifra.name());
                ack.put("aviso", avisoDe(cifra));
                PdvSmsLogger.i("GatewayListener", "ponta a ponta indisponivel: " + cifra);
            }
            if (base != null && !base.isEmpty()) {
                prefs.setPdvBaseUrl(base);
            }
            if ("configurar_email".equals(action)) {
                return dispatchEmailConfig(ack, entrada);
            }
            if (!"send_sms".equals(action)) {
                ack.put("error", "acao desconhecida");
                return ack;
            }
            if (envelope != null && !envelope.isEmpty()) {
                try {
                    byte[] plain = E2ECrypto.open(this, envelope, jobId.getBytes(StandardCharsets.UTF_8));
                    JSONObject inner = new JSONObject(new String(plain, StandardCharsets.UTF_8));
                    number = inner.optString("number", null);
                    message = inner.optString("message", null);
                    // uma fala que abriu e a prova viva de que o pareamento voltou
                    prefs.setE2eAviso(null);
                } catch (IllegalArgumentException torto) {
                    // o pedido veio malformado: nao ha nada a refazer no celular
                    ack.put("error", "envelope invalido");
                    PdvSmsLogger.i("GatewayListener", "envelope: " + torto.getMessage());
                    return ack;
                } catch (Exception naoAbre) {
                    // o pedido foi cifrado com uma chave que este aparelho nao tem mais: ele nao
                    // se reescreve sozinho, e o lojista precisa ver que a fala parou de ir
                    CarimboDeFormato.Estado estado = E2ECrypto.estado(this);
                    prefs.setE2eAviso(estado.name());
                    ack.put("error", "o pedido nao abriu com a chave deste celular");
                    ack.put("aviso", avisoDe(estado));
                    PdvSmsLogger.i("GatewayListener", "envelope: " + naoAbre.getMessage());
                    return ack;
                }
            }
            SmsDispatch.Ack resultado = SmsDispatch.enviar(
                    new SmsLocalState(this), new PhoneRadio(this), productora, jobId, seq, number, message);
            if (resultado.ok()) {
                // a trilha e local: o celular lembra por onde cada pedido saiu, sem devolver nada
                new TrilhaDoPedido(new PreferenciasChaveValor(this), CifraDoKeystore.doAparelho())
                        .registrar(jobId, productora, TrilhaDoPedido.CANAL_WIFI, number, "");
                ack.put("ok", true);
                ack.put("status", resultado.status());
                if (SmsDispatch.STATUS_ACEITO.equals(resultado.status())) {
                    PdvSmsLogger.i("GatewayListener", "Pedido entregue ao radio do celular.");
                }
            } else {
                ack.put("error", resultado.erro());
            }
        } catch (Exception e) {
            try {
                ack.put("ok", false);
                ack.put("error", "falha ao processar o pedido");
            } catch (Exception ignored) {
            }
            PdvSmsLogger.i("GatewayListener", "dispatchCommand: " + e.getMessage());
        }
        return ack;
    }

    /**
     * Recebe do Gaspar 2.0 a caixa de e-mail da loja: grava os ajustes, sela a senha
     * no keystore do aparelho, liga a ponte e a levanta. Nenhum segredo sai daqui:
     * o ack so diz o que o lojista precisa ver, e o log nunca ve conteudo.
     */
    private JSONObject dispatchEmailConfig(JSONObject ack, JSONObject entrada) {
        try {
            EmailPreferencias ponte = new EmailPreferencias(this);
            ponte.salvarAjustes(texto(entrada, "host_caixa"), entrada.optInt("porta_caixa", 0),
                    texto(entrada, "host_saida"), entrada.optInt("porta_saida", 0),
                    entrada.optBoolean("saida_starttls", false), texto(entrada, "usuario"),
                    texto(entrada, "caixa"), texto(entrada, "remetente"));
            String senha = texto(entrada, "senha");
            if (senha != null && !senha.trim().isEmpty()
                    && !EmailKeystore.guardarSenhaDeApp(this, senha.trim())) {
                ack.put("ok", false);
                ack.put("error", "a senha nao pode ser selada neste celular");
                return ack;
            }
            ponte.setAtiva(ponte.estaConfigurada());
            if (ponte.estaAtiva()) {
                startService(new Intent(this, EmailPonteServico.class));
            }
            ack.put("ok", true);
            ack.put("status", ponte.estaAtiva() ? "email_ligado" : "email_incompleto");
            PdvSmsLogger.i("GatewayListener", "Caixa de e-mail recebida do computador.");
        } catch (Exception e) {
            try {
                ack.put("ok", false);
                ack.put("error", "falha ao guardar a caixa de e-mail");
            } catch (Exception ignored) {
            }
            PdvSmsLogger.i("GatewayListener", "dispatchEmailConfig: " + e.getMessage());
        }
        return ack;
    }

    /** A frase que volta ao computador quando este celular nao consegue cifrar de ponta a ponta. */
    private static String avisoDe(CarimboDeFormato.Estado estado) {
        if (estado == CarimboDeFormato.Estado.FORMATO_MAIS_NOVO) {
            return "a protecao deste celular foi gravada por um app mais novo: atualize o aplicativo";
        }
        if (estado == CarimboDeFormato.Estado.NENHUM) {
            return "este celular ainda nao tem chave de ponta a ponta";
        }
        return "a chave deste celular mudou: refaca o pareamento para voltar a cifrar de ponta a ponta";
    }

    private static String texto(JSONObject objeto, String campo) {
        if (objeto == null || !objeto.has(campo) || objeto.isNull(campo)) return null;
        return objeto.optString(campo, null);
    }

    private void writeAck(Socket client, PareamentoPorOrigem.Par par, JSONObject ack) {
        try {
            byte[] blob = par.selar(ack.toString().getBytes(StandardCharsets.UTF_8));
            OutputStream out = client.getOutputStream();
            out.write(ByteBuffer.allocate(4).putInt(blob.length).array());
            out.write(blob);
            out.flush();
        } catch (Exception e) {
            PdvSmsLogger.i("GatewayListener", "ack: " + e.getMessage());
        }
    }

    private static String getLocalIpAddress() {
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces(); en.hasMoreElements(); ) {
                NetworkInterface intf = en.nextElement();
                for (Enumeration<InetAddress> enumIpAddr = intf.getInetAddresses(); enumIpAddr.hasMoreElements(); ) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!inetAddress.isLoopbackAddress() && inetAddress instanceof Inet4Address) {
                        return inetAddress.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.gateway_canal_nome), NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.gateway_canal_desc));
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification createNotification() {
        Intent intent = new Intent(this, ConfigActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.gateway_notif_titulo))
                .setContentText(getString(R.string.gateway_notif_texto))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }
}
