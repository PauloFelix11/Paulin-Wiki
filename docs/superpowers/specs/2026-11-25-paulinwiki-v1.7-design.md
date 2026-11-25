# PaulinWiki 1.7: Design

Data: 2026-11-25 · Base: v1.6.0

## 1. Página especial de Paulo (Pessoas)

- **Uma página só**, marcada como "dona" da wiki (`isOwner`).
  - Na aba Pessoas aparece no topo, num cartão "★ Sua página". Ela não entra na grade comum.
  - Se ainda não existir, o cartão mostra "Criar sua página". O título já vem como "Paulo" e pode ser editado.
  - Não precisa de grupo (IFTM, UFU…).
- **Campos diferentes dos de uma pessoa comum**:

  | Parte | Campos |
  |---|---|
  | Infobox | Nome completo, Apelidos, Aniversário, Cidade natal, Ocupação. Sem "Relação comigo" e sem "Primeira aparição". |
  | Quem eu sou | O campo de descrição da página. |
  | Autoavaliação | Qualidades, Pontos a melhorar, Sonhos e objetivos, Fase atual. |
  | Pessoas favoritas | Campo de texto. |
  | Mídias favoritas | Filmes, Séries, Jogos, Álbuns musicais, Livros. Cada mídia mostra também os artigos daquele tipo marcados com ★ na wiki. |
  | Anotações e Curiosidades | Dois campos separados. |
  | Galeria | Fotos e legendas, como nas outras pessoas. |
  | Mencionado em | As páginas que citam a página de Paulo. |

- **Menções e IA**:
  - Todos os campos de texto aceitam @menções.
  - O "✨ Preencher com IA" cobre todos os campos.
  - A IA usa só as anotações (como em Pessoas) e pode citar artigos existentes com `@[Título]`.
- **Armazenamento**: os campos novos ficam num mapa `extras` (JSON) no artigo, que também entra no backup.

## 2. Favoritos

- **Página do artigo**: uma ★ no topo marca e desmarca o favorito.
  - Favoritar não muda a data de edição da página.
- **Cartões**: um selo ★ no canto.
- **Listas**: em cada categoria, o chip "★ Favoritos" filtra a lista. Ele funciona junto com o filtro de tipo ou grupo e com o de gênero.

## 3. Apresentação dos grupos IFTM, UFU, Obramax e Band

- **Onde aparece**: com o filtro do grupo ligado na aba Pessoas, o topo da lista mostra um cartão com:
  - uma foto larga do lugar (16:9);
  - uma descrição breve, com @menções;
  - o botão "Editar".
- **Edição** (numa janela):
  - **Foto**: "Buscar no Google Imagens" (abre o navegador), "Escolher da galeria" ou "✨ Buscar foto com IA".
    - A busca com IA faz uma pesquisa na web e mostra até 6 fotos para escolher.
  - **Descrição**:
    - Campo com @menções.
    - Botão "✨ Gerar descrição com IA", com uma instrução opcional (ex.: "Band é minha banda de rock").
    - A geração pesquisa na web e cita artigos existentes.
- **Armazenamento**: tabela `group_intros`, que também entra no backup, junto com as fotos.

## 4. Banco

- **Versão 3.**
- **Migração 2 → 3**:
  - Novas colunas em `articles`: `favorite`, `isOwner` e `extras`.
  - Nova tabela `group_intros`.
- Os backups antigos continuam abrindo.

## 5. Versão

1.7.0 (versionCode 11).
