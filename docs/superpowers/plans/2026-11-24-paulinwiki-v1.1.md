# PaulinWiki 1.1 — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Corrigir o "Sem conexão" da busca de capas, preencher dados públicos das mídias a partir de bancos gratuitos e adicionar o assistente Claude (Haiku 5.5 por padrão) para preencher campos dos artigos.

**Architecture:** As falhas de cada fonte de capa passam a ser classificadas (`SourceFailure`) e a mensagem reflete o motivo. Um `DetailsFetcher` busca os detalhes do item escolhido. O `ClaudeAssistant` usa o SDK oficial `anthropic-java` (endpoint beta, para permitir o fallback do Opus) com uma ferramenta própria `strict` e a busca na web do servidor. A UI ganha a janela "Preencher com IA", com prévia e seleção por campo.

**Tech Stack:** o da 1.0 + `com.anthropic:anthropic-java` (3.13.0) + `com.squareup.okhttp3:mockwebserver3` (testes).

**Spec:** `docs/superpowers/specs/2026-11-24-paulinwiki-v1.1-design.md` (base: `docs/superpowers/specs/2026-11-24-paulinwiki-design.md`)

## Global Constraints

- Modelos, com os IDs exatos: padrão `claude-haiku-5-5`; opção `claude-opus-5-5`. Nunca enviar `budget_tokens`, `thinking: disabled`, `temperature`/`top_p`/`top_k` nem prefill.
- Busca na web, com `max_uses` 3: `web_search_20250305` no Haiku 5.5 e `web_search_20260209` no Opus 5.5. Nunca em Pessoas.
- O `fallbacks: "default"` (beta `server-side-fallback-2026-07-01`) vai **só** nas requisições do Opus 5.5.
- A IA só altera campos de texto do artigo: nunca `parentId`, links, `imagePath` ou subcategorias. Por padrão, só os campos vazios ficam selecionados.
- A Parte B nunca toca em campos pessoais: `ratingTenths`, `status`, `consumedAt`, `feelings`, `favorites`, `favoriteMoment` e as pessoas ligadas.
- As chaves (TMDB e Anthropic) e o modelo escolhido não vão no backup.
- Nenhum teste chama a API real da Anthropic. Os testes usam o MockWebServer.
- Textos da interface em pt-BR. Custo em US$ com 4 casas (`US$ 0,0021`).
- Preços: Haiku 5.5 US$ 0,10/0,50 e Opus 5.5 US$ 4/20 por milhão de tokens de entrada/saída; busca na web US$ 0,01 cada.
- Versão final 1.1.0 (versionCode 3), mesma keystore.

## Review Focus

1. **Resposta da IA com valor inválido** (status fora da lista, nota "11", chave de campo inexistente): o valor é ignorado, sem quebrar o app. → Task 4.
2. **Notas vazias em Pessoas:** o app não chama a API e pede as anotações. A requisição de Pessoas nunca leva busca na web. → Tasks 4 e 6.
3. **Descrições com HTML ou entidades** (Steam, Google Books): o texto chega limpo ao campo. → Task 2.
4. **Detalhes falham depois que a capa foi escolhida:** a capa e os dados da lista valem mesmo assim, com o aviso "Não foi possível buscar os detalhes". → Task 3.
5. **Rede cai no meio do pedido à IA:** aparece "Sem conexão com a internet", e as anotações digitadas continuam na janela. → Task 6.

---

## Estrutura de arquivos

```
app/src/main/java/com/paulinwiki/
  covers/SourceFailure.kt        FailureKind, SourceFailure, HttpStatusException, classify()
  covers/HttpFetcher.kt          (mod) timeouts 15/20 s, HttpStatusException com Retry-After
  covers/CoverSearch.kt          (mod) failures + uma nova tentativa
  covers/CoverSource.kt          (mod) CoverResult.sourceId
  covers/*Source.kt              (mod) preenchem sourceId; Open Library pede o campo `key`
  covers/MediaDetails.kt         MediaDetails, DetailsParsers, DetailsFetcher
  ai/AiModel.kt                  AiModel, AiSettings, custo
  ai/AiFields.kt                 AiField + campos por categoria
  ai/ClaudeAssistant.kt          AiFiller, AiCoverFinder, ClaudeAssistant, AiError, AiFillResult
  ai/Prompts.kt                  prompts de sistema em pt-BR
  ui/edit/CoverSearchViewModel.kt  (mod) mensagens, detalhes, busca com IA
  ui/edit/CoverSearchSheet.kt      (mod) "Buscar capa e dados", "Usar esta capa", "Buscar com IA"
  ui/edit/EditArticleViewModel.kt  (mod) applyChoice
  ui/edit/AiFillViewModel.kt, ui/edit/AiFillSheet.kt
  ui/edit/EditArticleScreen.kt     (mod) botão "✨ Preencher com IA"
  data/settings/SettingsStore.kt   (mod) anthropicKey, aiModel
  ui/settings/*                    (mod) seção do assistente
app/src/test/resources/details/   fixtures dos detalhes
app/src/test/resources/claude/    respostas da Messages API usadas como exemplo
```

---

### Task 1: Classificar falhas das fontes e mensagens verdadeiras (Parte A)

**Files:**
- Create: `covers/SourceFailure.kt`
- Modify: `covers/HttpFetcher.kt`, `covers/CoverSearch.kt`, `ui/edit/CoverSearchViewModel.kt`, `ui/edit/CoverSearchSheet.kt`, `PaulinWikiApp.kt`
- Test: `covers/SourceFailureTest.kt`, `covers/CoverSearchTest.kt` (mod), `ui/edit/CoverSearchViewModelTest.kt` (mod)

**Interfaces:**
- Produces:
  - `enum class FailureKind(val label: String) { OFFLINE("sem conexão"), LIMITE("limite de acesso"), DEMOROU("demorou demais"), ERRO("erro") }`
  - `data class SourceFailure(val source: String, val kind: FailureKind, val retryAfterSeconds: Long? = null)`
  - `class HttpStatusException(val code: Int, val retryAfterSeconds: Long?) : IOException("HTTP $code")`
  - `fun classify(source: String, e: Throwable): SourceFailure`: `UnknownHostException`/`ConnectException`/`NoRouteToHostException` ⇒ OFFLINE; `HttpStatusException` 429/403 ⇒ LIMITE (com o retry-after); `SocketTimeoutException`/`InterruptedIOException` ⇒ DEMOROU; o resto ⇒ ERRO.
  - `CoverSearchResult(results, failures: List<SourceFailure>, sources: List<String>)` mantém `failedSources: List<String>` (derivado), `allFailed` e o novo `offline: Boolean` (todas as falhas são OFFLINE).
  - `CoverSearch(fetcher, tmdbKey, retryDelay: suspend (Long) -> Unit = { delay(it * 1000) })`
  - `CoverUiState.Results(items: List<CoverResult>, failures: List<SourceFailure>)`; `CoverUiState.Error(message: String)`
  - `CoverSearchViewModel(search, downloader, images, hasTmdbKey: suspend () -> Boolean = { false }, isOnline: () -> Boolean = { true })` com `val tmdbHint: StateFlow<Boolean>`
  - `fun failureSummary(failures: List<SourceFailure>): String` → `"Wikipédia (limite de acesso), Google Books (limite de acesso)"`

- [ ] **Step 1: Testes que falham**
  - `SourceFailureTest`: `classify("X", UnknownHostException())` ⇒ OFFLINE; `classify("X", HttpStatusException(429, 30))` ⇒ LIMITE e `retryAfterSeconds == 30`; `HttpStatusException(403, null)` ⇒ LIMITE; `SocketTimeoutException()` ⇒ DEMOROU; `HttpStatusException(500, null)` ⇒ ERRO; `SerializationException("x")` ⇒ ERRO.
  - `CoverSearchTest.rateLimitedThenOk_retriesOnce`: o fetcher lança `HttpStatusException(429, 2)` na primeira chamada à Wikipédia e responde na segunda ⇒ há resultados, `failures` vazio, `retryDelay` chamado com 2.
  - `CoverSearchTest.longRetryAfter_noRetry`: 429 com retry-after 30 ⇒ uma única requisição e falha LIMITE.
  - `CoverSearchTest.timeout_retriesOnce`.
  - `CoverSearchViewModelTest.allSourcesRateLimited_isNotReportedAsOffline` (**reproduz o bug**): todas as fontes de FILME lançam `HttpStatusException(429, 30)` ⇒ `Error.message` não contém "Sem conexão" e contém "Wikipédia (limite de acesso)".
  - `CoverSearchViewModelTest.offline_saysNoInternet`: `isOnline = { false }` ou todas as falhas `UnknownHostException` ⇒ `Error("Sem conexão com a internet.")`.
  - `CoverSearchViewModelTest.tmdbHint_forFilmsWithoutKey`: FILME com falhas e `hasTmdbKey = { false }` ⇒ `tmdbHint.value == true`; com chave ⇒ false; LIVRO ⇒ false.
  - Atualizar os testes existentes que usam `failedSources`/`Results(items, failedSources)`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "com.paulinwiki.covers.*" --tests "com.paulinwiki.ui.edit.CoverSearchViewModelTest"` → FAIL (símbolos ausentes; o teste do bug falha porque a mensagem é "Sem conexão…").
- [ ] **Step 3: Implementar.** Timeouts: conexão 15 s, leitura 20 s. O `OkHttpFetcher` lança `HttpStatusException(code, header Retry-After como segundos)`. No `CoverSearch`, por fonte: tenta; se a falha for DEMOROU, ou LIMITE com retry-after ≤ 3, espera `retryDelay(retryAfter ?: 1)` e tenta de novo uma vez. Mensagens do ViewModel:
  - `offline` ou `!isOnline()` ⇒ `"Sem conexão com a internet."`;
  - todas falharam por outro motivo ⇒ `"As fontes não responderam agora: ${failureSummary}. Tente de novo em alguns segundos."`;
  - falha parcial ⇒ o aviso da janela muda para `"Algumas fontes não responderam: ${failureSummary}"`;
  - com `tmdbHint`, a janela mostra `"Dica: a chave grátis do TMDB (Configurações) deixa a busca de filmes e séries mais confiável."`.
  O `AppContainer` passa `isOnline` (via `ConnectivityManager.activeNetwork` com `NET_CAPABILITY_INTERNET`) e `hasTmdbKey`.
- [ ] **Step 4:** Os mesmos testes → PASS; depois a suíte inteira `./gradlew :app:testDebugUnitTest` → PASS.
- [ ] **Step 5:** Commit `fix: report real cover-source failures instead of "sem conexão"; retry once`.

---

### Task 2: Detalhes do item escolhido (Parte B, dados)

**Files:**
- Create: `covers/MediaDetails.kt`
- Modify: `covers/CoverSource.kt` (`CoverResult.sourceId: String? = null`), cada `*Source.kt` (preenche `sourceId`), `OpenLibrarySource` (`fields=key,title,author_name,first_publish_year,cover_i`)
- Test: `covers/DetailsParsersTest.kt`, `covers/DetailsFetcherTest.kt`, fixtures em `src/test/resources/details/`

**Interfaces:**
- Consumes: `CoverResult`, `HttpFetcher`, `CoverRequest`, `TmdbSource` (regras de chave da Task 5 da 1.0).
- Produces:
  - Formatos de `sourceId`: TMDB `"movie:598"` / `"tv:1396"`; Steam `"367520"`; iTunes `"1473446573"` (collectionId); Google Books `"<volume id>"`; Open Library `"/works/OL…W"`; TVmaze `"169"`; Wikipédia `"pt:<título>"` ou `"en:<título>"`.
  - `data class MediaDetails(val description: String? = null, val genre: String? = null, val creator: String? = null, val originalTitle: String? = null, val year: String? = null, val platform: String? = null)`
  - `object DetailsParsers { fun tmdb(body: String, tv: Boolean): MediaDetails; fun steam(body: String, appId: String): MediaDetails; fun itunes(body: String): MediaDetails; fun googleBooks(body: String): MediaDetails; fun openLibraryWork(body: String): MediaDetails; fun tvmaze(body: String): MediaDetails; fun wikipediaSummary(body: String): MediaDetails; fun plainText(html: String): String }`
  - `class DetailsFetcher(fetcher: HttpFetcher, tmdbKey: suspend () -> String?)` com `suspend fun details(result: CoverResult): MediaDetails?` (null quando a fonte não tem detalhes ou falta `sourceId`; lança a exceção da rede para o chamador decidir)

- [ ] **Step 1: Fixtures.**
  - Capturar das APIs reais (curl): Steam `appdetails?appids=367520&l=brazilian&cc=BR`; iTunes `lookup?id=1473446573&country=BR`; Open Library: a busca "Dom Casmurro" com o campo `key`, depois `works/<key>.json`.
  - Escrever à mão, no formato documentado: TMDB `movie/598` com `credits` e `tv/1396` com `created_by`; Google Books `volumes/<id>` com `description` em HTML; TVmaze `shows/169`; Wikipédia REST `page/summary` pt (`{"title":…,"extract":…}`).
- [ ] **Step 2: Testes que falham**
  - `DetailsParsersTest`:
    - `tmdb_movie` ⇒ `creator` = nomes da equipe com `job == "Director"` unidos por ", ", `genre` = `genres[].name` unidos por ", ", `description` = `overview`, `originalTitle`, `year == "2002"`;
    - `tmdb_tv` ⇒ `creator` de `created_by`;
    - `steam` ⇒ `creator == "Team Cherry"`, `genre == "Ação, Aventura, Indie"`, `platform == "Windows, Mac, Linux"`, `year == "2017"`, `description` começa com "Forje seu caminho" e não tem `<` nem `&quot;`;
    - `itunes` ⇒ `genre == "MPB"`, `creator == "Milton Nascimento & Lô Borges"`, `year == "1972"`;
    - `googleBooks` ⇒ `description` sem tags (`"<p>Um <b>clássico</b></p>"` ⇒ `"Um clássico"`) e `genre` de `categories`;
    - `openLibraryWork` ⇒ `description` aceita string ou `{"value":…}`;
    - `tvmaze` ⇒ `genre` e `year`, com `description == null` (está em inglês);
    - `wikipediaSummary` ⇒ `description == extract`;
    - `plainText("A&amp;B<br>C")` ⇒ `"A&B\nC"`.
  - `DetailsFetcherTest` (com `FakeFetcher`):
    - as URLs: TMDB `https://api.themoviedb.org/3/movie/598?language=pt-BR&append_to_response=credits` (+ a regra da chave), Steam `…/api/appdetails?appids=367520&l=brazilian&cc=BR`, iTunes `https://itunes.apple.com/lookup?id=…&country=BR`, Google Books `https://www.googleapis.com/books/v1/volumes/<id>`, Open Library `https://openlibrary.org/works/…json`, TVmaze `https://api.tvmaze.com/shows/169`, Wikipédia `https://pt.wikipedia.org/api/rest_v1/page/summary/<Título_com_underscores>`;
    - `en:` na Wikipédia ⇒ `null`, sem requisição;
    - TMDB sem chave ⇒ `null`.
  - Atualizar os testes de URL do Open Library e conferir o `sourceId` em cada teste de fonte existente.
- [ ] **Step 3:** Rodar `--tests "com.paulinwiki.covers.*"` → FAIL.
- [ ] **Step 4: Implementar.** `plainText`: `<br>` e `</p>` viram `\n`, as outras tags são removidas, as entidades HTML comuns são decodificadas, os espaços são aparados. O ano é sempre o primeiro `\d{4}` encontrado.
- [ ] **Step 5:** Rodar → PASS, e depois a suíte inteira. **Step 6:** Commit `feat: fetch public media details from the chosen source`.

---

### Task 3: Escolher capa e dados (Parte B, UI)

**Files:**
- Modify: `ui/edit/EditArticleViewModel.kt`, `ui/edit/CoverSearchViewModel.kt`, `ui/edit/CoverSearchSheet.kt`, `ui/edit/EditArticleScreen.kt` (botão "Buscar capa e dados"), `PaulinWikiApp.kt` (`AppContainer.details`)
- Test: `ui/edit/EditArticleViewModelTest.kt`, `ui/edit/CoverSearchViewModelTest.kt`, `ui/edit/EditScreenshotTest.kt` (texto do botão)

**Interfaces:**
- Consumes: `DetailsFetcher.details` e `MediaDetails` (Task 2); `SourceFailure` (Task 1).
- Produces:
  - `EditArticleViewModel.applyChoice(result: CoverResult, imagePath: String?, details: MediaDetails?)`: preenche só os campos vazios entre `originalTitle`, `year`, `genre`, `creator`, `platform` (só em JOGO) e `description`, primeiro com `details` e depois com `result`. Troca `imagePath` só se não for nulo (descartando a imagem anterior, como hoje). `tmdbId = result.tmdbId ?: a.tmdbId`. `applyCover(result, path)` passa a chamar `applyChoice(result, path, null)`.
  - `CoverSearchViewModel(…, details: suspend (CoverResult) -> MediaDetails? = { null })` com `suspend fun choose(result: CoverResult, useCover: Boolean): Chosen?`; `data class Chosen(val imagePath: String?, val details: MediaDetails?, val detailsFailed: Boolean)`. Devolve null só quando a capa pedida não pode ser baixada.
- [ ] **Step 1: Testes que falham**
  - `applyChoice_fillsOnlyEmptyPublicFields`: `year = "2003"` continua; `genre`, `creator` e `description` vazios recebem os valores de `details`; `feelings = "x"`, `ratingTenths = 87` e `status` continuam iguais.
  - `applyChoice_withoutImage_keepsCurrentImage`.
  - `applyChoice_platformOnlyForGames`: FILME com `details.platform = "Windows"` ⇒ `platform` continua vazio.
  - `choose_detailsFail_keepsCoverAndFlags`: o fornecedor de detalhes lança `IOException` ⇒ `Chosen(imagePath != null, details == null, detailsFailed == true)`.
  - `choose_withoutCover_skipsDownload`: `useCover = false` ⇒ o downloader não é chamado e `imagePath == null`.
- [ ] **Step 2:** FAIL. **Step 3:** Implementar. A janela passa a se chamar "Buscar capa e dados" e ganha a caixa "Usar esta capa", marcada quando `edit.ui.draft.article.imagePath == null`. Ao escolher um item: `choose`, depois `editVm.applyChoice(...)`; se `detailsFailed`, um Toast "Não foi possível buscar os detalhes"; e a janela fecha. **Step 4:** PASS e a suíte inteira, regravando as capturas. **Step 5:** Commit `feat: choosing a cover also fills public media fields`.

---

### Task 4: Cliente do Claude (Parte C, núcleo)

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts` (`implementation("com.anthropic:anthropic-java:3.13.0")`, `testImplementation(mockwebserver3 5.5.1)`; `packaging { resources { excludes += "META-INF/*" duplicados } }` se o build pedir)
- Create: `ai/AiModel.kt`, `ai/AiFields.kt`, `ai/Prompts.kt`, `ai/ClaudeAssistant.kt`
- Test: `ai/AiFieldsTest.kt`, `ai/ClaudeAssistantTest.kt`, fixtures em `src/test/resources/claude/`

**Interfaces:**
- Produces:
  - `enum class AiModel(val id: String, val label: String, val inputUsdPerMTok: Double, val outputUsdPerMTok: Double) { HAIKU_5_5("claude-haiku-5-5", "Claude Haiku 5.5 (mais barato)", 0.10, 0.50), OPUS_5_5("claude-opus-5-5", "Claude Opus 5.5 (melhor qualidade)", 4.0, 20.0); companion val DEFAULT = HAIKU_5_5 }`
  - `data class AiSettings(val apiKey: String?, val model: AiModel)`
  - `fun costUsd(model: AiModel, inputTokens: Long, outputTokens: Long, webSearches: Long): Double` e `fun formatUsd(v: Double): String` → `"US$ 0,0021"`
  - `data class AiField(val key: String, val label: String, val personal: Boolean, val get: (Article) -> String, val set: (Article, String) -> Article)`; `object AiFields { fun forArticle(category: Category, sub: Subcategory?): List<AiField> }`:
    - PESSOA (todos `personal = true`): `nome_completo, apelidos, aniversario, cidade_natal, ocupacao, relacao, primeira_aparicao, descricao, sentimentos, curiosidades`;
    - LUGAR: `descricao`, `curiosidades` e `endereco` (públicos), `primeira_visita` e `sentimentos` (pessoais);
    - MIDIA: `titulo_original, ano, genero, criador` (o rótulo vem de `MediaLabels.creator`), `plataforma` (só JOGO), `descricao` e `curiosidades` (públicos); `favoritos, momento_favorito, sentimentos, consumido_em, status, nota` (pessoais). `status.set` aceita só um `MediaStatus.label` (sem diferenciar maiúsculas) e ignora o resto; `nota.set` usa `Rating.parse` e ignora valores inválidos.
  - `data class AiFillResult(val values: Map<String, String>, val costUsd: Double)`; `data class AiCoverResult(val covers: List<CoverResult>, val costUsd: Double)`
  - `sealed class AiError(message: String) : Exception(message)`: `NoKey("Configure a chave da Anthropic em Configurações")`, `InvalidKey("Chave da Anthropic inválida")`, `RateLimited("Limite de uso da sua conta Anthropic. Confira seus créditos")`, `Overloaded("O serviço está sobrecarregado; tente de novo")`, `Network("Sem conexão com a internet")`, `Refused("A IA recusou este pedido")`, `NoAnswer("A IA não devolveu os campos; tente de novo")`, `MissingNotes("Escreva suas anotações sobre a pessoa")`
  - `fun interface AiFiller { suspend fun fill(article: Article, sub: Subcategory?, notes: String): AiFillResult }`; `fun interface AiCoverFinder { suspend fun findCovers(sub: Subcategory, title: String): AiCoverResult }`
  - `class ClaudeAssistant(settings: suspend () -> AiSettings, clientFactory: (String) -> AnthropicClient = { AnthropicOkHttpClient.builder().apiKey(it).build() }) : AiFiller, AiCoverFinder`

**Detalhes da requisição** (endpoint beta `client.beta().messages().create`, não-streaming):
- `model = settings.model.id`, `maxTokens = 16000`, nenhum `thinking`; adiciona `.addBeta("server-side-fallback-2026-07-01")` e `fallbacks "default"` só quando `model == OPUS_5_5`. Conferir o nome do builder com `javap` no jar; se o SDK não expuser, registrar uma Ruling e enviar sem fallback.
- Ferramenta `preencher_campos` (`BetaTool`, `strict(true)`, descrição em pt-BR): o `input_schema` tem um objeto com uma propriedade por `AiField.key`, cada uma `{"type": ["string", "null"], "description": label}`, todas em `required`, e `additionalProperties: false`.
- Busca na web, só em LUGAR, MIDIA e capas: `BetaWebSearchTool20250305` no Haiku e `BetaWebSearchTool20260209` no Opus, ambas com `maxUses(3)`.
- Ferramenta `propor_capas`: `{capas: [{url_imagem: string, titulo: string, ano: string|null, pagina: string|null}]}`, no máximo 6, usada nos resultados.
- `tool_choice` automático (não enviar). O sistema vem de `Prompts.fill(category)` / `Prompts.covers()`; a mensagem do usuário traz os valores atuais não vazios (`"rótulo: valor"`), o tipo e os grupos, e depois `"Anotações de Paulin:\n<notas>"`.
- Laço: `stop_reason == pause_turn` ⇒ reenviar com o conteúdo do assistente anexado intacto (até 3 vezes). `refusal` ⇒ `Refused`. Procurar o bloco `tool_use` com o nome da ferramenta; se não houver, repetir a chamada inteira uma vez e depois lançar `NoAnswer`. O custo vem de `usage.input_tokens`, `usage.output_tokens` e `usage.server_tool_use.web_search_requests` (somados entre as chamadas).
- Erros do SDK: `UnauthorizedException` ⇒ `InvalidKey`; `RateLimitException` ⇒ `RateLimited`; `InternalServerException` ou status 529 ⇒ `Overloaded`; `AnthropicIoException` ou `IOException` ⇒ `Network`. Os nomes exatos estão em `shared/error-codes.md`; conferir no jar.
- Antes de chamar: chave nula ⇒ `NoKey`; PESSOA com notas em branco ⇒ `MissingNotes`. Tudo roda em `Dispatchers.IO`.

**Regras do prompt (`Prompts.fill`)**, em pt-BR e curto:
- "Você ajuda a preencher uma página da wiki pessoal de Paulin."
- PESSOA: "Use apenas o que está nas anotações. Não invente nem deduza nada sobre a pessoa. Campo sem informação nas anotações = null."
- LUGAR/MIDIA: "Campos pessoais (lista) só a partir das anotações. Campos públicos: pesquise na web quando não tiver certeza; se não confirmar, null."
- "Escreva em português do Brasil. Datas dd/mm/aaaa. Curiosidades: uma por linha. Ao terminar, chame a ferramenta preencher_campos exatamente uma vez."

- [ ] **Step 1: Fixtures** em `src/test/resources/claude/`, no formato da Messages API:
  - `tool_use_pessoa.json`: um bloco `thinking` (texto vazio + assinatura) e depois um `tool_use` `preencher_campos` com `ocupacao` e `curiosidades`; `stop_reason: "tool_use"`; `usage` com 1200 de entrada e 300 de saída;
  - `pause_turn.json`;
  - `tool_use_midia.json`, com `usage.server_tool_use.web_search_requests: 2`;
  - `refusal.json`;
  - `end_turn_sem_tool.json`;
  - `error_401.json` (corpo `{"type":"error","error":{"type":"authentication_error",…}}`);
  - `error_429.json`;
  - `covers.json` (`propor_capas` com 2 capas).
- [ ] **Step 2: Testes que falham**
  - `AiFieldsTest`:
    - as chaves de PESSOA são exatamente as 10 listadas, todas pessoais;
    - `plataforma` só aparece em JOGO;
    - o rótulo de `criador` em LIVRO é "Autor(a)";
    - `status.set(a, "concluído")` ⇒ `CONCLUIDO`; `status.set(a, "talvez")` ⇒ o artigo não muda;
    - `nota.set(a, "8,7")` ⇒ 87; `nota.set(a, "11")` ⇒ sem mudança.
  - `ClaudeAssistantTest` (MockWebServer; cliente `AnthropicOkHttpClient.builder().apiKey("test").baseUrl(server.url("/").toString()).maxRetries(0).build()`):
    - `pessoa_requestHasNoWebSearch_andStrictTool`: o corpo da requisição tem `"model":"claude-haiku-5-5"`, a ferramenta `preencher_campos` com `"strict":true`, e não tem `web_search`, `budget_tokens`, `fallbacks` nem `temperature`;
    - `pessoa_returnsValues_andCost`: `values["ocupacao"]` igual ao do fixture; `costUsd == 1200*0.10/1e6 + 300*0.50/1e6`;
    - `pessoa_blankNotes_throwsMissingNotes_withoutRequest` (`server.requestCount == 0`);
    - `midia_haiku_usesBasicWebSearch` (`"type":"web_search_20250305"`, `"max_uses":3`);
    - `midia_opus_usesDynamicWebSearch_andFallbacks` (`web_search_20260209`, o header `anthropic-beta` contém `server-side-fallback-2026-07-01`, o corpo tem `"fallbacks":"default"`);
    - `pauseTurn_continuesWithAssistantContent` (a segunda requisição contém o conteúdo do assistente da primeira);
    - `refusal_throwsRefused`;
    - `noToolCall_retriesOnceThenNoAnswer` (3 respostas sem ferramenta ⇒ 2 requisições e `NoAnswer`);
    - `http401_throwsInvalidKey`; `http429_throwsRateLimited`;
    - `noKey_throwsNoKey`;
    - `unknownKeysIgnored` (o fixture com `"campo_x"` ⇒ não aparece em `values`);
    - `findCovers_parsesCovers` (`source == "IA"`, `imageUrl` e `title` preenchidos).
- [ ] **Step 3:** Rodar `--tests "com.paulinwiki.ai.*"` → FAIL.
- [ ] **Step 4: Implementar** conforme os Detalhes da requisição acima. O esquema JSON vai via `JsonValue.from(Map)`. Para ler `tool_use.input` (`_input()` / `JsonValue`), converter com Jackson ou kotlinx para `Map<String, String?>`.
- [ ] **Step 5:** PASS; a suíte inteira; `./gradlew :app:assembleRelease` passa (conferir no D8 que não há classes ausentes) e anotar o tamanho do APK no ledger. **Step 6:** Commit `feat: Claude assistant client (Haiku 5.5 default) with strict fill tool`.

---

### Task 5: Configurações do assistente

**Files:**
- Modify: `data/settings/SettingsStore.kt`, `ui/settings/SettingsViewModel.kt`, `ui/settings/SettingsScreen.kt`, `PaulinWikiApp.kt` (`AppContainer.claude`, `aiSettings`)
- Test: `data/settings/SettingsStoreTest.kt`, `ui/settings/SettingsViewModelTest.kt`

**Interfaces:**
- Produces:
  - `SettingsStore`: `val anthropicKey: Flow<String?>`, `suspend fun setAnthropicKey(key: String?)`, `val aiModel: Flow<AiModel>` (padrão `AiModel.DEFAULT`; valor desconhecido ⇒ padrão), `suspend fun setAiModel(m: AiModel)`
  - `SettingsState` ganha `anthropicKeySet: Boolean` e `aiModel: AiModel`; `SettingsViewModel.saveAnthropicKey(k: String)` e `setAiModel(m: AiModel)`
  - `SettingsContent(…, onSaveAnthropicKey: (String) -> Unit, onSelectModel: (AiModel) -> Unit)`
- [ ] **Step 1: Testes que falham:** `aiModel_defaultsToHaiku`; `anthropicKey_saveAndClear`; `unknownModelName_fallsBackToDefault`; `vm_saveAnthropicKey_message` ("Chave da Anthropic salva"); a captura `settings_ai` verifica "Assistente de IA (Claude)", "Claude Haiku 5.5 (mais barato)" selecionado e "Como conseguir uma chave"; e `backup_doesNotContainKeys` (o JSON exportado não contém a chave).
- [ ] **Step 2:** FAIL.
- [ ] **Step 3: Implementar.** A seção fica depois de "Busca de capas" e tem:
  - um campo mascarado e o botão "Salvar chave";
  - "Remover chave";
  - o link `https://platform.claude.com/settings/keys`;
  - os botões de seleção dos dois modelos;
  - o texto do custo: "Cada preenchimento custa cerca de US$ 0,04 a US$ 0,15 com o Opus 5.5 e menos de US$ 0,01 com o Haiku 5.5. A API é paga à parte da assinatura do Claude (créditos no Console)";
  - o aviso de privacidade: "Ao usar a IA, o texto da página e suas anotações são enviados à Anthropic".
- [ ] **Step 4:** PASS. **Step 5:** Commit `feat: assistant settings (Anthropic key, model)`.

---

### Task 6: "✨ Preencher com IA" com prévia

**Files:**
- Create: `ui/edit/AiFillViewModel.kt`, `ui/edit/AiFillSheet.kt`
- Modify: `ui/edit/EditArticleScreen.kt` (botão e callback `onOpenSettings`), `ui/navigation/WikiNavHost.kt` (o slot `aiSheet` e a navegação para Configurações)
- Test: `ui/edit/AiFillViewModelTest.kt`, `ui/edit/AiFillScreenshotTest.kt`

**Interfaces:**
- Consumes: `AiFiller`, `AiFields`, `AiError`, `formatUsd` (Task 4); `EditArticleViewModel.update` e `ui`.
- Produces:
  - `data class PreviewItem(val field: AiField, val current: String, val proposed: String, val selected: Boolean)`
  - `sealed interface AiFillState { data class Input(val notes: String, val error: String? = null); data object Loading; data class Preview(val items: List<PreviewItem>, val replaceFilled: Boolean, val costUsd: Double) }`
  - `AiFillViewModel(filler: AiFiller)` com `state: StateFlow<AiFillState>`, `fun setNotes(t: String)`, `fun run(article: Article, sub: Subcategory?)`, `fun toggle(key: String)`, `fun setReplaceFilled(on: Boolean)`, `fun applyTo(article: Article): Article`, `fun backToNotes()`
  - `AiFillContent(state, onNotes, onRun, onToggle, onReplaceFilled, onApply, onBack)` sem estado próprio, para as capturas
- [ ] **Step 1: Testes que falham**
  - `preview_selectsOnlyEmptyFields`: o artigo tem `occupation = "Engenheira"`; a IA propõe `ocupacao = "Arquiteta"` e `curiosidades = "Ama gatos"` ⇒ `ocupacao` não vem marcada e `curiosidades` vem.
  - `preview_omitsBlankAndUnchangedProposals`.
  - `replaceFilled_selectsAll`.
  - `applyTo_changesOnlySelectedFields_andNeverLinksOrPhoto`: `parentId`, `imagePath` e `tmdbId` iguais.
  - `error_keepsNotes`: a IA falsa lança `AiError.Network()` ⇒ `Input(notes = "minhas notas", error = "Sem conexão com a internet")`.
  - `missingNotes_message` para PESSOA.
  - Capturas: `ai_fill_input` e `ai_fill_preview` (verifica "Também substituir campos já preenchidos", "Aplicar" e `"US$ 0,0003"`).
- [ ] **Step 2:** FAIL.
- [ ] **Step 3: Implementar** a janela (`ModalBottomSheet`):
  - "Suas anotações" em várias linhas, com a dica "Escreva ou dite (microfone do teclado) o que você lembra…";
  - os botões "Preencher" e "Voltar";
  - a prévia com uma `Checkbox` por item ("Rótulo" acima, valor proposto abaixo; o valor atual aparece riscado quando existir);
  - "Aplicar" ⇒ `editVm.update { vm.applyTo(it) }` e fecha;
  - o botão no formulário, logo abaixo do título: "✨ Preencher com IA". Sem chave, ele abre um diálogo com o botão "Abrir Configurações".
- [ ] **Step 4:** PASS e a suíte inteira. **Step 5:** Commit `feat: fill article fields with Claude, with per-field preview`.

---

### Task 7: Buscar capa com IA

**Files:**
- Modify: `ui/edit/CoverSearchViewModel.kt` (`aiCovers: AiCoverFinder? = null`, `fun queryWithAi(sub, text)`), `ui/edit/CoverSearchSheet.kt` (botão "Buscar com IA" quando há chave), `PaulinWikiApp.kt`
- Test: `ui/edit/CoverSearchViewModelTest.kt`

- [ ] **Step 1: Testes que falham:**
  - `queryWithAi_showsAiResults` (o falso devolve 2 capas ⇒ `Results` com `source == "IA"`);
  - `queryWithAi_errorMessage` (`AiError.RateLimited` ⇒ `Error` com essa mensagem);
  - `queryWithAi_withoutFinder_isNoop`.
- [ ] **Step 2:** FAIL. **Step 3:** Implementar. O botão aparece sempre que `aiCovers != null` e a chave existe; quando todas as fontes falharam, ele fica em destaque. **Step 4:** PASS. **Step 5:** Commit `feat: AI cover search as a fallback`.

---

### Task 8: Versão 1.1.0, README e entrega

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 3`, `versionName = "1.1.0"`), `README.md` (seções "Assistente de IA (Claude)": chave, pagamento à parte, custos, privacidade; "Busca de capas e dados")
- Test: `FullAppScreenshotTest` (regravar)

- [ ] **Step 1:** Rodar `./gradlew clean :app:testDebugUnitTest :app:recordRoborazziDebug :app:assembleRelease`. Esperado: todos os testes passam, e `apksigner verify --print-certs` mostra o SHA-256 `f43a18a7…92e1` (o mesmo da 1.0).
- [ ] **Step 2:** `dist/PaulinWiki-1.1.0.apk`, as capturas novas e `dist/PaulinWiki-source.zip` (via `git archive`).
- [ ] **Step 3:** Commit `chore: version 1.1.0`.
