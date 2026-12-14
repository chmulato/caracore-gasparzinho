# AGENTS.md - Gasparzinho 2.0 (`caracore-gasparzinho`)

Memoria viva do repositorio para quem for trabalhar aqui (agentes ou pessoas).
Data desta escrita: 2026-12-14. O retrato datado de oficina fica em
[REGISTRO-STATUS.md](REGISTRO-STATUS.md), a narrativa da aplicacao em
[STATUS_ATUAL.md](STATUS_ATUAL.md) e a matriz de cenarios em
[REGRAS-TESTES.md](REGRAS-TESTES.md). Este arquivo registra o escopo
consolidado do produto e as reguas da casa; nao repete numeros de bateria,
que so se gravam depois de medidos no log do run citado.

## 1. O que e o Gasparzinho 2.0

- Aplicativo Android **complementar** do Gaspar 2.0 (pacote
  `br.com.caracore.pdv.sms`, nome na tela **Gasparzinho**). Ele nao substitui
  o Gaspar: recebe comandos cifrados e dispara o SMS pelo chip do celular.
- Visual **branco sobre grafite** (`#1E293B`, cor `brand_primary_dark`),
  identidade fixa; qualquer troca visual futura preserva isso.
- Protocolo **agnostico e unidirecional**: o Gaspar fala uma lingua neutra e o
  aplicativo nao conhece nenhum PDV, ERP ou programa de origem.
- Teto de **480 pontos de codigo** por SMS (medido em code point nos tres
  pontos da cadeia); mensagem **vazia ou so espacos** e bloqueada **sem
  gastar cota**.
- **Sem retrocompatibilidade com 1.7.4**: o canal 2.0 nao fala com o legado.
- Lancamento previsto para **30/12/2026**. Etiquetas e releases (`android-v2.0`)
  ficam para a **Sprint 4**; nada de tag ou release antes disso por pedido do
  dono.

## 2. Trava read-only enquanto conectado ao Gaspar

Peca central: `src/main/java/br/com/caracore/pdv/sms/TravaDoPareamento.java`
(commit `ce238c6`, 2026-12-14).

- Enquanto o celular esta **pareado/conectado ao Gaspar** (chave de pareamento
  valida no cofre), **toda** configuracao recebida no acoplamento fica
  estritamente em **read-only**: rede/endpoint, canal (interruptor) e e-mail de
  reserva (usuario, senha, entradas, saidas, caixa) nas tres telas
  `ConfigActivity`, `EmailActivity` e `WifiActivity`.
- A trava vale na **escrita**, nao so no dedo: alem de `setEnabled(false)` /
  foco / cursor, cada caminho de gravacao tem guarda propria (aviso na tela e
  retorno antecipado), porque um clique em vista desligada ainda dispara
  listener em varios cenarios.
- A edicao **so volta** ao acionar **Desconectar do Gaspar**
  (`btnDesconectar` no cartao da ligacao), que chama
  `SmsPreferences.esquecerPareamento()` e limpa chave da origem, chave por
  origem e as contagens de sequencia (sem isso um pareamento novo nasceria com
  sequencia velha e o celular recusaria pedido novo).
- Fica **fora** da trava, de proposito: a pausa do envio (`switchAtivo`, a
  saida de emergencia do dono), os caminhos de pareamento (QR de ligar de
  novo, Wi-Fi, e-mail) e as acoes que nada gravam (mostrar/copiar senha,
  testar ligacao, testar acesso, bateria).
- Cobertura em teste: `TravaDoPareamentoTest` (11 casos) e
  `TelasTravadasPeloPareamentoTest` (16 casos), com a saida de emergencia e a
  porta de saida da trava conferidas junto para a regra nao virar jaula.

## 3. Operacao: Wi-Fi contra e-mail de reserva

- **Com Wi-Fi / rede local**: o Gasparzinho recebe pela **porta direta**
  (escuta local do aplicativo) e dispara o SMS; sem canal de retorno complexo.
- **Fora do alcance / sem Wi-Fi**: o aplicativo **ouve a caixa de e-mail**
  repassada no pareamento (preset de provedor, entrada e saida cifradas no
  cofre do aparelho) e dispara o SMS do mesmo jeito; o teto de 480 pontos e o
  bloqueio de texto vazio valem igual nos dois caminhos.
- O pareamento e o unico momento em que um segredo chega pela rede; depois, o
  segredo vive cifrado pelo Keystore do aparelho.

## 4. Passo 6 - bancada fisica (Mascotes 2.0)

Medido em 2026-12-14 nesta arvore (`ce238c6`):

- Assinatura do APK 2.0 via instrumento `scratch/passo6_assina.py` do repo
  irmao `caracore-mascote`: APK `pdv-sms-enviar-2.0-release.apk`,
  **2 137 165 bytes**, SHA-256
  `f14f1d29556ab3a5d639a512d19cb6ef5a86f832ab2bddf89a61107363a26ad8`,
  `versionCode 9`, `versionName 2.0`, certificado publico
  `c2f09b230c26d54411f3e4d9394737dbf6eebb073336ee7db5b27e4ae7f79ccb`
  (a mesma chave do release publicado). As senhas do
  `keystore.properties` foram conferidas **como presentes**, sem leitura nem
  impressao.
- Instalacao no **Moto G50 5G (`0076468070`)** por `adb install -r` com o
  APK assinado (as chamadas do `publicar-celular.bat`): o aparelho ja trazia o
  pacote com a **mesma** assinatura de release, entao a troca foi no lugar e
  nada de pareamento ou configuracao foi apagado. O `.bat` do repositorio
  instala o APK de **debug** (certificado `27ffb666...`, de 13/12): usar o
  `.bat` cruo rebaixaria o app ou falharia por assinatura; a rota correta e a
  chamada `adb install -r` sobre o APK de release.
- Pareamento pelo **QR de 15 minutos** do painel do Gaspar 2.0: o QR so nasce
  dentro do painel no clique em "Parear Gasparzinho" (janela "Gaspar - Celular /
  SMS"); o app nao tem campo de digicao manual de pareamento, entao o bipe e
  fisico e o token nunca se gera antes da hora do bipe.
- Pendente desta bancada: bipar o QR, conferir read-only conectado / editavel
  desconectado na tela, e os dois testes de disparo (Wi-Fi ligado pela rede
  local; fora do Wi-Fi pela caixa de e-mail). Ao encerrar, `adb kill-server`.

## 5. Reguas da casa

- **Gate local** antes de versionar (regua medida no log, nao presumida):
  `gradlew.bat testDebugUnitTest --rerun lintDebug jacocoDebugUnitTestCoverageVerification`;
  a prova de execucao e `N actionable tasks: N executed` + `BUILD SUCCESSFUL`
  + zero `FAILED`, somando os XML de
  `build/test-results/testDebugUnitTest`. Tarefa `FROM-CACHE` nao conta como
  execucao.
- **Commit em ASCII puro** (zero bytes nao-ASCII na mensagem); inventariar so
  as linhas acrescentadas quando houver heranca acentuada.
- `git add` **explicito** por caminho; nunca `git add .`.
- `REGRAS-TESTES.md` e este arquivo em **ASCII puro**; o matriz de cenarios e
  os blocos datados de rodada vivem em `REGRAS-TESTES.md` (mais novo primeiro).
- **Cercas permanentes**: nao criar tags nem releases antes da Sprint 4; nao
  acessar `E:\` nem `E:\CC_KEYS`; **nunca** ler nem exibir senhas ou o conteudo
  de `keystore.properties`; nenhum segredo em texto aberto em log, registro ou
  tela.
- Publicacao por **PR com squash** e Portao verde no SHA quando a branch do
  tronco exigir; push direto so quando o dono autorizar explicitamente.