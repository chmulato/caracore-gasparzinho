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
2. O computador e o celular trocam o pedido pela rede Wi-Fi local.
3. O aplicativo envia o SMS pelo chip e devolve o resultado ao computador.

O envio não usa um servidor de internet como intermediário. O celular precisa
estar ligado à mesma rede local e pareado com o Gaspar.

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
As regras e os casos cobertos pelos testes estão em
[REGRAS-TESTES.md](../REGRAS-TESTES.md).

## Guias relacionados

- [Roteiro de campo do Gasparzinho 2](./validacao-de-campo-gasparzinho-2.md)
- [Arquivo de versões Android](./arquivo-de-versoes-android.md)
- [Funções e limites do aplicativo](../README-PDV-SMS.md)
- [Build e publicação](../BUILD.md)
- [Regras de testes](../REGRAS-TESTES.md)
- [Estado atual e limitações conhecidas](../STATUS_ATUAL.md)
