# Roteiro de campo — Gasparzinho 2 acoplado ao Gaspar

Roteiro prático para validar em aparelho físico e caixa de e-mail real o que o
aplicativo já faz. Cada bloco tem três partes: **o que fazer**, **o que já está
provado** (código e testes de máquina) e **o registrar** (o que anotar aqui ou no
[STATUS_ATUAL.md](../STATUS_ATUAL.md) para o bloco contar como fechado).

Este roteiro é o portão do que vem depois dele: etiqueta `android-v2.0`,
empacotamento assinado e publicação são decisões e tarefas de outro papel, e
nenhuma delas se antecipa aqui.

## Onde este registro foi escrito

| Dado | Medido |
|---|---|
| Aplicativo | 2.0 (código 9), minSdk 24, targetSdk/compileSdk 35 — `build.gradle:24-31` |
| Tronco deste repositório | `master` |
| Bancada local (JVM, sem aparelho) | **261 testes, 26 classes, 0 falhas, 0 erros, 0 ignorados**; cobertura de linhas 2023 de 4106 = 49,27% |
| Esteira | `App Android` dispara em `main` e `master` desde o lote do gatilho; desde 09/12/2026 a guarda de pacotes aceita o arquivo de versões declarado e reprova o resto (ver §6) |
| Gaspar no computador | tronco `2615099`, que já recebe `POST /api/mobile/confirmacao` (`gaspar/sms/server.py:366`) |

## 1. Conexão e despacho na rede local

**O que fazer**

1. Ligue o celular na mesma rede Wi-Fi do computador e abra o app.
2. No computador, pareie por QR (payload `CARACORE-SETUP|ip|porta|chave|token|licença`
   — `SetupPayload.java:26`) ou digite a chave na seção **Gateway Wi‑Fi**
   (`strings.xml:61`).
3. Confirme na tela inicial a linha "Este celular atende: PDV" (`strings.xml:156`;
   sem pareamento ela diz "Nenhum computador está ligado a este celular ainda",
   `:155`).
4. Mande um SMS de teste pelo programa de vendas, com texto de até 480 caracteres.
5. Mande um pedido com emoji (ex.: 240 emojis + 240 letras) e um com 481 caracteres.
6. Peça uma operação sensível (desconto, cancelamento ou sangria) e aprove com
   digital/rosto/PIN; depois repita a mesma operação e negue.
7. Sem tocar no celular, toque no aviso de pedido de confirmação e confirme que a
   tela é que abre (não o contrário).
8. Exercite **Pedido de teste** na tela de confirmação.

**O que já está provado**

- Descoberta UDP na porta **49999** com `CARACORE-PDV-DISCOVER`, respondendo
  `CARACORE-APK|ip|49998` — `GatewayListenerService.java:38-41` e `:122-131`.
- Comando JSON cifrado na porta TCP **49998**, ações `send_sms` e
  `confirmar_operacao` — `GatewayListenerService.java:33-34`, `:257`, `:260`.
- A volta do rádio sai por `POST /api/mobile/receipt`
  (`SmsReceiptSender.java:34`) e a decisão por `POST /api/mobile/confirmacao`
  (`ConfirmationResponder.java:61`), com reenvio quando o computador volta a
  responder. Também existem `POST /api/mobile/key` (`E2EKeySender.java:36`) e
  o diagnóstico `POST /api/mobile/diagnostic` (`SetupDiagnosticHelper.java:51`).
- A barra de texto conta **caracteres**, não unidades UTF-16:
  `SmsDispatch.java:109` com `TEXTO_MAXIMO = 480` (`:13`). Caso:
  `barraDeTextoContaCaracteresNaoUnidadesUtf16`.
- Janela da confirmação: prazo de **30 a 900 s** e valor até **R$ 100.000,00** —
  `ConfirmationRequest.java:18-20`, `:54`, `:61`.
- Os pedidos de permissão de SMS e de notificação aparecem **um depois do outro**.

**O registrar**

- [ ] Nome do computador / IP visto na descoberta e porta respondida.
- [ ] Hora do pedido e do "aceito"/"entregue" devolvido ao computador.
- [ ] Resultado dos três textos (normal, emoji, 481 caracteres).
- [ ] Se a tela abriu sozinha ou só pelo toque no aviso (deve ser só pelo toque).
- [ ] Se a decisão reapareceu no histórico do app.

## 2. Fallback e retorno por e-mail (fora do Wi-Fi da loja)

**O que fazer**

1. Na tela **Pedidos por e-mail**, informe servidor de entrada (IMAP, porta 993),
   servidor de saída (SMTP, 465 ou 587 com STARTTLS), a caixa da loja e a **senha
   de aplicativo** digitada ali mesmo — nunca em arquivo, log ou conversa.
2. Toque em **Testar agora** (`email_testar`, `strings.xml:228`) antes de ligar a
   ponte. Do lado do computador o botão equivalente se chama **Testar acesso**.
3. Ligue a ponte, desligue o Wi-Fi do celular (deixe no 4G) e mande um pedido pelo
   computador.
4. Acompanhe o aviso em primeiro plano "Gaspar está escutando o computador".
5. Desligue o celular e religue; confirme que a volta entra sem perda de estado.
6. Force dois erros seguidos (senha errada ou caixa indisponível) e confira a
   espera dobrada; depois desligue a ponte e confirme que o serviço sai da lista.

**O que já está provado**

- Portas e modo: caixa **993**, saída **465** (ou **587** com STARTTLS) —
  `EmailBridge.java:31-34`.
- Ciclo de leitura: espera base **30 s**, dobra até **300 s** —
  `EmailPonteServico.java:32-34`.
- O recado é reconhecido pelo assunto `GASPAR <origem> <referencia>` —
  `EmailEnvelope.java:18`, `:113-118` — e o pedido só entra pela fila da origem que
  o envelope declara: assunto e envelope têm de bater (`EmailBridge.java:298`).
- A fila de comprovantes tem teto de **200** e o número do destinatário é gravado
  cifrado — `EmailMemoria.java:34`, `:230`, `:249`.
- A senha do aplicativo mora no Android Keystore e sobrevive à reinstalação do APK.
- Casos de máquina: `leOPedidoDaCaixaDevolveOComprovantePelaSaida`,
  `recusaDoServidorMantemOComprovanteNaFila`,
  `quedaDepoisDoDataNaoReenviaONemContaComoEnviado`,
  `aFilaParaNoLimiteSegurandoOsMaisNovos`.

**O registrar**

- [ ] Provedor e porta usados, sem copiar senha nem número para o registro.
- [ ] Tempo entre o pedido no computador e a leitura na caixa (uma e duas voltas).
- [ ] O que o celular mostrou quando a caixa recusou (texto da tela).
- [ ] Se o comprovante chegou ao computador com o pedido feito fora do Wi-Fi.
- [ ] Se a ponte voltou sozinha depois do reinício.

## 3. PDV e HUB no mesmo aparelho (cota e repetição por origem)

**O que fazer**

1. Pareie as duas origens no mesmo celular (botões **PDV** e **Hub**).
2. Mande três pedidos pelo PDV e três pelo Hub, alternados.
3. Repita de propósito um `jobId` já aceito por uma origem e confira que ele não
   vira segundo envio.
4. Re-pareie **uma** das origens e confirme que a outra continua atendendo com a
   chave dela.
5. Confirme na tela que a linha de pareamento mostra as duas origens sem nunca
   mostrar a chave.

**O que já está provado**

- Uma chave por origem (`gateway_shared_secret_pdv` / `_hub`), com o pareamento
  único antigo ainda aceito — `SmsPreferences.java:186-234`; abertura pela chave
  autora e conferência da origem declarada (`PareamentoPorOrigem`).
- Cota do dia, sequência e lista de pedidos já vistos contam **por origem** —
  `SmsPreferences.java:260`, `:328-340`, `:342`, `:357`; o teto continua
  **300** por origem (`:51`).
- Re-parear uma origem limpa só a fala daquela origem; a das outras fica —
  `SmsPreferences.java:405`.
- Origem que ainda não contou nada herda a conta da loja inteira, para a
  separação não devolver cota já gasta — `SmsPreferences.java:332`.
- Casos: `cotaDoDiaUmaOrigemNaoEsgotaAOutra`,
  `origemQueAindaNaoContouHerdaAContaDaLojaInteira`,
  `pedidoVistoPorUmaOrigemNaoEContadoComoNovoParaAOutra`,
  `pareamentoPorOrigemSobrescreveLegadoESoLimpaARepeticaoDaPropriaOrigem`,
  `cadaProdutoAbreComaSuaChave`, `origemTrocadaNaoChegaAoRadio`.

**O registrar**

- [ ] Os seis pedidos alternados: nenhum recusado como repetido, nenhum enviado em
      duplicidade.
- [ ] O que a tela mostrou depois de re-parear uma origem (a outra continua listada).
- [ ] Limitação aceita de propósito: com as duas origens ligadas, o teto deixa de
      ser do celular e vira **300 por programa** — no pior caso 600 no dia.

## 4. Falhas do aparelho, da operadora e privacidade nos logs

**O que fazer**

1. Nega a permissão de SMS e manda um pedido: a recusa tem de ser nomeada.
2. Com o **App ativo** desligado, manda um pedido.
3. Tira o chip / usa linha sem crédito / procura sinal fraco e refaz o envio.
4. Deixa o app em segundo plano por 10 minutos e manda dois pedidos.
5. Depois de tudo isso, recolhe o log do aparelho (`TAG PdvSms`) e procura número
   de telefone e texto de mensagem.

**O que já está provado**

- As recusas têm nome: `pedido sem identificador`, `app inativo`,
  `pedido incompleto`, `numero invalido`, `mensagem acima de 480 caracteres`,
  `pedido repetido`, `permissao de SMS negada`, `limite diario do celular atingido`,
  `falha ao processar o pedido` — `SmsDispatch.java:20-28`, usadas em `:92-127`.
- O comprovante do rádio tem três estados: `sent`, `delivered`, `failed` —
  `SmsStatusReceiver.java:20-22`.
- Nada de segredo ou dado pessoal em claro: a trilha de pedidos e a fila dos
  comprovantes guardam o número cifrado (`TelefoneGuardado.java:20`, `:33`) e o
  cofre dos segredos grava blob + carimbo + sonda (`CofreDeSegredos.java:36`).
- Vazamento em log é falsificado por teste, com o registro inteiro verificado:
  `oNumeroNaoDormeEmClaroNaBarra`, `oNumeroNaoDormeEmClaroNaFila`,
  `chaveTrocadaDevolveATilhaSemONumero`, `chaveTrocadaDevolveAFilaSemONumero` e
  `chaveTrocadaNaoDevolveSegredoEMasNaoGravaOutroNoLugar` — nenhum deles aceita
  que o número apareça no log nem que um segredo novo seja gravado no lugar do que
  não abriu.

**O registrar**

- [ ] O texto exato que a tela ou o aviso mostrou em cada falha (sem número).
- [ ] Busca no log coletado: quantas ocorrências de número de telefone (deve ser 0)
      e de texto de mensagem (deve ser 0).
- [ ] Se o segundo pedido em segundo plano chegou ao computador.

## 5. Prova de máquina × prova de campo

| Assunto | Já provado em código/teste de máquina | Depende de campo |
|---|---|---|
| Portas, comandos e endpoints | sim | o computador real responder |
| Cifra dos segredos em repouso | sim (cifra da máquina no lugar do Keystore) | o **Keystore do aparelho**: reinstall com outra assinatura, restauração noutro celular |
| Cota e repetição por origem | sim, inclusive o teto de 300 | os 300 envios reais de um dia |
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
2. Registre o desvio no [STATUS_ATUAL.md](../STATUS_ATUAL.md) em bloco datado e
   atualize a linha correspondente em [REGRAS-TESTES.md](../REGRAS-TESTES.md)
   (as que dependem de aparelho são RN-02, RN-05, RN-08, RN-09, RN-11, RN-24a/24b,
   RN-30, RN-35 a RN-38, RN-45 e a parte de Keystore real das RN-46 a RN-48).
3. O que não puder ser medido fica como **não exercitado**, com o motivo. Nada de
   fechar bloco por leitura de código.
