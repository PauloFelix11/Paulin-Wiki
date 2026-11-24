# PaulinWiki

Enciclopédia pessoal no estilo das wikis Fandom, para Android: **Pessoas**, **Lugares** e **Mídias**.
Tudo fica guardado só no celular, com backup em arquivo `.zip`.

- Design: `docs/superpowers/specs/2026-11-24-paulinwiki-design.md`
- Plano: `docs/superpowers/plans/2026-11-24-paulinwiki.md`

## Instalar no celular

1. Copie `PaulinWiki-1.1.0.apk` para o celular e toque nele.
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

## Busca de capas e dados

Na edição de uma mídia, "Buscar capa e dados" procura pelo nome. Escolher o item certo baixa a
capa (se "Usar esta capa" estiver marcada) e preenche os campos públicos **vazios**: título
original, ano, gênero, direção/autor/artista/desenvolvedora, plataforma (jogos) e sinopse. Os
campos pessoais (nota, status, sentimentos, favoritos…) nunca são tocados.

| Tipo | Fontes | Detalhes | Chave? |
|---|---|---|---|
| Filmes | TMDB (se houver chave) → Wikipédia | TMDB em pt-BR; resumo da Wikipédia pt | TMDB opcional |
| Séries | TMDB (se houver chave) → TVmaze → Wikipédia | TMDB; gêneros e estreia do TVmaze | TMDB opcional |
| Jogos | Wikipédia → Steam | Steam em português (desenvolvedora, gêneros, plataformas) | não |
| Álbuns | iTunes (loja BR) → Wikipédia | iTunes (gênero, artista, ano) | não |
| Livros | Google Books → Open Library | descrição, autores, categorias | não |

**Por que "não responderam"?** A Wikipédia e o Google Books limitam acessos por IP, e nos dados
móveis o IP é compartilhado por muitos clientes. O app mostra o motivo real ("limite de acesso",
"demorou demais", "sem conexão"), tenta de novo uma vez e oferece "✨ Buscar com IA" quando há
chave da Anthropic. Com a chave grátis do TMDB, filmes e séries ficam confiáveis.

## Assistente de IA (Claude)

- Configure em **Configurações → Assistente de IA (Claude)** com uma chave criada em
  platform.claude.com (Configurações → API keys).
- **A API é paga à parte da assinatura do Claude**, com créditos pré-pagos no Console
  (Configurações → Cobrança). Os planos Max, Ultra e Team incluem créditos mensais de API.
- Modelo padrão: **Claude Haiku 5.5** (`claude-haiku-5-5`), opção **Claude Opus 5.5**
  (`claude-opus-5-5`). Preços: Haiku US$ 0,10/0,50 e Opus US$ 4/20 por milhão de tokens de
  entrada/saída; busca na web US$ 0,01 cada. A prévia mostra o custo de cada chamada.
- **"✨ Preencher com IA"** (edição):
  - Pessoas: organiza apenas as suas anotações, sem inventar nada nem buscar na web.
  - Lugares e Mídias: completa os dados públicos com busca na web; os campos pessoais saem só
    das anotações.
  - A prévia marca só os campos vazios; nada entra sem "Aplicar", e nada é salvo sem "Salvar".
- **Privacidade:** ao usar a IA, o texto da página e as anotações são enviados à Anthropic. As
  chaves ficam só no celular e não vão no backup.
- Implementação: SDK oficial `com.anthropic:anthropic-java` (`ai/ClaudeAssistant.kt`), testada
  com respostas simuladas (MockWebServer) — nenhum teste chama a API real.

## Links "Saiba mais"

Só o link da Wikipédia foi conferido de dentro do ambiente de desenvolvimento; os de Filmow,
AdoroCinema, Letterboxd, Metacritic, HowLongToBeat, IGDB, Last.fm, Discogs, Genius, Goodreads
e Google Livros seguem o formato público de busca de cada site. O Skoob é aberto por uma busca
`site:skoob.com.br` no Google. Se algum mudar, a URL fica em
`app/src/main/java/com/paulinwiki/domain/InfoLinks.kt`.
