# PaulinWiki Web e sincronização pelo Drive: Design

Data: 2026-11-26 · Base: Android 1.10.0

Decisões de Paulo:
- Hospedagem no GitHub Pages.
- Sincronização automática pelo Google Drive.
- Conta GitHub própria.

## 1. O site

- **Pilha:** PWA em React + TypeScript (Vite), estático, publicado no GitHub Pages por um GitHub Action.
- **Escopo:** as mesmas categorias, subcategorias, funções e o mesmo visual arcade do app:
  - Fontes Orbitron e Exo 2.
  - Verde neon, cantos chanfrados, brilho de tubo e scanlines.
- **Dados:** ficam no navegador (IndexedDB), no mesmo formato do backup do app (`data.json` + `images/`).
  - Nada pessoal vai para o GitHub: o repositório só tem o código.
- **Chaves de API** (Anthropic, TMDB, RAWG): ficam no `localStorage` do navegador. Não vão para o Drive nem para o GitHub.
- **Fontes de capa no navegador:** só as que permitem acesso do navegador (CORS):
  - TMDB, Wikipédia, TVmaze, iTunes, RAWG, Google Books, Open Library e BrasilAPI.
  - A Steam não permite: no site, jogos usam RAWG e Wikipédia.
- **Aniversários:** o site mostra a aba e avisa (Notification API) quando está aberto no dia.
  - Avisos com o site fechado dependem de um servidor, que não existe aqui: o celular continua fazendo isso.

## 2. Sincronização (celular ⇄ Drive ⇄ site)

- **No Drive**, uma pasta `PaulinWiki` criada pelo próprio app/site, com o escopo `drive.file`, que dá acesso só ao que o app criou. Dentro dela:
  - `data.json`: o mesmo JSON do backup.
  - `images/`: uma foto por arquivo, com o mesmo nome usado no celular.
- **Autenticação:** celular e site usam o mesmo projeto do Google Cloud. O `drive.file` vale por projeto, então os dois enxergam a mesma pasta.
  - Site: Google Identity Services (token no navegador).
  - Celular: `AuthorizationClient` do Google Play services.
- **Algoritmo**, igual nos dois lados. Cada aparelho guarda a `version` do `data.json` no Drive da última sincronização e um hash dos dados locais naquele momento.

  | Drive mudou? | Este aparelho mudou? | O que acontece |
  |---|---|---|
  | Não | Não | Nada. |
  | Sim | Não | Baixa: fotos que faltam, depois os dados. |
  | Não | Sim | Envia: fotos novas, depois os dados. Apaga do Drive as fotos que nenhum dado usa. |
  | Sim | Sim | Conflito: pergunta o que manter ("deste aparelho" ou "do Drive"). |

  - **Primeira vez:**
    - Drive vazio: envia.
    - Aparelho vazio: baixa.
    - Os dois com dados: pergunta o que manter.
- **Quando sincroniza:**
  - **Celular:**
    - Ao abrir.
    - Uns segundos depois de cada alteração (WorkManager, com rede).
    - Ao sair do app.
  - **Site:**
    - Ao abrir.
    - Uns segundos depois de cada alteração.
    - Ao esconder a aba.

## 3. Mudanças no app Android (1.11.0)

- **Configurações:**
  - "Sincronizar com o Google Drive": conectar e desconectar.
  - Última sincronização e botão "Sincronizar agora".
- **Conflito:** um aviso com as duas opções.
- **A chave de assinatura sai do repositório Git** antes da publicação.
  - Paulo recebe o arquivo da chave para guardar.
  - O GitHub não recebe a chave.

## 4. Configuração que só Paulo pode fazer

- **GitHub:**
  - Conectar o GitHub ao claude.ai.
  - Criar o repositório e informar `usuario/repositório`.
- **Google Cloud:**
  - Projeto com a Drive API.
  - Tela de consentimento em modo "Teste", com o próprio e-mail como testador.
  - Um ID de cliente "Aplicativo da Web", com origem `https://<usuario>.github.io`.
  - Um ID de cliente "Android", com o pacote `com.paulinwiki` e o SHA-1 da chave de assinatura.
