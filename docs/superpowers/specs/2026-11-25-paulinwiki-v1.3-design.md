# PaulinWiki 1.3: Design

Data: 2026-11-25 · Status: **aprovado** (respostas de Paulin às três perguntas) · Base: v1.2.0

## 1. Pedidos e decisões

1. **Álbuns musicais:** saem "Trecho favorito" e "Sinopse". Ficam "Faixas favoritas", Sentimentos,
   Curiosidades e "Pessoas que me lembram".
2. **Personagens favoritos:** Paulin escolheu manter como está. O campo já existe em Jogos, Filmes,
   Séries e Livros. Nada muda.
3. **Gêneros como categorias** (Jogos e Álbuns), a partir do campo Gênero (texto livre):
   - Os gêneros saem do campo, separados por vírgula, ponto e vírgula ou barra. "RPG, Ação" vira
     "RPG" e "Ação". Iguais sem acento e sem maiúsculas contam como um só.
   - **Lista:** com o filtro Jogos ou Álbuns musicais ligado, aparece uma segunda fileira,
     "Gênero:", com os gêneros já usados nesse tipo. Um toque filtra a lista.
   - **Página:** cada gênero entra no rodapé "Categorias:" (como no Fandom) e abre a lista filtrada.
   - **Editor:** abaixo do campo Gênero, chips com os gêneros já usados nesse tipo. Um toque
     acrescenta o gênero ao campo.
4. **Menções com @** em Descrição/Sinopse, Sentimentos, Curiosidades, Personagens/Faixas
   favoritas e Momento favorito:
   - Ao digitar `@` e o começo de um nome, aparecem até 5 artigos. Escolher um insere
     `@[Título do artigo]` no texto. No editor, a menção fica em verde.
   - Na leitura, a menção aparece só como "Título do artigo", em verde sublinhado, e abre o artigo.
     Se o artigo não existir mais, vira texto comum.
   - Ao salvar, o app grava as menções como ligações (`LinkKind.MENCIONA`). O artigo citado ganha a
     seção **"Mencionado em"**, com quem o cita.
   - **Renomear** um artigo atualiza `@[Nome antigo]` para `@[Nome novo]` nos artigos que o mencionam.
   - Os resumos (cartões, artigo do dia) mostram o título sem `@[ ]`.

## 2. Fora do escopo

- Menções em campos curtos (Ocupação, Endereço…).
- Mudar dados antigos: um álbum que já tinha sinopse guarda o texto no banco e no backup, mas ele
  não aparece mais.

## 3. Versão

1.3.0 (versionCode 6), mesma chave.
