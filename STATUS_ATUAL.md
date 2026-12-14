# Status atual - Gasparzinho, o app de envio de SMS da Cara Core

Documento de acompanhamento do estado da aplicação e da evolução. Atualizado conforme mudanças relevantes.

> **Medido em 13/12/2026 (lote de agnosticidade e identidade branca):** o
> Gasparzinho passou a aparecer no app como ele ja e na pratica: **branco**, produto da
> **Cara Core** so de **envio de SMS**, **agnostico**.
> **Tela (6 linhas de `strings.xml`, mesma contagem de linhas)**: `config_marca_slogan`
> (`:8`), `config_status_ativo` (`:14`), `config_ajuda_desc` (`:27`), o comentario do
> gateway (`:67`), `config_setup_qr_ajuda` (`:70`) e `wifi_teste_falhou` (`:113`) falam
> agora em **computador** e **Gaspar** - nenhum nome de programa de origem sobra em texto
> de tela (censo case-insensitive de `pdv`/`hub`/`comprovante` no arquivo: **0**). A linha
> `Este celular atende: %1$s` (`:122`) continua ecoando o rotulo que o pareamento declara,
> porque isso e dado do fio, nao conhecimento do app.
> **Teste de identidade invertido**: `IdentidadeGasparzinhoTest` *exigia* que slogan e
> status nomeassem as origens; agora `aMarcaCentralizaGasparzinhoECalaAsOrigens` e
> `oStatusDizQuemEnviaSemNomearOrigem` **proibem**, e a guarda nova
> `nenhumaStringDeTelaNomeiaProgramaDeOrigem` varre todos os `R.string` do app e falha se
> algum texto de tela nomear programa (os rotulos vedados sao montados por pedacos para a
> varredura do repo nao ler esta classe como superficie).
> **Visual branco sobre grafite**: os 10 PNGs legado do launcher (`ic_launcher.png` e
> `ic_launcher_round.png` de `mdpi` a `xxxhdpi`) trocaram o campo `#2F5200` por `#1E293B`
> pixel a pixel pela cobertura do fundo - **alfa identico**, **pixels do mascote byte
> identicos** e nenhum canal se moveu mais que o deslocamento do proprio campo
> (dr<=17, dg<=41, db<=59); verde dominante restante: **0** em todos. A paleta da marca em
> `colors.xml` saiu do verde para o grafite (`brand_primary #334155`,
> `brand_primary_dark #1E293B`, `brand_accent #64748B`, `brand_header_subtitle #CBD5E1`) e
> o `ic_launcher_background` da linha **10** acompanhou. Ficaram verdes de proposito as
> cores de **estado** (`status_on` e `licenca_ativa`, `#15803D`): semantica, nao marca.
> **Comentarios e scripts**: 11 linhas de javadoc em 10 arquivos apresentavam o app como
> produto do PDV e passaram a dizer "o computador" (`E2ECrypto`, `GatewayCrypto`,
> `WifiActivity`, `ScanSetupActivity`, `SmsPreferences`, `LicencaContentProvider` x2,
> `BackupToken`, `BackupUpdateReceiver`, `DeviceAuth`, `SmsDispatch`); `verificar-app.bat:48`
> deixou de chamar o app de artefato na mensagem de falha.
> **Fio intocado** (contagens re-medidas na arvore): `CARACORE-PDV-DISCOVER` 9,
> `CARACORE-APK` 5, `GASPAR PDV` 8, `br.com.caracore.pdv.sms` 156, `pdv-sms-enviar` 84,
> `pdv_sms_prefs` 5, `pdv_base_url` 1, `pdv_gateway_channel` 1, `pdv-phone` 2, e os rotulos
> `PDV`/`HUB` de `PareamentoPorOrigem.java:21-22`. A unica linha removida do lote que
> carregava token do fio foi a frase de display do `.bat`.
> **Deriva declarada**: o bloco de 12/12 acima descreve o campo verde que existia entao e
> pinava uma linha acima da atual para o fundo do launcher e uma abaixo para a descricao do
> mascote - medido hoje, `ic_launcher_background` esta em `values/colors.xml:10` e
> `config_marca_mascote` em `values/strings.xml:79`. O registro de 12/12 fica como foi
> escrito; esta linha nomeia a deriva. As quatro cercas que ainda dizem que o lote nao
> saiu do disco, no `REGRAS-TESTES.md`, sao de rodadas datadas (uma ja se declara
> vencida no proprio bloco), nao promessa viva; neste arquivo nao resta nenhuma delas.
> **Portao**: `lintDebug testDebugUnitTest jacocoDebugUnitTestCoverageVerification
> --rerun-tasks` - `BUILD SUCCESSFUL in 1m48s`, 40 de 40 tarefas executadas, **442 testes
> em 49 classes** (0 falhas, 0 erros, 0 pulos), lint **0 erros / 38 avisos**, cobertura de
> linhas **2.993 de 3.459 = 86,53%** (piso da casa 80%), metodos 547/584, classes 88/92.
> **Cerca**: commit local apenas, sem push, sem etiqueta, sem release, nada na esteira;
> Moto G50 5G (`0076468070`), tunel `49998` e `E:\` intocados.

> **Medido em 13/12/2026 (lote de limpeza sobre a árvore do corte, sem
> commit):** depois do laudo do validador, a oficina recebeu um retoque de 12
> arquivos — 8 de código e recurso, 4 de documentação. Saíram os **comentários que
> ainda prometiam o comprovante** na trilha de pedidos (a volta não existe mais: a
> única resposta é o ack do próprio quadro), o **rótulo de log** que fazia uma
> exceção parecer segredo (`E2EKeySender.java:62` agora diz
> `aviso ao entregar a chave publica:`), o bloco de javadoc órfão em
> `SmsPreferences.java` e as **3 cores órfãs** que sobraram da saída do
> `bg_chip.xml`. A gravação da cota do dia passou de `commit()` para `apply()`, o
> único caso que restava no app (`SmsPreferences.java:334`). Nenhuma linha de
> comportamento foi tocada: **`Registro.porEmail()` e `destino` ficaram** porque
> têm leitor — três e cinco assersões em `TrilhaDoPedidoTest`/`DespachoDeEmailTest`
> que provam o round-trip pela preferência; fica registrado, sem virar defeito, que
> a trilha inteira é escrita por `GatewayListenerService.java:270` e
> `EmailDespacho.java:36` e não tem leitor de produto. Vocabulário de teste
> alinhado com o caminho de hoje: `pareamentoPorOrigemSobrescreveLegado...` virou
> `pareamentoPorOrigemSobrescreveChaveDaLoja...`, `fonteLegado` virou `fonteDaLoja`,
> e o valor `"legado"` virou `"chave-da-loja"` — com os pinos das três
> documentações realinhados no mesmo lote. Continuam `legado`, porque é legado de
> verdade, a migração texto-claro→cofre (`CofreDeSegredos.java:23-92`) e o fixture
> dourado do canal (`latest-174.json`).
> **Portão reexecutado do zero neste lote:** `BUILD SUCCESSFUL in 1m44s`, 40 de 40
> tarefas executadas (`--rerun-tasks`), **441 testes em 49 classes** (0 falhas, 0
> erros, 0 pulos), lint **0 erros / 38 avisos** (caíram exatamente os 3
> `UnusedResources` e o 1 `ApplySharedPref`), cobertura de linhas **2.994 de 3.459 =
> 86,56%**, métodos 547 de 584 = 93,66%, classes 88 de 92 = 95,65%, verificação
> `jacocoDebugUnitTestCoverageVerification` verde contra o mínimo 0,8 da casa. O
> numerador da cobertura oscila entre execuções do mesmo código (2.995 → 2.999 →
> 2.994, sempre com denominador 3.459 e os mesmos 441 testes), e o motivo medido não
> é sorteio — não há `Random` em `src/test`; a régua da casa é o percentual, não o
> número cru. **Cerca (re-medida ao versionar):** o lote foi commitado localmente
> em `5ae400a` e continua sem push, sem etiqueta e sem release, nada na esteira;
> Moto G50 5G (`0076468070`), túnel `49998` e `E:\` intocados.

> **Medido em 13/12/2026 (árvore de trabalho, versionada em `5ae400a`):** o corte limpou a
> oficina: **21 arquivos apagados e 40 alterados** (só código e recursos:
> +337/−4766 linhas). O app
> passa a ser **receptor sem volta** — as únicas ações aceitas na porta 49998
> são `send_sms` e `configurar_email`; o resto devolve `acao desconhecida` e não
> faz nada. Saíram do código a confirmação de operações sensíveis
> (`ConfirmationActivity`, `ConfirmationRequest`, `ConfirmationStore`,
> `ConfirmationNotifier`, `ConfirmationResponder`, o switch e o botão **Pedido de
> teste**) e os comprovantes do rádio (`SmsStatusReceiver`, `SmsReceiptSender`):
> a única resposta do celular é o ack cifrado do próprio quadro, e a memória do
> que saiu é local (`TrilhaDoPedido`, número cifrado). A `1.7.4` deixou de ser
> compatibilidade — não há mais tela, parâmetro nem rota dela no app. **Gate
> local medido neste lote:** `BUILD SUCCESSFUL in 1m22s`, **441 testes em 49
> classes (0 falhas, 0 erros, 0 pulos)**, lint **0 erros / 42 avisos**, cobertura
> de linhas **2.995 de 3.459 = 86,59%** (a régua da casa é >80%), métodos 547 de
> 584 = 93,66%, classes 88 de 92 = 95,65%. **O placar cai de 503/52 para 441/49
> porque os casos foram embora junto com o código que eles exercitavam — não é
> regressão.** Duas ressalvas nomeadas: `setGatewaySecretFor` (chave por fala)
> continua com **0 chamadas de produto**, e `recriar-keystore.bat` foi apagado
> por engano neste lote e **restaurado do HEAD** (é custódia de chave, não
> legado). O lote foi versionado localmente em `5ae400a` e continua sem push, sem
> etiqueta e sem release; o Moto G50 5G (`0076468070`), o túnel 49998 e `E:\` não
> foram tocados. Os blocos datados
> anteriores e a seção «Histórico de alterações» registram o estado da época e
> envelhecem neles: «a 1.7 é a publicada», «o aviso do rádio volta cifrado», «a
> origem declarada ainda tem de bater com ela» e «Pedido de teste» deixaram de
> valer com este corte.

> **Medido em 12/12/2026 (`master`, com o lote deste bloco commitado):** o
> celular passa a vestir o **Gasparzinho** na v2.0: os icones do launcher
> (legado quadrado, redondo e foreground adaptativo, de `mdpi` a
> `xxxhdpi`) e a arte do cabecalho dos quatro paineis
> (`gasparzinho_mascote.png`) sao a arte oficial branca da versao crianca
> da oficina (`assets/gasparzinho.png`), sobre o verde profundo
> `#2F5200` da marca (`values/colors.xml:11`). O Gaspar verde continua
> sendo o mascote do computador; o painel de controle continua verde da
> marca e a descricao acessivel da arte passou a nomear o Gasparzinho
> (`values/strings.xml:78`). Gate local medido neste lote: **503 testes
> unitarios** em 52 classes (0 falhas, 0 erros, 0 pulados), `lintDebug`
> com **0 erros** (54 avisos) e cobertura de linhas **3605 de 4106 =
> 87,7983%** — o verificador do projeto exige mais de 80% e **aprova**.

> **Medido em 09/12/2026 (`master`, com o lote deste bloco commitado):** a versão
> em desenvolvimento continua sendo a **2.0 (código 9)** e **nada está publicado a
> partir deste repositório** — 0 etiquetas (local e remoto) e o único pacote desta
> medição é o de teste `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk`
> (2.555.988 B, sem assinar). Gate local verde: `assembleDebug` e **261 testes
> unitários** em 26 classes (0 falhas, 0 erros, 0 pulados) em 52 s. Cobertura de
> linhas medida: **2023 de 4106 = 49,27%**; o verificador do projeto exige mais de
> 80% e **reprova** — falha conhecida, declarada (ver [REGRAS-TESTES.md](REGRAS-TESTES.md)).
> O que este lote mudou no aparelho:
>
> - **Segredos cifrados em repouso**: `gateway_shared_secret`,
>   `gateway_shared_secret_pdv` / `_hub` e `backup_token` saem das preferências em
>   claro e passam para um cofre próprio (`CofreDeSegredos` + `CifraDoKeystore`,
>   AES-256-GCM com chave do Android Keystore, arquivo `pdv_sms_segs`), no padrão
>   de `WifiCredentialStore` e `EmailKeystore`. O que uma versão anterior gravou
>   em claro migra na primeira leitura, sem pedir nada ao lojista.
> - **Número de telefone cifrado em repouso** na trilha de pedidos e na fila dos
>   comprovantes (`TelefoneGuardado`): as linhas antigas, com número em claro,
>   continuam abrindo, e uma troca de chave devolve a trilha **sem** o número.
> - **Cota e anti-repetição por origem**: o teto de 300 SMS do dia, a sequência e a
>   lista de pedidos já vistos contam separados para PDV e Hub (sufixos `_pdv` /
>   `_hub`). Uma origem que ainda não contou nada herda a conta da loja inteira,
>   para a separação não devolver cota já gasta, e re-parear uma origem não apaga a
>   fala da outra. **Consequência declarada:** o teto deixa de ser do celular e
>   passa a ser por programa — no pior caso 300 do PDV mais 300 do Hub no mesmo dia.
> - **Barra do texto longo contada por caractere** (`codePointCount`, não
>   `length()`): 480 caracteres, emoji valendo 1 — como no computador e no PDV.
>   Antes, um emoji valia 2 e a mensagem era cortada antes da hora.
>
> **Do lado do computador, medido agora:** o tronco do mascote `2615099` (a rota
> entrou com `655a42f`, PR #28) **já recebe** `POST /api/mobile/confirmacao`
> (`gaspar/sms/server.py:366`), então a devolução cifrada da decisão feita neste
> app tem com quem falar. O computador ainda **não envia** `confirmar_operacao`: no
> tronco do mascote essa palavra só aparece em documento, não em código.
>
> Ficam **não exercitados**: aparelho físico (o gate acima é de máquina — Keystore,
> rádio SMS, biometria, notificação com tela bloqueada, QR lido pela câmera), caixa
> de e-mail real (a ponte foi testada contra endereço que não existe, de propósito)
> e a ida e volta da confirmação com o computador pedindo a operação.
>
> **Medido em 20/11/2026 (árvore de trabalho da época — superado pelo bloco
> acima: a 2.0 está no tronco deste repositório, `build.gradle:30-31`):** a versão em
> desenvolvimento é a **2.0 (código 9)** e **não está publicada** — o que está no
> ar continua sendo a 1.7 (código 8). Gate local verde: build, **109 testes
> unitários** (12 classes, 0 falhas, 0 erros, 0 pulados) e lint sem erros.
> APK debug `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk`, 2.948.982 B,
> SHA-256 `4fe511ad…59fc2c3`; manifesto medido no APK: versionCode 9, versão
> 2.0, minSdk 24, targetSdk 35, 9 permissões (nenhuma nova em relação à 1.7).
> **Exercitado em emulador Android 13 (API 33), APK 2.0 instalado** — a tela do
> lojista e as duas portas de pareamento: painel inicial sem jargão (Licença,
> Gateway e Backup escondidos atrás de **Mais opções**, que vira **Menos
> opções**), a linha de pareamento mudando de fato ("Nenhum computador está
> ligado a este celular ainda" → "Este celular atende: HUB" → "Este celular
> atende: PDV e HUB"), o par de chaves **por programa** gravado em sítios
> separados (`gateway_shared_secret_pdv` e `gateway_shared_secret_hub`) e o
> campo da chave mostrando a chave do programa escolhido no botão de opção,
> serviço de rede iniciado com a porta TCP 49998 escutando, os pedidos de
> permissão de SMS e de notificações **um depois do outro** em instalação nova,
> e o painel do e-mail: recusa ligar sem dados, gravação dos servidores e da
> caixa, senha do aplicativo guardada no Keystore (o campo volta mascarado e
> vazio, e a senha **sobrevive à reinstalação do APK**), "Testar agora"
> respondendo "Não consegui entrar na caixa de entrada
> (imap.exemplo.invalid:993)…" **sem mandar nada ao rádio**, aviso em
> primeiro plano "Gaspar está escutando o computador / Pedidos por e-mail:
> ligado", o laço da ponte tentando de novo com espera dobrada (duas tentativas
> a 60 s de intervalo, nenhuma mensagem enviada) e o desligar tirando o serviço
> da lista.
> Ficam **não exercitados** nesta versão: caixa de e-mail real (o teste foi
> contra endereço que não existe, de propósito), envio real de SMS com chip,
> biometria de digital, notificação com a tela bloqueada, QR lido pela câmera e
> o lado do computador (a ponte de e-mail do Gaspar está escrita e testada com
> dublês, mas nada na configuração do computador a escolhe, então nenhum pedido
> real sai dele para a caixa; `confirmar_operacao` também não é enviado).
>
> **Medido em 15/11/2026:** a **1.7 (código 8)** está **publicada** na
> [Release Android 1.7](https://github.com/chmulato/caracore-mascote/releases/tag/android-v1.7):
> APK assinado de 2.094.869 B (SHA-256 `aa67eba6…602a`) e AAB de 1.909.267 B
> (SHA-256 `006a41ce…cc4`), conferidos pelo `apksigner`, com as somas do
> `SHA256SUMS.txt` e baixados da release sem autenticação. O certificado é o
> mesmo da 1.6, e o APK assinado foi instalado por cima do 1.6 publicado no
> emulador (código 7 → 8, alvo 27 → 35).
> Gate local verde: build, 27 testes unitários (10 de confirmação, 3 de QR de
> Wi‑Fi, 8 da licença e 6 do token de backup) e lint sem erros. APK debug
> `build\outputs\apk\debug\pdv-sms-enviar-1.7.apk`, 2.456.228 B, SHA-256
> `249244a5…99673a`; manifesto medido no APK: versionCode 8, versão 1.7,
> targetSdk 35 e 9 permissões (sem `RECEIVE_SMS`, sem
> `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, sem `USE_FULL_SCREEN_INTENT`).
> **Exercitado em emulador Android 13 (API 33)**: instalação e abertura, licença
> digitada (chave inválida recusada; chave válida → "Licença Premium Ativa"),
> pedido de permissão de SMS seguido do de notificações **um depois do outro**,
> aviso de backup aceito com o token certo e ignorado com token errado ou sem
> token, pedido de confirmação chegando só como aviso e abrindo a tela ao toque
> (sem abrir sozinho e sem abrir por cima da tela bloqueada), botão de bateria
> abrindo a lista do sistema (app não isento) e versão "1.7" no painel.
> O envio de SMS, a biometria de digital, a notificação com a tela bloqueada, o
> QR lido pela câmera e o lado do computador seguem **não exercitados**.

---

## Propósito

Celular de envio da loja pela ponte local do Gaspar. O app escuta a rede
Wi‑Fi (`GatewayListenerService`), recebe o pedido **cifrado de ponta a
ponta**, abre com a chave que só ele tem, dispara o SMS pelo chip e anota o
pedido na trilha local. O celular é **receptor**: a única resposta dele é o
ack cifrado do próprio quadro — ele não devolve aviso de entrega nem conta
novidades por canal nenhum. O acionamento por intent/ADB foi encerrado: não
há mais activity de envio, e o serviço de rede não é exportado.

O mesmo celular guarda a senha do Wi‑Fi da loja (`WifiActivity`) e a caixa de
e-mail que o computador entrega, com a senha selada no Keystore do aparelho.

A partir da 2.0 o celular tem **duas portas** para escutar o computador — a
rede Wi‑Fi da loja e a **caixa de e-mail da loja** (quando o celular está no
4G, em casa, ou fora da rede) — e atende o que o computador mandar pelo mesmo
canal, sem conhecer regra nenhuma de programa algum: a chave que abre a cifra
é da loja e a fala declarada no pedido é só o rótulo da fila. As duas portas
entram pelo mesmo portão de regras (`SmsDispatch`), que é onde a licença, o
teto do dia, a sequência e a conferência de pedido repetido moram — regra
escrita no código e na trilha do pedido (`TrilhaDoPedido`), não na boa
vontade de quem atende.

---

## Funcionalidades atuais

- **Pareamento por QR**: `ScanSetupActivity` é a única porta de entrada da
  chave — não há campo para digitar segredo na tela. O payload
  `CARACORE-SETUP|ip|porta|chave|token|licenca` (`SetupPayload`) grava o
  endereço do computador, a chave da loja (`setGatewaySharedSecret`) e a
  licença; o app cria o par EC P-256 e manda o diagnóstico com a chave
  pública (`SetupDiagnosticHelper`). Na sequência, o computador entrega a
  caixa de e-mail pelo mesmo canal já pareado (`configurar_email`).
- **Envelope de ponta a ponta**: `E2ECrypto` (ECDH P-256, HKDF-SHA256,
  AES-256-GCM, chave privada protegida pelo Android Keystore) e `E2EKeySender`
  (publica a chave em `POST /api/mobile/key` quando o celular já está pareado).
- **Envio**: `GatewayListenerService` (UDP 49999 para descoberta, TCP 49998
  para comando cifrado) aceita **duas ações só**: `send_sms` e
  `configurar_email`; qualquer outra devolve `acao desconhecida` no ack e não
  faz nada. O pedido passa por `SmsDispatch`, que confere identificador,
  estado do app, número, texto (até 480 **pontos de código**), `id` repetido,
  sequência, permissão e cota do dia antes de chamar o `SmsManager`.
- **Trilha local** (`TrilhaDoPedido`): todo pedido aceito fica guardado no
  aparelho com o número cifrado (`TelefoneGuardado`) e o canal por onde
  entrou (`wifi` ou `email`). Saíram do app o `SmsStatusReceiver`, o
  `SmsReceiptSender` e a volta de decisão por `POST /api/mobile/confirmacao`
  — o receptor não devolve comprovante. Continuam existindo
  `POST /api/mobile/key` (`E2EKeySender`) e o diagnóstico
  `POST /api/mobile/diagnostic` (`SetupDiagnosticHelper`).
- **Ponte de e-mail** (`EmailBridge` + `ImapClient`/`SmtpClient` +
  `EmailPonteServico`): para a loja funcionar quando o celular sai da rede do
  Wi‑Fi (4G, casa). O computador escreve o pedido cifrado na caixa de e-mail da
  loja e o celular lê de lá a cada 30 s (dobra até 300 s em erro), em qualquer
  rede; o pedido entra pelo **mesmo portão** do pedido do Wi‑Fi
  (`EmailDespacho` → `SmsDispatch`): mesma conferência de repetição, mesmo teto
  de 300 SMS do dia daquela fala, mesmas permissões do rádio — e nenhum desses
  portões consulta validade de licença (quem consulta é `ConfigActivity.java:283`
  e `LicencaContentProvider.java:52`): o mesmo `id` que já saiu
  pelo Wi‑Fi é reconhecido pela caixa. O recado é achado pelo assunto
  `GASPAR <origem> <referencia>`, e a origem do assunto tem de bater com a do
  envelope. A guarda (`EmailMemoria`) é o cursor de UID mais os carimbos de
  recado já aberto (teto de 400, `EmailBridge.java:27`, os mais velhos caindo
  primeiro): o celular é receptor e **não escreve nada na saída SMTP**; o
  número fica cifrado na trilha. Nada é lido fora da caixa que o dono
  indicar, a senha do aplicativo mora no Android Keystore e o serviço é de
  primeiro plano, reaberto pelo `BootReceiver` — que também religa a escuta do
  gateway quando o celular está pareado e ativo.
- **Uma chave por fala** (`PareamentoPorOrigem`): o celular sabe guardar o
  segredo do PDV e o do Hub em sítios separados
  (`gateway_shared_secret_pdv` / `_hub`), abertos um a um — e a chave que
  decifra o quadro é a autoridade: a fala declarada dentro do pedido é
  **rótulo da fila, nunca trava** (sem fala declarada, o pedido paga a conta
  da fala cuja cifra abriu). O QR grava a **chave única da loja
  (`gateway_shared_secret`)**, que atende qualquer fala; o setter por fala
  (`setGatewaySecretFor`) **não tem chamada de produto** — lacuna declarada no
  roteiro de campo, re-parear por QR troca a chave da loja inteira. A mesma
  chave vale para as duas portas, Wi‑Fi e e-mail, então parear uma vez não
  cria duas verdades. As chaves e o token do backup **moram cifrados** no
  cofre do Keystore, e a cota do dia, a sequência e a lista de pedidos já
  vistos são contadas **por fala** — um programa falante não esgota o dia do
  outro, re-parear uma fala limpa só a conta daquela fala, e uma fala que
  ainda não contou nada herda a conta da loja inteira (para a separação não
  devolver cota já gasta).
- **Painel Wi‑Fi da loja** (`WifiActivity`): guarda nome e senha da rede da loja
  cifrados por chave do Android Keystore (`WifiCredentialStore`); mostra e copia
  a senha somente depois da confirmação do dono (digital/rosto ou PIN do
  aparelho, `DeviceAuth` + `androidx.biometric`); a senha na tela some em 30 s e
  a cópia em 60 s; gera QR no formato `WIFI:` (`WifiQr`) para outro aparelho
  entrar; testa se o computador responde (TCP no host/porta do
  pareamento). Não altera o roteador.
- Painel de controle (launcher): `ConfigActivity` com o cabeçalho do
  Gasparzinho e grafite da marca, texto em linguagem simples, a linha de quem
  está pareado ("Este celular atende: <rótulo do pareamento>"), sem nunca mostrar a chave,
  o aviso do sigilo (o que fazer quando a chave do aparelho mudou), switch
  para ativar/pausar o envio e os cartões de **Ligar ao Gaspar no computador**
  (um botão: ler o QR), **Wi‑Fi da loja**, **Pedidos por e-mail (fora da rede
  da loja)** e **Atualização do app**. Escondidos atrás de **Mais opções**, o
  que só quem configura mexe: status da licença (vermelho/verde) com campo
  para digitar a chave e botão "Salvar chave", "Verificar Conexão USB", o
  cartão de backup do banco de dados com o token e a versão instalada no
  rodapé. Uma gaveta lateral repete os atalhos e tem botão **explícito de
  fechar**. Não há mais par de botões PDV/Hub para a chave, nem cartão de
  confirmação pelo celular, nem campo de segredo digitável. A tela principal
  não tem jargão.
- Licença Premium **digitada no painel**: a chave é colada ou digitada no campo
  e salva pelo botão; `LicenseSms.chaveDe` normaliza e confere o formato
  CC-AAAAmm-{hex8} e `isLicencaValida()` exige mês atual ou futuro. O app **não lê
  SMS**: não há permissão `RECEIVE_SMS` nem receptor de SMS de licença no app.
  Quem já tinha licença salva continua com ela. O pareamento por QR também
  traz a chave no payload.
- **Aviso de backup protegido por token**: `BackupUpdateReceiver` só grava
  `last_backup_timestamp`/`last_backup_status` quando o aviso chega
  **endereçado ao app** (`-p br.com.caracore.pdv.sms`) e traz o token mostrado no
  painel (`BackupToken`, 32 caracteres hexadecimais, comparado com
  `MessageDigest.isEqual`). Token errado ou ausente não grava nada.
- Exposição para o PDV: `LicencaContentProvider` (authority
  `br.com.caracore.pdv.sms.licenca`) com `hardware_id` (ANDROID_ID), `chave`,
  `valida` e `mes_ano`. Protegido por `readPermission` de assinatura
  (`SMS_INTERNAL`) — só app assinado com a mesma chave lê, e o
  `adb shell content query` deixa de responder. O PDV 4.1.0 não consulta o
  provedor; o plano dele vem de `LicencaPro`.
- **Sem acionamento externo**: nenhuma tela é exportada além do
  launcher (`ConfigActivity`); `WifiActivity`, `EmailActivity` e
  `ScanSetupActivity` são internas, o serviço de rede e o da ponte não são
  exportados, e `SendSmsActivity` saiu do app junto com o acionamento por
  intent. O único `receiver` exportado do app é o `BackupUpdateReceiver`
  (`AndroidManifest.xml:59-65`), sem permissão do sistema: ele grava apenas o
  carimbo e o status de um backup quando o token de 32 caracteres bate
  (`BackupUpdateReceiver.java:27`, `BackupToken.confere`) — sem o token, o aviso é
  recusado e nada no celular muda.
- Permissões: **8 declaradas** no manifesto deste app — SEND_SMS (envio),
  INTERNET, CAMERA (QR), FOREGROUND_SERVICE,
  FOREGROUND_SERVICE_REMOTE_MESSAGING, POST_NOTIFICATIONS (pedida no Android
  13+, uma caixa por vez, depois da de SMS), RECEIVE_BOOT_COMPLETED e
  REQUEST_INSTALL_PACKAGES (o instalador do canal de atualização).
  USE_BIOMETRIC e USE_FINGERPRINT **não** são declaradas aqui: chegam do
  `androidx.biometric` no manifesto mesclado (10 no total,
  `build/intermediates/merged_manifest`). **Não** pede isenção de bateria
  como obrigatória, **não** usa aviso de tela cheia e **não** lê SMS.
- Tratamento de exceções: `PdvSmsLogger` (tag PdvSms), `ErrorReporter`,
  `AppExceptionHandler`; exceções de domínio em `SmsSendException`,
  `SmsPermissionException`, `SmsDisabledException`, `SmsValidationException` e
  `PdvSmsException`.
- Ícone: o Gasparzinho (fantasma branco da versão criança, arte oficial da
  oficina) em `mipmap-*` (legado, redondo e adaptativo) sobre o grafite profundo
  da marca, e skin clara com grafite da marca (`AppTheme`). Label: "Gasparzinho" (`app_name`).
- Build: Gradle (AGP 8.7.3, Gradle 8.9), saída em `build\`; `config.bat` procura
  JDK 17+; `build.bat` aceita debug, `release`, `bundle`/`aab`, `clean`;
  `instalar-gradle-wrapper.bat` monta o wrapper a partir do Gradle 8.9.
- Instalação: `publicar-celular.bat`. Verificação: `verificar-app.bat`
  (dispositivo, app e SEND_SMS; o teste de envio é feito no Gaspar). Assinatura:
  `criar-keystore.bat`, `verificar-keystore.bat`, `recriar-keystore.bat`.

---

## Pilha técnica

- Android: minSdk 24, targetSdk 35, compileSdk 35. Versão **2.0 (código 9)**
  na árvore — o app nasce na 2.0, a 1.7 não é compatibilidade deste projeto.
- Java 8 (source/target). JDK 17 para o build (AGP 8.7.3).
- Gradle 8.9, Android Gradle Plugin 8.7.3.
- Janela normal (não ocupa as bordas da tela) mesmo com alvo 35
  (`tools:targetApi="35"` no tema).
- Dependências: `androidx.core:core:1.6.0`,
  `androidx.biometric:biometric:1.1.0`,
  `com.journeyapps:zxing-android-embedded:4.3.0`, `junit:junit:4.13.2` (teste) e
  `org.json:json:20240303` (só teste: o `android.jar` dos testes traz esqueletos
  que estouram, e a leitura do envelope da ponte precisa do `org.json` de
  verdade). Nenhuma biblioteca de nuvem entra no APK, e nada de
  Play Services/Firebase.
- Declara que precisa de telefonia (`android.hardware.telephony`,
  `required=true`), então aparelhos sem chip não veem o app nas lojas.
- Atividades: 4 — `ConfigActivity` (MAIN/LAUNCHER), `WifiActivity`,
  `EmailActivity` (painel da ponte de e-mail), `ScanSetupActivity` (QR de
  pareamento). `PdvSmsApp` como Application. Serviços: 2 —
  `GatewayListenerService`, `EmailPonteServico`. Receptores: 2 —
  `BootReceiver`, `BackupUpdateReceiver`. Provedores: 2 —
  `LicencaContentProvider` (autoridade do app) e o `FileProvider` do canal de
  atualização. São 65 arquivos em `src/main/java`, 3 layouts
  (`activity_config`, `activity_wifi`, `activity_email`).
- Componentes: `GatewayListenerService` (UDP 49999 + TCP 49998, duas ações),
  `EmailPonteServico` (IMAP em primeiro plano, 30 s com dobra até 300 s),
  `BootReceiver` (religa a escuta e a ponte), `BackupUpdateReceiver`,
  `LicencaContentProvider`.
- Criptografia: `GatewayCrypto` (canal AES-GCM com o segredo do pareamento),
  `PareamentoPorOrigem` (chave por fala e a chave única da loja que o QR
  grava), `E2ECrypto` (envelope por pedido),
  `CofreDeSegredos` + `CifraDoKeystore` (chave do Keystore própria deste app,
  alias `gaspar_sms_key`, para as chaves de pareamento e o token do backup),
  `TelefoneGuardado` (mesma chave para o número na trilha),
  `CarimboDeFormato` (carimbo + sonda ao lado de cada blob, para dizer por que
  não abriu), `WifiCredentialStore` e `EmailKeystore` (AES-GCM com chave do
  Android Keystore para a senha do Wi‑Fi e para a senha do aplicativo).
- Permissões: SEND_SMS, INTERNET, CAMERA, FOREGROUND_SERVICE,
  FOREGROUND_SERVICE_REMOTE_MESSAGING, POST_NOTIFICATIONS,
  RECEIVE_BOOT_COMPLETED, REQUEST_INSTALL_PACKAGES (as 8 deste manifesto) +
  USE_BIOMETRIC, USE_FINGERPRINT vindas do `androidx.biometric` no mesclado.

---

## Build e implantação

- Desenvolvimento: `build.bat` (debug), `build.bat release` (com keystore.properties). `build.bat bundle` ou `build.bat aab` (AAB para Play Store). `build.bat clean` para limpar e evitar AccessDenied em .dex. Combinações: `build.bat clean release`, `build.bat clean bundle`.
- APK debug: `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk`. APK
  release: `build\outputs\apk\release\pdv-sms-enviar-2.0-release.apk` (o
  nome sai do `versionName`). AAB:
  `build\outputs\bundle\release\pdv-sms-enviar-release.aab`.
- Instalação em dispositivo: `publicar-celular.bat`. Requer ANDROID_HOME, adb, dispositivo em state=device, API >= 24. Na primeira execução, aceitar as permissões de SMS e, no Android 13+, as de notificações.
- Assinatura release e AAB: `criar-keystore.bat` gera `pdv-sms-release.keystore` e alias `pdv-sms`. `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword). `verificar-keystore.bat` valida a senha com keytool -list. `recriar-keystore.bat` renomeia o keystore antigo para .bak e chama `criar-keystore.bat`; usar apenas para app novo, não para atualização na loja.
- Android SDK: `sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"`.

---

## Limitações conhecidas

- **Falta aparelho físico para o que é rádio e tela**: envio real de SMS com
  chip, biometria de digital, notificação com a tela bloqueada, leitura do QR
  pela câmera, o QR lido por outro aparelho e a caixa de e-mail de um
  provedor de verdade seguem pendentes. O que a bancada de máquina cobre
  (441 testes) é o portão de regras, a cifra e a tela — não o rádio. Ver o
  roteiro em `docs/validacao-de-campo-gasparzinho-2.md`.
- **Ponte de e-mail provada contra caixa que não existe**: a tela, o serviço em
  primeiro plano, a dobra de espera, a senha no Keystore, a recusa de ligar sem
  dados e o botão "Testar agora" foram exercitados no emulador com host
  propositadamente inválido (`imap.exemplo.invalid` / `smtp.exemplo.invalid`).
  Nenhuma caixa real foi aberta e nenhum recado de provedor de verdade foi lido.
  Os dois lados combinam no papel (o mesmo marcador de assunto `GASPAR` e o
  mesmo envelope cifrado), mas isso é leitura de código: **nunca um recado
  atravessou uma caixa real entre o computador e o celular**. TLS do provedor,
  senha de app, tempo de resposta e limites da caixa seguem por conhecer.
- **O QR de pareamento não carrega a fala nem a caixa de e-mail**: o payload
  traz uma chave só, sem dizer se é do PDV ou do Hub, e nenhum campo de
  servidor de e-mail. A separação por fala no celular depende de
  `setGatewaySecretFor`, que hoje só os testes e a banca chamam — re-parear
  por QR troca a chave da loja inteira. Enquanto o QR for a porta de entrada,
  a chave única (que atende as duas falas) é o caminho que o dono percorre.
- **Do lado do computador a escolha existe no arquivo, não na tela.** Até a
  Onda B5, `smtp_email` e `android_lan` existiam com testes e o
  `TransportRegistry` sabia ligar cada fala a um motorista, mas ele nasce
  vazio. **Corrigido em 2026-11-21 (Onda B6-A):**
  `gaspar/messaging/transports/factory.py` monta o motorista que o
  `messaging.json` escolher por fala, com os ajustes em
  `transport_settings`; sem `state_path`, o estado da ponte vai para
  `<pasta de dados>/bridge-smtp.state`; e `gaspar/app.py` lê o arquivo e liga
  a barra quando `enabled: true`. Desde a **Onda B6-6 (21/11/2026)** a aba
  **Celular / SMS** do mascote tem o seletor por fala, a janela que sela a
  senha com o cofre da fila e o botão **Testar acesso** — o lojista não
  precisa mais editar `messaging.json`. Continua valendo desta nota: o
  segredo de pareamento não migra sozinho do `sms_config.json` antigo. Isto
  deixou de valer com o corte de 13/12/2026: o celular não recebe mais
  `confirmar_operacao` (a ação saiu do app e hoje é recusada como `acao
  desconhecida`), o botão **Pedido de teste** não existe mais, e a rota
  `/api/mobile/confirmacao` — que existe no tronco do mascote
  (`gaspar/sms/server.py:366`, medido em 09/12/2026 em `2615099`) —
  não tem mais destinatário deste lado. O teste de ligação do painel Wi‑Fi
  continua medindo só alcance TCP até o endereço do pareamento.
- **O computador precisa mandar o token do backup**: o aviso só é aceito
  quando chega endereçado ao app (`-p br.com.caracore.pdv.sms`) e com o token
  do painel. Um programa que nunca manda o token não vê o cartão de backup
  sair de "nenhum" (`AdbSmsProvider.sendBackupUpdateBroadcast` no PDV).
- **Proteção da senha do Wi‑Fi**: o texto fica cifrado por chave do Keystore, e o
  app só a devolve depois da confirmação do dono (`senha(context, true)`), mas a
  trava é de tela: um aparelho sem PIN/senha/biometria não é aceito para revelar
  a senha. Não há vínculo de hardware exigindo autenticação a cada leitura.
- **Cofre do app preso ao aparelho** (desde 09/12/2026): as chaves de pareamento,
  o token de backup e o número guardado na trilha usam a chave do Keystore deste
  app. Reinstalar com **outra assinatura** ou restaurar noutro celular troca a
  chave, e o que foi gravado antes não abre mais — o app diz `CHAVE_TROCADA` e pede
  para parear/digitar de novo em vez de regravar calado. Não há como recuperar o
  valor antigo, nem por backup: `allowBackup="false"`.
- **Teto por fala, não por celular**: com as duas falas separadas, a cota de
  300 SMS do dia é contada à parte para PDV e Hub. No pior caso o celular envia
  600 mensagens num dia. A conta da loja inteira vale para uma fala
  que ainda não contou nada (para a separação não devolver cota já gasta).
- AccessDenied em .dex no Windows: em alguns ambientes (antivírus, IDE) o erro pode ocorrer. Mitigações: `build.bat clean`, fechar o Android Studio, `--max-workers=1`, `org.gradle.workers.max=1`. Como último recurso, o administrador da máquina libera a pasta do projeto no painel do antivírus; o repositório não traz script que altere o antivírus.
- Envio depende de chip/SIM e permissão SEND_SMS. O switch **App ativo** é
  checado no serviço de rede; pedido com o app pausado é recusado com aviso.
- Sem o Gaspar pareado e com chave registrada, o celular não recebe pedido: o
  Gaspar recusa enfileirar (`e2e_required`).
- Play Protect pode bloquear instalação via adb (INSTALL_FAILED_VERIFICATION_FAILURE). Contornar: desativar temporariamente ou instalar o APK manualmente.
- Sem ofuscação nem minify no release (minifyEnabled false).
- `allowBackup="false"` no manifest: as preferências não vão para o backup do
  Google. A chave privada do envelope fica presa ao Keystore e não funciona em
  outro aparelho; o segredo do pareamento deve ser trocado pareando de novo.

---

## Possível evolução

- Dar uma porta de produto ao pareamento por fala (`setGatewaySecretFor`), se
  o dono decidir separar PDV e Hub no aparelho: hoje o QR só grava a chave
  única da loja, e o teto deixa de ser do celular quando as falas separam.
- Enviar o token do backup no aviso do computador, para o cartão do painel
  encher sozinho.
- Testar em aparelho real: biometria, PIN, SMS com chip, QR lido por outro
  celular, notificação com a tela bloqueada, ciclo e-mail→4G→SMS e o
  provedor de verdade da caixa.
- Logs opcionais em arquivo (sem número nem texto) para diagnóstico em campo.
- Ofuscação/minify no release e testes instrumentados (AndroidJUnitRunner) para
  o envelope e o fluxo de envio.
- Publicação em loja, se houver, ajustando o que a política exigir.

---

## Histórico de alterações (resumo)

- **2.0 (código 9, em desenvolvimento — NÃO publicada):** o celular passa a
  escutar o computador por duas portas. **Ponte de e-mail**
  (`EmailBridge` + `ImapClient`/`SmtpClient` + `EmailPonteServico`): a loja
  funciona com o celular fora do Wi‑Fi, o pedido entra pelo mesmo portão do
  pedido do Wi‑Fi (`EmailDespacho` → `SmsDispatch`) com a mesma licença, o mesmo
  teto de 300 SMS e a mesma conferência de repetição, e o aviso do rádio volta
  cifrado e fica em fila no aparelho (`EmailMemoria`, teto de 200). **Uma chave
  por programa** (`PareamentoPorOrigem`): o segredo do PDV e o do Hub em sítios
  separados, abertos um a um, com a origem declarada conferida contra a chave que
  abriu; o pareamento antigo de chave única continua aceito. **Senha do
  aplicativo no Android Keystore** (`EmailKeystore`), sobrevivendo à
  reinstalação do APK, e **tela do lojista sem jargão**: o painel conta o que o
  celular está fazendo em linguagem de loja, esconde licença/gateway/backup
  atrás de **Mais opções** e tem em "Testar agora" uma prova de ligação que abre
  a caixa, fala com a saída e fecha sem ler recado nenhum nem mandar nada ao
  rádio. Nenhuma biblioteca nova no APK (Java 8 puro, sem Play Services/
  Firebase; só os testes ganharam `org.json`), nenhuma permissão nova. Gate
  local: build, **109 testes unitários** (12 classes, 0 falhas) e lint verdes;
  APK debug 2.948.982 B (SHA-256
  `4fe511ad…59fc2c3`) exercitado em emulador Android 13. Nada commitado, nem
  etiqueta, nem release: a publicação espera a palavra do dono.

- **1.7 (código 8, publicada em 15/11/2026):** licença digitada
  no painel em vez de lida por SMS (permissão e receptor de SMS removidos);
  isenção de bateria deixada de pedir (o botão abre a lista do sistema); aviso
  de backup só aceito com token e endereçado ao app; confirmação de operações
  chegando só como aviso e abrindo a tela ao toque (sem tela cheia por cima do
  bloqueio); alvo Android atualizado para 35 (AGP 8.7.3, Gradle 8.9, JDK 17).
  Corrigido no caminho: os pedidos de permissão de SMS e de notificações
  concorriam, e o Android 13 descartava o segundo — agora são sequenciais. Gate
  local: build, 27 testes unitários (10 de confirmação, 3 de QR de Wi‑Fi,
  8 da licença e 6 do token de backup) e lint verdes; APK debug 2.456.228 B
  (SHA-256 `249244a5…99673a`) provado em emulador Android 13. APK assinado
  (2.094.869 B, SHA-256 `aa67eba6…602a`) e AAB (1.909.267 B, SHA-256
  `006a41ce…cc4`) publicados na Release Android 1.7; o APK assinado instalou
  por cima do 1.6 publicado e abriu com "Versão 1.7".

- **1.6 (código 7, publicado em 13/11/2026):** ícone do mascote
  Gaspar (legado, redondo e adaptativo) e skin clara com verde da marca; painel
  Wi‑Fi da loja com senha cifrada no Keystore, revelação/cópia/QR protegidos por
  digital ou PIN e teste de ligação com o computador; confirmação de desconto,
  cancelamento e sangria no celular, com prazo, anti-repetição, histórico,
  notificação de tela cheia e devolução cifrada da decisão. Gate local: build,
  21 testes e lint verdes; APK debug medido e exercitado em emulador Android 13,
  que apontou e já corrigiu dois acabamentos: valor em pt‑BR (R$ 15,00) e
  registro do método efetivo de aprovação no histórico (PIN × biometria). APK
  assinado (2.099.052 B, SHA-256 `76acbc6b…7ad1`) e AAB (1.915.879 B, SHA-256
  `b2a9b4e3…c89a`) publicados na Release Android 1.6; o APK de release instalou
  por cima do 1.5 e repetiu a aprovação por PIN.

- **1.5 (código 6, publicado):** trava do provedor de licença. O
  `LicencaContentProvider` passa a exigir a permissão de assinatura
  `SMS_INTERNAL` (`readPermission`), então nem o `adb shell content query` lê os
  dados. APK e AAB assinados pela esteira na
  [Release Android 1.5](https://github.com/chmulato/caracore-mascote/releases/tag/android-v1.5),
  com o mesmo certificado do 1.4, então instala por cima. O 1.4, também
  publicado, ficou com o provedor exportado e sem permissão de leitura.

- **1.4 (código 5, publicado):** filtro do SMS de licença
  corrigido. Antes o número oficial nunca era preenchido, então qualquer SMS com
  o prefixo gravava a chave; agora `LicenseSms` recusa tudo enquanto o número não
  for salvo no painel, confere o remetente e exige o formato da chave.
  `ConfigActivity` ganhou o campo "Número que envia a licença". Primeiros testes
  automatizados do app (`LicenseSmsTest`, 8 casos, JUnit 4).

- **Ponte com o Gaspar + ponta a ponta (versão em desenvolvimento):**
  `GatewayListenerService` (UDP/TCP), `GatewayCrypto`, `E2ECrypto`,
  `E2EKeySender`, `SmsReceiptSender`, `ScanSetupActivity`, `SetupPayload`,
  `SetupDiagnosticHelper`, `SmsStatusReceiver`, `BootReceiver`; `SendSmsActivity`
  deixou de ser exportada e exige permissão de assinatura; limite de 300 SMS por
  dia no aparelho; logs sem número nem texto. Guia em
  [README.md](README.md), o guia único do app; termo em
  [wiki.caracore.com.br/gaspar/privacidade.html](https://wiki.caracore.com.br/gaspar/privacidade.html).

- Alinhamento com CaraCore-PDV (v1.1): marca "CaraCore PDV - Envio SMS"; descrição "o que faz" em linguagem de operação sem internet; cores do header em verde (#059669) alinhadas ao portal; README e STATUS referem Enlace de Contingência; strings e comentários em pt-BR.
- Licença Premium: `SMSReceiver` (CC-LICENSE/CARACORE-KEY, filtro por número oficial), `SmsPreferences` (chave, número oficial, `isLicencaValida()`), `LicencaContentProvider` (hardware_id, chave, valida, mes_ano). `ConfigActivity`: status da licença (vermelho/verde), botão "Verificar Conexão USB". Permissões RECEIVE_SMS e SEND_SMS no Manifest e em runtime.
- Build em `build\` no projeto; `gradle.properties` e `-Dorg.gradle.vfs.watch=false` para reduzir AccessDenied. A pasta do projeto já cobre `build\`.
- `config.bat`: detecção de JDK 11+ (Java, Adoptium, Microsoft, Corretto) e fallback para JDK 8 com aviso.
- `ConfigActivity` como launcher com painel "CaraCore PDV - Envio SMS"; `SendSmsActivity` para intent de envio; `PdvSmsLogger`, `ErrorReporter`, `AppExceptionHandler`; exceções de domínio; ícone padrão; `SmsPreferences` para ativo/pausado.
- `build.bat`: suporte a `bundle` e `aab` (AAB para Play Store), `clean release`, `clean bundle`; correção de erro "foi inesperado neste momento" no CMD (ajustes em echo e em textos com parênteses dentro de blocos if). AAB renomeado para `pdv-sms-enviar-release.aab` em `build\outputs\bundle\release\`.
- Scripts de keystore: `verificar-keystore.bat` (valida senha com keytool -list); `recriar-keystore.bat` (backup do keystore e criação de novo).
- `BackupUpdateReceiver` no Manifest (intent BACKUP_UPDATE).
- Remoção de `android.enableR8` do `gradle.properties` global do Gradle (AGP 7+ tornou a opção obsoleta; R8 é o padrão).
