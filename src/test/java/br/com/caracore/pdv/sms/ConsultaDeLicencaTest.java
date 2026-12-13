// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.util.Calendar;
import java.util.Locale;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Robolectric.buildContentProvider;

/**
 * A porta que o PDV Desktop usa pelo ADB para conferir a licencia do celular
 * ({@code content query --uri content://br.com.caracore.pdv.sms.licenca/licenca}).
 * O que se cobra aqui e a forma do contrato: quatro colunas na ordem da casa, a chave
 * legivel, o mes da chave dito certo e nada escrito por quem so quer ler.
 */
@RunWith(RobolectricTestRunner.class)
public class ConsultaDeLicencaTest {

    private Context contexto;
    private LicencaContentProvider provedor;

    @Before
    public void liga() {
        contexto = RuntimeEnvironment.getApplication();
        provedor = buildContentProvider(LicencaContentProvider.class).create().get();
    }

    @Test
    public void consultaSemLicencaDevolveAsQuatroColunasDaCasa() {
        Cursor cursor = provedor.query(LicencaContentProvider.CONTENT_URI, null, null, null, null);

        assertNotNull("o PDV espera uma tabela, nao um vazio", cursor);
        assertArrayEquals(new String[]{LicencaContentProvider.COL_HARDWARE_ID,
                LicencaContentProvider.COL_CHAVE, LicencaContentProvider.COL_VALIDA,
                LicencaContentProvider.COL_MES_ANO}, cursor.getColumnNames());
        assertEquals(1, cursor.getCount());
        cursor.moveToFirst();
        assertEquals("", cursor.getString(1));
        assertEquals("sem chave nao ha licencia a mostrar", 0, cursor.getInt(2));
        assertEquals("", cursor.getString(3));
        cursor.close();
    }

    @Test
    public void chaveDoMesEmCursoVoltaLegivelComLicencaValida() {
        String chave = chaveDeMes(0);
        new SmsPreferences(contexto).setChaveLicenca(chave);

        Cursor cursor = consulta();
        cursor.moveToFirst();
        assertEquals(chave, cursor.getString(1));
        assertEquals(1, cursor.getInt(2));
        assertEquals("o mes da chave e o que o PDV confere", chave.substring(3, 9),
                cursor.getString(3));
        cursor.close();
    }

    @Test
    public void chaveDeMesQueJaPassouVoltaInvalida() {
        new SmsPreferences(contexto).setChaveLicenca(chaveDeMes(-12));

        Cursor cursor = consulta();
        cursor.moveToFirst();
        assertEquals("licenca vencida nao segura o envio", 0, cursor.getInt(2));
        cursor.close();
    }

    @Test
    public void chaveForaDoFormatoDaCasaNaoViraMesAno() {
        new SmsPreferences(contexto).setChaveLicenca("CC-2026-abcd");

        Cursor cursor = consulta();
        cursor.moveToFirst();
        assertEquals("", cursor.getString(3));
        assertEquals(0, cursor.getInt(2));
        cursor.close();
    }

    @Test
    public void outroCaminhoDaMesmaAutoridadeDevolveNada() {
        assertNull("a porta so atende a licenca",
                provedor.query(Uri.parse("content://" + LicencaContentProvider.AUTHORITY + "/outro"),
                        null, null, null, null));
    }

    @Test
    public void provedorSoLeENaoGraveaNadaPorQuemChegouParaConsultar() {
        assertNull(provedor.getType(LicencaContentProvider.CONTENT_URI));
        assertNull("quem so consulta nao escreve chave",
                provedor.insert(LicencaContentProvider.CONTENT_URI, null));
        assertEquals(0, provedor.delete(LicencaContentProvider.CONTENT_URI, null, null));
        assertEquals(0, provedor.update(LicencaContentProvider.CONTENT_URI, null, null, null));
    }

    // ------------------------------------------------------------------ miudezas

    private Cursor consulta() {
        Cursor cursor = provedor.query(LicencaContentProvider.CONTENT_URI, null, null, null, null);
        assertNotNull(cursor);
        return cursor;
    }

    /** Uma chave no formato da casa, {@code deslocamento} meses a partir do mes corrente. */
    private static String chaveDeMes(int deslocamento) {
        Calendar cal = Calendar.getInstance(Locale.US);
        cal.add(Calendar.MONTH, deslocamento);
        return String.format(Locale.US, "CC-%04d%02d-abcd1234",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
    }
}