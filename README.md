# App Android - Enviar SMS

Este diretório guarda o aplicativo que roda no celular Android e dispara os SMS
pedidos pelo Gaspar. Ele é a outra metade da ponte local de SMS descrita em
[wiki.caracore.com.br/gaspar/sms.html](https://wiki.caracore.com.br/gaspar/sms.html).

## Linha 1.8 em oficina pública (27/12/2026)

O Gasparzinho é um projeto aberto: o código, as branches e os testes correm à
vista aqui no GitHub, e o uso é gratuito — esta é a oficina pública do app do
celular.

A branch
[`release/gasparzinho-1.8-compat-1.7.4`](https://github.com/chmulato/caracore-gasparzinho/tree/release/gasparzinho-1.8-compat-1.7.4)
concentra a preparação do corte **Gasparzinho 1.8**: compatível com o **Gaspar
1.7.4**, com o ícone próprio do Gasparzinho, pareamento por QR na primeira
dobra e menu lateral. A validação técnica em bancada está concluída — 62
testes automatizados sem falha e APK release assinado exercitado no aparelho
de teste. A release **android-v1.8** foi publicada em **28/12/2026** com a
validação humana (dedo real) **declarada pendente** na nota; o teste do dono
está marcado para a janela de **02/01 a 03/01/2027**.

A linha **Mascotes 2.0** (Gaspar 2.0 + Gasparzinho 2.0) segue mantida no
marco de **18/06/2027**, sem antecipação.

> **Versão publicada deste app:** **Gasparzinho 1.8 (código 10)**, na
> [Release android-v1.8](https://github.com/chmulato/caracore-gasparzinho/releases/tag/android-v1.8),
> com o APK assinado como artefato da release. É a linha compatível com o
> **Gaspar 1.7.4** no computador; a assinatura é a mesma das versões
> anteriores, então instala por cima **sem desinstalar**.
>
> **Histórico datado (repositório antigo).** As séries anteriores ficaram
> publicadas em [caracore-mascote](https://github.com/chmulato/caracore-mascote/releases):
> **1.5** e **1.6 (código 7, de 13/11/2026)**, a **1.7 (código 8)** — que
> deixou de ler SMS (licença digitada ou pelo QR), deixou de pedir isenção da
> economia de bateria, exigiu token do PDV no aviso de backup, passou a mostrar
> a confirmação só depois do toque na notificação e compilou para o Android 15
> — e o **Gasparzinho 2.0 (código 9)**. Enquanto a 1.8 não estava neste
> repositório, a referência publicada era a **1.6**; hoje, instale a **1.8**
> daqui. O aplicativo **1.2** só atende o Gaspar **1.7.0**.

## Para que serve

- Recebe um pedido **cifrado de ponta a ponta** vindo do computador na mesma
  rede Wi-Fi e abre com a chave que só ele tem.
- Envia o SMS diretamente pelo chip do celular, sem abrir a tela de mensagens.
- Devolve ao Gaspar o "aceito" do chip e o "entregue" da operadora.
- Responde na rede local para o Gaspar encontrar o aparelho automaticamente.
- Lê o QR de pareamento gerado pelo Gaspar para guardar a chave e o endereço.
- Guarda a senha do Wi‑Fi da loja, mostra/copia/gera QR depois da confirmação do
  dono e testa se o computador responde.
- Pede aprovação de desconto, cancelamento e sangria no celular, com digital,
  rosto ou PIN, prazo e histórico.

O envio por cabo USB (ADB) foi **retirado**: a activity de envio não é mais
exportada e exige permissão interna de assinatura. O teste manual é feito pela
janela **Celular / SMS** do Gaspar.

## Como preparar o celular

1. Compile e instale o APK no aparelho (Android 7.0 ou superior).
2. Abra o aplicativo e conceda a permissão de **Enviar SMS** e, no Android 13
   ou superior, a de **notificações** (é por ela que o pedido de confirmação
   aparece).
3. Mantenha o celular e o computador na mesma rede Wi-Fi.
4. No Gaspar, abra a janela **Celular / SMS**, clique em **Parear celular** e leia o
   código com o aplicativo.
5. Se a licença não vier no QR, digite a chave na tela de configuração do app.

A 1.7 **não pede** isenção da economia de bateria. Deixar o app como "Sem
restrições" nas configurações do aparelho continua recomendado para o serviço
não ser encerrado em segundo plano, mas a escolha é do dono, nas configurações
do Android.

## Como compilar

O projeto usa Android Gradle Plugin 8.7.3, Gradle 8.9, compileSdk/targetSdk 35 e
exige JDK 17 ou superior. As instruções detalhadas de ambiente, assinatura e
instalação estão em [README-PDV-SMS.md](README-PDV-SMS.md). Os atalhos:

```bat
build.bat                :: gera o APK de depuração
build.bat release        :: gera o APK assinado (exige keystore.properties)
verificar-app.bat        :: confere dispositivo, app instalado e permissão de SMS
publicar-celular.bat     :: instala o APK no celular conectado por USB
criar-keystore.bat       :: cria o keystore da assinatura release
verificar-keystore.bat   :: confere a senha do keystore
```

## Segurança

- Nenhum keystore, senha ou arquivo `keystore.properties` faz parte deste
  repositório. Gere os seus com `criar-keystore.bat` e mantenha fora do Git.
- A chave de pareamento e o token da API ficam na pasta de dados do Gaspar, no
  perfil do usuário do Windows (ou em `~/.config/caracore/gaspar` no Linux).
- O celular cria o próprio par de chaves: a privada fica protegida pelo Android
  Keystore e nunca sai do aparelho; a pública vai ao Gaspar no pareamento. Cada
  pedido é fechado com a chave do celular (AES-256-GCM) e só vale para o `id`
  daquele pedido.
- Por cima, o tráfego na rede local vai cifrado com AES-256-GCM usando o segredo
  do pareamento. A rede ainda precisa ser confiável: o Gaspar só aceita pedidos
  da própria máquina e aplica limites de volume.
- O app não aceita acionamento por outros aplicativos e limita o envio a 300 SMS
  por dia no próprio aparelho.
- A partir da 1.7, o app **não lê SMS**: a licença Premium é digitada na tela ou
  vem no QR de configuração. O aviso de backup só é aceito quando traz o token
  gerado no próprio painel do celular (ver [README-PDV-SMS.md](README-PDV-SMS.md)).
- No código deste repositório, o Gaspar não guarda o número nem o texto: a
  auditoria e o histórico registram só metadados. O Gaspar **1.7.1** publicado
  já funciona assim. O **1.7.0** ainda grava o número completo e o texto no
  histórico local; o **1.7.1** é a versão recomendada.
  O termo completo está em
  [wiki.caracore.com.br/gaspar/privacidade.html](https://wiki.caracore.com.br/gaspar/privacidade.html).

## Limitações conhecidas

- O "entregue" depende da operadora devolver o recibo; quando ela não devolve,
  o pedido fica em "enviado", que já confirma que o SMS saiu do celular.
- A licença digitada confere formato e mês, sem assinatura digital.
- A confirmação de operações aparece como notificação normal: o celular precisa
  estar desbloqueado e o dono precisa tocar na notificação para abrir a tela.
  Não há mais tela cheia sobre a tela de bloqueio.
- O aviso de backup enviado pelo PDV só é aceito quando é endereçado ao app
  (`-p br.com.caracore.pdv.sms`) e traz o token mostrado no painel; sem isso o
  Android bloqueia o aviso ou o app o recusa. PDVs que ainda não enviam o token
  têm o aviso recusado até serem atualizados.
- O pareamento usa HTTP na rede local para o diagnóstico inicial; não há TLS.
- O SMS enviado fica na caixa **Enviadas** do aplicativo de mensagens, como
  qualquer SMS; o Gaspar não controla essa cópia.
- A 1.8 foi exercitada em celular físico (bancada de 27–28/12: ciclos da
  gaveta e diálogo com a ponte 1.7.4, este último sem aparelho — ver
  [STATUS_ATUAL.md](STATUS_ATUAL.md)); o toque humano real (validação com
  dedo) segue pendente. As 1.6 e 1.7 da série antiga foram exercitadas só em
  emulador.
