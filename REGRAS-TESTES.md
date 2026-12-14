# Cenarios canonicos das regras Android

Esta matriz desdobra os 45 itens do inventario anterior em regras de decisao
independentes. O identificador `RN-xx[a...]` conserva o numero do item original;
os sufixos distinguem decisoes que antes estavam agrupadas. Cada linha e o
unico cenario canonico daquela RN: suas variacoes compartilham um unico
oraculo (resultado observavel). Testes de outras regras podem aparecer no
mesmo fluxo, mas nao sao responsaveis pelo oraculo desta linha.

**Estado**:

* **Implementado**: existem testes especificos para as variacoes descritas.
* **Parcial**: ha teste especifico para parte das variacoes; as faltantes sao
  indicadas na propria linha.
* **Pendente**: nao ha teste especifico para o oraculo descrito; nao significa
  que a funcionalidade esteja ausente.

O estado avalia somente as variacoes e o oraculo especificados, nao a
validacao de plataforma real nem a independencia dos metodos: um metodo pode
conter assercoes para varias RNs. Os metodos citados existem no codigo local;
sua presenca nao implica que tenham sido executados nesta revisao. Testes com servidor local, mocks ou preferencias
simuladas nao comprovam comportamento em aparelho ou servidor real. Testes
ponta a ponta e instrumentados sao **complementares**: nao substituem os testes
especificos indicados abaixo. Cobertura JaCoCo de linhas nao prova cobertura
de decisoes ou de regras de negocio; veja [BUILD.md](BUILD.md).

## Rodada Q em 2026-12-14 (Passo 6 na bancada fisica e memoria do escopo consolidado)

* **Pedido do dono (14/12, segunda ordem)**: registrar o escopo consolidado do
  Gasparzinho 2.0 na memoria do repositorio e publicar local e remoto; confirmar a
  suite verde antes de versionar.
* **O que entrou de memoria**: `AGENTS.md` novo na raiz (identidade, trava
  read-only, Wi-Fi contra e-mail de reserva, Passo 6 medido e reguas da casa) e
  este bloco datado. `AGENTS.md` em ASCII puro, como esta matriz.
* **Gate medido na arvore `ce238c6` nesta volta**: `testDebugUnitTest --rerun`,
  `lintDebug`, `jacocoDebugUnitTestCoverageVerification` e
  `jacocoDebugUnitTestReport` num run so: `BUILD SUCCESSFUL in 1m 44s`,
  `40 actionable tasks: 5 executed, 35 up-to-date`; XML somados: **474 testes em
  51 classes**, 0 falhas, 0 erros, 0 pulados; cobertura de linhas **3 080 de
  3 549 = 86,79%** (piso da casa >80%, verificador passou); lint **0 erros e 38
  avisos**.
* **O primeiro gate desta volta nao valeu**: o `cmd /c` do Git Bash comeu a
  conversao de caminho (`/c` virou `C:/`) e o run saiu so com o banner do cmd; os
  artefatos de 17:02 eram de outra execucao. O segundo run, com
  `MSYS_NO_PATHCONV=1`, e o que fica registrado aqui.
* **Bancada fisica (Passo 6), medido em 14/12**: APK 2.0 assinado com a chave de
  release pelo instrumento `scratch/passo6_assina.py` do repo irmao: 2 137 165
  bytes, SHA-256
  `f14f1d29556ab3a5d639a512d19cb6ef5a86f832ab2bddf89a61107363a26ad8`,
  `versionCode 9`, `versionName 2.0`, certificado publico
  `c2f09b230c26d54411f3e4d9394737dbf6eebb073336ee7db5b27e4ae7f79ccb`; as senhas
  do `keystore.properties` conferidas como presentes, sem leitura nem impressao.
  Instalado no Moto G50 5G (`0076468070`) com `adb install -r` sobre o APK
  assinado: o aparelho ja trazia o pacote com a mesma assinatura, entao a troca
  foi no lugar e nada de pareamento ou configuracao foi apagado. O
  `publicar-celular.bat` instala o APK de **debug** (certificado `27ffb666...`);
  a rota correta para o APK de release e a chamada `adb install -r`, nao o `.bat`
  simples.
* **Pendente do Passo 6**: o bipe fisico no QR de 15 minutos do painel (o app nao
  tem campo de digicao manual de pareamento), a conferencia da trava read-only na
  tela nos dois estados e os dois testes de disparo (Wi-Fi ligado pela rede local
  e fora do Wi-Fi pela caixa de e-mail). O vigia da porta 49998 do celular avisa
  quando o pareamento fechar.
* **Cercas desta rodada**: sem tag nem release (`android-v2.0` e da Sprint 4), sem
  acesso a `E:\` nem `E:\CC_KEYS`, nenhuma senha em texto aberto.

## Rodada P em 2026-12-14 (trava de leitura enquanto o celular esta ligado ao Gaspar)

* **Pedido do dono (14/12)**: regra obrigatoria de bloqueio read-only nas
  configuracoes do Gasparzinho 2.0 - ligado ao Gaspar, tudo que veio do acoplamento
  fica so para leitura, e a edicao so volta quando o dono desconectar. Ficam intactos
  a identidade branca sobre grafite `#1E293B`, o teto de 480 pontos de codigo, o
  bloqueio de mensagem sem conteudo que nao gasta cota e o protocolo agnostico.
* **A trava e uma peca so**: `TravaDoPareamento.java` novo, com `pareado(prefs)`
  (le o acoplamento pelo `PareamentoPorOrigem`, sem regra de produto) e
  `aplicar(travado, controles...)`, que desliga o controle, tira o foco, o foco pelo
  toque e o cursor do campo de texto, e ignora o que falta na fila.
* **O que trava**: no painel, o canal e a chave de licenca com o botao de guardar; na
  ponte de e-mail, o interruptor, os sete campos da caixa e o botao de guardar; na
  rede da loja, SSID, senha e o botao de guardar. As tres telas ganham o aviso de
  leitura e o painel ganha o cartao da ligacao, com titulo, aviso e botao.
* **A trava vale na escrita, nao so no dedo**: `salvarChaveLicenca()`, `salvar()` da
  ponte e o gravar da rede comecam com a conferencia do pareamento e saida com
  `config_trava_negada`; os dois interruptores voltam ao que esta guardado e so
  avisam quando o pedido era diferente do guardado. Sem a guarda na escrita a trava
  nao seria provavel: `performClick()` do Robolectric dispara o ouvinte mesmo em
  vista desligada.
* **A saida existe no proprio lugar**: `btnDesconectar` no cartao da ligacao chama
  `SmsPreferences.esquecerPareamento()`, para a escuta do gateway e devolve a edicao
  sem fechar a tela. Licenca, endereco, token de backup, pausa do envio e par de
  chaves ficam.
* **`esquecerPareamento()` endurecido**: `setGatewaySecretFor(origem, null)` so limpa
  a repeticao quando o valor muda, entao a contagem velha sobrevivia quando a chave
  da loja era a unica gravada. Agora `limparRepeticoes(origem)` roda para cada fala e
  `limparRepeticoes(null)` para a loja, sempre: chave nova comeca do zero de verdade
  e o `last_sequence` velho nao segura um pedido novo depois do QR de novo.
* **O que fica fora da trava de proposito**: a pausa do envio (a valvula de emergencia
  que `SmsDispatch` confere antes do radio), o QR de ligar de novo, os paineis de rede
  e de e-mail, mostrar, copiar, QR e testar a ligacao, e os botoes de voltar. Travar
  o caminho de pareamento prenderia o dono dentro da trava.
* **Correcao minha nesta rodada**: o titulo da secao "Ligacao com o Gaspar" ficava
  visivel sem pareamento, cabecalho vazio sobre o cartao do Wi-Fi. Ganhou id proprio
  com `visibility="gone"` no layout e passa a sumir junto com o cartao no
  `aplicarTrava()`; dois testes pinam os dois estados.
* **Testes novos**: `TravaDoPareamentoTest` (11 casos) e
  `TelasTravadasPeloPareamentoTest` (16 casos), Robolectric com `CifraDaBanca` e as
  estaticas de `CifraDoKeystore`, `EmailKeystore` e `WifiCredentialStore` trocadas -
  nada de rede, nada de celular, nada de senha em claro. Duas assercoes minhas
  estavam com o sinal trocado (`assertFalse` onde o oraculo e "esta travado") e um
  caso nasceu de premissa falsa: `GatewayCrypto` nunca recusa chave curta (faz SHA-256
  do que tem menos de 32 bytes) e o `Base64.decode` do Android e tolerante, entao
  "chave que nao abre" nao existe por esse caminho. O caso virou
  `chaveEmBrancoNaoContaComoLigacao`, que e o que o codigo de fato recusa (`chaveDe`
  manda o branco para null).
* **Matriz**: RN-55 a RN-60 na secao "Trava de leitura enquanto o celular esta ligado
  ao Gaspar".
* **Portao**: `lintDebug testDebugUnitTest jacocoDebugUnitTestReport
  jacocoDebugUnitTestCoverageVerification --no-build-cache` - `BUILD SUCCESSFUL in
  2m 43s`, 40 tarefas da esteira (25 executadas, 15 em dia), **474 testes em 51
  classes** (0 falhas, 0 erros, 0 pulos: os 447 de antes + os 27 novos), lint **0
  erros / 38 avisos** (mesmo placar do lote anterior), cobertura de linhas **3080 de
  3549 = 86.79%** (piso 80%), metodos 557/593, classes 89/93. O numerador da
  cobertura oscila entre execucoes do mesmo codigo; a regua da casa e o percentual.
* **Cercas do despacho**: sem tag e sem release (0 tags no repo; `android-v2.0` fica
  para a Sprint 4), nada em `E:\` ou `E:\CC_KEYS`, e `keystore.properties` nao foi
  lido nem impresso - ele existe no disco, esta no `.gitignore:29` e fora do
  controle.

## Rodada O em 2026-12-14 (texto sem conteudo e alinhamento documental: L-1 a L-8)

* **Pedido do dono (14/12)**: ajuste fino da auditoria de tamanho e fluxo, mantendo o
  Gasparzinho branco sobre grafite `#1E293B`, produto da Cara Core exclusivamente de
  envio de SMS, 100% agnostico e com o fio de protocolo intacto.
* **L-3 no codigo**: `SmsDispatch.java:102` passou a conferir tambem
  `texto.trim().isEmpty()`, dentro do mesmo portao do numero ausente. O ack continua
  devolvendo `"pedido incompleto"` (`SmsDispatch.java:24`, valor que ja existia no fio:
  nada novo no protocolo), **sem** consumir a cota do dia e **sem** acionar o radio,
  porque a conferencia vem antes de `podeEnviarSms()` (`:120`) e de `consumirCota()`
  (`:123`). O teto de 480 pontos de codigo (`SmsDispatch.java:15`, `codePointCount`,
  emoji = 1) nao se mexeu. O arquivo ficou com as mesmas 138 linhas para nao mover os
  pinos `:111`, `:15`, `:22-30` e `:92-124` que o roteiro de campo pinna.
* **L-4 testes nos dois canais**: `SmsDispatchTest` ganhou
  `recusaTextoVazioSemCotarNemAcionarRadio`, `recusaTextoSoDeEspacosSemCotarNemAcionarRadio`
  e `pedidoBomDepoisDeTextoVazioRecusadoSaiNormal` (a recusa nao come a cota do pedido
  que vem depois). `DespachoDeEmailTest` ganhou `textoVazioPeloEmailRecusaSemCotarENemDeixarTrilha`
  e `textoSoDeEspacosPeloEmailRecusaSemCotarENemDeixarTrilha`, que rodam o portao de
  verdade (`EmailDespacho` com `SmsLocalState`, sem mock do `SmsDispatch`) e provam a
  ausencia de cota pela falta de qualquer chave `quota*` nas preferencias: sem cota nao
  houve radio, porque `consumirCota()` vem imediatamente antes dele.
* **L-1 e L-2 em BUILD.md**: subsecao nova "Teto do texto e campos do envelope de
  e-mail" registra o teto de 480 pontos de codigo, a recusa do texto sem conteudo, a
  cota de 300 por dia por origem e os campos que a ponte le do envelope (`v`, `tipo`,
  `referencia`, `origem`, `para`, `texto`; corpo de ao menos 28 bytes, base64 sem
  lacuna).
* **L-7 em docs/tecnico.md**: saiu a frase de que o envio nao usa servidor
  intermediario e de que o celular precisa estar na mesma rede local. O fluxo agora
  descreve os dois caminhos (Wi-Fi TCP 49998 e ponte de e-mail automatica por
  qualquer rede, uma volta a cada 30 s e teto de 300 s em erro) com o par da casa
  993/465 em TLS implicito e o chute de servidor pelo endereco (`@uol.com.br` ->
  `imap.uol.com.br`/`smtp.uol.com.br`), e diz que o ack confirma apenas aceite.
* **L-8 a verdade da licenca**: `EmailDespacho.java:9-11` e `SmsLocalState.java:8-9`
  deixaram de prometer "mesma licenca" e dizem que a porta de envio nao consulta
  validade de licenca; `STATUS_ATUAL.md` perdeu "mesma licenca" do bullet da ponte.
  Quem consulta licenca sao `ConfigActivity.java:283` e `LicencaContentProvider.java:52`,
  nenhum dos dois no caminho do envio. Os comentarios de codigo ficaram com o mesmo
  numero de linhas para nao mover o pino `EmailDespacho.java:36`.
* **Portao**: `lintDebug testDebugUnitTest jacocoDebugUnitTestCoverageVerification
  --rerun-tasks` - `BUILD SUCCESSFUL in 4m 53s`, 40 de 40 tarefas executadas, **447
  testes em 49 classes** (0 falhas, 0 erros, 0 pulos: os 442 de antes + os 5 novos),
  lint **0 erros / 38 avisos** (mesmo placar do lote anterior), cobertura de linhas
  **2998 de 3459 = 86.67%** (piso 80%), metodos 547/584, classes 88/92. O numerador
  da cobertura oscila entre execucoes do mesmo codigo; a regua da casa e o percentual.
* **Matriz**: RN-15c saiu de Parcial para Implementado (o cenario passou a nomear o
  texto vazio e o texto so de espacos); placar **39 Implementado / 22 Parcial / 14
  Pendente** nas 75 linhas - nenhuma RN saiu nem entrou.
* **Pinos realinhados no mesmo lote**: a rodada entrou acima da Rodada N e deslocou os
  tres pinos de `REGRAS-TESTES.md` em `REGISTRO-STATUS.md` (`:81-85` -> `:139-143`,
  `:86-92` -> `:144-150`, `:79-114` -> `:137-172`). Cada um foi re-medido linha a linha
  contra a arvore antes de gravar.
* **Residuo declarado, nao corrigido neste lote**: `EmailDespacho.java:32` continua com
  o comentario "(licenca, cota, permissao)" ao lado do portao que nao consulta licenca.
  Nao esta na lista do pedido do dono; corrigir e pedido proprio.
* **Cerca**: sem etiqueta e sem release (`android-v2.0` fica para a Sprint 4), sem
  sessao adb e sem tocar no Moto G50 5G (`0076468070`), tunel `49998` nao reaberto,
  `E:\` e `E:\CC_KEYS` nao acessados e nenhuma senha ou segredo em texto aberto.

## Rodada N em 2026-12-13 (agnosticidade na tela e identidade branca)

* **Pedido do dono (13/12)**: alinhar projeto e app a uma regra fechada - o Gasparzinho
  e branco (nao verde), produto da Cara Core exclusivamente de envio de SMS e
  100% agnostico: nao sabe nada de PDV, Hub ou regra de negocio, nao sabe o que a mensagem faz
  e tem apenas a porta para conversar com o Gaspar do computador.
* **Tela agnostica (6 linhas de `strings.xml`, contagem preservada)**: slogan, status,
  ajuda, comentario do gateway, ajuda do QR e falha do teste de rede passaram a nomear
  "o computador" e "o Gaspar". Censo case-insensitive de `pdv`/`hub`/`comprovante` no
  arquivo: **0**. A linha `Este celular atende: %1$s` fica porque ecoa o rotulo declarado
  no pareamento (dado do fio), nao conhecimento do app.
* **Teste de identidade invertido**: os dois metodos que **exigiam** os nomes das
  origens na tela passaram a **proibi-los** - `aMarcaCentralizaGasparzinhoECalaAsOrigens`
  e `oStatusDizQuemEnviaSemNomearOrigem`. Os nomes antigos nao ficam citados aqui para a
  varredura de simbolos nao ler a Rodada N como pino vivo. Guarda nova `nenhumaStringDeTelaNomeiaProgramaDeOrigem`, que percorre
  os campos de `R.string` com `getText()` (leitura crua, sem formatar) e falha se algum
  texto de tela nomear programa. Os literais vedados sao montados por pedacos na classe de
  teste para nao contaminar a varredura de textos do repo.
* **Identidade branca**: os 10 PNGs legado do launcher passaram do campo verde `#2F5200`
  para o grafite `#1E293B` por substituicao da cobertura do fundo (`P' = P + k*(N - G)`,
  `k = (g - r)/35`), valida antes de gravar: alfa identico, pixels do mascote byte
  identicos, nenhum canal deslocado alem do salto do campo (dr<=17, dg<=41, db<=59) e
  auto-prova de neutralidade quando o alvo e o proprio fundo (pior diff = 0). Verde
  dominante restante: **0**. Paleta `colors.xml` realcada para grafite nas 4 cores de marca
  mais o subtitulo; `ic_launcher_background` (linha 10) acompanhou; `status_on` e
  `licenca_ativa` continuam `#15803D` porque sao estado, nao marca.
* **Comentarios de produto**: 11 linhas em 10 arquivos `.java` apresentavam o app como
  coisa do PDV (javadoc de `E2ECrypto`, `GatewayCrypto`, `WifiActivity`, `ScanSetupActivity`,
  `SmsPreferences`, `LicencaContentProvider` x2, `BackupToken`, `BackupUpdateReceiver`,
  `DeviceAuth` e um comentario de `SmsDispatch`) e passaram a dizer "o computador".
  `verificar-app.bat:48` deixou de nomear o app pelo arquivo gerado na mensagem de falha.
* **Fio preservado** (o corte nao mexe na comunicacao com o desktop):
  `CARACORE-PDV-DISCOVER` 9, `CARACORE-APK` 5, `GASPAR PDV` 8, `br.com.caracore.pdv.sms`
  156, `pdv-sms-enviar` 84, `pdv_sms_prefs` 5, `pdv_base_url` 1, `pdv_gateway_channel` 1,
  `pdv-phone` 2 e os rotulos `PDV`/`HUB` de `PareamentoPorOrigem.java:21-22`. Nomes
  internos de preferencia, alias do Keystore e pacote continuam os mesmos: troca-los
  quebraria dados instalados e o contrato com o computador, e nao e o que a regra pede.
* **Portao**: `lintDebug testDebugUnitTest jacocoDebugUnitTestCoverageVerification
  --rerun-tasks` - `BUILD SUCCESSFUL in 1m48s`, 40 de 40 tarefas executadas, **442 testes
  em 49 classes** (0 falhas, 0 erros, 0 pulos: os 441 de sempre + a guarda nova), lint **0
  erros / 38 avisos** (mesmo placar do lote anterior), cobertura de linhas **2.993 de 3.459
  = 86,53%** (piso 80%), metodos 547/584, classes 88/92. O numerador da cobertura segue
  oscilando entre execucoes do mesmo codigo; a regua da casa e o percentual.
* **Docs**: `STATUS_ATUAL.md` ganhou o bloco datado deste lote no topo e realinhou as
  afirmacoes vivas (paragrafo do icone, painel de controle, teste de ligacao do Wi-Fi e a
  frase que dizia que a tela atende os dois programas). A descricao de 12/12 do campo verde
  fica como registro da epoca, com a deriva nomeada no bloco novo: medido hoje,
  `ic_launcher_background` esta em `values/colors.xml:10` e `config_marca_mascote` em
  `values/strings.xml:79`.
* **Cerca**: commit local apenas (sem push, sem etiqueta, sem release, nada na esteira).
  Moto G50 5G (`0076468070`), tunel `49998` e `E:\` nao foram tocados; nenhuma sessao adb
  foi aberta neste lote e nenhuma senha ou segredo foi exibido.
## Rodada M em 2026-12-13 (retoque do laudo: comentarios, rotulos e sobra de oficina)

* **Pedido do dono (13/12)**: limpeza pontual das ressalvas leves do laudo do
  validador, sem alterar a logica de negocio ja testada.
* **O que mudou (12 arquivos: 8 de codigo/recurso, 4 de documentacao)**: sairam os
  comentarios da trilha que prometiam a volta de comprovante (`TrilhaDoPedido.java`),
  o bloco de javadoc orfao em `SmsPreferences.java` e as 3 cores orfas deixadas pela
  saida do `bg_chip.xml`; o rotulo de log `chave:` virou `aviso ao entregar a chave
  publica` (`E2EKeySender.java:62`); a cota do dia gravou com `apply()` em vez de
  `commit()` (`SmsPreferences.java:334`, o ultimo `commit()` do app).
* **O que ficou de proposito**: `Registro.porEmail()` e `destino` nao foram
  removidos - tem leitor de teste (3 e 5 asseres em `TrilhaDoPedidoTest` e
  `DespachoDeEmailTest`) e provam o round-trip pela preferencia. Registrado como
  estado, nao como defeito: a trilha e escrita por `GatewayListenerService.java:270`
  e `EmailDespacho.java:36` e nao tem leitor de produto.
* **Vocabulario alinhado com o caminho de hoje**: o metodo
  `pareamentoPorOrigemSobrescreveLegadoESoLimpaARepeticaoDaPropriaOrigem` passou a
  `pareamentoPorOrigemSobrescreveChaveDaLojaESoLimpaARepeticaoDaPropriaOrigem`,
  `fonteLegado` passou a `fonteDaLoja`, e o valor `"legado"` passou a
  `"chave-da-loja"` em `SmsPreferencesTest`, `PareamentoPorOrigemTest` e
  `EmailPreferenciasTest`. Continuam com o nome certo porque o caso e de verdade:
  a migracao texto claro -> cofre (`CarimboDeFormatoTest:141`,
  `CofreDoAparelhoTest:295-331`) e o fixture dourado `canal/latest-174.json`.
* **Pinos realinhados no mesmo lote**: cortar 4 linhas de comentario deslocou os
  pinos de `SmsPreferences.java` em -4 (`:328-334` virou `:324-330`, `:342` virou
  `:338`, `:357` virou `:353`, `:405` virou `:401`, `:332` virou `:328`) e o pino do
  formato do QR em `BUILD.md` saiu da linha 13 e passou para a 15 de `WifiQr.java`
  (deriva antiga, nao
  deste lote). Cada um foi re-medido linha a linha contra a arvore, e o texto do
  roteiro de campo que dizia "nada de segredo ou dado pessoal em claro" passou a
  nomear cada lugar: numero cifrado, chaves no cofre, senha no Keystore, e
  configuracao de caixa e licenca em claro por decisao
  (`EmailPreferencias.java:74-83`).
* **Portao reexecutado do zero**: `BUILD SUCCESSFUL in 1m44s`, 40 de 40 tarefas
  executadas com `--rerun-tasks`, **441 testes em 49 classes** (0 falhas, 0 erros, 0
  pulos), lint **0 erros / 38 avisos** (cairam exatamente os 3 `UnusedResources` e o
  1 `ApplySharedPref`), cobertura de linhas **2.994 de 3.459 = 86,56%**, metodos 547
  de 584 = 93,66%, classes 88 de 92 = 95,65%, `jacocoDebugUnitTestCoverageVerification`
  verde contra o minimo 0,8. O numerador da cobertura oscila entre execucoes do mesmo
  codigo (2.995, 2.999, 2.994 - sempre com o mesmo denominador e os mesmos 441
  testes), sem sorteio em `src/test`; a regua da casa e o percentual.
* **Matriz**: 75 linhas, placar **38 Implementado / 23 Parcial / 14 Pendente** -
  inalterado; nenhuma RN saiu nem entrou. Varredura de citacoes dos documentos contra
  a arvore: os pinos `arquivo:linha` de `SmsPreferences.java`, `EmailPreferencias.java`,
  `GatewayListenerService.java`, `BackupUpdateReceiver.java`, `AndroidManifest.xml` e
  `WifiQr.java` caem todos na linha afirmada, e o metodo renomeado existe em
  `src/test` nas 3 citacoes (2 na matriz, 1 no roteiro). O que a varredura ainda aponta
  como ausente e de antes deste lote e fica declarado: nomes de tarefa do Gradle
  (`assembleDebug`, `conferirDadosDeCobertura`), chaves de preferencia e recursos
  (`config_confirmacao_*`, `confirm_*`) e casos da superficie cortada
  (`comprovanteComPreferenciasQuebradasViraFalsoENaoLanca`,
  `ConfirmationActivity.java`, `ConfirmationStore.java`) - todos em blocos
  historicos ou em texto que descreve o que saiu, nao em linha viva da matriz.
* **Cerca (re-medida ao versionar)**: os blocos das Rodadas L e M entraram como
  commit local `5ae400a`; continuam sem push, sem etiqueta e sem release, nada
  executado na esteira. Moto G50 5G (`0076468070`), tunel `49998` e `E:\` nao foram tocados.

## Rodada L em 2026-12-13 (corte 2.0: receptor sem volta, matriz recontada)

* **Pedido do dono (13/12)**: "arrumar a casa e limpar a oficina" - manter a
  identidade oficial do Gasparzinho, cortar de vez o legado da 1.7.4, fazer o QR
  entregar tudo sozinho (rede local com o Wi-Fi ligado, caixa de e-mail quando ele
  cai) e remover classes, layouts, recursos e scripts obsoletos, validando build e
  testes.
* **O que saiu do disco**: 21 arquivos apagados e 40 alterados (so codigo e
  recursos: +337/-4766 linhas).
  Saiu a confirmacao de operacoes sensiveis inteira - `ConfirmationActivity`,
  `ConfirmationRequest`, `ConfirmationStore`, `ConfirmationNotifier`,
  `ConfirmationResponder`, `activity_confirmation.xml` e as seis classes de teste
  dela (`AvisoDeConfirmacaoTest`, `ConfirmacaoBiometricaTest`,
  `ConfirmacaoHistoricoTest`, `ConfirmationRequestTest`, `ConfirmationStoreTest`,
  `TelaDeConfirmacaoTest`) - e a volta de comprovante (`SmsStatusReceiver`,
  `SmsReceiptSender`, `Comprovantes`, `ComprovantesTest`, `ResultadoDoRadioTest`).
  Sairam ainda `SendSmsActivity` com `EnvioInternoTest` (acionamento por intent),
  o `README-PDV-SMS.md` legado, `drawable/bg_chip.xml` e tres strings orfas.
* **O fluxo que fica**: o celular e receptor. Na porta 49998 entram duas acoes so,
  `send_sms` e `configurar_email`; qualquer outra devolve `acao desconhecida` e nao
  faz nada. A unica resposta e o ack cifrado do proprio quadro; a memoria do que
  saiu e local (`TrilhaDoPedido`, numero cifrado). Pareamento so por QR
  (`ScanSetupActivity`), sem campo de segredo na tela, e o `BootReceiver` religa as
  duas escutas.
* **Matriz**: foi de **96 para 75 linhas**. **24 retiradas** com a superficie
  cortada (RN-01b, RN-19a/19b, RN-20a/20b, RN-22a a 22f, RN-23a a 23c, RN-24a a
  24c, RN-25a/25b, RN-31a/31b, RN-33a/33b, RN-34), **7 reescritas** para dizerem o
  que o corte fez (RN-01a, RN-06, RN-07b, RN-21, RN-30, RN-32, RN-48) e **3
  novas** (RN-52 entrega da caixa pelo soquete, RN-53 escuta sem pareamento, RN-54
  a caixa nunca escreve na saida SMTP). Placar vivo: 38 Implementado, 23 Parcial,
  14 Pendente. Varredura da matriz viva: os 26 arquivos e os 123 simbolos citados
  existem em `src/` - nenhuma linha aponta para codigo que nao esta mais la.
* **Gate local nesta arvore**: `BUILD SUCCESSFUL in 1m22s`, **441 testes em 49
  classes** (0 falhas, 0 erros, 0 pulos), lint **0 erros / 42 avisos**, cobertura de
  linhas **2.995 de 3.459 = 86,59%** (regua da casa: mais de 80%), metodos 547 de
  584 = 93,66%, classes 88 de 92 = 95,65%. **A queda de 503 testes em 52 classes
  para 441 em 49 nao e regressao**: as nove classes de teste apagadas pertenciam a
  superficie cortada e sairam junto com o codigo que elas exercitavam.
* **O que nao se prova aqui**: o corte e de maquina. Aparelho fisico, caixa de
  e-mail de provedor de verdade, os 300 envios de um dia e o Keystore do celular
  seguem pendentes, com o roteiro em
  `docs/validacao-de-campo-gasparzinho-2.md`.
* **Blocos anteriores envelhecem neles**: as rodadas que citam
  `ConfirmationStore`, `ConfirmationActivity`, `ConfirmationResponder`,
  `SmsStatusReceiver` e a fila de comprovantes (J/L, H/N-1 a N-3, M-1'/L-c/L-e e o
  lote identidade/CTA) descrevem codigo que nao existe mais, assim como as
  comparacoes com a "ponte 1.7/174" e o "aviso do radio volta cifrado". Ficam como
  registro do dia em que foram medidos; o veredito vigente e este bloco.
* **Cerca**: na medicao o lote nao saiu do disco. Ele foi versionado localmente em
  `5ae400a` e segue sem push, sem etiqueta e sem release, nada executado na esteira.
  O Moto G50 5G (`0076468070`), o tunel 49998 (`PID 11588`) e `E:\` nao foram tocados.
## Rodada K em 2026-12-13 (caminho feliz da configuracao de e-mail)

* **Pedido do dono (13/12)**: simplificar a configuracao de pedidos por e-mail
  para usuario leigo - so o essencial na tela principal e campos em branco ou
  em excecao tratavel seguindo o caminho feliz, sem travar o fluxo.
* **O que ja existia**: o layout separava o essencial (interruptor, endereco,
  senha de aplicativo, botao de teste) do tecnico (servidores, portas e caixa
  atras de "mais opcoes", escondido por padrao). O layout nao mudou.
* **O que mudou - chute seguro** (novo `PadraoDoEndereco`): servidor em branco
  recebe o padrao do endereco digitado. Provedores conhecidos: gmail/googlemail
  -> imap/smtp.gmail.com; outlook/hotmail/live/windowslive ->
  outlook/smtp.office365.com; yahoo/ymail/rocketmail -> imap/smtp.mail.yahoo.com;
  uol/terra/bol -> os servidores deles. Demais dominios com ponto ->
  imap.<dominio>/smtp.<dominio>. Endereco sem dominio valido (sem arroba, sem
  ponto, arroba dupla, ponto nas bordas) devolve null: la a tela pede o resto
  em vez de inventar servidor.
* **Caminho feliz campo a campo**: `EmailPreferencias.salvarAjustes` infere os
  servidores em branco na hora de gravar; porta em branco ou invalida volta ao
  par da casa 993/465; caixa em branco continua significando a caixa de entrada
  (`ImapClient.selecionar` ja tratava vazio como INBOX - nao mudou). O aviso
  novo `email_padrao_aplicado` diz ao lojista que a ponte completou os campos.
* **Excecoes honestas** (`EmailActivity`): `salvar()` so bloqueia sem endereco
  (servidor deixou de ser obrigatorio); `ligar()` tem tres mensagens - sem
  senha (`email_sem_senha`), sem endereco (`email_faltam_dados`, texto novo:
  "Informe o endereco do e-mail da loja.") e com endereco mas sem servidor
  chutavel (`email_sem_padrao`, nova: pede "mais opcoes" ou o suporte). O
  texto de `email_teste_entrada_sem` tambem foi reescrito para leigo.
* **Limite declarado**: porta e TLS nao se chutam - `TlsDaPonte` abre TLS
  implicito (993/465), o unico modo que a ponte sabe. Conta que exigir
  STARTTLS na 587 falha no botao de teste com o erro honesto ja existente e
  pode ser preenchida em "mais opcoes". `starttls` segue false pela tela.
* **Retrocompat intacta**: ponte 1.7/174, `CARACORE-PDV-DISCOVER`, pareamento
  (`chaveDaPonte` inalterada), otimizacao de bateria e cofre de segredos - a
  senha nunca vai para log nem para a tela (o log so diz "Ajustes da ponte
  guardados.").
* **Testes**: novo `PadraoDoEnderecoTest` (4 casos: provedores, dominio
  proprio, caixa/espacos, dez nao-chutaveis); `TelaDeEmailTest` foi a 16 casos
  (+2 novos do caminho feliz, 1 reescrito - ligar com saida em branco agora
  segue o chute - e 1 de setup - estado incompleto agora sem endereco);
  `EmailPreferenciasTest` foi a 7 (+2). Gate focado (10 classes,
  `--rerun-tasks`): **112 testes, 0 falhas, 0 erros, 0 pulos**, `BUILD
  SUCCESSFUL in 1m 13s`, `37 actionable tasks: 37 executed`, `EXITCODE=0`.
* **lint**: **0 erros e 52 avisos** - a mesma contagem do censo da rodada J,
  0 dentro do arquivo novo. Dois erros declarados no caminho: o run 1 saiu
  vermelho porque a assercao nova esperava o endereco em minusculo e o contrato
  e guarda-lo como digitado (a inferencia e que ignora caixa - corrigido no
  teste); o run 2 saiu verde com 53 avisos (+1 `DefaultLocale` no arquivo
  novo, `toLowerCase` sem locale) e o run 3, depois do `Locale.ROOT`, fechou
  verde com 52.
* **Bateria completa e cobertura LINE diferidas**: a porta 49998 segue presa
  pelo tunel da bancada paralela (PID 11588, intocado), entao
  `OuvidorDaLojaTest` nao roda localmente; a bateria completa e o LINE sao
  medidos no CI Linux quando houver push (este despacho nao manda push).
* **Congelado**: 7 arquivos do lote com `sha256sum -c` OK depois do gate
  (arvore inalterada durante a corrida).
* Este registro foi **commitado junto com o lote em `f20226b`**: local
  somente (1 commit a frente de `origin/master`), sem push, sem tag e
  sem release.

## Registro do Portao no push da master em 2026-12-13 (run 49127978858: success)

* **Run "App Android"** (`android.yml`, gatilho `push` na `master`): **completed / success**,
  tentativa 1, `headSha=127008c` (commit do registro da bancada), criado 15:29:17Z ->
  completed 15:31:28Z. O verde foi lido no log bruto do job (salvo em
  `%TEMP%\ci-master-127008c\run-log.txt`), nao na conclusion.
* **Contexto**: `127008c` e so-docs (+41 linhas do bloco da bancada no
  REGRAS-TESTES.md) - o codigo deste run e identico ao do `4c6d448` e do `5509756`,
  ja provados verdes.
* **Passo do portao** (`lintDebug testDebugUnitTest conferirDadosDeCobertura
  jacocoDebugUnitTestReport jacocoDebugUnitTestCoverageVerification`): as cinco
  tasks aparecem no log (lintDebug 15:30:11, testDebugUnitTest 15:30:43,
  conferirDadosDeCobertura 15:31:23, jacocoDebugUnitTestReport 15:31:23,
  jacocoDebugUnitTestCoverageVerification 15:31:24), `BUILD SUCCESSFUL in 1m 45s`,
  `40 actionable tasks: 40 executed`, zero `FAILED`. O console plain nao imprime
  contagem de testes - a prova de execucao e as tasks + a cobertura que so nasce
  do report da suite.
* **Cobertura LINE (o piso diferido localmente)**: **3771 de 4278
  (88,14%)**, o piso exige 3423 e **sobram 348 linhas**;
  `jacocoDebugUnitTestCoverageVerification` passou.
* **Tres corridas verdes com codigo identico**: PR #2 em `5509756` (3772/4278 =
  88,17%, folga 349), master em `b208c26` (3767/4278 = 88,05%, folga 344) e
  master em `127008c` (3771/4278 = 88,14%, folga 348). O total e sempre 4278 e o
  coberto oscila +-5: sorteio sem semente da suite, com folga de sobra nas tres.
* **lintDebug**: 0 erros (build verde); o log do CI nao imprime a contagem
  de avisos - a referencia sao os 52 avisos medidos localmente na mesma arvore,
  byte-identica.
* **Passos pulados**: `Compilar APK debug`, `Gerar APK e AAB assinados`,
  `Gerar impressoes digitais` e `Guardar app` = skipped; o job
  `Rascunho de release` inteiro = skipped (manual-only da casa). `skipped`
  nao e falha e nenhum pacote foi gerado.
* **Cercas**: sem tag, sem release; a branch remota
  `feat/email-feliz-e-botao-fechar-gaveta` segue de pe (limpeza e pedido do dono).
* Este bloco foi gravado localmente; versionar (commit/push) e pedido aparte do
  dono.

## Registro da bancada Moto G50 5G em 2026-12-13 (APK 2.0 instalado no 0076468070)

* **Build**: `./gradlew assembleDebug --console=plain` -> **BUILD SUCCESSFUL in 8s**,
  `32 actionable tasks: 3 executed, 29 up-to-date`, exit 0. APK
  `build/outputs/apk/debug/pdv-sms-enviar-2.0.apk`, **2.993.941 B**, sha256
  `67c753a48196c4c20360ddfd3e558ace281b46ec0bfada5a21c1a7883dd9d187`, **debug**
  (P-3 fora desta rodada). O Gradle up-to-date prova que o APK bate com o HEAD
  `4c6d448` (codigo = `5509756`; os dois commits depois sao so-docs).
* **Rodada L provada dentro do APK** (aapt2 dump): a tabela de recursos tem
  `id/btnFecharGaveta` `0x7f080050`, `drawable/ic_fechar_menu` `0x7f070064` e
  `string/config_menu_fechar` `0x7f0e006a`; o layout compilado traz o
  `ImageButton` 48dp x 48dp com `src=@0x7f070064` e
  `contentDescription=@0x7f0e006a`, igual a fonte.
* **Instalacao**: `adb -s 0076468070 install -r` -> **Success**.
  `versionCode=9 / versionName=2.0` sem mudanca (mesma versao declarada); o que
  distingue o install novo e o `lastUpdateTime`: 08:54:04 -> **12:24:32**
  (`firstInstallTime` 2026-12-12 07:49:42 intacto).
* **Servico apos o reinstall**: o processo morre e o servico **nao** sobe
  sozinho; lancamento via `monkey` -> `GatewayListenerService` **rodando,
  `isForeground=true`, PID 21663**.
* **Pareamento/dados preservados**: `shared_prefs` identicos antes x depois -
  `gaspar_email_bridge.xml` 351 B, `pdv_sms_prefs.xml` 988 B,
  `pdv_sms_segs.xml` 1053 B, mtimes inalterados. Os conteudos **nao foram
  lidos** (podem guardar segredo); a prova e tamanho/mtime. `files/` e
  `databases/` nao existiam antes e seguem ausentes.
* **Tunel da porta 49998 intacto**: `adb forward --list` identico antes x depois
  (`0076468070 tcp:49998 tcp:49998`); **PID 11588 (servidor adb) vivo** - o
  install nao o reinicia. Conexao TCP de `127.0.0.1:49998` pelo tunel
  existente: **OK** (listener alcancavel ponta a ponta). GET cru devolve
  resposta vazia: o gateway 2.0 exige pedido assinado; teste de conteudo e
  fora desta rodada.
* **Git/encoding**: `git status --short` **0 linhas** (nada commitado, nada
  enviado); `git diff --check` exit 0; **0 BOM / 0 U+FFFD** nos 6 arquivos da
  frente (REGRAS-TESTES.md + lote da Rodada L).
* **CI**: run `49124595731` (push do `4c6d448`) **success**; nenhum run novo
  nesta rodada (sem push).
* **Cercas**: sem commit, sem push, sem tag, sem release; sem acesso a `E:\`,
  `E:\CC_KEYS`, repos vizinhos nem as portas 8766/8767 do Gaspar.
* Este bloco foi gravado localmente; versionar (commit/push) e pedido aparte do
  dono.

## Registro do Portao no push da master em 2026-12-13 (run 49123496148: success)

* **Run "App Android"** (`android.yml`, gatilho `push` na `master`): **completed / success**,
  tentativa 1, `headSha=b208c26` (commit do registro do PR #2), criado 14:46:27Z,
  primeiro passo 14:46:31Z -> completed 14:48:49Z. O verde foi lido no log do job,
  nao na conclusion.
* **Contexto**: o mesmo push que enviou `b208c26` fechou o PR #2 como MERGED
  (mergedAt 14:46:27Z, mergeCommit oid `5509756`). O codigo deste run e identico ao
  que o Portao do PR #2 ja provou: `b208c26` so acrescenta 40 linhas de doc ao
  REGRAS-TESTES.md (numstat medido no commit).
* **Passo do portao** (`lintDebug testDebugUnitTest conferirDadosDeCobertura
  jacocoDebugUnitTestReport jacocoDebugUnitTestCoverageVerification`): as cinco
  tasks aparecem no log (lintDebug 14:47:26, testDebugUnitTest 14:47:59,
  conferirDadosDeCobertura 14:48:43, jacocoDebugUnitTestReport 14:48:44,
  jacocoDebugUnitTestCoverageVerification 14:48:45), `BUILD SUCCESSFUL in 1m 55s`,
  `40 actionable tasks: 40 executed`, zero `FAILED`. O console plain nao imprime
  contagem de testes - a prova de execucao e as tasks + a cobertura que so nasce
  do report da suite.
* **Cobertura LINE (o piso diferido localmente)**: **3767 de 4278
  (88,05%)**, o piso exige 3423 e **sobram 344 linhas**;
  `jacocoDebugUnitTestCoverageVerification` passou.
* **Contra o run do PR #2 em `5509756`** (3772/4278 = 88,17%, folga 349): mesmo
  total de 4278 linhas, coberto 5 linhas abaixo e folga de 349 para 344 -
  oscilacao do sorteio sem semente da suite em arvore de codigo identica; as duas
  corridas verdes com folga de sobra.
* **lintDebug**: 0 erros (build verde); o log do CI nao imprime a contagem
  de avisos - a referencia sao os 52 avisos medidos localmente na mesma arvore,
  byte-identica.
* **Passos pulados**: `Compilar APK debug`, `Gerar APK e AAB assinados`,
  `Gerar impressoes digitais` e `Guardar app` = skipped; o job
  `Rascunho de release` inteiro = skipped (manual-only da casa). `skipped`
  nao e falha e nenhum pacote foi gerado.
* **Cercas**: sem tag, sem release; a branch remota
  `feat/email-feliz-e-botao-fechar-gaveta` segue de pe (limpeza e pedido do dono).
* Este bloco foi gravado localmente; versionar (commit/push) e pedido aparte do
  dono.

## Registro do Portao no PR #2 em 2026-12-13 (run 49120182938: success)

* **PR #2** (`feat/email-feliz-e-botao-fechar-gaveta` -> `master`): OPEN/MERGEABLE,
  head `5509756`, 3 commits (`f20226b` rodada K, `9299b63` frases corrigidas,
  `5509756` rodada L), 12 arquivos, **+421/-24** medido em
  `git diff --stat 4ec9717..5509756`.
* **Run "App Android"** (`android.yml`, unico workflow do repo),
  gatilho `pull_request`: **completed / success**, tentativa 1,
  `headSha=5509756`, criado e iniciado 14:14:46Z -> completed 14:16:45Z.
  O verde foi lido no log do job, nao na conclusion.
* **Passo do portao** (`lintDebug testDebugUnitTest conferirDadosDeCobertura
  jacocoDebugUnitTestReport jacocoDebugUnitTestCoverageVerification`): as
  cinco tasks aparecem no log, `BUILD SUCCESSFUL in 1m 34s`, `40 actionable
  tasks: 40 executed`, zero `FAILED`. O console plain nao imprime contagem
  de testes - a prova de execucao e as tasks + a cobertura que so nasce do
  report da suite.
* **Cobertura LINE (o piso diferido localmente)**: **3772 de 4278
  (88,17%)**, o piso exige 3423 e **sobram 349 linhas**;
  `jacocoDebugUnitTestCoverageVerification` passou. A `OuvidorDaLojaTest`
  rodou no CI Linux onde a porta 49998 esta livre - a suite inteira ficou
  verde (local segue presa pelo tunel da bancada paralela, PID 11588,
  intocado).
* **Contra o run do PR #1 em `f93dbdd`** (3736/4243 = 88,05%, piso 3395,
  folga 341): o total cresceu 35 linhas (codigo novo das rodadas K e L), o
  coberto cresceu 36 e a folga subiu de 341 para 349.
* **lintDebug**: 0 erros (build verde); o log do CI nao imprime a contagem
  de avisos - a referencia sao os 52 avisos medidos localmente na mesma
  arvore, byte-identica (congelados 7/7 da rodada K e 5/5 da rodada L OK
  por sha256 apos os commits).
* **Passos pulados**: `Compilar APK debug`, `Gerar APK e AAB assinados`,
  `Gerar impressoes digitais` e `Guardar app` = skipped; o job
  `Rascunho de release` inteiro = skipped (manual-only da casa). `skipped`
  nao e falha e nenhum pacote foi gerado.
* **Cercas cumpridas**: sem push na `master` (remota `4ec9717` inalterada;
  a branch do PR saiu do HEAD local sem checkout e foi enviada so como
  branch), sem tag, sem release; 0 runs em voo conferidos antes do push
  (nada cancelado); a master local segue com 3 commits a frente do remoto.
  O merge e pedido proprio.
* Este registro fica **sem commit**; versionar e pedido aparte.

## Registro do Portao no PR #1 em 2026-12-13 (run 49112856688: success)

* **PR #1** (`fix/pom-legado-e-rodadas-h-j` -> `master`): OPEN/MERGEABLE,
  head `f93dbdd`, 3 commits (`552aef0` pom legado, `95f2dae` rodada H,
  `f93dbdd` rodada J), 25 arquivos, **+1005/-205** medido em
  `git diff --stat 0c3a3bc..f93dbdd`.
* **Run "App Android"** (`android.yml`, unico workflow do repo),
  gatilho `pull_request`: **completed / success**, `headSha=f93dbdd`,
  queued 13:02:25Z -> completed 13:04:40Z. O verde foi lido no log do
  job, nao na conclusion.
* **Passo do portao** (`lintDebug testDebugUnitTest
  conferirDadosDeCobertura jacocoDebugUnitTestReport
  jacocoDebugUnitTestCoverageVerification`): as cinco tasks aparecem no
  log (`> Task :lintDebug` ... `> Task
  :jacocoDebugUnitTestCoverageVerification`), `BUILD SUCCESSFUL in
  1m 43s`, `40 actionable tasks: 40 executed`, zero `FAILED`. O console
  plain nao imprime contagem de testes - a prova de execucao e as
  tasks + a cobertura que so nasce do report da suite.
* **Cobertura LINE (o piso diferido localmente)**: **3736 de 4243
  (88,05%)**, o piso exige 3395 e **sobram 341 linhas**;
  `jacocoDebugUnitTestCoverageVerification` passou. A
  `OuvidorDaLojaTest`, travada localmente pelo tunel da porta 49998
  (PID 11588, intocado), rodou no CI Linux onde a porta esta livre -
  a suite inteira ficou verde.
* **lintDebug**: 0 erros (build verde); o log do CI nao imprime a
  contagem de avisos - a referencia sao os 52 avisos medidos
  localmente no mesmo SHA `f93dbdd`.
* **Passos pulados**: compilacao e geracao de APK/AAB assinados,
  impressoes digitais, guarda do app e o job de rascunho de release -
  regra da casa: empacotamento apenas em etiqueta/dispatch manual;
  `skipped` nao e falha e nenhum pacote foi gerado.
* **Cercas cumpridas**: sem push na `master` (remota `0c3a3bc`
  inalterada), sem tag, sem release; a `master` foi medida **sem
  protection** (404 "Branch not protected") - a cerca "sem push
  direto" e convenio deste despacho, nao trava do GitHub. O merge e
  pedido proprio.
* Este registro fica **sem commit** (edicao apenas do
  REGRAS-TESTES.md); versionar e pedido aparte.
* **Squash-merge do PR #1** (pedido do dono, 13/12): MERGED as
  13:08:46Z -> `master` em `6b59dea`, pai unico `0c3a3bc` (`^2` nao
  existe), arvore `2c421430...` **identica** a de `f93dbdd` (nao-perda
  provada por tree hash), subject com "(#1)", mensagem 4.681 bytes.
  Branch `fix/pom-legado-e-rodadas-h-j` apagada (remota e local);
  backup local `backup/pr1-f93dbdd-13-12` = `f93dbdd` mantem a ponta.
* **Realinhamento da master local** por `update-ref` com o valor
  antigo como guarda (`f93dbdd`), nunca `--hard` (a arvore tinha o
  registro nao commitado); HEAD == `origin/master`, ahead 0 / behind 0.
* **O bullet anterior ("fica sem commit") esta vencido**
  (`REGRAS-TESTES.md:63-64` na versao commitada em `4ec9717`): o
  registro foi commitado como `4ec9717` ("docs: registro do Portao do
  PR #1 no REGRAS-TESTES.md", ASCII provado por byte, DCO) e enviado
  (`6b59dea..4ec9717`, fast-forward, `ls-remote` == HEAD, 0 tags).
* **Portao no SHA mesclado - cancelado (erro declarado)**: o run
  `49113490407` (push em `6b59dea`) fechou `completed/cancelled` aos
  2min14s. Causa: `android.yml` usa `cancel-in-progress: true` no
  grupo `android-branch-master` e o push de `4ec9717` entrou no mesmo
  grupo. A casa manda avisar antes de push com run em voo; o push foi
  feito sem aviso.
* **Run substituto `49113715198` em `4ec9717`** (mesmo codigo: diff
  `6b59dea..4ec9717` e somente docs, provado - unico arquivo
  `REGRAS-TESTES.md`, +40/-1): **completed / success**,
  13:11:01Z -> 13:12:57Z. Log do job: `BUILD SUCCESSFUL in 1m 33s`,
  `40 actionable tasks: 40 executed`, zero `FAILED`, com as tasks
  `:lintDebug`, `:testDebugUnitTest`, `:conferirDadosDeCobertura` e
  `:jacocoDebugUnitTestCoverageVerification` no log.
* **Cobertura LINE em `4ec9717`**: **3732 de 4243 (87,95%)**, o piso
  exige 3395 e **sobram 337 linhas**; verificacao jacoco passou.
  Contra o run do PR em `f93dbdd` (3736/4243 = 88,05%) o coberto
  oscila -4 com o mesmo total: oscilacao +/-4 sem semente (fenomeno
  conhecido da casa); o codigo e identico e os dois runs estao verdes.
* **Passos pulados**: APK/AAB assinados, impressoes digitais, guarda
  do app e o job "Rascunho de release" - regra da casa; `skipped`
  nao e falha e nenhum pacote foi gerado.
* **O veredito literal em `6b59dea` nao existe como run verde.** Se o
  dono quiser, a opcao e rerun do `49113490407` apos o
  `49113715198` (custo: mais um run de CI para o mesmo codigo) -
  decisao do dono.
* Este acrescimo foi **commitado em `f20226b`**: local somente (1 commit
  a frente de `origin/master`), sem push, sem tag e sem release.

## Estado da bancada em 2026-12-13 (historico, superado pelo bloco acima: rodada J L-J1/L-J2/L-J3/L-J4)

* **L-J1 (guardas contra leitura quebrada no ConfirmationStore)**: as
  cinco leituras publicas ganhou try/catch com log
  `PdvSmsLogger.w("ConfirmationStore", ...)`: `pendente` devolve null,
  `decidido` devolve false, `pendentesIds` devolve lista vazia,
  `marcadoEnviado` devolve false e `historicoFormatado` devolve lista
  vazia. Guardas apenas na fronteira do store, por decisao de
  revisao dos chamadores: `ConfirmationActivity.java:64` le via
  `pendente` e a guarda de `:66` (`pedido == null || decidido`) ja
  mostra `confirm_pedido_inexistente` e fecha a tela; `ConfigActivity
  .java:495-498` (`mostrarHistoricoConfirmacao`) ja ramifica
  `linhas.isEmpty()` para `config_confirmacao_historico_vazio`. com as
  leituras protegidas um try/catch nos chamadores seria codigo morto e
  nao foi feito. Chamadores de producao medidos zero (grep em
  src/main/java fora do proprio store): `pendentesIds` e
  `marcadoEnviado` (so contratos de teste); `conhecido` so interno
  (`ConfirmationStore.java:93`, guarda ja existente de `enfileirar`).
  Teste: `preferenciasQuebradasViramRetornoControladoENaoLancam`
  ganhou 5 assercoes (null/false/vazia/false/vazia) e o `atLeast(4)`
  virou `atLeast(9)`.
* **L-J2 (mensagem propria para SEM_PORTA)**: o recurso
  `confirm_sem_porta` (removido na rodada H como orphan) volta ao
  `strings.xml` agora com referencia real - reversao nomeada da
  remocao: ela estava correta na epoca (zero referencias medidas), e
  a rodada J da um destino real ao retorno. O ramo `SEM_PORTA` de
  `ConfirmationActivity.finalizar` mostra mensagem que nao promete
  reenvio. Teste novo `semPortaDizQueFicouGuardadaSemPrometerReenvio`:
  computador falso (ServerSocket(0) em loopback) aceita o POST, le o
  corpo ate o fim e responde 404 (helper `responder404`, com
  `Bancada.leLinha`/`Bancada.escrever`); a tela deve mostrar
  `confirm_sem_porta`, o texto nao pode conter "quando voltar", a
  decisao sai da fila de envio e continua no historico com o motivo
  "nao chegou".
* **L-J3 (orphan confirm_prazo_vencido)**: removido do `strings.xml`;
  medida: zero referencias em src/ (codigo, layouts e testes). O lint
  antigo do lote M-1' prova que ele era avisado (`UnusedResources`);
  o lint da rodada J ja nao o acusa.
* **L-J4 (aviso honesto quando a fila recusa)**:
  `ConfigActivity.abrirPedidoDeTeste` confere o retorno de
  `ConfirmationStore.enfileirar`; na recusa registra
  `PdvSmsLogger.w("Config.teste", ...)`, mostra o toast
  `config_confirmacao_teste_sem_fila` e retorna sem notificar nem
  abrir tela que fecharia sozinha. Teste novo
  `pedidoDeTesteQueNaoEnfileiraNaoAbreTelaNemAviso` (mockStatic com
  `enfileirar` false): nenhum ConfirmationActivity iniciado, toast e o
  do recurso novo e `enfileirar` chamado uma vez.
* **Gate focado da rodada J** (5 classes, `--rerun-tasks --continue`):
  **72 testes, 0 falhas, 0 erros e 0 pulos** (`BUILD SUCCESSFUL in
  1m 7s`, `EXITCODE=0`, `37 actionable tasks: 37 executed`, zero
  `FAILED` no log): TelaDeConfirmacaoTest 17 (16 da rodada H + 1
  novo), TelaDeConfiguracaoTest 30 (inclui o novo da L-J4; a contagem
  anterior nao foi re-medida nesta rodada), ConfirmationStoreTest 8
  (mesmo 7+1 da rodada H, teste existente estendido),
  ConfirmacaoHistoricoTest 7 e ComunicacaoPdvTest 10.
* **lintDebug**: **0 erros e 52 avisos**. Delta: 53 (rodada H) para 52,
  o aviso a menos e exatamente o orphan `confirm_prazo_vencido`;
  contra os 54 do lote M-1' o delta e -2, ambos nomeados
  (`confirm_sem_porta` removido na H e agora usado - sem aviso; e
  `confirm_prazo_vencido` removido na J). Os 11 avisos dentro dos 7
  arquivos da rodada sao byte-identicos ao censo antigo (pre-existentes;
  unica mudanca entre os censos: `UnusedResources` em strings.xml de
  5 para 3). Zero avisos sobre as tres strings mexidas na rodada.
* **Congelado**: 7 arquivos do lote congelados por sha256; conferencia
  apos o gate **7 OK / 0 FAILED** (`sha256sum -c`).
* **Bateria completa e cobertura LINE: nao executadas nesta rodada.**
  A porta 49998 segue ocupada pelo tunel `adb forward tcp:49998
  tcp:49998` da sessao paralela de bancada (netstat medido nesta
  rodada: 127.0.0.1:49998 LISTENING no PID 11588, intocado), o que
  trava `OuvidorDaLojaTest`. O piso de 80% LINE so pode ser medido
  quando a porta liberar.
* **Retrocompatibilidade**: a ponte 1.7 (versao 174), o
  `CARACORE-PDV-DISCOVER`, o pareamento por origem e o som de sucesso
  nao foram tocados nesta rodada (nenhum desses arquivos foi editado).
* **Sem commit nesta rodada**: o diff fica pronto (7 arquivos de
  L-J1..L-J4 + este bloco do REGRAS-TESTES.md = 8 modificados),
  aguardando autorizacao do dono.
* Erro declarado: a primeira versao do script de correcao trazia a
  ancora `decidedo` (typo por `decidido`); a assercao de contagem
  unique pegou o erro apos 6 de 15 edicoes aplicadas e as 9 restantes
  foram aplicadas por script de continuacao com a ancora correta.

## Estado da bancada em 2026-12-13 (historico, superado pelo bloco acima: rodada H N-1/N-2/N-3)

* **N-2 (recurso orphan e ramo duplicado)**: `confirm_sem_porta` saiu
  de `strings.xml` (zero referencias no codigo antes da remocao) e o
  ramo duplicado de `ConfirmationActivity.finalizar` (`SEM_PORTA` e o
  `else` com o mesmo `confirm_guardado`) virou um `else` so. Prova
  medida: o lint da bateria anterior acusava `UnusedResources:
  R.string.confirm_sem_porta`; o lint novo tem **53 avisos contra 54**
  - o aviso a menos e exatamente o do orphan.
  `ConfirmationResponder.SEM_PORTA` continua existindo e sendo
  devolvido internamente (:40/:73), sem aviso novo.
* **N-3 (transicao expirado/guardado)**: para status `expirado`, a
  tela mostra `confirm_expirado` com o nome de quem pediu e **termina**
  - sem linha de volta. Antes, a linha de volta rodava para todo status
  e sobrescrevia "Nada foi aplicado" com `confirm_guardado` ("o
  computador recebe quando voltar a responder"), uma promessa falsa:
  a casa descarta vencidos sem tentar de novo
  (`ConfirmationResponder.reenviarPendentes`) e o contrato
  `decisaoDePedidoVencidoSaiDaFilaSemChamarOPdv` (`ComunicacaoPdvTest`)
  prova que decisao vencida nao chama o PDV. A limpeza da fila de
  vencidos continua sendo do dreno do servico (motivo no historico).
* **N-1 (pedido ja decidido)**: leitura nova `ConfirmationStore.decidido`
  (varre so o historico) e guarda no `onCreate` da tela: `pedido == null
  || decidido` -> aviso `confirm_pedido_inexistente` + `finish`. O aviso
  ja prometia "nao encontrado ou ja decidido", mas `pendente` faz busca
  dupla (pendentes e historico - contrato provado em
  `ConfirmacaoHistoricoTest`) e a tela abria pedido ja decidido para
  decidir de novo, com `decidir` ignorando o id em silencio. Revisao das
  demais leituras pedidas: `pendentesIds` e `marcadoEnviado` tem zero
  chamadores de producao (contratos de teste apenas, cobertos por
  testes existentes); `historicoFormatado` e `enfileirar` em
  `ConfigActivity` (:495/:516) estao consistentes com o store - nenhum
  dos tres mudou.
* Testes: 2 novos (`pedidoJaDecididoNaoAbreParaDecidirDeNovo` na tela,
  `decididoSoMarcaQuemJaTemRegistroNoHistorico` no store) e 2
  atualizados: o do pedido-6 agora exige mensagem final `confirm_expirado`
  (`idleFor` de 3 s sem mudanca na mensagem) e o L-c troca o
  `Thread.sleep(3000)` por um probe no soquete falso (`setSoTimeout(500)`
  + `accept` com `fail`): conexao nenhuma depois da decisao vencida.
* Gate focado da rodada (4 classes, `--rerun-tasks --continue`):
  **41 testes, 0 falhas, 0 erros e 0 pulos** (`BUILD SUCCESSFUL in 48s`,
  `EXITCODE=0`): TelaDeConfirmacaoTest 16 (15+1), ConfirmationStoreTest
  8 (7+1), ConfirmacaoHistoricoTest 7 e ComunicacaoPdvTest 10.
  `lintDebug`: **0 erros e 53 avisos**, 0 nos 5 arquivos da rodada.
  A arvore do lote foi recongelada antes do gate e os 22 hashes
  conferiram **22 OK / 0 FAILED** antes e depois do run.
* **Bateria completa e cobertura LINE: nao executadas nesta rodada.**
  A porta 49998 do host segue ocupada pelo tunel `adb forward
  tcp:49998 tcp:49998` da sessao paralela de bancada (netstat medido
  nesta rodada: 127.0.0.1:49998 LISTENING no PID 11588), o que trava
  `OuvidorDaLojaTest`. A regra da casa e nao tocar estado de sessao
  alheia: a bateria completa e o piso de 80% LINE so podem ser medidos
  quando a porta liberar.
* Observacoes registradas (sem acao): apos o colapso do N-2, o caso
  SEM_PORTA da linha de volta mostra `confirm_guardado` generico; o
  motivo honesto ("o computador nao recebe decisoes por esta porta")
  continua no historico via `marcarDescarte`. E `confirm_prazo_vencido`
  (`strings.xml`) tambem e orphan (zero referencias medidas), mas nao
  foi nomeado na rodada H - permanece intocado.
* Retrocompatibilidade: a ponte 1.7 (versao 174), o
  `CARACORE-PDV-DISCOVER`, o pareamento por origem e o som de sucesso
  nao foram tocados nesta rodada.
* Rodada H commitada localmente com `git commit -s` nesta mesma arvore,
  sobre o HEAD `552aef0`; sem `git push`, sem tag e sem release. Os 23
  arquivos do commit sao os 22 do lote M-1'/L-c/L-e (os 5 da rodada H
  ja estavam dentro dele) mais este bloco do `REGRAS-TESTES.md`. Os
  vizinhos medidos nesta rodada: `caracore-mascote` 0, `caracore-oidc`
  0 e `caracore-site` 0 arquivos sujos.

## Estado da bancada em 2026-12-13 (historico, superado pelo bloco acima: lote M-1'/L-c/L-e blindagem defensiva)

* A bateria completa rodou com `--rerun-tasks` e `--continue` na arvore
  congelada deste lote (22 arquivos, sha256 verificado 22/22 antes e
  depois do run) e terminou **vermelha por causa ambiental**: **546
  testes, 12 falhas, 0 erros e 0 ignorados**, em **57 classes**, em 4m50s
  (`BUILD FAILED`, `EXITCODE=1`, 51/51 tasks executadas). As 12 falhas sao
  todas de `OuvidorDaLojaTest`, todas com a mesma mensagem ("as portas da
  loja continuam atendidas ~15000 ms depois de desligar o servico"): a
  porta 49998 do host esta ocupada pelo `adb forward tcp:49998
  tcp:49998` do aparelho `0076468070`, registrado por uma sessao paralela
  de bancada (evidencia: `netstat` mostra 127.0.0.1:49998 LISTENING no
  PID 11588 e `adb forward --list` mostra o tunel). A regra da casa e nao
  tocar o estado de sessao alheia: enquanto o tunel existir o servico nao
  consegue prender a porta e a classe nao fecha verde. As outras 56
  classes fecharam verdes, inclusive os **7 testes novos deste lote
  (7/7 presentes e executados)**.
* A primeira execucao deste lote parou vermelha com 13 falhas: as 12
  ambientais mais **1 defeito meu no teste L-c**. Causa raiz medida: sem
  AndroidKeyStore no Robolectric o `CofreDeSegredos.guardar` engole a
  falha da cifra e devolve false, entao `setGatewaySharedSecret` nao
  grava nada e `ConfirmationResponder.entregar` devolve `TENTA_DEPOIS` na
  porta do `secret == null` (:57) sem nunca tocar o soquete falso -
  `confirm_guardado` sobrescrevia `confirm_expirado`. Correcao pelo padrao
  da casa (o `pareia()` de `OuvidorDaLojaTest`): a chave entra em CLARO no
  arquivo `pdv_sms_prefs` e o cofre a migra na primeira leitura
  (`CofreDeSegredos.migrar`), o que vale tambem na linha da volta, que
  roda sem mock. Prova em execucao focada antes da bateria nova:
  `TelaDeConfirmacaoTest` 15/15 com o caso do prazo vencido ok em 3,24 s;
  depois a arvore foi recongelada e a bateria reexecutada do zero. O mesmo
  padrao foi aplicado ao teste do dreno
  (`drenoDasDecisoesGuardadasTerminaSemComputadorESoltaATrava`), mas a
  prova em execucao dele fica **suspendida** enquanto a classe estiver
  bloqueada pela porta (ele falha na guarda de portas antes da assercao
  nova - mensagem medida).
* Erro declarado desta rodada: a primeira bateria foi **encerrada no meio
  da execucao** (`TaskStop`) contra a regra da casa de nunca matar gate em
  voo. O estrago foi contido e medido: nenhum dos 22 arquivos do lote
  mudou (sha256 22/22 conferidos apos o kill) e a reinjecao regenera tudo
  do zero com `--rerun-tasks`.
* Cobertura LINE: **nao medida nesta bateria**. A cadeia
  `conferirDadosDeCobertura` -> `jacocoDebugUnitTestReport` ->
  `jacocoDebugUnitTestCoverageVerification` depende de
  `testDebugUnitTest`, e task com falha bloqueia as dependentes mesmo com
  `--continue` (rodou apenas o que nao depende dela: `lintDebug` e
  `assembleDebug`). O portao da casa fecha as saidas: `conferir` exige a
  task de testes no grafo (recusa `-x`) e recusa filtro de testes ("A
  cobertura exige a suite unitaria completa"). O exec fresco existe
  (`build/jacoco/testDebugUnitTest.exec`) mas o relatorio nao foi
  regenerado; os 3675/4181 (87,8976%) que estao no disco sao de um
  relatorio anterior (07:48, arvore do lote anterior) e **nao descrevem
  esta arvore**. O piso de 80% segue sem prova nesta arvore ate a classe
  destravar.
* O `lintDebug` reportou **0 erros e 54 avisos** (XML de 61.334 B). A
  bateria vermelha do mesmo dia mediu 53 numa arvore que difere desta so
  pelos dois arquivos de teste corrigidos; uma sonda com
  `lintDebug --rerun-tasks` **reproduziu 54** (deterministico nesta
  arvore) e os dois arquivos corrigidos tem **0 avisos** medidos. O XML
  da vermelha foi sobrescrito pela bateria, entao a entrada que mudou nao
  e mais comparavel.
* O `assembleDebug` gerou o APK de teste
  `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk` (**2.539.150 B**,
  sha256
  `8e774a635ce9421410976c0d5a66bed101e7e98a12d4c3b76a3e76baa6ed3721`,
  assinatura de debug, nao publicado). O Moto G50 `0076468070` **estava
  conectado** e o `adb install -r` devolveu **Success** ("Performing
  Streamed Install"), sem aviso de assinatura (a chave de debug e a da
  maquina); o `install -r` preserva os dados da sessao de bancada.
* **M-1' (blindagem defensiva)**: falha inesperada de keystore, E/S,
  banco ou rede vira log via `PdvSmsLogger` e retorno controlado, nunca
  queda do processo - `GatewayListenerService` (linha da chave e2e e
  linha do dreno com `catch (Exception)` antes do `finally` que solta a
  trava), `ConfirmationActivity` (registrar a decisao, cancelar o aviso e
  a linha de volta na tela), `ConfirmationResponder` (`entregar` devolve
  `TENTA_DEPOIS`; `reenviarPendentes` so loga), `Comprovantes.devolver`
  (false + log) e `ConfirmationStore` (`enfileirar` false;
  `marcarEnviado` e `marcarDescarte` log; `filaDeEnvio` fila vazia).
  **L-e**: o `SmsStatusReceiver` estreitou o `catch (Throwable)` para
  `catch (Exception)`, para nao engolir `Error` fatal da JVM.
* **L-c**: o teste `pedidoExpiradoMostraQueNadaFoiAplicadoEmQuemPediu`
  prova que pedido expirado mostra `confirm_expirado` com o nome de quem
  pediu ("CaraCore Hub", jamais "PDV"), a tela segue de pe com o botao de
  fechar, e a volta da decisao fica presa num soquete real que aceita a
  conexao mas nunca responde (timeout de leitura de 2,5 s).
* Os 7 testes novos: `preferenciasQuebradasViramRetornoControladoENaoLancam`,
  `comprovanteComPreferenciasQuebradasViraFalsoENaoLanca`,
  `reenvioDePendentesComFilaQuebradaViraLogENaoLanca`,
  `entregaComPreferenciasQuebradasDevolveTentaDepoisENaoLanca`,
  `pedidoExpiradoMostraQueNadaFoiAplicadoEmQuemPediu`,
  `decisaoQueNaoGravaViraLogENaoQuebraATela` e
  `drenoDasDecisoesGuardadasTerminaSemComputadorESoltaATrava`.
* Retrocompatibilidade do lote: a ponte 1.7 (versao 174), o
  `CARACORE-PDV-DISCOVER`, o pareamento por origem e o som de sucesso nao
  foram tocados.
* Este lote nao fez `git commit`, nao fez `git push`, nao criou tag e nao
  publicou release; a arvore fica com os 22 arquivos do lote mais este
  bloco, sobre o HEAD `552aef0`. Os vizinhos `caracore-mascote` e
  `caracore-oidc` ficaram limpos; `caracore-site` segue com 7 PNGs nao
  rastreados em `vibe_images/` (alheio, intocado).

## Estado da bancada em 2026-12-13 (historico, superado pelo bloco acima: lote identidade/CTA M-1, M-2, M-3 e ajustes leves)

* A bateria completa rodou com `--rerun-tasks` na arvore congelada deste lote
  (`lintDebug`, `testDebugUnitTest`, `conferirDadosDeCobertura`,
  `jacocoDebugUnitTestReport`, `jacocoDebugUnitTestCoverageVerification` e
  `assembleDebug`) e terminou sem falha: **539 testes, nenhuma falha, nenhum
  erro e nenhum ignorado**, em **57 classes de teste**, em 2m 49s de build
  (54/54 tasks). A medida anterior da casa era 534 testes em 57 classes (lote
  GPL-3 do mesmo dia): este lote acrescenta 5 testes e nenhuma classe. A
  primeira execucao deste lote parou vermelha por dois motivos deste proprio
  builder: a API do `ShadowLog` (`Log` contra `LogItem`, corrigida pelo
  precedente da casa em `OuvidorDaLojaTest`) e o token `(?U)` literal na
  mensagem de assercao de `EmailEnvelopeTest`, que a guarda da casa pegou,
  como promete; ambos corrigidos, a arvore recongelada e a bateria reexecutada
  do zero.
* O relatorio JaCoCo unitario registrou **3679 de 4181 linhas (87,9933%)** na
  bateria final, que correu sobre a arvore congelada deste lote. A verificacao
  de cobertura **passou**: o alvo e **mais de 80%**. A medida anterior era 3672
  de 4174 (87,9732%): o lote acrescentou 7 linhas ao denominador e 7 cobertas
  ao numerador, que sao exatamente as linhas novas do lote (`nomeDaOrigem` e o
  `catch` do receptor), todas exercitadas. A oscilacao de +ou-4 entre duas
  execucoes da mesma arvore vale aqui como sempre. O `lintDebug` reportou
  **0 erros e 53 avisos**; o registro da casa em 12/12 era 54 e a diferenca e
  anterior a este lote, que nao criou nem removeu aviso: os 14 avisos que
  moram em arquivos do lote sao de categorias pre-existentes
  (`UseSwitchCompatOrMaterialCode`, `ObsoleteSdkInt`, `UnusedResources`,
  `PluralsCandidate`, `SetTextI18n`).
* **M-1**: `SmsStatusReceiver` cerca agora `Comprovantes.devolver` com um
  `catch (Throwable)` que registra `[Comprovante]` via `PdvSmsLogger.w` e
  segue com o `finally` do `pending.finish()`: falha de keystore, de rede ou
  de processamento na volta do comprovante vira log em vez de excecao nao
  capturada que mata o processo. O teste
  `falhaInesperadaNaVoltaDoComprovanteViraLogENaoMorre` (em
  `ResultadoDoRadioTest`) entrega a thread do receptor um contexto sem
  aplicacao (`ContextWrapper` com `getApplicationContext()` nulo) e confere o
  log no `ShadowLog` pela tag da casa, o `wentAsync()` vivo e a ausencia de
  `[UncaughtException]`.
* **M-2**: `ConfirmationRequest.nomeDaOrigem()` da o nome de vitrine de quem
  pediu (`PDV` = CaraCore PDV, `HUB` = CaraCore Hub, origem vazia, de teste ou
  desconhecida = computador). As tres strings que forvavam "no PDV"
  (`confirm_expirado`, `confirm_aprovar_sub`, `confirm_negado_msg`) viraram
  `%s` preenchido pela origem; `ConfirmationNotifier` passou a dizer de quem
  e o pedido no corpo do aviso; e a docstring da tela deixou de prometer
  "devolvida ao PDV". Quatro testes novos cobrem o mapeamento (puro), a
  pergunta de aprovacao, a caixa de negacao e o aviso na variacao HUB, e a
  assercao da caixa de negacao PDV passou a exigir "CaraCore PDV".
* **L-1 a L-4 (ajustes leves)**: docstrings residuais de "PDV Enviar SMS" e
  "reporta ao PDV" alinhadas com a identidade (`PdvSmsApp`, `PdvSmsException`,
  `SetupDiagnosticHelper`, `ConfigActivity`); concordancia "envie" corrigida
  em `config_o_que_faz_desc`; o comentario da secao do gateway passou a cobrir
  PDV e CaraCore Hub; e a guarda de `EmailEnvelopeTest` recusa agora apenas a
  bandeira que derruba o ICU (o token fica fragmentado no proprio teste para
  nao contaminar a varredura da guarda da casa), em vez de qualquer prefixo de
  bandeira, que marcaria tambem um grupo sem captura legitimo como ofensor.
* Esta matriz segue com os 96 cenarios e as mesmas contagens do bloco de
  12/12 (48 implementados, 31 parciais e 17 pendentes): os testes novos deste
  lote complementam RN-19b e as RN-22/RN-24 sem mover oraculos canonicos, e
  nenhuma linha foi reescrita.
* O `assembleDebug` gerou o APK de teste
  `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk` (**2.538.258 B**, sha256
  `b7825a3d39a93da4a3884f4e07e6cb6839543a6d0e1c01051e92cbb11742a36f`,
  assinatura de debug, nao publicado); o nome do artefato segue o de sempre.
  O Moto G50 **nao estava conectado** (`adb devices` vazio) e o
  `adb install -r` nao foi executado nesta rodada; o "hu-plim" real segue
  **nao exercitado em aparelho**.
* Retrocompatibilidade do lote: a ponte 1.7 (versao 174), o pareamento por
  origem e o som de sucesso nao foram tocados -- `Comprovantes.devolver` mantem
  assinatura e protocolo, o gateway e as chaves ficam intactos e
  `SomDoPareamento` nao mudou.
* Este lote nao fez `git commit`, nao fez `git push`, nao criou tag e nao
  publicou release; a arvore fica com os 14 arquivos do lote mais este bloco.

## Estado da bancada em 2026-12-12 (historico, superado pelo bloco acima)

* A bateria completa rodou com `--rerun-tasks` na arvore deste lote (`lintDebug`,
  `testDebugUnitTest`, `conferirDadosDeCobertura`, `jacocoDebugUnitTestReport`,
  `jacocoDebugUnitTestCoverageVerification` e `assembleDebug`) e terminou sem
  falha: **526 testes, nenhuma falha, nenhum erro e nenhum ignorado**, em
  **56 classes de teste**, em 2m 18s de build (54/54 tasks). A auditoria citou
  522 testes em 55 classes: a diferenca sao os 4 casos e a classe acrescentados
  pelas correcoes desta propria rodada.
* O relatorio JaCoCo unitario registrou **3672 de 4174 linhas (87,9732%)** na
  bateria final, que correu sobre a arvore congelada deste lote; a execucao
  anterior na mesma arvore marcou 3673 (87,9971%) - a oscilacao de +ou-4 entre
  duas execucoes da mesma arvore vale aqui. A verificacao de cobertura
  **passou**: o alvo e **mais de 80%**. A auditoria citou 3666 de 4170: este
  lote acrescentou linhas ao denominador e linhas cobertas ao numerador (o
  `catch` do `SomDoPareamento` agora solta o player: **24/24 = 100%**);
  `EmailEnvelope` segue em 49/54 (90,7%) e `ScanSetupActivity` em 56/56 (100%).
  O `lintDebug` reportou **0 erros e 54 avisos**.
* Esta matriz registra 96 cenarios: **48 implementados, 31 parciais e 17
  pendentes**. A RN-11 saiu de pendente para parcial com
  [SomNoSucessoDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/SomNoSucessoDoPareamentoTest.java),
  que exercita a tela real com QR cancelado, QR invalido e QR valido contra um
  servidor de loopback; a faltante declarada e a mesma de sempre: a gravacao
  das preferencias para o payload aceito nao e asserida. A RN-29b ganha
  `juntaColunasComEspacoTabulacaoEOutrasLacunas`, do lote da regex ICU.
* As tres ressalvas da auditoria do Gasparzinho Validator foram enderecadas assim:
  * **Guarda da regex ICU**: [GuardaRegexIcuTest](src/test/java/br/com/caracore/pdv/sms/GuardaRegexIcuTest.java)
    percorre `src/main/java` e `src/test/java`, retira comentarios e recusa a
    bandeira `(?U)` e a flag `UNICODE_CHARACTER_CLASS` no codigo - as duas formas
    que derrubam o motor ICU do Android dentro de `Pattern.compile` (o crash era
    no `EmailEnvelope`, em aparelho). Um teste com arquivo plantado prova que a
    guarda reprova a violacao real e nao trata comentario como ofensor; os tokens
    proibidos ficam fragmentados no proprio arquivo da guarda para nao contaminar
    a varredura.
  * **Som do pareamento**: o comentario do `SomDoPareamento` agora diz o ganho
    real (volume em 55% e pico do WAV em meia escala) em lugar do "abaixo da
    metade" que contradizia o valor configurado; e quando o carregamento lanca
    excecao, o player ja criado e solto no `catch` - antes so o listener de carga
    o soltava, e se o carregamento falhasse ninguem soltava. O caminho de falha
    sincrona foi coberto por `tocarSoltaOPlayerSeOCarregamentoLancaExcecao`; a
    falha assincrona (`status != 0`) ja estava coberta.
  * **Registro**: este bloco e as duas linhas da matriz acima atualizam as
    contagens; os blocos historicos nao foram reescritos.
* O `assembleDebug` gerou o APK de teste
  `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk` (**2.537.678 B**, sha256
  `22760fa78627db226c6d867049ead5b123ee6b0a5385e8fb78ae27100a9651e7`, assinatura
  de debug, nao publicado). Ele foi instalado com `adb install -r` no aparelho
  conectado (Moto G50 5G) e a `ConfigActivity` abriu com `Status: ok`, sem crash
  no buffer depois da instalacao. O "hu-plim" real segue **nao exercitado em
  aparelho**: ele exige escanear o QR de verdade do PDV na tela.
* Este lote nao fez `git commit`, nao fez `git push`, nao criou tag e nao
  publicou release; a arvore fica pronta para teste no aparelho.

## Estado da bancada em 2026-12-09 (historico, superado pelo bloco acima)

* A bateria completa rodou com `--rerun-tasks` na arvore deste lote (`lintDebug`,
  `testDebugUnitTest`, `conferirDadosDeCobertura`, `jacocoDebugUnitTestReport` e
  `jacocoDebugUnitTestCoverageVerification`) e terminou sem falha: **503 testes,
  nenhuma falha, nenhum erro e nenhum ignorado**, em 52 classes de teste, em
  2m 3s de build.
* O relatorio JaCoCo unitario registrou **3601 de 4106 linhas (87,7009%)** na
  bateria que correu sobre a arvore final deste lote. A verificacao de cobertura
  **passou**: o alvo e **mais de 80%** e a folga medida e de 316 linhas sobre o
  minimo de 3285. A corrida imediatamente anterior, com o mesmo codigo, marcou
  **3605 de 4106 (87,7983%)**: quatro linhas de oscilacao entre duas execucoes da
  mesma arvore, e o piso folgado nas duas. O `lintDebug` reportou **0 erros e 54
  avisos**. Nenhum APK foi empacotado nesta bateria.
* Esta matriz registra 96 cenarios: **48 implementados, 30 parciais e 18
  pendentes**.
* Os doze testes novos deste lote fecham RN-07b, RN-08, RN-09a e RN-09b em
  [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java),
  que sobe o servico pareado e fala com ele por soquete de verdade em 127.0.0.1,
  sem aparelho e sem rede externa; e acrescentam a variacao da ponte de e-mail
  desligada a [ReligaAoReiniciarTest](src/test/java/br/com/caracore/pdv/sms/ReligaAoReiniciarTest.java).
  RN-05a e RN-19b ja tinham teste especifico e esta matriz os marcava como
  pendentes: a correcao ai e de registro, nao de codigo. RN-38 segue **parcial**
  porque a variacao de timeout nao se exercita na JVM sem sair do loopback, e o
  oraculo do timeout e o mesmo da recusada.
* A bancada de maquina nao cobre Keystore de verdade, radio, biometria, instalador
  nem servico real; o que antes dependia de Robolectric segue pendente.
* **Regravado na mesma data:** uma versao anterior deste mesmo bloco registrava
  **261 testes em 26 classes**, **2023 de 4106 linhas (49,269362%)** com a
  verificacao de cobertura **falhando**, matriz em **41 implementados, 29
  parciais e 26 pendentes**, e um `assembleDebug` que gerou o APK de teste
  `build\outputs\apk\debug\pdv-sms-enviar-2.0.apk` (2.555.988 B, nao assinado).
  Esses valores foram medidos em arvore anterior a deste lote e ficam aqui como
  registro do que se leu entao; o estado medido agora e o dos tres primeiros
  itens. A linha desta matriz que fala de 90 cenarios esta dentro do bloco
  de 2026-12-01 ja rotulado como historico e nao foi alterada
  (revisao de 12/12/2026: a ancora 'linha 50' envelheceu com as insercoes
  acima; a contagem viva 48/30/18 esta no item vivo desta secao).

## Estado da bancada em 2026-12-01 (historico, superado pelo bloco acima)

* A suite `testDebugUnitTest`, executada em copia isolada sem configuracao de
  assinatura, terminou com **241 testes, nenhuma falha e nenhum ignorado**.
* O relatorio JaCoCo unitario registrou **1884 de 3913 linhas (48,147202%)**.
  A verificacao de cobertura falhou corretamente: o alvo e **mais de 80%**.
  As classes Java de producao debug compoem o denominador; testes
  instrumentados nao fazem parte desta medicao.
* Esta matriz registra 90 cenarios: 35 implementados, 29 parciais e 26
  pendentes, no escopo dos oraculos e variacoes declarados. Esses numeros
  nao sao uma medicao de cobertura de linhas ou uma garantia de integracao.
* Proximos passos: completar as variacoes parciais e os cenarios pendentes,
  sobretudo servicos e telas Android; acrescentar testes em aparelho para
  permissoes, radio, biometria, Keystore e instalador; executar novamente a
  suite completa e o gate JaCoCo sem excluir classes para atingir a meta.
* Para reproduzir, consultar [BUILD.md](BUILD.md). Como a configuracao Gradle
  pode ler dados locais de assinatura, a validacao acima usou uma copia isolada
  dos arquivos versionados e dos testes, sem configuracao ou chaves de
  assinatura. Nenhum APK foi gerado nessa validacao.

## Ativacao, pareamento e diagnostico

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-01a | Preferencia de envio ausente, ativada ou pausada | Valor de ativacao lido apos salvar | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `ativacaoComecaLigadaEPodeSerPausada` |
| RN-02a | Permissao SMS concedida ou negada ao abrir configuracao | Solicitacao de permissao SMS somente quando necessaria | Pendente |
| RN-02b | Resultado da permissao SMS e permissao de notificacao | Fluxo de solicitacao de notificacao apos SMS | Pendente |
| RN-03a | Aparelho com ou sem recurso de telefonia | Instalabilidade conforme requisito do manifesto | Pendente |
| RN-03b | Aparelho com ou sem camera | Instalabilidade conforme camera opcional no manifesto | Pendente |
| RN-04 | Ajuste de economia de bateria solicitado | Acao Android de ajuste apresentada | Pendente |
| RN-05a | Boot com gateway pareado e ativo ou sem uma dessas condicoes | Inicializacao do servico gateway | Implementado: [ReligaAoReiniciarTest](src/test/java/br/com/caracore/pdv/sms/ReligaAoReiniciarTest.java) `celularSemPareamentoNaoAcendeOuvidorDaLoja`, `comPareamentoERadioLigadoReligaOAguiaDaLoja`, `radioDesligadoNaoReligaOOuvidorMesmoComPareamento` |
| RN-05b | Boot com ponte de e-mail ativa ou inativa | Inicializacao do servico da ponte | Implementado: [ReligaAoReiniciarTest](src/test/java/br/com/caracore/pdv/sms/ReligaAoReiniciarTest.java) `comAPonteDeEmailLigadaReligaATambem`, `comOsDoisLigadosReligaOsDois`, `ponteDeEmailDesligadaNaoReligaMesmoComPareamento` |
| RN-06 | Chaves pareadas uma por fala, uma so para a loja inteira, ou ausentes | Abertura do quadro pela chave que o assinou, nunca pela fala declarada | Implementado: [PareamentoPorOrigemTest](src/test/java/br/com/caracore/pdv/sms/PareamentoPorOrigemTest.java) `cadaProdutoAbreComaSuaChave`, `cadaChavePropiaCobreSoASuaFala`, `aChaveUnicaDaLojaCobreTodasAsFalas`, `chaveDeQuemNaoEstaPareadoNaoAbreNada` |
| RN-07a | Chave especifica ausente ou presente com a chave da loja configurada | Chave escolhida para a origem | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `pareamentoPorOrigemSobrescreveChaveDaLojaESoLimpaARepeticaoDaPropriaOrigem` |
| RN-07b | Comando com fala declarada, com fala vazia ou sem fala nenhuma | A fala e rotulo da fila: nao trava o atendimento e nao cobra a conta errada | Implementado: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `aFalaDeclaradaNoComandoERotuloNaoTrava`, `pedidoSemFalaDeclaradaPagaAContaDaFalaQueAbreACifra`; a mesma casa de chaves em [PareamentoPorOrigemTest](src/test/java/br/com/caracore/pdv/sms/PareamentoPorOrigemTest.java) `aChaveUnicaDaLojaCobreTodasAsFalas` |
| RN-08 | Descoberta UDP com mensagem reconhecida ou alheia | Resposta de descoberta somente para mensagem reconhecida | Implementado: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `descobertaReconhecidaRecebeQuemEAPortaDaLoja`, `descobertaAlheiaNaoRecebeResposta` |
| RN-09a | Quadro TCP com tamanho zero, negativo, ate 65536 ou maior | Aceitacao ou descarte do quadro pelo gateway | Implementado: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `quadroNoTetoExatoAindaEAtendido`, `quadroUmaNotaAcimaDoTetoEIgnorado`, `tamanhoZeroONegativoNoCabecalhoNaoAbreNada` |
| RN-09b | Recepcao TCP interrompida ou com timeout | Encerramento do atendimento sem despachar comando incompleto | Implementado: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `cabecalhoIncompletoEncerraSemResponder`, `corpoIncompletoEncerraSemResponder`, `ligacaoMudaEEncerradaPeloCelular`; a variante do timeout custa os quinze segundos que o proprio servico espera |
| RN-09c | Envelope de gateway com chave correta, errada ou conteudo alterado | Resultado da autenticacao e abertura da cifra | Parcial: [BridgeCryptoVectorsTest](src/test/java/br/com/caracore/pdv/sms/BridgeCryptoVectorsTest.java) `abreOMesmoPedidoQueOGasparEscreveu`, `chaveDeOutroPareamentoNaoAbreONossoEnvelope`; adulteracao do blob nao exercitada aqui |
| RN-10 | QR de setup com campos obrigatorios validos, ausentes ou porta nao numerica; licenca opcional | Payload interpretado ou `null` | Implementado: [SetupPayloadTest](src/test/java/br/com/caracore/pdv/sms/SetupPayloadTest.java) `aceitaPareamentoComLicencaEFormaEnderecoDoPdv`, `aceitaPareamentoSemLicenca`, `recusaFormatoIncompletoOuDadosObrigatoriosAusentes`; o codigo nao valida faixa de IP nem porta |
| RN-11 | Aplicacao de QR valido ou invalido na tela | Alteracao das preferencias somente para payload aceito | Parcial: [SomNoSucessoDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/SomNoSucessoDoPareamentoTest.java) `pareamentoCanceladoNaoTocaSom`, `qrcodeInvalidoNaoTocaSom`, `sucessoComOGasparTocaOPlimESoltaOPlayer`; a gravacao das preferencias do payload aceito nao e asserida |
| RN-12a | Diagnostico sem URL ou token, ou com ambos | Aceitacao ou recusa dos dados antes da requisicao | Parcial: [ComunicacaoPdvTest](src/test/java/br/com/caracore/pdv/sms/ComunicacaoPdvTest.java) `diagnosticoRecusaDadosAusentesSemChamarPdv`; campos validos sao exercitados em fluxo integrado |
| RN-12b | PDV responde 2xx, erro HTTP ou falha de rede ao diagnostico | Resultado devolvido pelo diagnostico | Parcial: [ComunicacaoPdvTest](src/test/java/br/com/caracore/pdv/sms/ComunicacaoPdvTest.java) `diagnosticoEnviaCamposEPropagaRespostaDoPdv`; falha de rede pendente |
| RN-13a | Texto de licenca em formatos aceitos, vazio ou invalido | Chave extraida ou ausencia de chave | Parcial: [LicenseSmsTest](src/test/java/br/com/caracore/pdv/sms/LicenseSmsTest.java) `chavePuraEhAceita`, `smsInteiroEhAceito`, `formatoErradoEhRecusado` |
| RN-13b | Licenca ausente, formato ou mes invalido, mes vencido, atual ou futuro | Validade mensal informada | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `licencaDoMesAtualOuFuturoEValidaMasVencidaNao`, `licencaAusenteOuComMesInvalidoNaoAtiva` |

## Despacho pelo radio

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-14 | Despacho com app ativo ou inativo | Resultado do portao de ativacao | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `recusaComAppInativo`, `aceitaPedidoValidoEPassaORadioLimpo`; a validade da licenca nao e consultada por esse portao |
| RN-15a | Identificador SMS vazio, nulo ou nao vazio | Aceitacao ou recusa do identificador | Parcial: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `recusaPedidoSemIdentificador`, `aceitaPedidoValidoEPassaORadioLimpo`; nulo pendente |
| RN-15b | Numero apos limpeza com menos de 10, de 10 a 15 ou mais de 15 caracteres | Aceitacao ou recusa do destino | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `recusaNumeroForaDaFaixaOuSemDigito`, `aceitaLimitesDeNumeroETexto` |
| RN-15c | Texto nulo, vazio, so de espacos, ate 480 ou acima de 480 caracteres | Aceitacao ou recusa do texto | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `recusaPedidoIncompleto`, `recusaTextoVazioSemCotarNemAcionarRadio`, `recusaTextoSoDeEspacosSemCotarNemAcionarRadio`, `pedidoBomDepoisDeTextoVazioRecusadoSaiNormal`, `recusaTextoAcimaDoLimite`, `aceitaLimitesDeNumeroETexto`; na ponte de e-mail [DespachoDeEmailTest](src/test/java/br/com/caracore/pdv/sms/DespachoDeEmailTest.java) `textoVazioPeloEmailRecusaSemCotarENemDeixarTrilha`, `textoSoDeEspacosPeloEmailRecusaSemCotarENemDeixarTrilha` |
| RN-16a | ID ja conhecido ou novo | Status de repeticao sem novo envio para ID conhecido | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `reenviarPedidoAceitoNaoConsomeNovaCotaNemAcionaRadio`, `aceitaPedidoValidoEPassaORadioLimpo` |
| RN-16b | Sequencia positiva menor, igual ou maior que a ultima, ou nao positiva | Aceitacao ou recusa pela sequencia | Parcial: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `sequenciaAntigaDeOutroPedidoNaoDisparaSms`, `recusaSequenciaRepisada`, `pedidoSemSequenciaNaoTropecaNaTrava`, `aceitaPedidoValidoEPassaORadioLimpo`; sequencia negativa pendente |
| RN-16c | Historico de IDs com repeticao e acima de 100 registros | IDs retidos e ordem de descarte | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `historicoDeIdsLimitaCemEAtualizaARecenciaDoDuplicado` |
| RN-16d | Pareamento substituido ou mantido | Preservacao ou limpeza da sequencia e dos IDs | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `alterarPareamentoLimpaSequenciaEIdsMasRepetirNaoLimpa` |
| RN-17a | Cota diaria antes e apos o limite de 300, inclusive mudanca de dia | Aceitacao do consumo da cota | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `cotaDiariaAceitaTrezentosPedidosERecusaOProximo`, `cotaDeOutroDiaNaoBloqueiaOPrimeiroPedidoDeHoje` |
| RN-17b | Radio aceita ou falha apos cota liberada | Consumo de uma unidade por tentativa | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `radioQuebradoNaoRegistraOPedido`, `depoisDeFalhaNoRadioMesmoPedidoPodeSerTentadoNovamente` |
| RN-18a | Permissao SMS presente ou negada | Resultado do portao de permissao | Parcial: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `recusaSemPermissaoDeSms`; permissao real Android pendente |
| RN-18b | Radio aceita ou lanca falha | Registro do pedido apenas apos envio aceito | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `aceitaPedidoValidoEPassaORadioLimpo`, `radioQuebradoNaoRegistraOPedido` |
| RN-21 | Pedido que saiu pelo Wi-Fi da loja ou pela caixa de e-mail | Canal de origem gravado na trilha local, sem retorno por canal nenhum | Implementado: [TrilhaDoPedidoTest](src/test/java/br/com/caracore/pdv/sms/TrilhaDoPedidoTest.java) `aTrilhaSobreviveAoReinicioComTodosOsCampos`, `oWiFiTambemTemTrilhaMasSemEnderecoDeVolta`; [DespachoDeEmailTest](src/test/java/br/com/caracore/pdv/sms/DespachoDeEmailTest.java) `aceitoGuardaACaixaDeOrigemNaTrilhaLocal` |

## Ponte de e-mail

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-26a | Preferencia de ponte ausente, ligada ou desligada | Estado de ativacao lido | Implementado: [EmailPreferenciasTest](src/test/java/br/com/caracore/pdv/sms/EmailPreferenciasTest.java) `ponteIniciaDesligadaEAtivacaoPersiste` |
| RN-26b | Hosts, usuario e senha disponiveis ou ausentes | Indicacao de configuracao completa | Parcial: [EmailPreferenciasTest](src/test/java/br/com/caracore/pdv/sms/EmailPreferenciasTest.java) `configuracaoExigeHostsUsuarioESenhaDisponivel`; senha real do Keystore nao exercitada |
| RN-27a | Senha de e-mail ausente, com formato futuro ou nao decifravel | Estado da senha no cofre de e-mail | Pendente: testes de `CarimboDeFormato` isoladamente nao exercitam o cofre |
| RN-27b | Senha valida gravada e lida no mesmo aparelho | Texto recuperado somente por decifragem do cofre | Pendente |
| RN-28 | Consulta IMAP apos ultimo UID, sem marcar ou apagar mensagens | Comandos IMAP emitidos para leitura | Parcial: [EmailClientsTest](src/test/java/br/com/caracore/pdv/sms/EmailClientsTest.java) `leOsRecadosNovosSemTirarNinguemDaCaixaDeNaoLidos`; servidor real e TLS pendentes |
| RN-29a | Assunto com marca e origem conhecida ou texto alheio | Reconhecimento da origem pelo assunto | Parcial: [EmailEnvelopeTest](src/test/java/br/com/caracore/pdv/sms/EmailEnvelopeTest.java) `reconheceOAssuntoDaPonteEaSuaOrigem` |
| RN-29b | Envelope valido, malformado ou cifrado com outra chave | Resultado da abertura do envelope | Parcial: [EmailEnvelopeTest](src/test/java/br/com/caracore/pdv/sms/EmailEnvelopeTest.java) `leOPedidoQueOGasparEscreveuNoComputador`, `recusaCorpoVazioOuQueNaoEBase64`, `recusaEnvelopeQueNAoAbreComEstaChave`, `juntaColunasComEspacoTabulacaoEOutrasLacunas`; adulteracao do blob nao exercitada aqui |
| RN-30 | UID de recado recusado seguido de outra leitura | Proximo UID consultado | Parcial: [EmailBridgeTest](src/test/java/br/com/caracore/pdv/sms/EmailBridgeTest.java) `parearDepoisRecuperaEmailCujoUidJaTinhaAvancado`; persistencia Android real pendente |
| RN-31c | Memoria de mensagens lidas acima do limite | Carimbos retidos | Implementado: [EmailMemoriaTest](src/test/java/br/com/caracore/pdv/sms/EmailMemoriaTest.java) `osCarimbosMaisVelhosSaoOsPrimeirosACairem` |
| RN-32 | Volta da ponte com sucesso ou com falhas consecutivas | Intervalo de espera calculado | Pendente |

## Wi-Fi, backup e atualizacao

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-35 | SSID vazio ou preenchido e senha abaixo de 8, entre 8 e 63, ou acima de 63 caracteres | Aceitacao pela tela de Wi-Fi | Pendente |
| RN-36a | Senha Wi-Fi ausente, em formato futuro ou nao decifravel | Estado da senha no cofre Wi-Fi | Pendente: testes de `CarimboDeFormato` isoladamente nao exercitam o cofre |
| RN-36b | Tentativa de revelar, copiar ou mostrar QR com autenticacao aceita ou cancelada | Execucao da acao somente apos autorizacao | Pendente |
| RN-37a | Conteudo QR Wi-Fi com caracteres normais ou reservados | Payload QR escapado | Implementado: [WifiQrTest](src/test/java/br/com/caracore/pdv/sms/WifiQrTest.java) `payloadSimples`, `escapaCaracteresReservados` |
| RN-37b | Senha revelada e relogio ultrapassa 30 segundos | Senha deixa de ser exibida | Pendente |
| RN-37c | Senha copiada permanece ou e substituida antes de 60 segundos | Limpeza da area de transferencia somente se ainda contem a senha | Pendente |
| RN-38 | Teste TCP ao PDV com conexao bem-sucedida, recusada ou timeout | Estado apresentado na tela | Parcial: [PainelDaRedeTest](src/test/java/br/com/caracore/pdv/sms/PainelDaRedeTest.java) `testarComComputadorNoArRespondeEDevolveOBotao`, `testarComComputadorDesligadoDizQueNadaResponde`, `testarComEnderecoQuebradoMostraOEnderecoCru`; a variante timeout nao se exercita na JVM sem sair do loopback e o oraculo e o mesmo da recusada (`WifiActivity.java:262-266`) |
| RN-39a | Broadcast de backup com token ausente, incorreto ou valido | Aceitacao da atualizacao de backup | Implementado: [BackupUpdateReceiverTest](src/test/java/br/com/caracore/pdv/sms/BackupUpdateReceiverTest.java) `ignoraAvisoSemAcaoOuTokenCorreto`, `tokenValidoAtualizaBackupEStatusPadrao` |
| RN-39b | Backup aceito com status ausente, vazio ou informado | Status persistido, `OK` se ausente ou vazio | Parcial: [BackupUpdateReceiverTest](src/test/java/br/com/caracore/pdv/sms/BackupUpdateReceiverTest.java) `tokenValidoAtualizaBackupEStatusPadrao`, `tokenValidoPreservaStatusDeErro`; status vazio pendente |
| RN-40 | Canal desligado ou ligado ao consultar | Abertura de conexao somente com canal ligado | Parcial: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `desligadoNaoAbreNenhumaConexao`; estado inicial persistido nao exercitado diretamente |
| RN-41 | Consulta automatica antes ou no limite de 30 minutos e consulta manual forcada dentro do intervalo | Decisao de consultar | Implementado: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `duasVoltasSeguidasSaoUmaSoConexao`, `oBotaoForcaUmaVoltaEOPisoValeParaAproxima` |
| RN-42a | Manifesto com assinatura valida, alterada ou de outra chave | Aceitacao da assinatura | Implementado: [ManifestoDoCanalTest](src/test/java/br/com/caracore/pdv/sms/ManifestoDoCanalTest.java) `oManifestoPublicadoConfereComAChavePinada`, `umaLetraTrocadaNoManifestoPublicadoDerrubaAAssinatura`, `assinaturaDeOutroParNaoValeNada` |
| RN-42b | Manifesto valido com ou sem pacote Android | Estado da consulta quanto a disponibilidade do pacote | Parcial: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `manifestoPublicadoSemPacoteDoCelularNaoEErro`, `pacoteMaisNovoVemComEnderecoDaLojaEHash`; canal real pendente |
| RN-43a | Pacote com codigo de versao igual, inferior ou superior ao instalado | Indicacao de novidade | Parcial: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `quemJaEstaNaVersaoDoCanalNaoRecebeAviso`, `pacoteMaisNovoVemComEnderecoDaLojaEHash`; codigo inferior pendente |
| RN-43b | Versao instalada abaixo, no piso ou acima dele, com pacote novo | Indicacao de atualizacao exigida | Parcial: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `versaoAbaixoDoPisoExigeAtualizacao`, `quemEstaNoPisoRecebeOAvisoComum`; acima do piso pendente |
| RN-43c | Versao ignorada pelo usuario com anuncio obrigatorio ou opcional | Indicacao de aviso para a versao ignorada | Implementado: [ClienteDeCanalTest](src/test/java/br/com/caracore/pdv/sms/ClienteDeCanalTest.java) `aPessoaPodePedirParaNaoLembrarDestaVersao`, `anuncioObrigatorioNaoOuveOPedidoParaCalar` |
| RN-44a | URL de origem permitida ou externa para manifesto e pacote | Decisao do portao de host | Parcial: [PortaoDeHostTest](src/test/java/br/com/caracore/pdv/sms/PortaoDeHostTest.java) `oManifestoSoVemDosEnderecosDaCasa`, `oPacotePodeVirDaLojaDaCasaOuDosHostsDoGithub`, `servidorAlheioOuHttpDeForaERrecusado` |
| RN-44b | Redirecionamento permitido, externo, invalido ou acima do teto | Aceitacao do proximo destino | Implementado: [TransporteDoCanalTest](src/test/java/br/com/caracore/pdv/sms/TransporteDoCanalTest.java) `desvioDentroDaCasaESegueAteOFim`, `desvioParaHostDeForaERecusado`, `desvioSemDestinoOuComEsquemaEstranhaORrecusado`, `excessoDeDesviosParaSemChamarDeNovo` |
| RN-44c | Nome de APK permitido ou invalido | Aceitacao do nome para download | Implementado: [DescarregaApkTest](src/test/java/br/com/caracore/pdv/sms/DescarregaApkTest.java) `baixaEGuardaComONomeQueObuildProduz`, `nomeQueObuildNAoProduzErecusadoSemAbrirAConexao` |
| RN-44d | Tamanho do APK igual ou diferente do anunciado, ou acima do teto | Aceitacao do tamanho baixado | Parcial: [DescarregaApkTest](src/test/java/br/com/caracore/pdv/sms/DescarregaApkTest.java) `tamanhoQueNAoBateComAnuncioErecusado`, `pacoteAcimaDoTetoDoCelularErecusado`, `baixaEGuardaComONomeQueObuildProduz`; limite exato pendente |
| RN-44e | Hash do APK baixado ou local igual ou diferente do anunciado | Aceitacao da integridade do arquivo | Implementado: [DescarregaApkTest](src/test/java/br/com/caracore/pdv/sms/DescarregaApkTest.java) `shaDiferenteDoAnunciadoApagaOTrechoEBloqueiaAInstalacao`, `confereArquivoQueJaEstaNoCelular`; a conferencia final do antigo item 45 pertence a esta mesma RN |
| RN-45 | Instalacao com permissao Android concedida ou negada | Abertura do instalador ou solicitacao de permissao | Pendente |

## Repouso cifrado e isolamento por origem (medido em 2026-12-09)

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-46 | Segredo de pareamento ou token de backup ausente, gravado em claro por versao anterior, ou ja no cofre | Persistencia so cifrada e no arquivo proprio, com migracao na primeira leitura | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `segredosNaoFicamEmClaroNasPreferencias`, `segredoEmClaroDeVersaoAnteriorMigraParaOCofre`; a chave do Keystore do aparelho nao e exercitada em maquina |
| RN-47 | Chave do aparelho trocada, blob danificado, formato mais novo ou nada gravado | Estado nomeado, sem regravar segredo no lugar | Implementado: [CarimboDeFormatoTest](src/test/java/br/com/caracore/pdv/sms/CarimboDeFormatoTest.java) `chaveTrocadaDoAparelhoDizChaveTrocada`, `blobDanificadoComChaveBoaDizDano`, `formatoMaisNovoNuncaEAbertoPorEstaVersao`, `nadaGuardadoDizNenhum`; [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `chaveTrocadaNaoDevolveSegredoEMasNaoGravaOutroNoLugar` |
| RN-48 | Numero de telefone gravado agora, legado em claro, ou com a chave trocada, na trilha | Ausencia de numero em claro na guarda e no log | Implementado: [TrilhaDoPedidoTest](src/test/java/br/com/caracore/pdv/sms/TrilhaDoPedidoTest.java) `oNumeroNaoDormeEmClaroNaBarra`, `linhaDeAntesComNumeroEmClaroAindaAbre`, `chaveTrocadaDevolveATilhaSemONumero` |
| RN-49 | Cota do dia gasta por uma origem, pela outra, ou por origem que ainda nao contou nada | Consumo independente por origem, com heranca da conta da loja na primeira vez | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `cotaDoDiaUmaOrigemNaoEsgotaAOutra`, `origemQueAindaNaoContouHerdaAContaDaLojaInteira` |
| RN-50 | Re-pareamento de uma origem com a outra ja registrada | Sequencia e ids ja vistos da outra origem preservados | Implementado: [SmsPreferencesTest](src/test/java/br/com/caracore/pdv/sms/SmsPreferencesTest.java) `pareamentoPorOrigemSobrescreveChaveDaLojaESoLimpaARepeticaoDaPropriaOrigem`, `pedidoVistoPorUmaOrigemNaoEContadoComoNovoParaAOutra` |
| RN-51 | Texto de 480 caracteres em letras, com emoji, ou um a mais que a barra | Aceitacao contada por caractere, nao por unidade UTF-16 | Implementado: [SmsDispatchTest](src/test/java/br/com/caracore/pdv/sms/SmsDispatchTest.java) `barraDeTextoContaCaracteresNaoUnidadesUtf16` |

## Entrega remota dos ajustes (criada no corte 2.0 de 2026-12-13)

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-52 | Comando `configurar_email` pelo soquete da loja com caixa completa, sem senha ou sem pareamento | Ajustes gravados, e a ponte so liga quando a config esta completa | Parcial: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `aCaixaDeEmailChegaDoComputadorEFicaGuardada` (sem senha selada nada liga, e nenhum conteudo do comando aparece no log); a senha real do Keystore do aparelho e o ramo completo nao se exercitam em maquina |
| RN-53 | Servico de escuta iniciado sem nenhum pareamento no cofre | A porta de comando nem abre, e nada se guarda | Implementado: [OuvidorDaLojaTest](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java) `semPareamentoOOuvidorNemAbreAPortaDeComando` |
| RN-54 | Recado da caixa que espera pareamento, que o radio recusa ou que abre um pedido valido | Nenhuma palavra sai pela saida SMTP: o celular e receptor | Implementado: [EmailBridgeTest](src/test/java/br/com/caracore/pdv/sms/EmailBridgeTest.java) `leOPedidoDaCaixaSemEscreverNaSaida`, `origemSemPareamentoNaoChegaAoRadio`, `despachoQueRecusaNaoContaMasNaoFazReler` |

## Trava de leitura enquanto o celular esta ligado ao Gaspar (criada em 2026-12-14)

| RN | Cenario canonico: condicoes e variacoes | Oraculo exclusivo | Estado e teste especifico |
|---|---|---|---|
| RN-55 | Celular com a chave da loja no cofre, com chave propria de uma fala, com chave em branco, ou sem chave nenhuma | O que conta como ligacao: a trava so vale com chave que o pareamento monta | Implementado: [TravaDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TravaDoPareamentoTest.java) `aChaveDaLojaLigaOProdutoInteiroDeUmaVez`, `umaChavePropriaDeUmaFalaTambemLigaOCelular`, `chaveEmBrancoNaoContaComoLigacao`, `semChaveNinguemEstaLigadoENadaTrava`; a chave do Keystore do aparelho nao se exercita em maquina |
| RN-56 | Controle travado ou destravado: campo de texto, botao, ou vista que falta na fila | Travado nao aceita dedo, foco nem cursor; destravado volta a aceitar; o que falta na fila nao derruba a trava | Implementado: [TravaDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TravaDoPareamentoTest.java) `campoTravadoNaoAceitaDedoNemCursor`, `campoDestravadoVoltaAAceberDedoENemCursor`, `botaoDeGravarTravaEVoltaALiberar`, `vistaQueFaltaNaFilaNaoDerrubaATrava` |
| RN-57 | Dono tenta mudar a configuracao com a trava posta: guardar chave de licenca, ligar o canal, guardar a caixa da ponte, guardar rede nova | Nada se grava (a trava vale na escrita, nao so no dedo) e a tela diz por que; o interruptor volta ao que estava guardado | Implementado: [TelasTravadasPeloPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TelasTravadasPeloPareamentoTest.java) `ligadoAoGasparGuardarChaveDeLicencaNaoGraveNada`, `ligadoAoGasparInterruptorDoCanalVoltaAoQueEstavaGuardado`, `emailLigadoAoGasparGuardarDadosDaCaixaNaoGraveNada`, `emailLigadoAoGasparInterruptorDaPonteVoltaAoQueEstava`, `redeLigadaAoGasparGuardarRedeNovaNaoGraveNada` |
| RN-58 | As tres telas lidas com o celular pareado e despareado | Pareada: canal, chave de licenca, campos da caixa e rede sem dedo, com o aviso da ligacao a mostra; despareada: tudo editavel e o aviso some | Implementado: [TelasTravadasPeloPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TelasTravadasPeloPareamentoTest.java) `painelLigadoAoGasparTravaOCanalEAChaveDeLicenca`, `painelDesligadoDoGasparDeixaTudoEditavel`, `telaDeEmailLigadaAoGasparTravaACaixaInteira`, `telaDeEmailDesligadaDoGasparDeixaACaixaEditavel`, `telaDeRedeLigadaAoGasparTravaRedeESenha`, `telaDeRedeDesligadaDoGasparDeixaRedeEditavel` |
| RN-59 | O que fica fora da trava com ela posta: pausa do envio, QR de ligar de novo, paineis de rede e de e-mail, mostrar, copiar e testar | Tudo isso segue livre: a trava nao pode virar jaula nem prender o dono dentro dela | Implementado: [TelasTravadasPeloPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TelasTravadasPeloPareamentoTest.java) `pausaDoEnvioFicaLivreMesmoComATravaPosta`, `lerOQrDeLigarDeNovoFicaLivreMesmoComATravaPosta`, `redeLigadaAoGasparMostrarCopiarETestarSeguemLivres` |
| RN-60 | Desconectar do Gaspar pelo botao que existe no proprio lugar | Sai a chave da loja e a de cada fala, a contagem recomeca do zero, a edicao volta sem fechar a tela, e licenca, endereco, e-mail e cota ficam | Implementado: [TravaDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TravaDoPareamentoTest.java) `desconectarTiraAChaveDaLojaEDeCadaFala`, `desconectarNaoApagaNadaDaCasa`, `desconectarZeraAContagemDeQuemSaiu`; [TelasTravadasPeloPareamentoTest](src/test/java/br/com/caracore/pdv/sms/TelasTravadasPeloPareamentoTest.java) `desconectarDevolveAEdicaoNoProprioLugar`, `desconectarTrazAEdicaoDeVoltaParaAsOutrasTelas` |

## Evidencia complementar de fluxos

Estes testes percorrem varias regras ou componentes; nao mudam o estado das
RNs acima nem substituem casos especificos:

* [EmailBridgeTest](src/test/java/br/com/caracore/pdv/sms/EmailBridgeTest.java)
  `oReinicioDoServicoNaoReleONemEntregaDeNovo`: a ponte sobre a memoria real e a guarda do
  aparelho, com a caixa postal simulada.
* [ComunicacaoPdvTest](src/test/java/br/com/caracore/pdv/sms/ComunicacaoPdvTest.java)
  `chavePublicaETransmitidaCifradaSomenteQuandoHaPareamento`: oferta da chave de ponta a
  ponta contra um servidor local, com reenvio recusado em 403.
* [SomNoSucessoDoPareamentoTest](src/test/java/br/com/caracore/pdv/sms/SomNoSucessoDoPareamentoTest.java)
  `sucessoComOGasparTocaOPlimESoltaOPlayer`: a tela de setup responde a um 2xx e a
  um 500 de servidor de loopback, e o "hu-plim" so soa no ramo de sucesso.

Nao foi identificada uma suite instrumentada em `android/src/androidTest` nesta
arvore. Validacao em aparelho, radio, biometria, Keystore, permissoes,
instalador e interoperabilidade com servicos reais permanece complementar e
pendente; nao ha afirmacao de execucao ponta a ponta neste documento.
