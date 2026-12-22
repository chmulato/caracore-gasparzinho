# Arquivo de versões Android

Este arquivo cataloga os APKs e AABs históricos preservados no repositório do
Gasparzinho. Os arquivos foram conferidos contra os digests das releases de
origem; o conteúdo não foi recompilado nem alterado.

| Versão | Estado da origem | Artefatos |
| --- | --- | --- |
| 1.2 | publicada | [APK](../releases/archive/android-v1.2/pdv-sms-enviar-1.2-release.apk), [AAB](../releases/archive/android-v1.2/pdv-sms-enviar-1.2-release.aab), [SHA256SUMS](../releases/archive/android-v1.2/SHA256SUMS.txt) |
| 1.3 | publicada | [APK](../releases/archive/android-v1.3/pdv-sms-enviar-1.3-release.apk), [AAB](../releases/archive/android-v1.3/pdv-sms-enviar-1.3-release.aab), [SHA256SUMS](../releases/archive/android-v1.3/SHA256SUMS.txt) |
| 1.4 | publicada | [APK](../releases/archive/android-v1.4/pdv-sms-enviar-1.4-release.apk), [AAB](../releases/archive/android-v1.4/pdv-sms-enviar-1.4-release.aab), [SHA256SUMS](../releases/archive/android-v1.4/SHA256SUMS.txt) |
| 1.5 | publicada | [APK](../releases/archive/android-v1.5/pdv-sms-enviar-1.5-release.apk), [AAB](../releases/archive/android-v1.5/pdv-sms-enviar-1.5-release.aab), [SHA256SUMS](../releases/archive/android-v1.5/SHA256SUMS.txt) |
| 1.6 | publicada | [APK](../releases/archive/android-v1.6/pdv-sms-enviar-1.6-release.apk), [AAB](../releases/archive/android-v1.6/pdv-sms-enviar-1.6-release.aab), [SHA256SUMS](../releases/archive/android-v1.6/SHA256SUMS.txt) |
| 1.7 | publicada | [APK](../releases/archive/android-v1.7/pdv-sms-enviar-1.7-release.apk), [AAB](../releases/archive/android-v1.7/pdv-sms-enviar-1.7-release.aab), [SHA256SUMS](../releases/archive/android-v1.7/SHA256SUMS.txt) |
| 2.0 | publicada em 13/12/2026, sem aviso automático de versão nova | [APK](../releases/archive/android-v2.0/pdv-sms-enviar-2.0-release.apk), [AAB](../releases/archive/android-v2.0/pdv-sms-enviar-2.0-release.aab), [SHA256SUMS](../releases/archive/android-v2.0/SHA256SUMS.txt) |

O Gasparzinho 2.0 foi publicado como release `android-v2.0` em 13/12/2026, com
quatro arquivos: APK, AAB, `SHA256SUMS.txt` e `CERT-FINGERPRINT-gaspar.txt`. O
APK guardado neste repositório tem o mesmo digest do arquivo publicado
(`f538042e1a70dd324eeec8b8ffe148610173c54c1f18f25debc0a6842c28f69b`); nada foi
recompilado. A cópia daqui continua arquivo histórico: o download de referência
é o da release.

Duas ressalvas valem para quem baixa o 2.0 hoje:

- **O aplicativo não avisa sozinho que existe versão nova.** O pacote do celular
  não entra no `latest.json` publicado — o manifesto no ar anuncia `windows-setup`
  e `linux-deb` —, então a troca é manual: baixar o APK de novo e instalar.
- **Quem está com build de depuração precisa desinstalar antes.** O Android recusa
  a instalação por cima quando a chave de assinatura muda, e o pareamento é refeito
  lendo o QR de novo na tela do Gaspar. Quem vem do 1.5, 1.6 ou 1.7 publicado,
  assinado pela mesma chave de lançamento, atualiza por cima sem perder o pareamento.

Nenhuma chave de assinatura, certificado ou arquivo de keystore faz parte deste
arquivo. A base ativa do computador continua o Gaspar 1.7.4; o pacote conjunto
Mascotes 2.0 tem marco em 18/06/2027.

O mascote alternativo preservado durante a separação está em
[`assets/archive/gasparzinho-variant.png`](../assets/archive/gasparzinho-variant.png);
o README usa a arte principal em `assets/gasparzinho.png`.
