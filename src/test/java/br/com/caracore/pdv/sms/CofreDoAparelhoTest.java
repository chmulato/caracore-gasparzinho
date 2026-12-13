// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato
package br.com.caracore.pdv.sms;

import android.security.keystore.KeyGenParameterSpec;
import android.util.Base64;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Os cofres que usam a chave do aparelho: a senha de app do correio, a rede Wi-Fi da loja e
 * a cifra do pareamento. Sem celular o AndroidKeyStore nao existe, entao a bancada empresta
 * uma chave de verdade da maquina num cofre falso. O que se confere aqui e a promessa da
 * casa: o que entra cifrado volta igual, a chave trocada se nomeia sem expor conteudo, e
 * nenhum segredo aparece em claro no disco nem no log.
 */
public class CofreDoAparelhoTest {

    private final PreferenciasDeTeste guarda = new PreferenciasDeTeste();
    private final Map<String, String> falou = new HashMap<>();

    private MockedStatic<KeyStore> cofreEstatico;
    private MockedStatic<KeyGenerator> geradorEstatico;
    private MockedStatic<Base64> base64Estatico;
    private MockedStatic<PdvSmsLogger> logEstatico;
    private MockedConstruction<KeyGenParameterSpec.Builder> specFalso;
    private SecretKey chave;
    private boolean temAlias = true;

    /** Uma chave AES de verdade, so que da maquina de testes. */
    private static SecretKey chaveNova() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SecretKeySpec(bytes, "AES");
    }

    @Before
    public void ligaBancada() throws Exception {
        chave = chaveNova();
        cofreEstatico = mockStatic(KeyStore.class);
        KeyStore cofre = mock(KeyStore.class);
        Mockito.when(cofre.containsAlias(anyString())).thenAnswer(c -> temAlias);
        Mockito.when(cofre.getEntry(anyString(), isNull()))
                .thenAnswer(c -> temAlias ? new KeyStore.SecretKeyEntry(chave) : null);
        cofreEstatico.when(() -> KeyStore.getInstance(anyString())).thenReturn(cofre);

        geradorEstatico = mockStatic(KeyGenerator.class);
        KeyGenerator gerador = mock(KeyGenerator.class);
        Mockito.when(gerador.generateKey()).thenAnswer(c -> chave);
        geradorEstatico.when(() -> KeyGenerator.getInstance(anyString(), anyString())).thenReturn(gerador);
        geradorEstatico.when(() -> KeyGenerator.getInstance(anyString())).thenCallRealMethod();

        base64Estatico = mockStatic(Base64.class);
        base64Estatico.when(() -> Base64.encodeToString(any(byte[].class), anyInt()))
                .thenAnswer(c -> java.util.Base64.getEncoder().encodeToString(c.getArgument(0)));
        base64Estatico.when(() -> Base64.decode(anyString(), anyInt()))
                .thenAnswer(c -> java.util.Base64.getDecoder().decode((String) c.getArgument(0)));

        logEstatico = mockStatic(PdvSmsLogger.class);
        logEstatico.when(() -> PdvSmsLogger.i(anyString(), anyString())).thenAnswer(c -> {
            falou.put(c.getArgument(0), c.getArgument(1));
            return null;
        });

        specFalso = Mockito.mockConstruction(KeyGenParameterSpec.Builder.class,
                Mockito.withSettings().defaultAnswer(Mockito.RETURNS_SELF));
    }

    @After
    public void desligaBancada() {
        specFalso.close();
        logEstatico.close();
        base64Estatico.close();
        geradorEstatico.close();
        cofreEstatico.close();
        falou.clear();
    }

    /** O arquivo inteiro como o disco veria. */
    private String disco() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> entrada : guarda.valores.entrySet()) {
            sb.append(entrada.getKey()).append('=').append(entrada.getValue()).append(';');
        }
        return sb.toString();
    }

    private void trocaAChaveDoAparelho() {
        chave = chaveNova();
    }

    // ---------------------------------------------------------------- e-mail

    @Test
    public void senhaDeAppVoltaIgualENadaFicaEmClaroNoDisco() {
        assertTrue(EmailKeystore.guardarSenhaDeApp(guarda.contexto, "  abc123xyz  "));
        assertEquals("abc123xyz", EmailKeystore.senhaDeApp(guarda.contexto));
        assertTrue(EmailKeystore.temSenhaDeApp(guarda.contexto));
        assertEquals(CarimboDeFormato.Estado.ABRE, EmailKeystore.estadoSenhaDeApp(guarda.contexto));
        assertTrue("em claro no arquivo jamais: " + disco(), !disco().contains("abc123xyz"));
        String blob = (String) guarda.valores.get("seg_senha_app");
        assertFalse("o blob e de uma linha so: " + blob, blob.contains("\n"));
        assertTrue("IV de 12 bytes na frente: " + blob.length(),
                java.util.Base64.getDecoder().decode(blob).length > 12);
    }

    @Test
    public void senhaVaziaOuSemValorNaoGuardaNada() {
        assertTrue(EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz"));
        assertFalse(EmailKeystore.guardarSenhaDeApp(guarda.contexto, "   "));
        assertTrue("o valor em branco apaga o de antes: " + disco(), guarda.valores.isEmpty());
        assertFalse(EmailKeystore.guardarSenhaDeApp(guarda.contexto, null));
        assertEquals(CarimboDeFormato.Estado.NENHUM, EmailKeystore.estadoSenhaDeApp(guarda.contexto));
    }

    @Test
    public void esquecerTiraOBlobOCarimboEAsonda() {
        EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz");
        assertEquals(3, guarda.valores.size());
        EmailKeystore.esquecerSenhaDeApp(guarda.contexto);
        assertTrue(guarda.valores.isEmpty());
        assertNull(EmailKeystore.senhaDeApp(guarda.contexto));
        assertFalse(EmailKeystore.temSenhaDeApp(guarda.contexto));
    }

    @Test
    public void chaveTrocadaDizOEstadoSemFalarDaSenha() {
        EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz");
        trocaAChaveDoAparelho();
        assertNull(EmailKeystore.senhaDeApp(guarda.contexto));
        assertEquals(CarimboDeFormato.Estado.CHAVE_TROCADA, EmailKeystore.estadoSenhaDeApp(guarda.contexto));
        assertFalse(EmailKeystore.temSenhaDeApp(guarda.contexto));
        assertTrue("o aparelho pede o segredo de novo: ",
                CarimboDeFormato.pedeReconfiguracao(EmailKeystore.estadoSenhaDeApp(guarda.contexto)));
        assertFalse("o log nao pode conter a senha: " + falou, falou.toString().contains("abc123xyz"));
    }

    @Test
    public void blobDanificadoComAChaveDeSempreEFDano() {
        EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz");
        byte[] bruto = java.util.Base64.getDecoder().decode((String) guarda.valores.get("seg_senha_app"));
        bruto[bruto.length - 1] ^= 0x01;
        guarda.valores.put("seg_senha_app", java.util.Base64.getEncoder().encodeToString(bruto));
        assertEquals(CarimboDeFormato.Estado.DANO, EmailKeystore.estadoSenhaDeApp(guarda.contexto));
        assertNull(EmailKeystore.senhaDeApp(guarda.contexto));
    }

    @Test
    public void carimboMaisNovoNaoEAbertoPorEstaVersao() {
        EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz");
        guarda.valores.put("seg_senha_app.carimbo", "gk2");
        assertEquals(CarimboDeFormato.Estado.FORMATO_MAIS_NOVO,
                EmailKeystore.estadoSenhaDeApp(guarda.contexto));
        assertNull(EmailKeystore.senhaDeApp(guarda.contexto));
        assertFalse("formato mais novo nao e para digitar de novo: ",
                CarimboDeFormato.pedeReconfiguracao(EmailKeystore.estadoSenhaDeApp(guarda.contexto)));
    }

    @Test
    public void aparelhoSemAliasAindaGuardaComAChaveQueOCofreCriou() {
        temAlias = false;
        assertTrue(EmailKeystore.guardarSenhaDeApp(guarda.contexto, "abc123xyz"));
        assertEquals("abc123xyz", EmailKeystore.senhaDeApp(guarda.contexto));
        geradorEstatico.verify(() -> KeyGenerator.getInstance(anyString(), anyString()),
                Mockito.atLeastOnce());
        assertTrue("o spec do aparelho foi montado: ", specFalso.constructed().size() > 0);
    }

    // ------------------------------------------------------------------ wifi

    @Test
    public void redeESenhaDaLojaVoltamEASemAutorizacaoNadaSai() {
        assertTrue(WifiCredentialStore.guardar(guarda.contexto, "  Loja 5G ", "senhaDeRede"));
        assertEquals("Loja 5G", WifiCredentialStore.ssid(guarda.contexto));
        assertTrue(WifiCredentialStore.temRede(guarda.contexto));
        assertTrue(WifiCredentialStore.temSenha(guarda.contexto));
        assertNull("sem o sim da tela a senha nao sai: ", WifiCredentialStore.senha(guarda.contexto, false));
        assertEquals("senhaDeRede", WifiCredentialStore.senha(guarda.contexto, true));
        assertEquals(CarimboDeFormato.Estado.ABRE, WifiCredentialStore.estadoSenha(guarda.contexto));
        assertTrue("em claro no arquivo jamais: " + disco(), !disco().contains("senhaDeRede"));
    }

    @Test
    public void redeSemNomeOuCredencialVaziaNaoEntram() {
        assertFalse(WifiCredentialStore.guardar(guarda.contexto, "   ", "senhaDeRede"));
        assertFalse(WifiCredentialStore.guardar(guarda.contexto, "Loja", null));
        assertFalse(WifiCredentialStore.temRede(guarda.contexto));
        assertTrue(guarda.valores.isEmpty());
    }

    @Test
    public void chaveTrocadaDaRedeNaoExpoeONomeNemASenha() {
        WifiCredentialStore.guardar(guarda.contexto, "Loja", "senhaDeRede");
        trocaAChaveDoAparelho();
        assertNull(WifiCredentialStore.ssid(guarda.contexto));
        assertFalse(WifiCredentialStore.temRede(guarda.contexto));
        assertEquals(CarimboDeFormato.Estado.CHAVE_TROCADA, WifiCredentialStore.estadoSenha(guarda.contexto));
        assertFalse("o log nao pode conter a credencial: " + falou, falou.toString().contains("senhaDeRede"));
    }

    // -------------------------------------------------------------- cifra comum

    @Test
    public void cifraDoAparelhoAbreOQueElaMesmaFechou() throws Exception {
        CarimboDeFormato.Cifra cifra = CifraDoKeystore.doAparelho();
        String blob = cifra.cifrar("4388");
        assertNotEquals("4388", blob);
        assertEquals("4388", cifra.decifrar(blob));
        String longo = new String(new char[400]).replace('\0', 'a');
        assertEquals(longo, cifra.decifrar(cifra.cifrar(longo)));
    }

    @Test
    public void blobSemIvnuncaAbreComoSegredoVazio() throws Exception {
        CarimboDeFormato.Cifra cifra = CifraDoKeystore.doAparelho();
        String curto = java.util.Base64.getEncoder()
                .encodeToString("pouco".getBytes(StandardCharsets.UTF_8));
        try {
            assertNull(cifra.decifrar(curto));
            fail("um blob tronco nao pode abrir");
        } catch (Exception esperado) {
            assertNotNull(esperado);
        }
        assertEquals("4388", cifra.decifrar(cifra.cifrar("4388")));
    }

    @Test
    public void cofreQueNaoCifraNaoEscreveNadaEAvise() {
        final Map<String, String> arquivo = new HashMap<>();
        ChaveValor cofre = new ChaveValor() {
            @Override
            public String texto(String chave) {
                return arquivo.get(chave);
            }

            @Override
            public void gravarTexto(String chave, String valor) {
                if (valor == null) {
                    arquivo.remove(chave);
                } else {
                    arquivo.put(chave, valor);
                }
            }
        };
        CofreDeSegredos segredo = new CofreDeSegredos(cofre, cofre, new CarimboDeFormato.Cifra() {
            @Override
            public String cifrar(String texto) throws Exception {
                throw new IllegalStateException("sem chave neste aparelho");
            }

            @Override
            public String decifrar(String blob) throws Exception {
                throw new IllegalStateException("sem chave neste aparelho");
            }
        });
        assertFalse("sem cifra o segredo nao entra em claro: ", segredo.guardar("telefone", "11999998888"));
        assertTrue(arquivo.isEmpty());
        assertNull(segredo.abrir("telefone"));
        assertFalse("o registro fala do estado, nao do conteudo: " + falou,
                falou.toString().contains("11999998888"));
    }

    @Test
    public void cofreQueAbreEMigraOQueVEioEmClaroUmaSoVez() {
        final Map<String, String> arquivo = new HashMap<>();
        final Map<String, String> legado = new HashMap<>();
        ChaveValor cofre = new ChaveValor() {
            @Override
            public String texto(String chave) {
                return arquivo.get(chave);
            }

            @Override
            public void gravarTexto(String chave, String valor) {
                if (valor == null) {
                    arquivo.remove(chave);
                } else {
                    arquivo.put(chave, valor);
                }
            }
        };
        ChaveValor antes = new ChaveValor() {
            @Override
            public String texto(String chave) {
                return legado.get(chave);
            }

            @Override
            public void gravarTexto(String chave, String valor) {
                if (valor == null) {
                    legado.remove(chave);
                } else {
                    legado.put(chave, valor);
                }
            }
        };
        CarimboDeFormato.Cifra cifraDaMaquina = new CifraDaBanca("chave da bancada");
        CofreDeSegredos segredo = new CofreDeSegredos(cofre, antes, cifraDaMaquina);
        legado.put("chave_pareamento", "  km-2024  ");
        assertEquals("km-2024", segredo.abrir("chave_pareamento"));
        assertTrue("o valor foi para o cofre: " + arquivo, arquivo.containsKey("seg_chave_pareamento"));
        assertTrue("e saiu do lugar de antes: " + legado, legado.isEmpty());
        assertEquals("km-2024", segredo.abrir("chave_pareamento"));
        segredo.esquecer("chave_pareamento");
        assertNull(segredo.abrir("chave_pareamento"));
    }
}
