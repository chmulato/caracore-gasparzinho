# Gasparzinho — README_NERD (transparência técnica do repositório público)

Este é o caderno técnico do [README.md](README.md): estado das releases, códigos
de conferência (hashes), como verificar um download, o que o aplicativo faz na
rede, o que protege (e o que **não** protege) as etiquetas, e o mapa das
licenças. Nada aqui muda o guia de uso — quem só quer instalar e usar pode
ficar no [README.md](README.md).

Todos os números abaixo foram medidos em **30/12/2026** contra o GitHub
(`chmulato/caracore-gasparzinho`), contra as etiquetas git e contra os testes
executados na bancada. Se uma release nova sair depois desta data, o
[quadro de releases](https://github.com/chmulato/caracore-gasparzinho/releases)
é a fonte viva.

## 1. Estado das releases

| Versão | Estado | Data | Etiqueta | Onde vive |
| --- | --- | --- | --- | --- |
| **Gasparzinho 1.8** (código 10) | **Publicada** — compatível com o Gaspar **1.7.4** | 28/12/2026 | `android-v1.8` | branch `release/gasparzinho-1.8-compat-1.7.4`, commit `c833f62` |
| Gasparzinho 2.0 (código 9) | Publicada **no repositório antigo**; o tronco deste repositório é a oficina da linha 2.0, sem corte novo publicado aqui | 13/12/2026 | `android-v2.0` (em `caracore-mascote`) | branch `master` deste repo |
| Gasparzinho 1.7 (código 8) | Publicada no repositório antigo | 15/11/2026 | `android-v1.7` (em `caracore-mascote`) | — |
| Gasparzinho 1.5 e 1.6 (códigos 6 e 7) | Publicadas no repositório antigo | 13/11/2026 (1.6) | `android-v1.5` / `android-v1.6` (em `caracore-mascote`) | — |

A 1.8 é a **ponte** para quem ainda usa o Gaspar 1.7.4 no computador: mesma
assinatura das versões anteriores, então instala por cima sem desinstalar. A
linha **Mascotes 2.0** segue no marco de **18/06/2027**, sem antecipação. Este
repositório nasceu do desmembramento de [caracore-mascote](https://github.com/chmulato/caracore-mascote)
em dezembro/2026; a base comum entre o tronco e a branch da 1.8 é o commit
`019388f`, e as duas linhas seguem sem merge enquanto o corte estiver publicado.

**Validação humana:** a 1.8 foi validada em bancada automatizada (27–28/12/2026,
15/15 ciclos de interface sem falha) e o teste com dedo real do dono está
marcado para a janela **02/01–03/01/2027**. Até lá a nota da release declara a
validação humana **pendente** — a 1.8 não deve ser citada como "homologada por
humano".

## 2. Artefatos da 1.8 e códigos de conferência

Publicado na [página da release android-v1.8](https://github.com/chmulato/caracore-gasparzinho/releases/tag/android-v1.8):

| Arquivo | Tamanho | SHA-256 |
| --- | --- | --- |
| `pdv-sms-enviar-1.8-release.apk` | 2.073.273 B | `c94c7d86b9bc8b7b0bfd295acb306f20e2ea9a835eaeb289c0a6f76c46dabd10` |

- Manifesto do pacote: `versionCode 10`, `versionName 1.8`, Android 7.0 ou
  superior.
- Certificado de assinatura (o mesmo das versões anteriores): SHA-256
  `c2f09b230c26d54411f3e4d9394737dbf6eebb073336ee7db5b27e4ae7f79ccb`.
- A release carrega **somente o APK** — não há AAB nem arquivo lateral de
  hashes nesta etiqueta. A conferência é feita direto contra a tabela acima.
- A identidade de bytes foi provada por re-download do anexo publicado e
  recomputação do SHA-256 (bateu caractere por caractere).
- **Arquivo histórico no tronco:** `releases/archive/` guarda os APK/AAB de
  `android-v1.2` a `v2.0` (≈ 17,7 MB, **sem** a 1.8, que vive como anexo da
  release). Se esse arquivo continua na árvore ou vira só release + lista de
  hashes, é decisão pendente da dona — registrado aqui para não virar promessa.

## 3. Como verificar um download

1. Baixe o APK **somente** da página da release linkada acima.
2. Calcule o código do arquivo baixado:
   - Windows (PowerShell): `certutil -hashfile pdv-sms-enviar-1.8-release.apk SHA256`
     — ou `Get-FileHash pdv-sms-enviar-1.8-release.apk -Algorithm SHA256`.
   - Linux/macOS: `sha256sum pdv-sms-enviar-1.8-release.apk`.
3. Compare com a tabela da seção 2, caractere por caractere.
4. Opcional — conferência da assinatura com as ferramentas do Android SDK:
   `apksigner verify --print-certs pdv-sms-enviar-1.8-release.apk` deve
   devolver a impressão digital do certificado listada acima. O certificado
   público está dentro do próprio pacote; a conferência por terceiros não
   depende de nenhum segredo da casa.

Se qualquer um dos códigos divergir, não instale e avise pelos canais oficiais.

## 4. Canal de atualização

- O aplicativo do celular **não se autoatualiza** nem consulta servidor de
  atualização: na 1.8 a troca de versão é manual (baixar e instalar por cima).
- O canal de atualização publicado da Cara Core cobre **os instaladores do
  computador** (Gaspar) — o celular não entra nesse canal.
- Nada no app 1.8 abre aviso para computador por internet: as conversas com o
  computador acontecem na rede local da loja (ver seção 5).

## 5. O que o app faz na rede (e o que não faz)

| Frente | Comportamento medido |
| --- | --- |
| Pareamento | Lê o QR gerado pelo Gaspar (seis campos) e entrega ao computador a chave pública do celular por HTTP na rede local (`E2EKeySender`). O segredo do pareamento tem uso único: reuso é recusado com `403`. |
| Envio de SMS | Recebe o pedido cifrado (AES-256-GCM) do computador na rede local, dispara pelo chip e **devolve ao computador** o "aceito" do chip e o "entregue" da operadora por POST autenticado (`SmsReceiptSender`); o "entregue" depende da operadora devolver recibo — sem isso o pedido fica em "enviado". |
| Confirmações | Pedidos de desconto, cancelamento e sangria esperam aprovação com digital, rosto ou PIN no celular; a resposta volta ao computador pelo mesmo canal (`ConfirmationResponder`). |
| Aviso de backup | O PDV pode avisar o último backup, mas o app só aceita o aviso endereçado (`-p br.com.caracore.pdv.sms`) com o token mostrado no painel; token ausente ou errado não grava nada. |
| Descoberta | Responde na rede local para o Gaspar encontrar o aparelho sozinho. |
| Limites | Até **300 SMS por dia** no aparelho (`SmsPreferences.DAILY_LIMIT = 300`). |

E o que **não** existe na 1.8 (medido no código do corte):

- **Nenhuma perna de e-mail**: nenhum arquivo do aplicativo publica, lê ou
  recebe e-mail; a entrega "por caixa de e-mail" é recurso da linha 2.0 em
  oficina no tronco deste repositório, não do pacote publicado.
- Nenhum servidor de internet no caminho do pedido; nenhum telemetry ou aviso
  para fora da rede da loja.
- O app não lê as mensagens SMS recebidas; a licença Premium é digitada na
  tela ou vem no QR de configuração.
- O SMS enviado fica na caixa **Enviadas** do aplicativo de mensagens, como
  qualquer SMS.

## 6. Guardas do repositório (medidas, não prometidas)

Registradas como estão em 30/12/2026 — inclusive as **ausências**, para o
quadro não prometer proteção que não existe:

- **Rulesets: nenhum.** Esta repo não tem ruleset de etiquetas nem de branch, e
  `master` não tem proteção de branch (lido na API: `404`). A etiqueta
  `android-v1.8` está **desprotegida** contra apagamento ou movimento — criar a
  guarda é decisão da dona (item E10 em aberto).
- **Esteira (CI):** `.github/workflows/android.yml` roda análise e testes em
  todo push para `main`/`master` e em todo pull request; em etiquetas
  `android-v*` faz o build empacotado (a assinatura só acontece se os segredos
  estiverem configurados na nuvem). A branch da 1.8 passou a carregar o mesmo
  arquivo de esteira neste lote de equalização.
- **Portão local da casa:** antes de cada corte desta linha rodam, na bancada,
  **8 classes de teste, 62 casos, 0 falhas** com `--rerun-tasks --no-build-cache`,
  e cada guarda nova de código recebe controle negativo (mutação plantada que
  precisa deixar exatamente o número previsto de testes vermelhos).
- **DCO:** o [CONTRIBUTING.md](CONTRIBUTING.md) exige a linha `Signed-off-by:`
  em todo commit a partir de 13/12/2026. Contando linhas de trailer nos
  corpos (medido em 30/12/2026): **19 em 70** commits no tronco, **2 em 29**
  na linha da 1.8 e **24 em 105** somando todos os refs locais — os
  assinados são herdados do repositório de origem; a série 1.8 anterior a
  este lote não signou — declarado, não reescrito: histórico público não se
  reescreve sem ordem da dona.
- **Wiki:** a aba wiki está habilitada nas configurações do repositório; a
  URL pública `/wiki` responde **302 → raiz do repositório** (sem conteúdo
  de wiki) e o **404** aparece apenas no endpoint da API — link morto no
  menu, correção pendente.

## 7. Licenças por linha

- **Código (as duas linhas, 1.8 e 2.0):** **GPL-3.0-or-later**, texto
  integral em [LICENSE](LICENSE) (35.149 B). A relicença do projeto foi
  registrada em 13/12/2026 no repositório de origem.
- **Cabeçalhos por arquivo:** o tronco 2.0 carrega cabeçalho SPDX em
  **121** arquivos-fonte; a branch da 1.8 (corte anterior à varredura) ainda
  **não** carrega cabeçalho por arquivo — a licença vale pelo `LICENSE` e por
  este quadro. Declarado, não maquiado.
- **A etiqueta `android-v1.8`** foi cortada antes de o `LICENSE` e o `NOTICE`
  chegarem à branch: a árvore da etiqueta não traz os arquivos de licença. A
  partir deste lote eles vivem no topo da branch, e a próxima etiqueta os
  carrega.
- **Marca, personagens e arte:** o nome **Gasparzinho**, o traço do mascote, os
  ícones (`assets/`, `res/drawable-*`, `res/mipmap-*`) e os textos estão
  **fora** da licença de código — titularidade reservada à Cara Core
  Informática, registrada em [NOTICE](NOTICE).
- **Dependências de terceiros** (AndroidX, bibliotecas de teste) seguem nas
  licenças próprias de cada pacote, conforme o grafo do build Gradle.

## 8. Trilha de auditoria

- **Etiqueta:** `android-v1.8` (anotada) → commit `c833f62` na branch
  `release/gasparzinho-1.8-compat-1.7.4`; a [página da release](https://github.com/chmulato/caracore-gasparzinho/releases/tag/android-v1.8)
  traz o APK conferido na seção 2.
- **Cadeia do corte:** `git log --oneline 019388f..release/gasparzinho-1.8-compat-1.7.4`
  devolve a narrativa datada: identidade própria → QR simplificado → CTA da
  primeira dobra → gaveta → gaveta fora do padrão → reabertura → licença de
  sessão → documentação de publicação.
- **Smoke de interoperabilidade 1.8 ↔ Gaspar 1.7.4 (28/12/2026):** fio completo
  executado sem aparelho — pareamento fechou `200 paired` com o segredo
  morrendo em `403` no reuso, e o recibo do celular entrou na rota do
  computador e confirmou o pedido. Veredito registrado na bancada: **nenhuma
  regressão de compatibilidade**; os laudos de validação ficam na custódia
  interna da casa (fora deste repositório) por conterem números de série de
  aparelho e caminhos de bancada.
- **Pendências declaradas da 1.8:** validação humana com dedo real (janela
  02/01–03/01/2027); destino de `releases/archive/` (seção 2); ruleset de
  etiquetas e proteção do `master` (seção 6); rótulo duplicado no diagnóstico
  da gaveta (legibilidade, próximo ciclo de código).
- **Fontes vivas:** [releases deste repo](https://github.com/chmulato/caracore-gasparzinho/releases)
  · [releases da série antiga](https://github.com/chmulato/caracore-mascote/releases)
  · [vitrine oficial](https://download.caracore.com.br)
  · wiki do produto: [SMS](https://wiki.caracore.com.br/gaspar/sms.html) ·
  [privacidade](https://wiki.caracore.com.br/gaspar/privacidade.html).

---

*Mantido por Cara Core Informática — Christian Vladimir Uhdre Mulato.*
*Marca, personagens e artes fora da licença do código (ver [NOTICE](NOTICE)).*
