<p align="center">
  <img src="assets/gasparzinho.png" alt="Gasparzinho" width="150">
</p>

# Gasparzinho

### O app que envia pelo celular os SMS pedidos no computador

O Gasparzinho trabalha junto com o Gaspar no computador. Quando o programa de
vendas da loja pede um SMS, o Gaspar entrega o pedido ao celular pela rede Wi-Fi
da loja — ou pela caixa de e-mail da loja, quando o celular está fora dela. O
celular envia a mensagem usando o chip e guarda o pedido na sua trilha local.

## Licença e Propriedade Intelectual

O **Gasparzinho** é o nó mobile local do sistema Cara Core: o aplicativo de
celular que recebe, pela rede Wi-Fi da loja ou pela caixa de e-mail, os pedidos
enviados pelo **Gaspar** — o programa que roda no computador da loja — e dispara
as mensagens pelo chip do celular.

Este software é distribuído sob a licença **GNU General Public License v3.0 ou
posterior (GPL-3.0-or-later)**. Qualquer redistribuição ou modificação
distribuída deve manter o código-fonte aberto sob a mesma licença — o texto
integral está no arquivo [LICENSE](LICENSE).

**Aviso de Marca:** *CaraCore Gasparzinho* é uma denominação de software
utilitário mobile desenvolvida e mantida pela **Cara Core Informática**. O
projeto, seu nome e sua identidade visual própria são voltados exclusivamente
à engenharia de software local-first e não possuem qualquer vínculo,
afiliação, endosso ou relação com personagens, obras audiovisuais ou marcas
registradas de terceiros.

Desenvolvido e mantido por **Cara Core Informática**.

Vitrine oficial de downloads: https://download.caracore.com.br

## Como começar

1. Instale e abra o aplicativo em um celular Android 7.0 ou mais novo.
2. Permita o envio de SMS e o uso da câmera para ler o QR de pareamento. No
   Android 13 ou mais novo, permita também as notificações.
3. Conecte o celular e o computador à mesma rede Wi-Fi e deixe o Gaspar aberto.
4. No Gaspar, abra **Celular / SMS**, escolha **Parear celular** e leia o QR
   code com o aplicativo. O QR traz a chave da loja; na sequência, o computador
   entrega a caixa de e-mail pelo mesmo canal. O celular grava tudo sozinho e
   passa a escutar — o dono não digita nada.
5. Com o Wi-Fi da loja ligado, o celular recebe os pedidos pela rede local. Com
   ele desligado, ele busca os mesmos pedidos na caixa de e-mail que o computador
   configurou. O celular reconhece o pedido repetido e não envia duas vezes.

## O que é bom saber

- O SMS sai pelo chip do celular e pode ser cobrado conforme o plano da loja.
- O celular e o computador conversam pela rede da loja; o envio não passa por
  um servidor de internet.
- O aplicativo não lê as mensagens recebidas no celular.
- O limite é de até 300 mensagens por dia no aparelho.
- O celular é receptor: ele envia e anota o pedido na sua trilha local, sem
  devolver aviso ao computador por canal nenhum.

## Baixar e tirar dúvidas

O pacote deste aplicativo ainda não foi publicado neste repositório; a vitrine
oficial de downloads é https://download.caracore.com.br.
O passo a passo de uso está no guia [SMS no dia a dia](https://wiki.caracore.com.br/gaspar/sms.html), e os detalhes sobre dados e privacidade estão em [Segurança e privacidade](https://wiki.caracore.com.br/gaspar/privacidade.html).

Para build, testes e estrutura do projeto, consulte a
[documentação técnica](BUILD.md).
