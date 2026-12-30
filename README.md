<p align="center">
  <img src="assets/gasparzinho.png" alt="Gasparzinho" width="150">
</p>

# Gasparzinho

### O app que envia pelo celular os SMS pedidos no computador

O Gasparzinho é o aplicativo do celular no sistema Cara Core. Quando o programa
de vendas da loja pede um SMS, o **Gaspar** — o programa que roda no computador
— entrega o pedido ao celular pela rede Wi-Fi da loja. O celular envia a
mensagem pelo chip e conta de volta ao computador o que aconteceu.

> **Quer ver por dentro?** Hashes, verificação de download, licenças e as
> guardas reais do repositório estão no [README_NERD.md](README_NERD.md). Esta
> página continua sendo o guia de uso; a outra é o caderno de transparência.

|  |  |
| --- | --- |
| Versão publicada deste app | **Gasparzinho 1.8** (código 10), publicada em **28/12/2026** — [Release android-v1.8](https://github.com/chmulato/caracore-gasparzinho/releases/tag/android-v1.8) |
| Compatível com | **Gaspar 1.7.4** no computador (a linha 2.0 tem corte próprio, em oficina) |
| Linha 2.0 deste app | em preparação no tronco deste repositório; marco **Mascotes 2.0** em **18/06/2027**, sem antecipação |
| Plataformas | Android **7.0** ou mais novo |
| Licença do código | **GPL-3.0-or-later** — texto em [LICENSE](LICENSE); detalhe por linha no [README_NERD.md](README_NERD.md) |
| Marca e mascote | fora da licença do código — **[NOTICE](NOTICE)**; dono: **Cara Core Informática** |
| Conferência do pacote | tabela de hashes e passo a passo no [README_NERD.md](README_NERD.md) |

## O que ele faz

- Recebe do computador, **pela rede Wi-Fi da loja e cifrado de ponta a ponta**,
  o pedido de SMS — nada passa por servidor de internet.
- Envia a mensagem pelo chip do celular, sem abrir a tela de mensagens.
- **Devolve ao computador** o "aceito" do chip e o "entregue" da operadora,
  pelo mesmo canal local. (Quando a operadora não devolve o recibo, o pedido
  fica em "enviado", que já confirma que o SMS saiu do celular.)
- Responde na rede local para o Gaspar encontrar o aparelho automaticamente.
- Lê o **QR de pareamento** gerado no Gaspar e grava chave e endereço sozinho
  — o dono não digita nada no pareamento padrão.
- Guarda a senha do Wi-Fi da loja e mostra, copia ou gera QR dela depois da
  confirmação do dono.
- Pede aprovação de desconto, cancelamento e sangria no celular, com digital,
  rosto ou PIN, prazo e histórico — e manda a resposta de volta ao computador.

A versão publicada **1.8 não usa e-mail** para receber pedidos: a porta da
caixa de e-mail é recurso da linha 2.0, ainda em oficina no tronco deste
repositório.

## Como começar

1. Instale o APK publicado (link na tabela acima ou na
   [página de releases](https://github.com/chmulato/caracore-gasparzinho/releases))
   em um celular Android 7.0 ou mais novo. A assinatura é a mesma das versões
   anteriores, então ele instala **por cima** da 1.7.4 ou da 2.0 sem desinstalar.
2. Conceda a permissão de **Enviar SMS** e, no Android 13 ou mais novo, a de
   **notificações** (é por elas que o pedido de confirmação aparece).
3. Deixe celular e computador na mesma rede Wi-Fi da loja e o Gaspar aberto.
4. No Gaspar, abra a janela **Celular / SMS**, clique em **Parear celular** e
   leia o QR com o aplicativo.
5. Se a chave de licença não vier no QR, digite-a na tela de configuração do
   app.

## O que é bom saber

- O SMS sai pelo chip e pode ser cobrado conforme o plano da loja.
- O limite é de até **300 mensagens por dia** no aparelho.
- O aplicativo **não lê** as mensagens recebidas no celular.
- O pedido só entra pelo canal cifrado do pareamento; outros aplicativos não
  conseguem acionar o envio.
- O envio por cabo (ADB) foi retirado: o teste manual é pela janela
  **Celular / SMS** do Gaspar.
- O app não se autoatualiza: trocar de versão é instalar o pacote novo por
  cima (detalhes no [README_NERD.md](README_NERD.md)).
- O menu lateral (gaveta) do app mostra status e diagnóstico em linguagem
  simples, inclusive quem tentou mexer na janela sem licença.

## Estado de validação (o que já foi provado)

- A 1.8 passou pelo portão automatizado (**8 classes de teste, 62 casos,
  0 falhas**) e por bancada com aparelho físico em 27–28/12/2026: ciclos da
  gaveta sem fechamento fantasma e conversa comprovada com a ponte do Gaspar
  1.7.4 (pareamento, recibo e cifra conferidos).
- Falta ainda a **validação humana com dedo real** do dono, marcada para a
  janela de **02/01 a 03/01/2027**; até lá a release declara essa validação
  como pendente.
- O histórico datado das séries anteriores (1.5, 1.6, 1.7 e o Gasparzinho 2.0
  de código 9) está publicado em
  [caracore-mascote/releases](https://github.com/chmulato/caracore-mascote/releases);
  o aplicativo **1.2** só atende o Gaspar **1.7.0**.

## Projeto aberto

O Gasparzinho é um projeto aberto: código, branches e testes correm à vista
aqui no GitHub, e o uso é gratuito. A branch
[`release/gasparzinho-1.8-compat-1.7.4`](https://github.com/chmulato/caracore-gasparzinho/tree/release/gasparzinho-1.8-compat-1.7.4)
concentra a linha 1.8; o tronco `master` é a oficina da linha 2.0. Quem for
compilar, assinar ou instalar por cabo encontra o passo a passo em
[BUILD.md](BUILD.md); para contribuir, vale a regra de origem do
[CONTRIBUTING.md](CONTRIBUTING.md). As guardas reais do repositório — o que
existe e o que ainda não — estão listadas, medidas e sem promessa, no
[README_NERD.md](README_NERD.md).

Vitrine oficial de downloads da família Cara Core: https://download.caracore.com.br
Guia do produto: [SMS no dia a dia](https://wiki.caracore.com.br/gaspar/sms.html) ·
[Segurança e privacidade](https://wiki.caracore.com.br/gaspar/privacidade.html)
