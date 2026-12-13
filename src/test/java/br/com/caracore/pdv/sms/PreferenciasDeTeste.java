// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

final class PreferenciasDeTeste {
    final Map<String, Object> valores = new HashMap<>();
    final Context contexto = mock(Context.class);
    final SharedPreferences preferencias = mock(SharedPreferences.class);
    final SharedPreferences.Editor editor = mock(SharedPreferences.Editor.class);

    PreferenciasDeTeste() {
        when(contexto.getApplicationContext()).thenReturn(contexto);
        when(contexto.getSharedPreferences(anyString(), anyInt())).thenReturn(preferencias);
        when(preferencias.edit()).thenReturn(editor);
        when(preferencias.getString(anyString(), nullable(String.class)))
                .thenAnswer(c -> valores.containsKey(c.getArgument(0))
                        ? valores.get(c.getArgument(0)) : c.getArgument(1));
        when(preferencias.getInt(anyString(), anyInt()))
                .thenAnswer(c -> valores.containsKey(c.getArgument(0))
                        ? valores.get(c.getArgument(0)) : c.getArgument(1));
        when(preferencias.getLong(anyString(), anyLong()))
                .thenAnswer(c -> valores.containsKey(c.getArgument(0))
                        ? valores.get(c.getArgument(0)) : c.getArgument(1));
        when(preferencias.getBoolean(anyString(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenAnswer(c -> valores.containsKey(c.getArgument(0))
                        ? valores.get(c.getArgument(0)) : c.getArgument(1));
        // a existencia da chave importa: cota e sequencia por origem herdam a lista de
        // antes so na primeira vez, e sem este conferir tudo viraria heranca para sempre.
        when(preferencias.contains(anyString())).thenAnswer(c -> valores.containsKey(c.getArgument(0)));
        when(editor.putString(anyString(), nullable(String.class))).thenAnswer(c -> guardar(c.getArgument(0), c.getArgument(1)));
        when(editor.putInt(anyString(), anyInt())).thenAnswer(c -> guardar(c.getArgument(0), c.getArgument(1)));
        when(editor.putLong(anyString(), anyLong())).thenAnswer(c -> guardar(c.getArgument(0), c.getArgument(1)));
        when(editor.putBoolean(anyString(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenAnswer(c -> guardar(c.getArgument(0), c.getArgument(1)));
        when(editor.remove(anyString())).thenAnswer(c -> guardar(c.getArgument(0), null));
        when(editor.commit()).thenReturn(true);
    }

    private SharedPreferences.Editor guardar(String chave, Object valor) {
        if (valor == null) {
            valores.remove(chave);
        } else {
            valores.put(chave, valor);
        }
        return editor;
    }
}
