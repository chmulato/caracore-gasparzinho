# Roteiro de campo — Gasparzinho 2 acoplado ao Gaspar

Roteiro prático para validar em aparelho físico e caixa de e-mail real o que o
aplicativo já faz. Cada bloco tem três partes: **o que fazer**, **o que já está
provado** (código e testes de máquina) e **o registrar** (o que anotar aqui ou no
caderno interno de status — custódia da casa, fora deste repositório — para o
bloco contar como fechado).

Este roteiro é o portão do que vem depois dele: etiqueta `android-v2.0`,
empacotamento assinado e publicação são decisões e tarefas de outro papel, e
nenhuma delas se antecipa aqui.

## Onde este registro foi escrito

| Dado | Medido |
|---|---|
| Aplicativo | 2.0 (código 9), minSdk 24, targetSdk/compileSdk 35 — `build.gradle:35-42` |
| Tronco deste repositório | `master` |
| Bancada local (JVM, sem aparelho) | **441 testes em 49 classes, 0 falhas, 0 erros, 0 pulos**; lint 0 erros / 42 avisos; cobertura de linhas 2.995 de 3.459 = **86,59%** (regra da casa >80%), métodos 547 de 584 = 93,66%, classes 88 de 92 = 95,65% — re-medido no corte de 2026-12-13 |
| Esteira | `App Android` dispara em `main` e `master` desde o lote do gatilho; desde 09/12/2026 a guarda de pacotes aceita o arquivo de versões declarado e reprova o resto (ver §6) |
| Gaspar no computador | tronco `2615099`. O celular receptor não chama rota de volta nenhuma: a única resposta dele é o ack cifrado do próprio quadro |

## 1. Conexão e despacho na rede local

**O que fazer**

1. Ligue o celular na mesma rede Wi-Fi do computador e abra o app.
2. No computador, pareie por QR (payload `CARACORE-SETUP|ip|porta|chave|token|licença`
   — `SetupPayload.java:7`, `:32`). Não existe mais campo para digitar a chave: o QR é
   a porta de entrada.
3. Confirme na tela inicial a linha "Este celular atende: PDV" (`strings.xml:122`;
   sem pareamento ela diz "Nenhum computador está ligado a este celular ainda",
   `:121`).
4. Mande um SMS de teste pelo programa de vendas, com texto de até 480 caracteres.
5. Mande um pedido com emoji (ex.: 240 emojis + 240 letras) e um com 481 caracteres.
6. Mande de propósito o mesmo `id` duas vezes e confira que o celular não dispara
   de novo.
7. Deixe o computador entregar a caixa de e-mail (comando `configurar_email`) e abra
   a tela **Pedidos por e-mail**: ela tem de mostrar a caixa recebida sem que você
   digite nada.

**O que já está provado**

- Descoberta UDP na porta **49999** com `CARACORE-PDV-DISCOVER`, respondendo
  `CARACORE-APK|ip|49998` — `GatewayListenerService.java:41-44` e `:115-121`.
- Comando JSON cifrado na porta TCP **49998**, com duas ações só: `send_sms` e
  `configurar_email`. Qualquer outra é recusada como `acao desconhecida`, e o pedido
  continua cifrado no quadro de 4 bytes — `GatewayListenerService.java:235-241`.
- O celular é receptor: a única resposta é o ack cifrado do próprio quadro. Saíram do
  app o `confirmar_operacao`, a volta de decisão por `POST /api/mobile/confirmacao` e
  o comprovante do rádio por `POST /api/mobile/receipt`. Continuam existindo
  `POST /api/mobile/key` (`E2EKeySender.java:38`) e o diagnóstico
  `POST /api/mobile/diagnostic` (`SetupDiagnosticHelper.java:53`).
- A barra de texto conta **pontos de código**, não unidades UTF-16:
  `SmsDispatch.java:111` com `TEXTO_MAXIMO = 480` (`:15`). Casos:
  `barraDeTextoContaCaracteresNaoUnidadesUtf16`, e a repetição entre canais em
  `oMesmoPedidoQueChegaPorWifiEDepoisPorEmailDisparaUmaVez` e
  `pedidosSimultaneosPelosDoisCanaisNaoDisparamDuasVezes`.
- Sem pareamento o ouvidor nem abre a porta de comando —
  `semPareamentoOOuvidorNemAbreAPortaDeComando`.
- O aviso em primeiro plano diz que o celular está escutando o computador
  (`servicoAvisaNaBandejaQueEstaEscutandoOComputador`) e o serviço se recusa a
  escutar sem pareamento (`servicoSemPareamentoDesligaSemFicarEscutando`).
- Os pedidos de permissão de SMS e de notificação aparecem **um depois do outro**
  (`semChaveSemSmsSemBateriaONavisoVaiNaOrdemCerta`).

**O registrar**

- [ ] Nome do computador / IP visto na descoberta e porta respondida.
- [ ] Hora do pedido e o status que veio no ack cifrado (`aceito`, `repetido` ou o
      motivo da recusa).
- [ ] Resultado dos três textos (normal, emoji, 481 caracteres).
- [ ] Se a caixa de e-mail apareceu na tela depois do comando do computador, sem
      nenhuma digitação — e sem número nem senha no registro.
- [ ] Que nenhuma tela abriu sozinha: o celular só avisa na bandeja.

## 2. Fallback e retorno por e-mail (fora do Wi-Fi da loja)

**O que fazer**

1. O caminho novo é o computador entregar a caixa: leia o QR e mande o comando
   `configurar_email`. A tela **Pedidos por e-mail** tem de mostrar a caixa ligada.
2. Se precisar digitar, informe servidor de entrada (IMAP, porta 993), servidor de
   saída (SMTP, 465 ou 587 com STARTTLS), a caixa da loja e a **senha de aplicativo**
   digitada ali mesmo — nunca em arquivo, log ou conversa.
3. Toque em **Testar agora** (`email_testar`, `strings.xml:193`) antes de ligar a
   ponte. Do lado do computador o botão equivalente se chama **Testar acesso**.
4. Ligue a ponte, desligue o Wi-Fi do celular (deixe no 4G) e mande um pedido pelo
   computador.
5. Desligue o celular e religue; confirme que a volta entra sem perda de estado.
6. Force dois erros seguidos (senha errada ou caixa indisponível) e confira a
   espera dobrada; depois desligue a ponte e confirme que o serviço sai da lista.

**O que já está provado**

- Portas e modo: caixa **993**, saída **465** (ou **587** com STARTTLS) —
  `EmailBridge.java:32`, `:34-35`.
- Ciclo de leitura: espera base **30 s**, dobra até **300 s** —
  `EmailPonteServico.java:33`, `:35`, `:85`.
- O recado é reconhecido pelo assunto `GASPAR <origem> <referencia>` —
  `EmailEnvelope.java:21`, `:86` — e a origem do assunto tem de bater com a do
  envelope: sem isto um pedido do Hub entraria pela fila do PDV
  (`EmailBridge.java:224-226`, caso `envelopeComOrigemTrocadaNaoPassa`).
- O receptor **não escreve na saída SMTP**: ele lê a caixa, manda pelo chip e anota o
  pedido na trilha local — `leOPedidoDaCaixaSemEscreverNaSaida`,
  `despachoQueRecusaNaoContaMasNaoFazReler`, `appPausadoConsomeOPedidoDeEmailSemMexerNaTrilha`.
- A guarda da caixa é o cursor de UID mais os carimbos de recado já aberto, com teto
  de **400** (`EmailBridge.java:27`) e os mais velhos caindo primeiro
  (`EmailMemoria.java:25`, `:118`): `soOUidMaisAltoFicaMarcado`,
  `osCarimbosMaisVelhosSaoOsPrimeirosACairem`, `carimboRepetidoNaoDobraAGuarda`.
- Sem pareamento o recado da caixa não chega ao rádio, e a chave única da loja atende
  qualquer fala — `origemSemPareamentoNaoChegaAoRadio`, `aChaveUnicaDaLojaAtendeQualquerFala`.
- A senha do aplicativo mora no Android Keystore e sobrevive à reinstalação do APK.

**O registrar**

- [ ] Provedor e porta usados, sem copiar senha nem número para o registro.
- [ ] Tempo entre o pedido no computador e a leitura na caixa (uma e duas voltas).
- [ ] O que o celular mostrou quando a caixa recusou (texto da tela).
- [ ] Se a ponte voltou sozinha depois do reinício (`ReligaAoReiniciarTest` cobre o
      restart do serviço, o aparelho é campo).
- [ ] Se o mesmo pedido que já saiu pelo Wi-Fi foi reconhecido como repetido pela
      caixa, em vez de sair duas vezes.

## 3. Duas falas no mesmo aparelho (cota e repetição por origem)

**O que fazer**

1. Pareie o celular por QR. A chave que o QR grava é a da loja e atende qualquer
   fala — hoje **não há botão para parear PDV e Hub separadamente** na tela.
2. Mande três pedidos de uma fala e três de outra, alternados, pelo computador.
3. Repita de propósito um `jobId` já aceito e confira que ele não vira segundo envio.
4. Confirme na tela que a linha de pareamento mostra as falas atendidas sem nunca
   mostrar a chave.

**O que já está provado**

- Uma chave por fala (`gateway_shared_secret_pdv` / `_hub`) convive com a chave única
  da loja (`gateway_shared_secret`), que é o que o QR grava — `SmsPreferences.java:35-37`,
  `:192`, `:210`. O setter por fala (`setGatewaySecretFor`) **não tem chamada de
  produto**: só os testes e a banca escrevem por fala. Lacuna declarada, não bug —
  re-parear por QR troca a chave da loja inteira.
- A abertura é pela chave que decifra o quadro; a fala declarada no comando é rótulo
  da fila, nunca trava — `GatewayListenerService.java:194-196`, casos
  `aFalaDeclaradaNoComandoERotuloNaoTrava` e
  `pedidoSemFalaDeclaradaPagaAContaDaFalaQueAbreACifra`.
- Cota do dia, sequência e lista de pedidos já vistos contam **por fala** —
  `SmsPreferences.java:324-330`, `:338`, `:353`; o teto continua **300**
  (`SmsPreferences.java:51`).
- Re-parear uma fala limpa só a conta daquela fala; a das outras fica —
  `SmsPreferences.java:401`.
- Fala que ainda não contou nada herda a conta da loja inteira, para a separação não
  devolver cota já gasta — `SmsPreferences.java:328`.
- Casos: `cotaDoDiaUmaOrigemNaoEsgotaAOutra`,
  `origemQueAindaNaoContouHerdaAContaDaLojaInteira`,
  `pedidoVistoPorUmaOrigemNaoEContadoComoNovoParaAOutra`,
  `pareamentoPorOrigemSobrescreveChaveDaLojaESoLimpaARepeticaoDaPropriaOrigem`,
  `cadaProdutoAbreComaSuaChave`, `cadaChavePropiaCobreSoASuaFala`.

**O registrar**

- [ ] Os seis pedidos alternados: nenhum recusado como repetido, nenhum enviado em
      duplicidade.
- [ ] O que a tela mostrou depois de re-parear (a linha de pareamento troca, a chave
      nunca aparece).
- [ ] Limitação aceita de propósito: com duas falas separadas, o teto deixa de ser do
      celular e vira **300 por fala** — no pior caso 600 no dia.

## 4. Falhas do aparelho, da operadora e privacidade nos logs

**O que fazer**

1. Nega a permissão de SMS e manda um pedido: a recusa tem de ser nomeada.
2. Com o **App ativo** desligado, manda um pedido.
3. Tira o chip / usa linha sem crédito / procura sinal fraco e refaz o envio.
4. Deixa o app em segundo plano por 10 minutos e manda dois pedidos.
5. Depois de tudo isso, recolhe o log do aparelho (TAG `PdvSms`) e procura número
   de telefone e texto de mensagem.

**O que já está provado**

- As recusas têm nome: `pedido sem identificador`, `app inativo`,
  `pedido incompleto`, `numero invalido`, `mensagem acima de 480 caracteres`,
  `pedido repetido`, `permissao de SMS negada`, `limite diario do celular atingido`,
  `falha ao processar o pedido` — `SmsDispatch.java:22-30`, usadas em `:92-124`.
- O rádio que falha **não** registra o pedido, e o mesmo pedido pode ser tentado de
  novo: `radioQuebradoNaoRegistraOPedido`,
  `depoisDeFalhaNoRadioMesmoPedidoPodeSerTentadoNovamente`,
  `mensagemCurtaSaiPorInteiroSemArmarAvisoDeVolta` e
  `mensagemLongaSaiPeloCanalDePartesSemArmarAvisoDeVolta` (a parte corta como o
  Android corta, sem PendingIntent de volta).
- O que é segredo fica cifrado: o número de telefone na trilha
  (`TelefoneGuardado.java:13`, `:26`, `:46`) e as chaves e tokens no cofre, em
  blob + carimbo + sonda (`CofreDeSegredos.java:45`). A senha do aplicativo nunca
  passa por ali: mora no Android Keystore (`EmailKeystore.guardarSenhaDeApp`, chamada
  em `GatewayListenerService.java:305`).
- O que é configuração fica em claro por decisão: os ajustes da caixa — servidor,
  porta, usuário, caixa e remetente (`EmailPreferencias.java:74-83`) — e a chave de
  licença (`SmsPreferences.java:22`). Nenhum dos dois serve de credencial para abrir
  o quadro cifrado nem para autorizar um envio.
- Vazamento em log é falsificado por teste, com o registro inteiro verificado:
  `oNumeroNaoDormeEmClaroNaBarra`, `chaveTrocadaDevolveATilhaSemONumero`,
  `segredosNaoFicamEmClaroNasPreferencias` e
  `chaveTrocadaNaoDevolveSegredoEMasNaoGravaOutroNoLugar` — nenhum deles aceita
  que o número apareça no log nem que um segredo novo seja gravado no lugar do que
  não abriu.
- A caixa de e-mail é a mesma regra: o log da casa nunca vê o conteúdo do comando
  recebido (`aCaixaDeEmailChegaDoComputadorEFicaGuardada`).

**O registrar**

- [ ] O texto exato que a tela ou o aviso mostrou em cada falha (sem número).
- [ ] Busca no log coletado: quantas ocorrências de número de telefone (deve ser 0)
      e de texto de mensagem (deve ser 0).
- [ ] Se o segundo pedido em segundo plano chegou ao celular e saiu pelo chip.

## 5. Prova de máquina × prova de campo

| Assunto | Já provado em código/teste de máquina | Depende de campo |
|---|---|---|
| Portas, comandos e endpoints | sim | o computador real responder |
| Cifra dos segredos em repouso | sim (cifra da máquina no lugar do Keystore) | o **Keystore do aparelho**: reinstall com outra assinatura, restauração noutro celular |
| Cota e repetição por fala | sim, inclusive o teto de 300 | os 300 envios reais de um dia |
| Rádio (SIM, sinal, crédito) | não (dublê) | **tudo** |
| Biometria, PIN, notificação com tela bloqueada | não | **tudo** |
| QR lido pela câmera | formato validado em teste | leitura por outro aparelho |
| Caixa de e-mail real | não (endereçamento inválido de propósito) | **tudo** |
| Instalador do canal de atualização | teste com manifesto publicado | instalação em aparelho |

## 6. Estado conhecido da esteira neste lote

Em 09/12/2026 a guarda
[Conferir que segredo não foi versionado](../.github/workflows/android.yml) foi
estreitada em vez de removida: continua vermelha para `keystore.properties`,
`*.keystore`, `*.jks` e para qualquer `.apk`/`.aab` fora do arquivo de versões, e
passa a aceitar os 14 pacotes já arquivados em `releases/archive/android-v*/`
desde que o nome do pacote confira com a versão da própria pasta. A regra de
custódia é a de
[arquivo-de-versoes-android.md](./arquivo-de-versoes-android.md), onde não entra
chave, certificado nem keystore. O passo deixa de reprovar o estado de `master`,
o que foi conferido contra a listagem versionada de `git ls-files` deste lote.
O placar que vale para o app continua sendo o da **bancada local** (§"Onde este
registro foi escrito"), e a validação de campo deste documento não pode ser
substituída por run de CI.

## 7. Como fechar um bloco

1. Escreva o resultado medido na lista do bloco, com data e aparelho (modelo e
   versão do Android) — sem número de telefone, sem texto de mensagem, sem chave.
2. Registre o desvio no caderno interno de status (custódia da casa, fora deste
   repositório) em bloco datado e atualize a linha correspondente no caderno
   interno de regras de teste
   (as que dependem de aparelho são RN-02a/02b, RN-03a/03b, RN-04, RN-27a/27b,
   RN-32, RN-35, RN-36a/36b, RN-37b/37c, RN-45 e a parte de Keystore real das
   RN-46, RN-47 e RN-52).
3. O que não puder ser medido fica como **não exercitado**, com o motivo. Nada de
   fechar bloco por leitura de código.
