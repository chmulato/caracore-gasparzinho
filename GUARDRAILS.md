# GUARDRAILS — contrato compartilhado anti-lock-in

> Arquivo neutro e versionado, legível por qualquer ferramenta ou agente de IA. Replica os guardrails transversais da Cara Core Informática (CNPJ 23.969.028/0001-37) para que a fronteira não dependa da memória de uma IDE. Este arquivo convive com o `AGENTS.md` local da oficina e não substitui as regras próprias dela. Divergência com o Dono do Negócio se reporta, não se reescreve sozinho.

## 1. Papel deste repositório

- **Superfície:** oficina do app Android do Gaspar (`caracore-gasparzinho`) — frente **Gasparzinho Builder**.
- **Cerca:** código-fonte Android, testes, scripts de build e documentação técnica interna (`BUILD.md`, especificações). A loja do Gaspar não mora aqui.

## 2. Separação de superfícies (vitrine × aplicação)

- **Site Builder** — responsável exclusivo por vitrines, páginas comerciais e técnicas públicas (`docs/`, `docs/index.html`, `docs/tecnico.html`), site institucional (`caracore-site`), loja (`caracore-loja`), wiki (`caracore-wiki`), portal Retrô e blogs. Proibido alterar código-fonte de aplicação, testes ou rotinas internas de build.
- **Product Builders** (`Eco Builder`, `Gasparzinho Builder`, `Gaspar Builder`, `Ink Builder`, `PDV Builder`, `RU Builder`, `CSO Transport Builder`, `CSO Frota Builder`, `Hub Builder`) — responsáveis exclusivos por código-fonte, testes, scripts de build e documentação técnica interna (`BUILD.md`, especificações internas) do respectivo produto. Proibidos de editar, criar, mover, apagar ou executar `git add` em vitrines, lojas, wiki ou `docs/` de superfície pública.
- Conflito de fronteira se resolve pelo dono da cerca do repositório, nunca por costume da ferramenta.

## 3. Regra de parada (break) e isolamento

- Ao detectar arquivo modificado ou não rastreado fora da própria cerca: **parar**. Não reverter, não comitar, não apagar o trabalho alheio; reportar ao Dono do Negócio.
- Manter os demais repositórios com `0` alterações e nunca usar `git add .` nem `git add -A`; só caminhos explícitos entram no lote.
- Proibido `git reset --hard`, `git clean`, `--force` e qualquer reescrita de história publicada.

## 4. Segredos e releases

- Proibido criar tags, publicar ou promover releases, alterar `latest.json` ou o canal de atualização sem autorização explícita.
- Proibido acessar `E:\CC_KEYS`, cofres de chaves e ambientes de produção sem autorização explícita.
- Correção de artefato publicado se faz publicando versão nova; nunca se troca o asset de uma release existente.

## 5. Evidência acima de opinião

- Sem medição (`arquivo:linha`, constante, endpoint, digest) não é fato; documento de memória não é prova de código.
- Estado antes do adjetivo: `publicado`, `pré-release`, `em homologação` ou `roadmap`; data futura só como "planejado para".
- Alegação vencida se corrige no lugar, datada; não se apaga o registro anterior.

## 6. Regra cognitiva

- No máximo **5 a 6 frentes ativas** ao mesmo tempo; acima disso o Dono do Negócio corta.
- Toda entrega encerra com **Resumo de Balcão** de até **3 frases** objetivas.
- Higiene de arquivo: UTF-8 sem BOM, sem `U+FFFD`, EOL limpo, `git diff --check` aprovado e mensagem de commit em ASCII puro.

## 7. Git desta oficina

- Branch de trabalho: `master`. Fluxo: editar a própria cerca, validar, `git add <caminho explícito>`, commit descritivo e `git push` para o remoto correspondente.
- Push é passo explícito e autorizado por pedido; tags e releases ficam fora do fluxo comum.
