# PaulinWiki — Design

Data: 2026-11-24 · Status: aguardando aprovação

## 1. Intenção

Um app Android pessoal que funciona como **a enciclopédia da vida de Paulin**: cataloga pessoas,
lugares e mídias consumidas, com páginas no estilo das wikis da plataforma Fandom (infobox,
seções com títulos, sumário, galeria, categorias no rodapé). É um app de um usuário só, usado no
próprio celular, para guardar memórias, sentimentos e curiosidades sobre o que marcou essa vida.

Esta é a primeira versão. Outras categorias podem vir depois ("Vamos começar por Pessoas…"), então
o modelo de dados precisa aceitar novas categorias sem reescrita.

## 2. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- Três categorias, cada uma com subcategorias próprias e um layout de página próprio:
  Pessoas, Lugares e Mídias.
- Criar, editar e apagar páginas (artigos) com fotos tiradas da galeria do celular.
- Página inicial que permite navegar pelas categorias e mostra um **Artigo do dia**.
- Mídias: busca de capa pelo nome, links para sites de informação, nota de 0 a 10 com decimais,
  informações pessoais e ligação com páginas de Pessoas.
- Visual verde, branco e preto.
- Backup completo (dados + fotos) que pode ser exportado e importado.

**Não-objetivos (fora desta versão)**
- Sincronização na nuvem, login, vários usuários ou vários aparelhos ao mesmo tempo.
- Ler fotos da biblioteca do Google Fotos (a API do Google não permite mais desde 2025).
- Publicar na Play Store. O APK é instalado manualmente ("fontes desconhecidas").
- Versão para iPhone ou web.

**Anti-objetivos (seria um fracasso mesmo funcionando)**
- **Perder dados.** Fotos que somem porque o app guardou só um "atalho" para a galeria; uma
  atualização do app que não instala por cima da anterior e obriga a desinstalar; ou um backup
  que não restaura tudo.
- Exigir conta, cadastro ou internet para o uso normal. A internet só é usada na busca de capas
  e nos links externos.
- Ficar com cara de formulário de banco de dados em vez de cara de wiki.

## 3. Restrições

- **Plataforma:** Android, minSdk 26 (Android 8.0), target na API estável mais recente.
- **Compilação neste ambiente:** o SDK do Android vem de `dl.google.com`, que hoje está bloqueado
  pela rede do ambiente; Paulin aprova a liberação desse host. Não há KVM, então **não há
  emulador**: a verificação é por testes na JVM (incluindo Robolectric) e capturas de tela geradas
  sem emulador. O teste final é no celular de Paulin.
- **Este ambiente é temporário.** O código e a chave de assinatura precisam ficar num lugar
  durável (ver seção 10).
- **Interface toda em português do Brasil.** Datas no formato dd/mm/aaaa; nota com vírgula (8,7).

## 4. Abordagens consideradas

| Abordagem | Prós | Contras |
|---|---|---|
| **Nativo: Kotlin + Jetpack Compose + Room** (escolhida) | Padrão atual do Android; seletor de fotos do sistema; banco local robusto; APK leve | Precisa do SDK do Android (host bloqueado, liberável) |
| Flutter | APK real; abriria caminho para iOS | Mesmo SDK necessário; nenhuma vantagem para um app só de Android |
| App web instalável (PWA) | Não precisa do SDK | Dados no armazenamento do navegador, que o Chrome pode apagar; fere o anti-objetivo de não perder dados |

Paulin deixou a forma de construir por minha conta; a escolha do nativo é minha, pelos motivos acima.

**Decisões de Paulin:** dados guardados **só no celular**, com exportação e importação de backup.

## 5. Arquitetura

- Um módulo `app`, Kotlin, Jetpack Compose + Material 3, Navigation Compose.
- **Room** para o banco de dados; **DataStore** para as configurações (chave do TMDB).
- **Coil** para exibir imagens; **OkHttp** + **kotlinx.serialization** (JSON) para a busca de capas
  e para o arquivo de backup.
- ViewModels por tela sobre um repositório único (`WikiRepository`). Nada de injeção de
  dependências pesada: um `AppContainer` manual é suficiente.
- Todas as imagens (perfil, galeria, capas) são **copiadas para o armazenamento interno do app**
  (`filesDir/images/<uuid>.jpg`), reduzidas para no máximo 1600 px no maior lado, JPEG 85%,
  respeitando a rotação EXIF. Assim nenhuma foto depende da galeria do celular continuar igual.
  Apagar uma foto ou um artigo apaga os arquivos correspondentes.
- Fotos escolhidas pelo **seletor de fotos do Android** (`PickVisualMedia` / `PickMultipleVisualMedia`),
  que não pede permissão de armazenamento.

### 5.1 Modelo de dados

```
Article
  id (Long), category (PESSOA | LUGAR | MIDIA), title, imagePath?,
  description, feelings, trivia (uma curiosidade por linha),
  googlePhotosUrl?, createdAt, updatedAt
  + campos específicos (nulos quando não se aplicam), ver 6.x

ArticleSubcategory (articleId, subcategory)   — muitos-para-muitos
GalleryImage       (id, articleId, path, position, caption?)
ArticleLink        (fromId, toId, kind)         — kind: LEMBRA_PESSOA (mídia → pessoa)
Place.parentId     (coluna em Article: "Localizado em", aponta para outro Lugar)
```

- Subcategorias são valores fixos de um enum por categoria, guardados como texto, para facilitar
  criar novas categorias depois.
- Apagar uma pessoa remove os links que apontam para ela. Apagar um lugar que é "pai" de outros
  deixa os filhos sem pai (não apaga os filhos).
- Uma única tabela de artigos (com colunas específicas por categoria) foi escolhida por deixar a
  busca global, o artigo do dia e o backup simples. **[decisão minha]**

## 6. Categorias

Todas as páginas seguem o mesmo esqueleto Fandom (seção 7). O que muda é a infobox e as seções.

### 6.1 Pessoas

**Subcategorias:** IFTM, Família, UFU, Band, Obramax, Outros.
Uma pessoa pode estar em **mais de uma** (ex.: estudou no IFTM e depois na UFU); pelo menos uma é
obrigatória. **[decisão minha]**

**Infobox "Informações básicas"** (todos opcionais, texto livre, exceto onde indicado)
- Foto de perfil
- Nome completo, Apelido(s)
- Aniversário (dd/mm/aaaa, ano opcional; se tiver ano, a infobox mostra a idade)
- Cidade natal, Ocupação
- Relação comigo (ex.: amigo, prima, colega de trabalho)
- Primeira aparição (quando/onde conheci; nome emprestado das wikis de série) **[decisão minha]**

**Seções:** Descrição · Sentimentos · Curiosidades · Galeria · Aparições.
- **Galeria:** fotos do celular (grade; toque abre em tela cheia, com deslizar entre fotos) e um
  campo opcional "Álbum no Google Fotos" (link de álbum compartilhado). Na página, vira o botão
  "Abrir álbum no Google Fotos", que abre o app Fotos ou o navegador.
- **Aparições:** lista automática das mídias que marcaram essa pessoa em "Pessoas que me lembram"
  (o caminho inverso do link). **[decisão minha]**

### 6.2 Lugares

**Subcategorias (tipos):** Lugar, Bairro, Cidade, Estado, País. Um tipo por lugar.

**Infobox**
- Foto principal
- Tipo
- Localizado em (link para outro Lugar). A página mostra a trilha completa, ex.:
  Brasil › Minas Gerais › Uberaba › Bairro X. **[decisão minha]**
- Endereço (opcional). Se preenchido, vira o botão "Abrir no Maps".
- Primeira visita (texto livre)

**Seções:** Descrição geral · Sentimentos · Curiosidades · Galeria (igual à de Pessoas, com o link
do Google Fotos) · Lugares aqui (lista automática dos lugares localizados neste).

### 6.3 Mídias

**Subcategorias:** Filmes, Séries, Jogos, Álbuns musicais, Livros. Uma por mídia.

**Infobox**
- Capa / pôster
- Título (pt-BR), Título original, Ano, Gênero
- Criador, com rótulo por tipo: Direção (filme) · Criação (série) · Desenvolvedora (jogo) ·
  Artista (álbum) · Autor(a) (livro)
- Plataforma (só jogos: onde joguei)
- Status: Quero ver · Em andamento · Concluído · Abandonado **[decisão minha]**
- Consumido em (texto livre, ex.: "março de 2023")
- **Nota:** 0,0 a 10,0, opcional, com uma casa decimal. Na edição: um slider de 0,1 em 0,1 e
  botões − / + para ajuste fino, com o número grande na tela. Na infobox: "8,7 / 10" com uma barra
  verde.

**Seções**
- Sinopse / Descrição · Sentimentos · Curiosidades
- **Minha experiência:**
  - Personagens favoritos (filmes, séries, jogos, livros) / Faixas favoritas (álbuns)
  - Momento favorito (filmes, séries, jogos) / Trecho favorito (livros, álbuns)
  - **Pessoas que me lembram:** escolhidas numa lista com busca entre as páginas de Pessoas;
    aparecem como "chips" com foto, e tocar abre a página da pessoa.
- **Saiba mais:** botões que abrem os sites de informação (6.3.2).

#### 6.3.1 Busca de capa pelo nome

Na edição de uma mídia: "Buscar capa". O campo vem preenchido com o título; o app consulta as
fontes do tipo e mostra uma grade de resultados (imagem, título, ano). Ao tocar num resultado, a
imagem é baixada e salva no app, e os campos **vazios** (título original, ano, criador) são
preenchidos com os dados do resultado. Nada que já estava escrito é sobrescrito.

| Tipo | Fontes (em ordem) | Chave? |
|---|---|---|
| Filmes | TMDB `search/movie` em pt-BR (se houver chave) → iTunes Search (`media=movie`, `country=BR`) | TMDB: chave grátis, opcional |
| Séries | TMDB `search/tv` em pt-BR (se houver chave) → iTunes Search (`media=tvShow`, `entity=tvSeason`, `country=BR`) | idem |
| Jogos | Wikipédia pt e en (`pageimages` com `pilicense=any`) → Steam store search | não |
| Álbuns | iTunes Search (`entity=album`, `country=BR`, capa ampliada para 600×600) | não |
| Livros | Google Books (`volumes?q=`) → Open Library (busca + capas) | não |

- A chave do TMDB é digitada em Configurações. Sem ela, filmes e séries usam só o iTunes.
- Quando o resultado escolhido vem do TMDB, o ID é guardado para o link "Ver no TMDB" ir direto
  na página certa.
- Sempre existe a saída manual: "Buscar no Google Imagens" (abre o navegador com
  `"<título> poster"`, `capa do livro`, `capa do álbum` etc.) e "Escolher da galeria".
- Sem internet: mensagem clara ("Sem conexão; tente de novo ou escolha da galeria").

#### 6.3.2 Sites de informação ("Saiba mais")

Botões que abrem a busca pelo título em cada site, priorizando os que têm conteúdo em pt-BR:

| Tipo | Sites |
|---|---|
| Filmes | TMDB (pt-BR) · Filmow · AdoroCinema · Letterboxd · Wikipédia (pt) |
| Séries | TMDB (pt-BR) · Filmow · AdoroCinema · Wikipédia (pt) |
| Jogos | Wikipédia (pt) · Metacritic · HowLongToBeat · IGDB |
| Álbuns | Last.fm (pt) · Wikipédia (pt) · Discogs · Genius |
| Livros | Skoob · Goodreads · Google Livros · Wikipédia (pt) |

Para jogos e álbuns existem poucos sites de informação em português; os que não estão em pt-BR
entraram por serem as maiores referências. O construtor deve conferir se cada URL de busca
funciona antes de fixá-la.

## 7. Layout e navegação

### 7.1 Visual
- **Paleta:** fundo branco, texto preto, verde como cor de destaque (cabeçalhos de seção, links,
  botões, nota), preto nos cabeçalhos da infobox e na barra superior.
  Verde principal na faixa de `#1E8E3E`; a cor exata fica a critério do construtor, desde que
  tenha contraste AA sobre branco e sobre preto.
- Modo escuro segue o sistema: fundo preto, texto branco, mesmo verde. **[decisão minha]**
- Ícone do app: "PW" em branco/verde sobre fundo preto (ícone adaptativo vetorial).

### 7.2 Navegação
- **Barra inferior:** Início · Pessoas · Lugares · Mídias.
- **Barra superior:** logo "PaulinWiki", lupa (busca global), menu ⋮ → Configurações.

### 7.3 Início (como a página principal de uma wiki Fandom)
```
┌──────────────────────────────┐
│ ▓ PaulinWiki            🔍 ⋮ │  barra preta, logo verde
├──────────────────────────────┤
│ Bem-vindo à PaulinWiki       │
│ a enciclopédia da vida de    │
│ Paulin · 42 artigos          │
├──────────────────────────────┤
│ ★ ARTIGO DO DIA              │  card com borda verde
│ [foto]  Fulano de Tal        │
│         Pessoas › IFTM       │
│         "Primeiras linhas da │
│          descrição…"         │
│                  Ler artigo →│
├──────────────────────────────┤
│ NAVEGAR                      │
│ [Pessoas] [Lugares] [Mídias] │  cards com contagem
│  IFTM · Família · UFU · …    │  chips das subcategorias
├──────────────────────────────┤
│ EDITADOS RECENTEMENTE        │
│ • Uberaba          há 2 dias │
└──────────────────────────────┘
```
- **Artigo do dia:** sorteia uma categoria entre as que têm artigos e, dentro dela, um artigo.
  O sorteio usa a data como semente, então o artigo fica o mesmo o dia inteiro e muda à
  meia-noite. Sem artigos: card "Crie sua primeira página".

### 7.4 Lista de uma categoria
- Chips no topo: "Todos" + subcategorias.
- Grade de cards com imagem e título. Em Mídias, o card mostra a capa e um selo com a nota.
- Ordenação: A–Z por padrão; em Mídias também "Maior nota" e "Recentes".
- Botão flutuante "+ Nova página" (já vem com a subcategoria do chip selecionado).

### 7.5 Página de artigo (estilo Fandom, adaptado para celular)
```
┌──────────────────────────────┐
│ ← Pessoas › IFTM          ✎  │
│ Fulano de Tal                │  título grande
│ ──────────────────────────── │
│ ┌──────────────────────────┐ │
│ │▓▓ Fulano de Tal ▓▓▓▓▓▓▓▓│ │  infobox: cabeçalho preto
│ │      [ foto de perfil ]  │ │
│ │░ Informações básicas ░░░│ │  faixa verde
│ │ Apelido     Fulaninho    │ │
│ │ Aniversário 12/03/2001   │ │
│ │             (25 anos)    │ │
│ │ Relação     Amigo        │ │
│ └──────────────────────────┘ │
│ Conteúdo ▾                   │  sumário recolhível
│  1 Descrição  2 Sentimentos… │
│ Descrição                    │  título + linha verde
│ ──────────────────────────── │
│ texto…                       │
│ Curiosidades                 │
│ • uma por linha              │
│ Galeria                      │
│ [▢][▢][▢]  Abrir no Google…  │
│ Aparições                    │
│ [capa] Filme X               │
│ ──────────────────────────── │
│ Categorias: Pessoas · IFTM   │  rodapé, chips clicáveis
└──────────────────────────────┘
```
- No celular, a infobox fica acima do texto (como no Fandom mobile).
- Seções vazias não aparecem na leitura; na edição, todas aparecem.
- Curiosidades: cada linha digitada vira um item de lista.

### 7.6 Edição
- Tela de formulário dividida nas mesmas seções da página. Salvar e Cancelar no topo; sair com
  alterações não salvas pede confirmação.
- Apagar página: no menu da página, com confirmação.

### 7.7 Busca global
- Busca por título, apelidos, título original e texto da descrição, em todas as categorias.
  Resultados agrupados por categoria.

### 7.8 Configurações
- Chave do TMDB (com link "Como conseguir uma chave").
- **Exportar backup:** gera `paulinwiki-backup-AAAA-MM-DD.zip` (`data.json` + pasta `images/`) e
  abre o seletor de arquivos do Android, onde dá para escolher o Google Drive.
- **Importar backup:** escolhe um `.zip`, mostra quantos artigos o arquivo tem e, após confirmação,
  **substitui** todos os dados atuais. **[decisão minha: substituir é mais previsível que mesclar]**
- O `data.json` tem um campo `version` (começa em 1). A chave do TMDB não vai no backup.
- Sobre: versão do app.

## 8. Tratamento de erros e casos de borda
- Busca de capa: sem internet, tempo esgotado ou fonte fora do ar mostram mensagem e mantêm as
  outras fontes funcionando. Uma fonte com erro não derruba as outras.
- Link do Google Fotos inválido: o botão só aparece se o texto começar com `http`.
- Importação de backup corrompido ou de versão desconhecida: erro claro, **nada é apagado**. A
  importação monta tudo num lugar temporário e só troca os dados no final.
- Títulos repetidos são permitidos.

## 9. Testes e verificação
- **Testes na JVM:** sorteio do artigo do dia, formatação e leitura da nota, cálculo de idade,
  montagem das URLs dos sites e das buscas, leitura dos JSONs de cada fonte de capa (com respostas
  de exemplo salvas), ida e volta do backup (exportar → importar → dados iguais).
- **Robolectric:** DAOs do Room (inclusive as regras de apagar) e capturas de tela das telas
  principais (Início, lista, página de Pessoa, Lugar e Mídia, edição), que serão mostradas ao
  Paulin como prévia.
- Sem emulador neste ambiente; o teste final é instalar o APK no celular.

## 10. Entrega
- **APK assinado** enviado aqui na conversa, para instalar no celular.
- A **chave de assinatura** precisa ser sempre a mesma, senão as próximas versões não instalam por
  cima e seria preciso desinstalar (perdendo os dados que não estiverem no backup). A chave
  fica junto do código.
- O código-fonte, com a chave, precisa de um lugar durável, porque este ambiente é apagado:
  - **Preferido:** um repositório privado no GitHub de Paulin, criado vazio, para onde eu
    envio o código.
  - **Alternativa:** um `.zip` com o código e a chave enviado na conversa, para Paulin guardar
    e reenviar quando quiser evoluir o app.

## 11. O que fica a critério do construtor
- Versões exatas do Gradle, do AGP, do Kotlin e das bibliotecas.
- O tom exato do verde, a tipografia e os espaçamentos, dentro da seção 7.1.
- A organização dos pacotes e das telas em arquivos.
- Os textos de estado vazio e as mensagens de erro, em pt-BR.
- As URLs exatas de busca de cada site, conferidas antes de fixar.
