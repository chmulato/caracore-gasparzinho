# Documentação técnica do Gasparzinho

Este documento reúne a estrutura do aplicativo, seu fluxo de comunicação e os
comandos básicos de validação. As instruções completas de publicação e operação
estão nos guias especializados ao final.

## Estrutura do projeto

- `src/main/java/br/com/caracore/pdv/sms/`: código Java do aplicativo.
- `src/main/res/`: telas, textos, ícones e outros recursos visuais.
- `src/test/java/`: testes unitários do aplicativo.
- `build.gradle`, `settings.gradle` e `gradle/`: configuração do projeto e
  wrapper do Gradle.
- `.github/workflows/android.yml`: análise, testes e empacotamento automatizados.
- `assets/gasparzinho.png`: mascote usado no README.

## Fluxo do SMS

1. O Gaspar no computador recebe do programa de vendas um pedido de SMS.
2. O pedido chega ao celular por um de dois caminhos, e o aplicativo trata os dois
   pelo mesmo portão:
   - **Wi-Fi local:** o computador fecha o pedido com a chave do celular e o
     entrega na porta TCP **49998**. É o caminho direto, quando os dois estão na
     mesma rede.
   - **Ponte de e-mail (automática):** com a caixa de e-mail configurada, o celular
     consulta a caixa de meio em meio minuto (e até de cinco em cinco minutos quando
     o provedor começa a recusar) e lê o recado cifrado. Funciona por qualquer rede
     — em casa, na loja pelo Wi-Fi ou na rua pelo 4G — e é o caminho que salva o
     pedido quando computador e celular não estão na mesma rede.
3. O aplicativo envia o SMS pelo chip.

Os servidores de e-mail não precisam ser digitados. Com o campo em branco o
aplicativo segue o padrão do endereço (`@uol.com.br` cai em `imap.uol.com.br` e
`smtp.uol.com.br`) e usa o par da casa: caixa na porta **993** (IMAPS) e saída na
porta **465** (SMTPS), os dois com TLS implícito.

O que o celular devolve é o **aceite** do pedido: `aceito` ou `repetido`, e o
motivo quando recusa. Não há aviso de entrega — o receptor não volta a dizer se o
SMS chegou ao destino, e o pedido fica registrado apenas na trilha local do
próprio celular.

## Plataforma e permissões

O aplicativo é feito em Java para Android. Ele precisa de permissão para enviar
SMS e usar a câmera durante o pareamento por QR code. A partir do Android 13,
também precisa de permissão para exibir notificações.

O app não solicita acesso às mensagens recebidas. O SMS enviado pode aparecer na
caixa de mensagens enviadas do próprio celular e segue as condições do plano do
chip.

## Compilar e testar

Use Java 17 e execute os comandos na raiz do repositório, em um terminal Windows:

```powershell
.\gradlew.bat lintDebug testDebugUnitTest
.\gradlew.bat assembleDebug
```

O primeiro comando roda análise e testes unitários; o segundo gera o APK de
depuração. Para assinatura, publicação e solução de problemas, siga as
[instruções de build](../BUILD.md).

## Esteira automatizada

A esteira em
[`.github/workflows/android.yml`](../.github/workflows/android.yml) roda análise
e testes nas alterações e também pode gerar pacotes de depuração ou de release.
As regras e os casos cobertos pelos testes estão na custódia interna da casa,
fora deste repositório público.

## Guias relacionados

- [Roteiro de campo do Gasparzinho 2](./validacao-de-campo-gasparzinho-2.md)
- [Arquivo de versões Android](./arquivo-de-versoes-android.md)
- [Funções e limites do aplicativo](../README.md)
- [Build e publicação](../BUILD.md)
- [Transparência técnica (releases, hashes, guardas)](../README_NERD.md)
- Cadernos de regras de teste e de status da aplicação: custódia interna da
  casa, fora deste repositório
