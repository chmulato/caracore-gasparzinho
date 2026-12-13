// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

/**
 * O plim do fantasminha: som curto e suave que so toca quando o pareamento com o
 * Gaspar fecha com sucesso. Sai pela trilha de sonoridade, entao o silencioso do
 * aparelho continua valendo. O volume fica em 55% e o pico do arquivo ja e meia
 * escala: os dois juntos ficam longe de estourar o aparelho de quem pareia.
 */
final class SomDoPareamento {

    private static final float VOLUME = 0.55f;

    /** O arquivo tem ~450 ms; solta o player com folga para a cauda nao ser cortada. */
    private static final long LIBERAR_EM_MS = 900;

    private SomDoPareamento() {
    }

    /** Toca uma vez. O player se libera sozinho quando o som acaba: nada vaza. */
    static void tocar(Context contexto) {
        SoundPool player = null;
        try {
            final Context app = contexto.getApplicationContext();
            AudioAttributes atributos = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            player = new SoundPool.Builder()
                    .setMaxStreams(1)
                    .setAudioAttributes(atributos)
                    .build();
            final SoundPool dono = player;
            final Handler fila = new Handler(Looper.getMainLooper());
            dono.setOnLoadCompleteListener((pool, amostra, status) -> {
                if (status == 0) {
                    pool.play(amostra, VOLUME, VOLUME, 1, 0, 1f);
                }
                fila.postDelayed(pool::release, LIBERAR_EM_MS);
            });
            dono.load(app, R.raw.som_fantasminha, 1);
        } catch (RuntimeException falhou) {
            // som de festa nunca pode derrubar o pareamento; o player ja criado se solta aqui,
            // porque sem som nenhum o listener de carga nao vai avisar o fim depois
            if (player != null) {
                player.release();
            }
            PdvSmsLogger.w("SomDoPareamento", "som nao tocado: " + falhou);
        }
    }
}