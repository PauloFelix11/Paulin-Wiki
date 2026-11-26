# PaulinWiki Web e sincronização com o Google Drive

O site fica em `web/` (React + Vite) e é publicado no GitHub Pages pelo workflow
`.github/workflows/web.yml` a cada push na branch `main` que mexa em `web/`.

O app do celular (1.11.0 ou mais novo) e o site guardam a wiki numa pasta **PaulinWiki**
do seu Google Drive (`data.json` + subpasta `images/`). Cada um sincroniza sozinho: ao
abrir, alguns segundos depois de cada mudança e ao sair. Se os dois mudarem ao mesmo
tempo, aparece a pergunta “Qual versão fica?”.

## 1. Publicar o site (uma vez)

1. Crie um repositório no GitHub e envie este projeto para a branch `main`.
2. No repositório: **Settings → Pages → Build and deployment → Source: GitHub Actions**.
3. Rode o workflow (aba **Actions → Site (GitHub Pages) → Run workflow**) ou faça um push.
4. O endereço fica `https://SEU-USUARIO.github.io/NOME-DO-REPOSITORIO/`.

## 2. Projeto no Google Cloud (uma vez, ~10 min)

O site e o app precisam ser do **mesmo projeto** para enxergarem a mesma pasta.

1. Abra <https://console.cloud.google.com/>, crie um projeto (ex.: “PaulinWiki”).
2. **APIs e serviços → Biblioteca →** procure **Google Drive API → Ativar**.
3. **APIs e serviços → Tela de consentimento OAuth (Google Auth Platform)**:
   - Tipo: **Externo**; nome do app: PaulinWiki; seu e-mail como suporte e contato.
   - **Escopos:** adicione `.../auth/drive.file` (só os arquivos criados pelo app).
   - **Público-alvo / Usuários de teste:** adicione o seu próprio e-mail do Google.
     (Em modo “Teste” só os usuários de teste entram; para uso pessoal não precisa publicar.)
4. **Credenciais → Criar credenciais → ID do cliente OAuth → Aplicativo da Web**:
   - Origens JavaScript autorizadas: `https://SEU-USUARIO.github.io`
   - (Para testar no computador: `http://localhost:5173` também.)
   - Copie o **ID do cliente** (termina em `.apps.googleusercontent.com`).
5. **Credenciais → Criar credenciais → ID do cliente OAuth → Android**:
   - Nome do pacote: `com.paulinwiki`
   - Impressão digital SHA-1 da chave de assinatura do app:
     `D4:14:88:18:83:02:D0:02:CA:FD:43:83:0F:AD:9E:55:3E:B6:1F:7A`
   - O app não precisa de nenhum ID copiado: o Google reconhece o app pelo pacote + SHA-1.

## 3. Ligar o ID de cliente ao site

Escolha um:

- **Recomendado:** no GitHub, **Settings → Secrets and variables → Actions → Variables →
  New repository variable**: nome `GOOGLE_CLIENT_ID`, valor = o ID do passo 2.4. Rode o
  workflow de novo. (O ID não é segredo; ele vai no `config.json` do site.)
- Ou, no próprio site: **Configurações → ID de cliente do Google**, cole e salve
  (fica só naquele navegador).

## 4. Primeira sincronização

1. No celular: **Configurações → Sincronizar com o Google Drive → Conectar ao Google Drive**,
   escolha a conta e permita. O celular envia tudo (páginas e fotos) para o Drive.
2. No site: **Configurações → Conectar ao Google Drive**. Como o site está vazio, ele baixa
   tudo do Drive.
3. Pronto: daí em diante, mudanças num lado aparecem no outro sozinhas.

## Limitações do site

- O login do Google no navegador dura 1 hora; depois disso aparece uma faixa
  “Sincronizar” — um toque renova.
- Avisos de aniversário no site só aparecem com o site aberto (no celular, chegam sempre).
- Jogos: a Steam não permite acesso pelo navegador, então o site usa a RAWG (com chave)
  e a Wikipédia.
- As chaves (Anthropic, TMDB, RAWG) não vão para o Drive: configure em cada aparelho.

## Chave de assinatura do app

A chave `keystore/` **não** fica no git (está no `.gitignore`). Guarde a cópia que você
recebeu num lugar seguro: sem ela não dá para publicar atualizações do app que instalem
por cima da versão atual, e o SHA-1 acima deixaria de valer.
