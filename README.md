# PaulinWiki

Enciclopédia pessoal no estilo das wikis Fandom, para Android: **Pessoas**, **Lugares** e **Mídias**.
Tudo fica guardado só no celular, com backup em arquivo `.zip`.

- Design: `docs/superpowers/specs/2026-11-24-paulinwiki-design.md`
- Plano: `docs/superpowers/plans/2026-11-24-paulinwiki.md`

## Instalar no celular

1. Copie `PaulinWiki-1.0.1.apk` para o celular e toque nele.
2. Se o Android pedir, permita "instalar apps desconhecidos" para o app que abriu o arquivo
   (Arquivos, Chrome, Drive…).
3. Versões novas instalam por cima e mantêm os dados, **desde que sejam assinadas com a mesma
   chave** (veja "Assinatura").

## Compilar

Requer JDK 17+ e o Android SDK (platform `android-37.2`, build-tools 37).

```bash
echo "sdk.dir=/caminho/para/android-sdk" > local.properties
./gradlew :app:testDebugUnitTest      # testes (JVM + Robolectric)
./gradlew :app:recordRoborazziDebug   # capturas de tela em app/build/outputs/roborazzi/
./gradlew :app:assembleRelease        # APK assinado em app/build/outputs/apk/release/
```

## Assinatura

A chave fica em `keystore/` (senhas em `keystore/keystore.properties`).
**Não perca esses arquivos:** sem a mesma chave, versões novas do app não instalam por cima da
anterior, e seria preciso desinstalar (perdendo o que não estiver no backup).

## Busca de capas

| Tipo | Fontes | Chave? |
|---|---|---|
| Filmes | TMDB (se houver chave) → Wikipédia | TMDB opcional |
| Séries | TMDB (se houver chave) → TVmaze → Wikipédia | TMDB opcional |
| Jogos | Wikipédia → Steam | não |
| Álbuns | iTunes (loja BR) → Wikipédia | não |
| Livros | Google Books → Open Library | não |

A Wikipédia é consultada em português (para entender o título brasileiro) e a imagem vem da
página em inglês, que tem os pôsteres. A chave grátis do TMDB é colocada em Configurações.

Respostas de exemplo em `app/src/test/resources/covers/`: iTunes, Steam, Open Library e
Wikipédia pt foram capturadas das APIs reais; TMDB, TVmaze, Google Books e Wikipédia en foram
escritas à mão seguindo a documentação. Uma checagem manual contra as APIs reais (álbum, jogo,
filme e livro) funcionou em 24/11/2026.

## Links "Saiba mais"

Só o link da Wikipédia foi conferido de dentro do ambiente de desenvolvimento; os de Filmow,
AdoroCinema, Letterboxd, Metacritic, HowLongToBeat, IGDB, Last.fm, Discogs, Genius, Goodreads
e Google Livros seguem o formato público de busca de cada site. O Skoob é aberto por uma busca
`site:skoob.com.br` no Google. Se algum mudar, a URL fica em
`app/src/main/java/com/paulinwiki/domain/InfoLinks.kt`.
