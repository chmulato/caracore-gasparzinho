# Compilar, assinar e instalar o app do celular

Referência de ambiente, build, assinatura, instalação por cabo e erros
conhecidos do aplicativo Android da loja. O que conversa com quem usa o
aplicativo está no [README.md](README.md), o guia de uso; a visão de cada
versão e a trilha de validação moram na custódia interna da casa, fora deste
repositório público. O conteúdo abaixo foi transferido
do README sem perda de comando ou de caminho. A seção do painel de Wi-Fi foi conferida
e reescrita contra o código do aplicativo em 23/11/2026.

## Requisitos

| Item | Descrição |
|------|-----------|
| JDK 17 ou superior | Android Gradle Plugin 8.7 exige JDK 17+ (não aceita mais JDK 8/11). O config.bat procura JDK 21 e 17. |
| Android SDK | ANDROID_HOME definido ou SDK em %LOCALAPPDATA%\Android\Sdk. Inclui platform-tools (adb) e, para build, platforms;android-35 e build-tools 35.0.0. |
| Celular | Android 7.0 (API 24) ou superior, chip/SIM, depuração USB ativada, cabo USB conectado ao PC. Android 13+ pede também a permissão de notificações. |

Detalhes de instalação: use os atalhos `config.bat`, `build.bat` e
`publicar-celular.bat` deste diretório, com JDK 17+ e Android SDK instalados.

## Configuração inicial

### Java (JAVA_HOME)

O `config.bat` detecta JDK 17+ automaticamente (C:\Program Files\Java\jdk-21 e
jdk-17; Eclipse Adoptium; Amazon Corretto). Se nenhum for encontrado, exibe aviso:
o AGP 8.7 exige JDK 17+ e o build vai falhar. JDK 8 e 11 não servem mais.

Para fixar um JDK, edite `config.bat` e defina, por exemplo:

```batch
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
```

Ou copie `config.bat.example` para `config.bat` e ajuste. O config.bat é usado por:
build.bat, criar-keystore.bat, verificar-keystore.bat, instalar-gradle-wrapper.bat.

### Android SDK (ANDROID_HOME)

Defina ANDROID_HOME apontando para a raiz do SDK. Se não estiver definido,
build.bat e publicar-celular.bat usam %LOCALAPPDATA%\Android\Sdk se existir.

Conteúdo mínimo do SDK (via sdkmanager): platform-tools, platforms;android-35,
build-tools;35.0.0. Exemplo:

```batch
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

Para instalar o SDK do zero: use `baixar-dependencias-android.bat` (requer Python
3.6+). Opções: --sdk-root=..., --accept-licenses, --install-cmdline-tools.

### Gradle Wrapper

Se `gradle\wrapper\gradle-wrapper.jar` não existir, o build.bat chama
automaticamente `instalar-gradle-wrapper.bat`. Para instalar ou reinstalar
manualmente:

```batch
instalar-gradle-wrapper.bat
```

O script usa o Gradle apontado pela variável GRADLE_89 (a pasta de uma
distribuição sua, ex.: `C:\tools\gradle-8.9`) se
existir bin\gradle.bat; caso contrário, baixa Gradle 8.9. Para outro caminho:
defina GRADLE_89 antes de executar.

## Build

O projeto usa Android Gradle Plugin 8.7.3, Gradle 8.9, compileSdk/targetSdk 35 e
exige JDK 17 ou superior.

### Testes unitarios de regressao

Os testes em `src\test` executam na JVM, sem instalar o aplicativo no celular.
Para executar todos, no diretorio `android`:

```batch
gradlew.bat testDebugUnitTest
```

Para exercitar somente as regras de despacho de SMS, da escuta do gateway e da
leitura do QR de pareamento:

```batch
gradlew.bat testDebugUnitTest --tests br.com.caracore.pdv.sms.SmsDispatchTest --tests br.com.caracore.pdv.sms.OuvidorDaLojaTest --tests br.com.caracore.pdv.sms.SetupPayloadTest
```

Estes casos cobrem limites, duplicidade e recusa de SMS, alem de campos
obrigatorios do QR. Nao substituem testes no emulador ou no aparelho,
nem comprovam cobertura total. O Gradle configura o projeto antes de executar
os testes e pode ler a configuracao local de assinatura; nao use esse comando
quando o acesso a ela estiver proibido.

O mapeamento entre as regras inventariadas, testes existentes e lacunas está na
custódia interna da casa, fora deste repositório.

### Cobertura local com JaCoCo

No diretorio `android`, execute:

```batch
gradlew.bat jacocoDebugUnitTestCoverageVerification
```

O comando executa `testDebugUnitTest`, gera os relatorios HTML e XML em
`build\reports\jacoco\jacocoDebugUnitTestReport\` e falha quando a cobertura
de linhas nao for **maior que 80%**. Falta de dados de execucao ou de classes
de producao, omissao da tarefa de testes ou filtros de testes tambem causam
falha. Para apenas gerar o relatorio completo, sem exigir o limite, use
`gradlew.bat jacocoDebugUnitTestReport`.

O denominador inclui todas as classes Java de producao da variante debug,
inclusive telas e servicos; somente classes geradas `R`, `BuildConfig` e
`Manifest` sao excluidas. Esta medicao considera apenas testes unitarios; nao
inclui testes no emulador nem garante que todas as regras de negocio foram
exercitadas. Consulte a matriz de regras para localizar as lacunas.
Como os demais comandos Gradle deste projeto, a configuracao pode ler a
configuracao local de assinatura.

### APK debug (teste e publicar-celular)

```batch
build.bat
```

O build usa o diretório `build\` no projeto. O APK fica em
`build\outputs\apk\debug\pdv-sms-enviar-<versao>.apk` (o nome sai do
`versionName` do `build.gradle`; na 2.0 e `pdv-sms-enviar-2.0.apk`) para scripts
como publicar-celular.bat.

O script: aplica config.bat para JAVA_HOME; verifica ANDROID_HOME; chama
instalar-gradle-wrapper.bat se o jar do wrapper não existir; executa gradlew
--stop, gradlew assembleDebug --no-build-cache --max-workers=1
-Dorg.gradle.vfs.watch=false.

### APK release (assinado, Play Store ou distribuição)

Exige `keystore.properties` com storeFile, storePassword, keyAlias e keyPassword.
Veja a seção Assinatura release.

```batch
build.bat release
```

O APK é gerado em `build\outputs\apk\release\pdv-sms-enviar-<versao>-release.apk`
(o `versionName` no nome; na 2.0, `pdv-sms-enviar-2.0-release.apk`).

### AAB para Play Store (bundle)

Exige `keystore.properties` configurado (mesma seção Assinatura release).

```batch
build.bat bundle
```

Ou, como alias:

```batch
build.bat aab
```

O AAB é gerado em `build\outputs\bundle\release\pdv-sms-enviar-release.aab`. Para
limpar antes: `build.bat clean bundle`.

### Build com limpeza (evitar AccessDenied em .dex)

Se houver AccessDeniedException num `.dex` do build, rode:

```batch
build.bat clean
```

Ou para release:

```batch
build.bat clean release
```

O clean executa gradlew --stop, gradlew clean e remove `build\`. Se AccessDenied
persistir, feche o Android Studio e rode `build.bat clean` de novo. Como último
recurso, o administrador da máquina pode liberar a pasta do projeto no painel do
antivírus instalado — o projeto não traz nem executa nenhum script para isso.

## Instalação no celular por cabo

Conecte o celular por USB com Depuração USB ativada. No celular, aceite "Permitir
depuração USB" (e "Sempre permitir" se existir).

```batch
publicar-celular.bat
```

O script: valida ANDROID_HOME e adb; gera o APK com build.bat se o APK debug não
existir; verifica dispositivo em state=device (adb devices) e Android API >= 24;
tenta desativar verifier_verify_adb_installs e package_verifier_enable; instala com
adb install -r; em falha, tenta adb install -r -t e, se precisar, adb push + pm
install -r -t.

Log: `publicar-celular.log` na pasta do script.

Se adb devices mostrar offline: desligue e reconecte o cabo; aceite "Permitir
depuração USB"; em Opções do desenvolvedor, "Revogar autorizações de depuração
USB" e reconecte. Tente também: adb kill-server e adb start-server.

Se mostrar unauthorized: no celular deve aparecer "Permitir depuração USB?". Toque
em Permitir. Se não aparecer: desbloqueie a tela, reconecte o cabo ou revogue as
autorizações em Opções do desenvolvedor e reconecte.

Se a instalação falhar com INSTALL_FAILED_VERIFICATION_FAILURE: desative
temporariamente o Play Protect (Google, Segurança, Verificação de apps); ou copie
o APK para o celular e instale abrindo o arquivo.

## Conferir se o app está funcionando

Com o celular conectado por cabo e o app instalado:

```batch
verificar-app.bat
```

Verifica: dispositivo conectado e autorizado (adb devices com linha terminando em
"device"); app br.com.caracore.pdv.sms instalado; permissão SEND_SMS concedida
(dumpsys package). Encerra com código 0 se tudo OK, 1 se algo falhar.

O envio de teste **não** é feito por cabo. Abra o Gaspar, entre em **Celular /
SMS** e use **Enviar teste**; o pedido chega cifrado ao celular, o celular manda
pelo chip e responde na hora com o ack cifrado (aceito, repetido ou recusado com
o motivo). O celular guarda o pedido na sua trilha local e não devolve aviso por
nenhum outro canal.

Alternativa para conceder SEND_SMS sem abrir o app (em muitos dispositivos
funciona):

```batch
adb shell pm grant br.com.caracore.pdv.sms android.permission.SEND_SMS
```

## Caminho do pedido e contrato do pareamento

O acionamento externo por cabo foi desativado de propósito: o envio por
`adb shell am start -e number -e body` não funciona mais porque a activity de envio
deixou de ser exportada e passou a exigir a permissão de assinatura interna. O caminho
normal é:

1. O Gaspar está aberto no computador, com **Ponte ativa**.
2. O celular está na mesma rede e pareado (chave pública registrada).
3. O PDV (ou o **Enviar teste** do painel) entrega o pedido ao Gaspar.
4. O Gaspar fecha o pedido com a chave do celular e envia pela porta TCP **49998**
   (a descoberta do aparelho usa UDP **49999**).

O celular conhece duas ações, já descifradas do envelope:

```json
{"action":"send_sms","id":"p-001","origem":"PDV","seq":1,
 "number":"+5541999998888","message":"sua conta está vencida"}
```

```json
{"action":"configurar_email","id":"c-001","usuario":"loja@loja.local",
 "host_caixa":"imap.loja.local","porta_caixa":993,
 "host_saida":"smtp.loja.local","porta_saida":465,"saida_starttls":true,
 "caixa":"pedidos@loja.local","remetente":"Loja da Esquina","senha":"..."}
```

- `origem` é rótulo da fila, nunca trava: a chave que abre o quadro é a
  autoridade. Ação que não é nenhuma das duas é recusada como
  `"acao desconhecida"`.
- `send_sms` aceita o pedido em claro ou dentro de `envelope`, cifrado ponta a
  ponta com a chave pública que o celular ofereceu no próprio ack.
- `configurar_email` grava os ajustes, sela a senha no Keystore do aparelho e
  levanta a ponte; sem senha o ack diz `email_incompleto` e nada liga.
- O celular recusa pedido repetido (`id` já visto), fora das regras ou com o
  switch desligado, e responde no ack com o motivo.
- O ack cifrado é a única resposta. Não há rota de devolução: o receptor envia,
  grava o pedido na trilha local e se cala.

### Teto do texto e campos do envelope de e-mail

* O teto do texto é de **480 pontos de código** (`SmsDispatch.TEXTO_MAXIMO`,
  `SmsDispatch.java:15`), medido com `codePointCount`: um emoji vale um, não dois.
  Acima do teto o ack devolve `"mensagem acima de 480 caracteres"`. O texto que
  passa vai ao operadora como chegou, sem aparar as pontas.
* Texto vazio (`""`) ou feito só de espaço, tabulação e quebra de linha cai no
  mesmo portão do número ausente: o ack devolve `"pedido incompleto"`, **sem**
  consumir a cota do dia e **sem** acionar o rádio do celular. Vale igual nos dois
  caminhos, porque os dois chamam o mesmo portão (`SmsDispatch.enviar`).
* A cota é de **300 SMS por dia por `origem`** (`SmsPreferences.DAILY_LIMIT`); a
  fala que não declara origem paga a conta do contador comum.
* A ponte de e-mail lê o envelope cifrado com estes campos: `v` (versão, hoje `1`),
  `tipo` (tem de ser `"pedido"`), `referencia` (não vazia, é a trava de repetição),
  `origem` (precisa bater com a origem do assunto, quando declarada) e `para`/`texto`.
  O corpo cifrado precisa ter ao menos 28 bytes (IV de 12 + etiqueta GCM de 16) e ser
  base64 sem lacuna. Campo que falta ou envelope que não abre gera recusa muda,
  nunca envio.
* A porta de envio **não consulta validade de licença**: quem consulta é a tela de
  configuração (`ConfigActivity.java:283`) e o provedor de licença
  (`LicencaContentProvider.java:52`).

O aviso de fim de backup é um broadcast do Android endereçado ao app:

```batch
adb shell am broadcast -p br.com.caracore.pdv.sms -a br.com.caracore.pdv.sms.BACKUP_UPDATE --es token <token> --es timestamp <YYYY_MM_DD_HH_MM_SS> --es status OK
```

O `-p` é obrigatório: a partir do Android 8, broadcast implícito para app em
segundo plano é bloqueado pelo sistema ("Background execution not allowed") e o
aviso nunca chega. Medido no emulador Android 13: sem `-p` o receptor não roda;
com `-p` e token certo grava `last_backup_timestamp`/`last_backup_status`; com
`-p` e token errado não grava nada. O app compara o token com o guardado em
comparação de tempo constante; recusa gera a linha "Aviso de backup recusado:
token ausente ou invalido." no log.

O código do PDV que manda esse aviso (projeto separado) fica em
`AdbSmsProvider.sendBackupUpdateBroadcast`.

## Vetores compartilhados de cifra (AES-GCM)

Os envelopes trocados entre o Gaspar (computador) e o Gasparzinho (celular)
seguem as mesmas regras de `gaspar/sms/crypto.py`, replicadas em
`GatewayCrypto.java`:

- Chave: `base64` do segredo compartilhado; com menos de 32 bytes deriva-se
  SHA-256; em qualquer caso só os primeiros 32 bytes são a chave AES-256.
- Envelope: IV aleatório de 12 bytes na frente, texto cifrado no meio e
  etiqueta GCM de 16 bytes no fim, sem dados autenticados extras (AAD).

Os vetores de teste compartilhados vivem em
`src/test/java/br/com/caracore/pdv/sms/BridgeCryptoVectorsTest.java`: quatro
pares de segredo/blob (18, 32 e 48 bytes, mais um caso com acentuação UTF-8),
gerados pelo cifrador do Gaspar na máquina que roda a ponte de e-mail, e oito
casos que provam os dois sentidos: o celular abrindo exatamente o que o
computador escreve (inclusive o corpo quebrado em linhas de e-mail e a recusa
de chave de outro pareamento) e o que o celular escreve voltando pelo caminho
inverso (IV na frente, etiqueta de 16 bytes no fim, IV aleatório).

A conferência reproduzível no lado do computador usa os mesmos literais do
teste; como o IV está dentro de cada blob, a decifragem é determinística:

```python
import base64, hashlib
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

def chave(segredo_b64):
    bruto = base64.b64decode(segredo_b64, validate=True)
    if len(bruto) < 32:
        bruto = hashlib.sha256(bruto).digest()
    return bruto[:32]

def abre(segredo_b64, blob_b64):
    blob = base64.b64decode(blob_b64)
    return AESGCM(chave(segredo_b64)).decrypt(blob[:12], blob[12:], None).decode("utf-8")
```

Rodar `abre` com os quatro pares registrados devolve os textos claros do
teste (`CLARO_PEDIDO`, `CLARO_COMPROVANTE`, `CLARO_RESPOSTA`, `CLARO_UTF8`).
Para gerar um blob novo no lado do computador, use
`crypto.encrypt(crypto.key_from_base64(segredo_b64), texto)`.

## Estado das ações do celular e da distribuição (corte de 2026-12-13)

O celular chegou a conhecer três ações. `confirmar_operacao` saiu do app no
corte da 2.0: o computador nunca emitiu o pedido (`confirmar_operacao` tinha 0
ocorrências em `gaspar/` na `master`, medido em 12/12/2026) e a volta
`POST /api/mobile/confirmacao` ficou sem destino. O telefone é receptor: o que
resta são `send_sms` e `configurar_email`, e a única resposta é o ack cifrado do
próprio quadro.

A publicação do pacote Android continua dependente de autorização explícita:
a esteira `.github/workflows/android.yml` só empacota APK/AAB assinados em
etiqueta `android-v*` ou em disparo manual com os segredos do keystore
(`android.yml:14` e `:150`), e o manifesto do canal é assinado à parte. Sem
etiqueta autorizada e sem manifesto não há pacote publicado.

## Painel do Wi-Fi da loja

O cartão **Wi-Fi da loja** guarda SSID e senha no próprio aparelho, pela
`WifiCredentialStore`, cifrados com chave do Android Keystore (`AES/GCM`, tag de 128
bits e IV aleatório gravado na frente do blob). As regras medidas no código:

- Senha aceita de **8 a 63 caracteres** (`WifiActivity.java:74`). Fora disso o app
  recusa e nada é gravado.
- Revelar, copiar e gerar QR passam antes por `comAutorizacao`: aparelho sem trava de
  tela (`KeyguardManager.isDeviceSecure`, `WifiActivity.java:121`) recusa, e com trava a
  confirmação sai por `DeviceAuth.confirmar` — biometria ou PIN/senha do próprio celular.
- A senha revelada volta a ficar mascarada em **30 s** (`TEMPO_SENHA_NA_TELA`,
  `WifiActivity.java:37`); a cópia sai da área de transferência em **60 s**
  (`TEMPO_SENHA_COPIADA`), e só quando o conteúdo ainda é aquela senha. No Android 13 ou
  mais novo a cópia vai marcada como sensível (`ClipDescription.EXTRA_IS_SENSITIVE`).
- O QR usa o formato `WIFI:T:WPA;S:<ssid>;P:<senha>;H:false;;` (`WifiQr.java:15`), é
  gerado em 640×640 e se esconde em **60 s**.
- **Testar ligação** abre um TCP ao host e porta do pareamento com prazo de
  **2 500 ms** (`WifiActivity.java:250`) e mostra o tempo gasto; sem conexão ele orienta
  em vez de só falhar.

Nada do painel é enviado para servidor nenhum e o app não altera o roteador.

## Licença Premium e exposição para o PDV

A chave (`CC-AAAAmm-{hex8}`) é aceita de duas formas:

1. **Digitada no painel**: o cartão **Licença** tem o campo da chave e o botão
   **Salvar chave**. O texto é normalizado por `LicenseSms.chaveDe`: aceita a
   chave pura, o prefixo `CC-LICENSE:` / `CARACORE-KEY:` em qualquer caixa e
   espaços em volta; o que não casar com `CC-\d{6}-[0-9a-fA-F]{8}` é recusado com
   aviso e nada é gravado.
2. **Pelo QR de configuração**, aplicada junto com IP, porta e segredo.

A chave fica em `SmsPreferences` e `isLicencaValida()` exige mês atual ou futuro.
O botão "Verificar Conexão USB" consulta `adb_enabled` e indica se a depuração USB
está ativa para o PDV. O app deixou de ter o campo "Número que envia a licença" e
o receptor de SMS.

Consulta protegida (a partir do 1.5, publicado): o ContentProvider `licenca` exige
a permissão de assinatura `br.com.caracore.pdv.sms.permission.SMS_INTERNAL`. Só um
aplicativo assinado com a mesma chave deste app lê `hardware_id` (ANDROID_ID),
`chave`, `valida` (1 ou 0) e `mes_ano` (YYYYMM extraído da chave). O
`adb shell content query` deixa de responder: o shell não tem essa permissão. O
APK do 1.4 publicado na
[Release Android 1.4](https://github.com/chmulato/caracore-mascote/releases/tag/android-v1.4)
**não** tem essa trava: nele o provedor está exportado e sem permissão de leitura,
medido no APK baixado da release.

O PDV 4.1.0 não consulta esse provedor — ele decide o plano Premium pela licença
assinada da máquina (`LicencaPro`), não pela chave que chega por SMS ao celular. A
exposição foi mantida apenas como recurso interno, restrito aos apps da Cara Core
assinados com a mesma chave.

## Estado de qualidade do corte 2.0 (medido em 2026-12-13)

Gate local verde na árvore do corte: `lintDebug` com 0 erros e 42 avisos,
**441 testes em 49 classes**, 0 falhas, 0 erros, 0 pulos, e o portão de cobertura
passando — linhas 2.995 de 3.459 = **86,59**% contra a régua da casa (>80%),
métodos 547 de 584 = 93,66%, classes 88 de 92 = 95,65%. O corte tirou a
confirmação de operação, o comprovante do rádio e a tela de envio interna, então a
contagem caiu da linha anterior; o que ficou cobre o fluxo enxuto da 2.0: QR,
escuta na rede da loja, entrega remota da caixa de e-mail, cota e trilha por fala.
A prova em aparelho físico e em caixa de e-mail real continua em
[docs/validacao-de-campo-gasparzinho-2.md](https://github.com/chmulato/caracore-gasparzinho/blob/master/docs/validacao-de-campo-gasparzinho-2.md),
que é o portão da etiqueta e do empacotamento.

## Assinatura release

### 1. Criar o keystore

```batch
criar-keystore.bat
```

Gera `pdv-sms-release.keystore` e o alias `pdv-sms` (RSA 2048, validade 10000
dias). Use uma senha segura. O keytool pede senha e dados do certificado (nome,
organização, etc.).

Se o keystore já existir, o script avisa e não sobrescreve. Apague o arquivo se
quiser criar outro. Nenhum keystore, senha ou `keystore.properties` faz parte
deste repositório.

### 2. Configurar keystore.properties

```batch
copy keystore.properties.example keystore.properties
```

Edite `keystore.properties`:

```
storeFile=pdv-sms-release.keystore
storePassword=SUA_SENHA
keyAlias=pdv-sms
keyPassword=SUA_SENHA
```

Caminhos em storeFile são relativos ao diretório do projeto ou absolutos.
Não versionar keystore.properties nem o .keystore (inclua no .gitignore).

Para validar a senha do keystore antes do build:

```batch
verificar-keystore.bat
```

O script pede a senha e executa `keytool -list`. Se o alias `pdv-sms` for
exibido, a senha está correta. Se o build release ou bundle ainda falhar, verifique
espaços, BOM ou encoding em `keystore.properties` (ANSI ou UTF-8 sem BOM).

Se a senha foi esquecida ou o keystore está corrompido, use `recriar-keystore.bat`:
renomeia o keystore atual para `.bak` e chama `criar-keystore.bat`. Use apenas para
app novo; apps já publicados na Play Store precisam do mesmo keystore para
atualização.

### 3. Build release

```batch
build.bat release
```

Para AAB (Play Store): `build.bat bundle` ou `build.bat aab`. Saída:
`build\outputs\bundle\release\pdv-sms-enviar-release.aab`.

## Estrutura do projeto

```
caracore-gasparzinho/
  build.bat                     build APK debug, release ou AAB (Gradle); build em build\
  config.bat                    JAVA_HOME; procura JDK 17+ (AGP 8.7 não aceita JDK 8/11)
  config.bat.example            modelo para config.bat
  criar-keystore.bat            gera pdv-sms-release.keystore
  recriar-keystore.bat          backup do keystore e cria novo; só para app novo
  verificar-keystore.bat        valida senha do keystore com keytool -list
  instalar-gradle-wrapper.bat   instala gradle-wrapper.jar (Gradle 8.9)
  publicar-celular.bat          instala APK via adb; valida dispositivo, API 24+
  verificar-app.bat             verifica: dispositivo, app instalado, permissão SEND_SMS
  validar-canal-atualizacao.bat bancada da esteira do canal (manifesto, assinatura, APK)
  baixar-dependencias-android.bat  chama script Python para baixar platform-tools, platforms, build-tools
  baixar-dependencias-android.py
  build.gradle                  build em build\ (pasta do projeto), JaCoCo e a régua de cobertura
  gradle.properties             org.gradle.workers.max=1, org.gradle.parallel=false
  settings.gradle
  gradlew, gradlew.bat, gradle/wrapper/
  keystore.properties.example   copiar para keystore.properties e preencher
  src/main/
    AndroidManifest.xml         PdvSmsApp; ConfigActivity (launcher), WifiActivity,
                                EmailActivity, ScanSetupActivity (QR);
                                GatewayListenerService, EmailPonteServico;
                                BootReceiver, BackupUpdateReceiver;
                                LicencaContentProvider e o FileProvider do canal
    java/br/com/caracore/pdv/sms/   65 arquivos
      telas: PdvSmsApp, ConfigActivity, ScanSetupActivity, WifiActivity, EmailActivity
      escuta do computador: GatewayListenerService, GatewayCrypto, E2ECrypto,
        E2EKeySender, SetupPayload, SetupDiagnosticHelper, PareamentoPorOrigem,
        PortaoDeHost, PadraoDoEndereco, TelefoneGuardado, SomDoPareamento
      envio pelo chip e trilha: SmsDispatch, PhoneRadio, SmsLocalState, SmsPreferences,
        TrilhaDoPedido, LicenseSms, BackupToken
      caixa de e-mail: EmailBridge, EmailDespacho, EmailEnvelope, EmailKeystore,
        EmailMemoria, EmailPonteServico, EmailPreferencias, EmailRecado, ImapClient,
        SmtpClient, TlsDaPonte, GuardaDeLinhas
      Wi-Fi da loja: WifiCredentialStore, WifiQr, DeviceAuth
      canal de atualização: ClienteDeCanal, ManifestoDoCanal, MemoriaDoCanal,
        PreferenciasDoCanal, TransporteDoCanal, DescarregaApk, InstaladorDoApk,
        NumeroDaVersao, Ed25519Puro, B64DoAparelho
      sigilo e casa: CifraDoKeystore, CofreDeSegredos, ChaveValor, PreferenciasChaveValor,
        CarimboDeFormato, B64, PdvSmsLogger, ErrorReporter, AppExceptionHandler,
        PdvSmsException e as exceções (SmsSendException, SmsValidationException,
        SmsPermissionException, SmsDisabledException)
      Android: BootReceiver, BackupUpdateReceiver, LicencaContentProvider
    res/layout/activity_config.xml, activity_wifi.xml, activity_email.xml
    res/values/strings.xml, colors.xml, styles.xml
    res/drawable/ (bg_header, bg_card, ic_menu_hamburger, ic_fechar_menu),
    res/drawable-nodpi/gasparzinho_mascote.png, res/raw/som_fantasminha.wav,
    res/xml/file_paths.xml, res/mipmap-*/ic_launcher*
  src/test/java/br/com/caracore/pdv/sms/   testes unitários (Robolectric + JVM)
  docs/tecnico.md, docs/arquivo-de-versoes-android.md,
  docs/validacao-de-campo-gasparzinho-2.md
  ferramentas/assinar_manifesto_do_canal.py
  releases/archive/             pacotes publicados de cada versão
  assets/                       imagem da vitrine e arquivo
  .github/workflows/android.yml build, testes, lint e empacotamento
  README.md, README_NERD.md, BUILD.md, CONTRIBUTING.md, LICENSE, NOTICE
  (os cadernos internos de status, regras de teste e guardas vivem fora deste
  repositório, na custódia interna da casa)
```

## Erros comuns

| Erro | Causa ou solução |
|------|------------------|
| Java não encontrado / AGP exige JDK 17 | Instale JDK 17 ou 21 (ex.: Eclipse Adoptium). Ajuste config.bat com o caminho em JAVA_HOME. |
| ANDROID_HOME não definido | Defina a variável para a raiz do Android SDK ou instale em %LOCALAPPDATA%\Android\Sdk. |
| gradle-wrapper.jar não encontrado | Execute instalar-gradle-wrapper.bat. O build.bat tenta chamá-lo automaticamente. |
| aapt2 / no repositories | Em settings.gradle deve haver dependencyResolutionManagement com repositories { google(); mavenCentral() }. |
| keytool não reconhecido | Use criar-keystore.bat, que usa %JAVA_HOME%\bin\keytool. |
| Keystore was tampered with or password incorrect (release/bundle) | Execute verificar-keystore.bat para validar a senha. Confira storePassword e keyPassword em keystore.properties (sem espaços antes/depois do =). Salve em ANSI ou UTF-8 sem BOM. |
| adb: device offline | Desconecte e reconecte o cabo; aceite "Permitir depuração USB"; tente adb kill-server e adb start-server. |
| device unauthorized | No celular, toque em Permitir em "Permitir depuração USB?". Se não surgir, desbloqueie a tela, reconecte ou revogue autorizações em Opções do desenvolvedor. |
| INSTALL_FAILED_VERIFICATION_FAILURE | Desative Play Protect ou instale o APK manualmente (copiar para o aparelho e abrir o arquivo). |
| AccessDeniedException num `.dex` do build | O build usa build\ no projeto. Rode build.bat clean e em seguida build.bat. Se persistir, feche o Android Studio; como último recurso, o administrador da máquina libera a pasta do projeto no painel do antivírus. |
| APK vazio ou muito pequeno | Verifique ANDROID_HOME e se existem platforms e build-tools. Tente: gradlew clean assembleDebug --no-build-cache. |

## Referências

- [README.md](README.md) – visão do aplicativo para quem usa.
- [README_NERD.md](README_NERD.md) – transparência técnica: releases, hashes,
  guardas medidas e licenças.
- [Variáveis de ambiente do Android (ANDROID_HOME)](https://developer.android.com/studio/command-line/variables)
- [sdkmanager](https://developer.android.com/studio/command-line/sdkmanager)
- [Assinatura de apps Android](https://developer.android.com/studio/publish/app-signing)
