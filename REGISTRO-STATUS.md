# Registro de Status — Oficina Gasparzinho 2 (`caracore-gasparzinho`)

**Data de referência:** 2026-12-09 (medições desta volta, 16:20 -0300)
**Responsável:** Christian Vladimir Uhdre Mulato (Cara Core Informática)
**Escopo:** retrato datado da oficina — estado do repositório e da esteira, regras
de oficina, contratos de rede/e-mail com o Gaspar, isolamento por origem e as
pendências reais de bancada. Não substitui o [STATUS_ATUAL.md](STATUS_ATUAL.md)
(narrativa da aplicação) nem o [REGRAS-TESTES.md](REGRAS-TESTES.md) (matriz de
cenários); os números de bateria e cobertura deste arquivo são extraídos de lá e
do log do run citado.

## 1. Estado do repositório e da esteira

| Item | Medido em 2026-12-09 |
|---|---|
| HEAD | `8af6ff8830dc72bddc7b4fd71b4e94a8eaa99028` |
| Sincronia com `origin/master` | `0/0`, árvore limpa, sem não rastreados |
| Etiquetas | 0 locais, 0 no remoto, 0 na ponta |
| Releases | nenhuma neste repositório |

- **Run de referência:** `48362133831` na `master`, `completed` / `success`
  (17:30:43Z), com o lote deste HEAD. O job `Analisar, testar e conferir a
  cobertura` imprime `Classes sondadas para os testes: 123`, `BUILD SUCCESSFUL
  in 1m 18s`, `40 actionable tasks: 40 executed` e, no passo `Imprimir a
  cobertura medida`, `Cobertura de linhas: 3597 de 4106 (87,60%). O piso exige
  3285 e sobram 312 linhas.` O job `Rascunho de release` ficou `skipped` — regra
  da casa: empacotamento só em etiqueta ou disparo manual, não é falha nem pacote.
- **Bateria local no mesmo SHA (o que o log do run não prova):** **503 testes**
  em **52 classes**, 0 falhas, 0 erros, 0 ignorados, em 2m 3s, com
  `--rerun-tasks` sobre a árvore do lote — registro em
  [REGRAS-TESTES.md:139-143](REGRAS-TESTES.md#L139). O Gradle com `--console=plain`
  não imprime contagem de testes, então a suíte não deve ser atribuída ao log do
  run: o que atesta a execução ali são as 40 tarefas executadas e as 123 classes
  sondadas.
- **Ressalva de oscilação da cobertura:** a mesma árvore marcou **3601 de 4106
  (87,7009%)** na corrida local final e **3605 de 4106 (87,7983%)** na corrida
  local imediatamente anterior — quatro linhas de oscilação entre duas execuções
  ([REGRAS-TESTES.md:144-150](REGRAS-TESTES.md#L144)). O runner mediu **3597 de
  4106 (87,60%)**: quatro linhas abaixo da leitura local final e oito abaixo da
  anterior, com o **denominador idêntico (4106)** nos três casos. As leituras não
  são da mesma máquina nem do mesmo JDK (local Temurin `21.0.11+10`, runner
  Temurin `17.0.21+1`) e nenhuma causa foi atribuída à diferença. O veredito não
  muda: em todas as três o piso de 80% (mínimo 3285 linhas cobertas) é superado
  com folga de 312 a 320 linhas, e o verificador de cobertura passou nas duas
  corridas locais.

## 2. Regras de oficina e restrições obrigatórias

- **Isolamento de oficina:** atuar estritamente no escopo autorizado; não
  modificar repositórios vizinhos (`caracore-mascote`, `caracore-pdv`,
  `caracore-hub`, `caracore-eco`, `caracore-loja`, `caracore-wiki`,
  `caracore-ink`, `caracore-site`, `caracore-retro`, `caracore-cso-transportes`,
  entre outros). Vitrine, loja e documentação web pública pertencem ao Site
  Builder; release, pacote e chave privada pertencem ao Release Builder.
- **Restrições operacionais proibidas:** não acessar `E:` ou `E:\CC_KEYS`; não
  executar comandos no Railway; não endereçar `emulator-5556` (nem emuladores
  substitutos); não alterar WSL ou Docker.
- **Higiene (GUARDRAILS.md:38):** UTF-8 sem BOM, sem `U+FFFD`, EOL limpo,
  `git diff --check` aprovado e mensagem de commit em ASCII puro.

## 3. Contratos, segurança e isolamento de origem (`PDV` × `HUB`)

### 3.1 Rede local (UDP/TCP)

Descoberta UDP na porta `49999` (pedido `CARACORE-PDV-DISCOVER`, resposta com o
carimbo `CARACORE-APK|`) e comandos TCP na porta `49998`. Quadro com cabeçalho de
4 bytes (tamanho, grande-endian) e teto de 65536 bytes. Cifra AES-256-GCM com IV
de 12 bytes, etiqueta de 128 bits, chave de 32 bytes, sem AAD, derivando por
SHA-256 quando o segredo base64 decodifica curto. As duas pontas batem byte a
byte: deste lado, [GatewayListenerService.java:38-41](src/main/java/br/com/caracore/pdv/sms/GatewayListenerService.java#L38)
e [GatewayCrypto.java:25-58](src/main/java/br/com/caracore/pdv/sms/GatewayCrypto.java#L25);
do lado do Gaspar, `caracore-mascote:gaspar/sms/protocol.py:9-20` e
`caracore-mascote:gaspar/sms/crypto.py:16-32`.

O contrato não é só leitura de código: o serviço sobe pareado e um cliente fala
com ele por **soquete real** em 127.0.0.1 nos 11 casos de
[OuvidorDaLojaTest.java](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java)
— descoberta respondendo com a porta do comando (`:143`), recusa de mensagem
estrangeira com controle positivo (`:159`), quadro no teto exato (`:179`), uma
nota acima do teto (`:197`), tamanho zero ou negativo (`:210`), cabeçalho e corpo
pela metade (`:227`, `:242`) e ligação muda encerrada pelo celular em 15 s
(`:259`). Sem aparelho e sem rede externa.

**O que isso não cobre:** o rádio Wi-Fi real do aparelho, o broadcast pela subnet
da loja e a rota entre as duas máquinas.

### 3.2 Ponte de e-mail (fallback)

Assunto `GASPAR <ORIGEM> <id>`, envelope com `VERSAO = 1`, tipos `pedido` /
`comprovante` / `resposta` e estados `enviado` / `entregue` / `falhou`; selo
AES-GCM em base64 de uma linha, mínimo de 28 bytes (IV 12 + etiqueta 16).
Carimbo `Message-ID` no domínio `gaspar.local`, com 400 itens relidos para não
processar o mesmo recado duas vezes.

**Portas e TLS:** SMTP **465 por TLS implícito** e IMAP **993**. STARTTLS é
**opção** de configuração (em geral na 587), não o padrão de nenhum dos dois
lados — deste lado `portaDaSaida = 465` com `starttls = false`
([EmailBridge.java:33-35](src/main/java/br/com/caracore/pdv/sms/EmailBridge.java#L33),
lidos em [EmailPreferencias.java:74-75](src/main/java/br/com/caracore/pdv/sms/EmailPreferencias.java#L74));
no Gaspar `smtp_port = 465` com `smtp_security = "ssl"`, aceitando `starttls` e
`plano` (este só para tubo de teste local) em
`caracore-mascote:gaspar/messaging/transports/smtp_email.py:182-184`. Ligar
STARTTLS na 465 derruba a conexão.

O e-mail é **reserva**, nunca meio principal: a fábrica do Gaspar só o monta com
consentimento, com o Wi-Fi escolhido e com `fora_do_alcance`, além de usuário,
senha selada, chave da ponte selada e servidores de saída e de leitura
(`caracore-mascote:gaspar/messaging/transports/factory.py:132-153`).

### 3.3 Chave da ponte por origem — alinhamento concluído

A assimetria medida em 09/12 (o celular pedia uma chave por origem e o computador
usava uma só) foi **resolvida no Gaspar em `1e0d50d` (PR #33)**, sozinho — 5
arquivos, +474/−32: `bridge_keys_sealed` por origem
(`smtp_email.py:198`), reserva na chave única (`smtp_email.py:303-304`), cifra da
**ida** pela origem (`smtp_email.py:655`), abertura da **volta** pela origem
(`smtp_email.py:852-859`), redação de log percorrendo todas as chaves seladas
(`smtp_email.py:616`, `:635`) e recusa de campo em claro estendida a `bridge_keys`
(`factory.py:52`). A ponta atual do Gaspar, `062c2a6` (PR #34), **não** participa
desse alinhamento: é um commit só de documentação, uma linha de
`manual-tecnico/tecnico.md`, sobre a agenda da vigilância.

Deste lado nada precisou mudar, e os dois sentidos fecham: a chave vem da origem
([EmailPreferencias.java:112-115](src/main/java/br/com/caracore/pdv/sms/EmailPreferencias.java#L112))
e o comprovante volta selado pela chave daquela origem
([EmailBridge.java:338](src/main/java/br/com/caracore/pdv/sms/EmailBridge.java#L338)
→ [:322-332](src/main/java/br/com/caracore/pdv/sms/EmailBridge.java#L322)).

### 3.4 Isolamento de origem (`PDV` × `HUB`)

- **Wi-Fi:** o celular tenta as chaves que tem, a que abre é a autora, e a origem
  declarada ainda precisa bater
  ([PareamentoPorOrigem.java:8-21](src/main/java/br/com/caracore/pdv/sms/PareamentoPorOrigem.java#L8),
  `servePara` em `:53-55`). Prova por execução em
  [OuvidorDaLojaTest.java:84](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java#L84),
  [:104](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java#L104) e
  [:121](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java#L121).
- **E-mail:** a origem sai do assunto, a chave é buscada dela e o pedido é
  recusado quando a origem do envelope não bate com a do assunto — o motivo está
  escrito no comentário do código
  ([EmailBridge.java:276-303](src/main/java/br/com/caracore/pdv/sms/EmailBridge.java#L276)).
  Prova em [EmailBridgeTest.java:254](src/test/java/br/com/caracore/pdv/sms/EmailBridgeTest.java#L254),
  com duas chaves de teste distintas (`:29-30`).
- **Cota e anti-repetição** por origem (`_pdv` / `_hub`), com a limitação
  declarada no próprio código: enquanto a loja tiver uma única chave, a origem é
  a que o comando diz e o celular não tem como conferir
  ([PareamentoPorOrigem.java:17-20](src/main/java/br/com/caracore/pdv/sms/PareamentoPorOrigem.java#L17)).

### 3.5 Manifesto e Keystore

`android:allowBackup="false"` medido em
[AndroidManifest.xml:28](src/main/AndroidManifest.xml#L28) — a chave do Keystore
não sai do aparelho e não copia com o backup. A senha de app do correio é cifrada
por chave do `AndroidKeyStore` com alias `gaspar_email_key`
([EmailKeystore.java:32-36](src/main/java/br/com/caracore/pdv/sms/EmailKeystore.java#L32))
e o segredo de pareamento mora no cofre do aparelho
(`CifraDoKeystore.java:43`, `:76`), com migração do legado em claro na primeira
leitura ([CofreDeSegredos.java:89-96](src/main/java/br/com/caracore/pdv/sms/CofreDeSegredos.java#L89)).

No JVM o provedor `AndroidKeyStore` não existe, então `CofreDeSegredos.guardar`
falha em silêncio e os testes pareiam pelo caminho legado — é o que
[OuvidorDaLojaTest.java:290-296](src/test/java/br/com/caracore/pdv/sms/OuvidorDaLojaTest.java#L290)
faz, com o motivo declarado no comentário. Persistir a chave, sobreviver a
reinício e recusar blob vindo de outra máquina são comportamento **de aparelho**.

## 4. Pendências reais

1. **Aparelho físico.** Bancada em campo bloqueada nesta máquina: `adb devices`
   vazio, `adb get-state` devolve `error: no devices/emulators found` e a
   enumeração USB do Windows não lista interface Android/ADB/MTP alguma. Sem
   aparelho não se validam rádio, SMS, broadcast de descoberta na subnet,
   biometria, instalador nem `AndroidKeyStore` real. Nenhum emulador foi usado.
2. **Caixa Gmail.** A senha de app precisa ser digitada pelo operador **no
   painel** do aplicativo no momento do teste — nunca em código, arquivo, log ou
   conversa. Sem isso o *fallback* tem o contrato provado, mas não a jornada.
3. **Roteiro da jornada com dois produtos.** Com aparelho e caixa no ar: parear
   PDV e Hub com segredos distintos, mandar um pedido por origem e conferir fila
   separada, comprovante voltando para a caixa de quem pediu, pedido com chave
   trocada descartado e o e-mail de um produto sem abrir na fila do outro.
4. **Certificado / assinatura.** Os APKs de teste continuam em debug (`P-3`);
   nenhuma etiqueta ou release nova nesta rodada.
5. **Combinado desde 28/11:** avisar na abertura da execução que a bancada pede
   aparelho físico na USB com depuração ativa e caixa Gmail com senha de app
   digitada no painel.

## 5. Snapshot dos vizinhos (medido, nada tocado)

Estado em 2026-12-09, 16:20 -0300 — fotografia, não afirmação permanente:

| Repositório | Situação |
|---|---|
| `caracore-mascote` | `062c2a6`, `0/0` com `origin/master`, árvore limpa |
| `caracore-pdv` | `42aaf57`, `0/0`; os 15 arquivos em andamento das 16:12 foram commitados e enviados |
| `caracore-eco` | 5 arquivos abertos (`BUILD.md` e quatro `.java` em `android/` e `ionic/`) |
| `caracore-ru` | 1 arquivo não rastreado (`BUILD.md`) |

As três últimas linhas pertencem a outras frentes: reportadas, não tocadas e não
revertidas.

## 6. Limitações deste registro

- **`STATUS_ATUAL.md` tem bloco de cabeçalho vencido.** A abertura daquele
  arquivo registra 261 testes em 26 classes e 2023 de 4106 (49,27%) com a
  verificação de cobertura **reprovando** — números da árvore anterior ao lote
  `8af6ff8`, superados pelo bloco datado de
  [REGRAS-TESTES.md:137-172](REGRAS-TESTES.md#L137). Este registro não corrigiu
  aquele arquivo: reescrever cabeçalho de doc de status é pedido próprio.
- Nada aqui foi provado em aparelho físico nem em caixa postal real; as
  evidências são de código, de bateria JVM com soquete de verdade em 127.0.0.1 e
  do log do run `48362133831`.
- Referências a `caracore-mascote:` são de leitura e envelhecem com o tronco
  daquele repositório; o commit citado como fonte do alinhamento é `1e0d50d`.
