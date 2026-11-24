# PaulinWiki — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android offline que funciona como uma wiki estilo Fandom da vida de Paulin, com as categorias Pessoas, Lugares e Mídias.

**Architecture:** Um módulo `app` em Kotlin com Jetpack Compose. Um repositório único (`WikiRepository`) sobre Room. Imagens copiadas para `filesDir/images`. A lógica pura (nota, idade, artigo do dia, links, parsers de capa) fica em funções testáveis na JVM. As telas usam ViewModels criadas por um `AppContainer` manual.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, Navigation Compose (rotas tipadas), Room (KSP), DataStore Preferences, Coil 3, OkHttp, kotlinx.serialization, androidx.exifinterface, JUnit4, Robolectric, Roborazzi, kotlinx-coroutines-test, Turbine.

**Spec:** `docs/superpowers/specs/2026-11-24-paulinwiki-design.md`

## Global Constraints

- Pacote / applicationId: `com.paulinwiki`. Nome do app: `PaulinWiki`.
- minSdk 26. compileSdk/targetSdk: a API estável mais recente que o Robolectric suporte (se não suportar, os testes rodam com `sdk=35` em `robolectric.properties`).
- Toda a interface em pt-BR. Datas `dd/mm/aaaa`. Nota com vírgula e uma casa (`8,7`).
- A nota é guardada como **décimos inteiros** (`ratingTenths: Int?`, de 0 a 100).
- Os caminhos de imagem no banco são **relativos** a `filesDir` (ex.: `images/<uuid>.jpg`).
- Imagem importada: maior lado ≤ 1600 px, JPEG qualidade 85, rotação EXIF aplicada.
- O backup é um `.zip` com `data.json` (`version = 1`) + `images/`. A chave do TMDB não vai no backup.
- Paleta: fundo branco, texto preto, destaque verde (perto de `#1E8E3E`, contraste AA sobre branco e sobre preto), cabeçalhos de infobox e barra superior em preto. Modo escuro segue o sistema.
- Sem emulador: a verificação é por testes JVM/Robolectric + capturas Roborazzi em `app/build/outputs/roborazzi/`.
- Rede do ambiente: precisa de `dl.google.com` (SDK + repositório `google()`). O Robolectric baixa de `repo1.maven.org`, que já funciona.
- O código nunca inclui nome de modelo de IA; commits terminam com as linhas de atribuição da sessão.

## Review Focus

1. **Backup malicioso ou corrompido** (entrada `../x` no zip, JSON inválido, `version` 2): import recusa com `BackupException` e os dados atuais ficam intactos. → Task 6.
2. **Foto grande, girada ou HEIC vinda do seletor**: fica em pé, com ≤ 1600 px, e salva como JPEG. → Task 4.
3. **Apagar uma pessoa ligada a mídias, ou um lugar que é pai de outros**: os links somem, os filhos ficam com `parentId = null` e os arquivos de imagem do artigo apagado são removidos. → Task 3.
4. **Ciclo em "Localizado em"** (A dentro de B, B dentro de A): `placeTrail` termina, e o seletor de pai exclui o próprio lugar e seus descendentes. → Tasks 3 e 11.
5. **Busca de capa com uma fonte fora do ar ou chave TMDB inválida (401)**: as outras fontes continuam aparecendo, e a fonte com falha é listada. → Task 5.

---

## Estrutura de arquivos

```
app/src/main/java/com/paulinwiki/
  PaulinWikiApp.kt            Application + AppContainer
  MainActivity.kt
  domain/  Category.kt (Category, Subcategory, MediaStatus, LinkKind)
           Rating.kt  Birthday.kt  MediaLabels.kt  InfoLinks.kt  ArticleOfTheDay.kt
           ArticleSummary.kt
  data/db/ Entities.kt  ArticleFull.kt  Converters.kt  ArticleDao.kt  WikiDatabase.kt
  data/    WikiRepository.kt  ArticleDraft.kt
  data/images/   ImageStore.kt
  data/backup/   BackupManager.kt  BackupData.kt
  data/settings/ SettingsStore.kt
  covers/  CoverResult.kt  CoverSource.kt  TmdbSource.kt  ItunesSource.kt
           WikipediaSource.kt  SteamSource.kt  GoogleBooksSource.kt  OpenLibrarySource.kt
           CoverSearch.kt  HttpFetcher.kt
  ui/theme/       Color.kt  Theme.kt  Type.kt
  ui/navigation/  Routes.kt  WikiNavHost.kt  WikiScaffold.kt
  ui/components/  Infobox.kt  Section.kt  TableOfContents.kt  CategoryFooter.kt
                  ArticleCard.kt  RatingBar.kt  PhotoGrid.kt  ImageViewer.kt  WikiImage.kt
  ui/home/        HomeScreen.kt  HomeViewModel.kt
  ui/list/        CategoryListScreen.kt  CategoryListViewModel.kt
  ui/article/     ArticleScreen.kt  ArticleViewModel.kt  PersonBody.kt  PlaceBody.kt  MediaBody.kt
  ui/edit/        EditArticleScreen.kt  EditArticleViewModel.kt  RatingInput.kt
                  PersonPickerDialog.kt  PlacePickerDialog.kt  CoverSearchSheet.kt  CoverSearchViewModel.kt
  ui/search/      SearchScreen.kt  SearchViewModel.kt
  ui/settings/    SettingsScreen.kt  SettingsViewModel.kt
app/src/test/java/com/paulinwiki/   (espelha os pacotes acima)
  testing/SampleData.kt              artigos fictícios + bitmaps coloridos para capturas
app/src/test/resources/covers/      respostas JSON de exemplo de cada fonte
keystore/paulinwiki-release.jks, keystore/keystore.properties
```

---

### Task 1: Ambiente, esqueleto do projeto, tema e assinatura

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `gradlew` (wrapper), `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/paulinwiki/{PaulinWikiApp,MainActivity}.kt`, `ui/theme/{Color,Theme,Type}.kt`, `app/src/main/res/values/strings.xml`, `keystore/*`, `.gitignore`, `README.md`
- Test: `app/src/test/java/com/paulinwiki/ui/theme/ThemeScreenshotTest.kt`

**Interfaces:**
- Produces: `PaulinWikiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)`; `WikiColors` com `green: Color`, `black: Color`, `white: Color`; `PaulinWikiApp.container: AppContainer` (vazio por enquanto, preenchido nas Tasks 3–6).

- [ ] **Step 1:** Pedir a liberação de `dl.google.com` (e, para validar os parsers da Task 5, `itunes.apple.com`, `pt.wikipedia.org`, `en.wikipedia.org`, `store.steampowered.com`, `openlibrary.org`) com as ferramentas de ambiente. Verificar: `curl -s -o /dev/null -w "%{http_code}" https://dl.google.com/android/repository/repository2-3.xml` → `200`.
- [ ] **Step 2:** Instalar as command-line tools em `/opt/android-sdk` e depois `platforms;android-<API>`, `build-tools;<API>.0.0` e `platform-tools`, aceitando as licenças. Exportar `ANDROID_HOME`; gravar `sdk.dir` em `local.properties` (que fica no `.gitignore`).
- [ ] **Step 3:** `git init` em `/home/user/PaulinWiki`; criar os arquivos Gradle com version catalog e as dependências do Tech Stack; plugins `com.android.application`, `kotlin-android` (ou o Kotlin embutido no AGP, se for AGP 9), `kotlin.plugin.compose`, `kotlin.plugin.serialization`, `com.google.devtools.ksp`, `io.github.takahirom.roborazzi`. Em `testOptions.unitTests`: `isIncludeAndroidResources = true`.
- [ ] **Step 4:** Gerar a keystore com `keytool` (alias `paulinwiki`, validade de 10000 dias) e o `keystore/keystore.properties` com as senhas. Configurar `signingConfigs.release` lendo esse arquivo; `release` sem minify.
- [ ] **Step 5:** Escrever `ThemeScreenshotTest.paletteSample` (`@GraphicsMode(NATIVE)`, `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`): um `Surface` com texto preto, um botão verde e uma faixa preta, capturado com `captureRoboImage()` nos temas claro e escuro.
- [ ] **Step 6:** Implementar o tema (`lightColorScheme`/`darkColorScheme` com `primary = green`) e uma `MainActivity` que mostra "PaulinWiki" dentro do tema.
- [ ] **Step 7:** Rodar `./gradlew :app:recordRoborazziDebug :app:assembleDebug :app:assembleRelease`. Esperado: BUILD SUCCESSFUL, duas PNGs em `app/build/outputs/roborazzi/` e `app-release.apk` assinado (`apksigner verify` → sem erros).
- [ ] **Step 8:** Commit: `chore: scaffold PaulinWiki Android project`.

---

### Task 2: Lógica de domínio (puro Kotlin)

**Files:**
- Create: `domain/{Category,Rating,Birthday,MediaLabels,InfoLinks,ArticleOfTheDay,ArticleSummary}.kt`
- Test: `domain/{CategoryTest,RatingTest,BirthdayTest,MediaLabelsTest,InfoLinksTest,ArticleOfTheDayTest}.kt`

**Interfaces:**
- Produces:
  - `enum class Category(val label: String) { PESSOA("Pessoas"), LUGAR("Lugares"), MIDIA("Mídias") }` com `val multipleSubcategories: Boolean` (true só em PESSOA).
  - `enum class Subcategory(val category: Category, val label: String)` com os valores, nesta ordem: `IFTM, FAMILIA("Família"), UFU, BAND("Band"), OBRAMAX("Obramax"), OUTROS("Outros")`; `LOCAL("Lugar"), BAIRRO, CIDADE, ESTADO, PAIS("País")`; `FILME("Filmes"), SERIE("Séries"), JOGO("Jogos"), ALBUM("Álbuns musicais"), LIVRO("Livros")`. Mais `companion fun of(category: Category): List<Subcategory>`. (O nome `LOCAL` evita confusão com `Category.LUGAR`; o rótulo continua "Lugar".)
  - `enum class MediaStatus(val label: String) { QUERO_VER("Quero ver"), EM_ANDAMENTO("Em andamento"), CONCLUIDO("Concluído"), ABANDONADO("Abandonado") }`
  - `enum class LinkKind { LEMBRA_PESSOA }`
  - `object Rating { fun format(tenths: Int): String; fun parse(text: String): Int?; fun clamp(tenths: Int): Int }`
  - `object Birthday { fun age(text: String, today: LocalDate): Int?; fun isValid(text: String): Boolean }`
  - `object MediaLabels { fun creator(s: Subcategory): String; fun favorites(s: Subcategory): String; fun moment(s: Subcategory): String; fun hasPlatform(s: Subcategory): Boolean; fun hasFavorites(s: Subcategory): Boolean }`
  - `data class InfoLink(val site: String, val url: String)`; `object InfoLinks { fun forMedia(s: Subcategory, title: String, tmdbId: Long?): List<InfoLink>; fun imageSearch(s: Subcategory, title: String): String; fun maps(address: String): String }`
  - `data class ArticleSummary(val id: Long, val category: Category, val title: String, val imagePath: String?, val subcategories: List<Subcategory>, val ratingTenths: Int?, val excerpt: String, val updatedAt: Long)`
  - `object ArticleOfTheDay { fun pick(articles: List<ArticleSummary>, date: LocalDate): ArticleSummary? }`

- [ ] **Step 1: Escrever os testes que falham**

```kotlin
// RatingTest
assertEquals("8,7", Rating.format(87)); assertEquals("10,0", Rating.format(100)); assertEquals("0,0", Rating.format(0))
assertEquals(87, Rating.parse("8,7")); assertEquals(87, Rating.parse("8.7")); assertEquals(100, Rating.parse("10"))
assertEquals(88, Rating.parse("8,75"))          // arredonda HALF_UP
assertNull(Rating.parse("10,1")); assertNull(Rating.parse("-1")); assertNull(Rating.parse("abc")); assertNull(Rating.parse(""))
assertEquals(100, Rating.clamp(130)); assertEquals(0, Rating.clamp(-5))
// BirthdayTest  (hoje = 2026-11-24)
assertEquals(25, Birthday.age("12/03/2001", today)); assertEquals(24, Birthday.age("25/11/2001", today))
assertEquals(25, Birthday.age("24/11/2001", today)); assertNull(Birthday.age("12/03", today))
assertNull(Birthday.age("31/02/2001", today)); assertNull(Birthday.age("abc", today))
assertTrue(Birthday.isValid("12/03")); assertTrue(Birthday.isValid("")); assertFalse(Birthday.isValid("32/01/2000"))
// CategoryTest
assertEquals(listOf("IFTM","Família","UFU","Band","Obramax","Outros"), Subcategory.of(Category.PESSOA).map { it.label })
assertEquals(listOf("Lugar","Bairro","Cidade","Estado","País"), Subcategory.of(Category.LUGAR).map { it.label })
assertEquals(listOf("Filmes","Séries","Jogos","Álbuns musicais","Livros"), Subcategory.of(Category.MIDIA).map { it.label })
// MediaLabelsTest
assertEquals(listOf("Direção","Criação","Desenvolvedora","Artista","Autor(a)"), listOf(FILME,SERIE,JOGO,ALBUM,LIVRO).map(MediaLabels::creator))
assertEquals("Faixas favoritas", MediaLabels.favorites(ALBUM)); assertEquals("Personagens favoritos", MediaLabels.favorites(LIVRO))
assertEquals("Trecho favorito", MediaLabels.moment(LIVRO)); assertEquals("Trecho favorito", MediaLabels.moment(ALBUM)); assertEquals("Momento favorito", MediaLabels.moment(JOGO))
assertTrue(MediaLabels.hasPlatform(JOGO)); assertFalse(MediaLabels.hasPlatform(FILME))
// InfoLinksTest
assertEquals(listOf("TMDB","Filmow","AdoroCinema","Letterboxd","Wikipédia"), InfoLinks.forMedia(FILME, "Cidade de Deus", null).map { it.site })
assertEquals("https://www.themoviedb.org/search/movie?query=Cidade+de+Deus&language=pt-BR", InfoLinks.forMedia(FILME, "Cidade de Deus", null)[0].url)
assertEquals("https://www.themoviedb.org/movie/598?language=pt-BR", InfoLinks.forMedia(FILME, "Cidade de Deus", 598)[0].url)
assertEquals("https://www.themoviedb.org/tv/1399?language=pt-BR", InfoLinks.forMedia(SERIE, "x", 1399)[0].url)
assertEquals(listOf("TMDB","Filmow","AdoroCinema","Wikipédia"), InfoLinks.forMedia(SERIE,"x",null).map{it.site})
assertEquals(listOf("Wikipédia","Metacritic","HowLongToBeat","IGDB"), InfoLinks.forMedia(JOGO,"x",null).map{it.site})
assertEquals(listOf("Last.fm","Wikipédia","Discogs","Genius"), InfoLinks.forMedia(ALBUM,"x",null).map{it.site})
assertEquals(listOf("Skoob","Goodreads","Google Livros","Wikipédia"), InfoLinks.forMedia(LIVRO,"x",null).map{it.site})
assertTrue(InfoLinks.forMedia(LIVRO, "Ação & Reação", null).all { "A%C3%A7%C3%A3o+%26+Rea%C3%A7%C3%A3o" in it.url || "A%C3%A7%C3%A3o%20%26%20Rea%C3%A7%C3%A3o" in it.url })
assertEquals("https://www.google.com/search?tbm=isch&q=Dom+Casmurro+capa+do+livro", InfoLinks.imageSearch(LIVRO, "Dom Casmurro"))
// ArticleOfTheDayTest
assertNull(ArticleOfTheDay.pick(emptyList(), d))
assertEquals(ArticleOfTheDay.pick(list, d), ArticleOfTheDay.pick(list.shuffled(), d))   // independe da ordem
assertTrue((0 until 365).map { ArticleOfTheDay.pick(list, d.plusDays(it.toLong()))!!.category }.toSet() == Category.entries.toSet())
assertEquals(only.id, ArticleOfTheDay.pick(listOf(only), d)!!.id)
```

- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "com.paulinwiki.domain.*"` → FAIL (símbolos não existem).
- [ ] **Step 3: Implementar.** Pontos que os testes não fixam:
  - `ArticleOfTheDay.pick`: `Random(date.toEpochDay())`; as categorias presentes ordenadas por `ordinal`, sorteia uma; dentro dela, artigos ordenados por `id`, sorteia um.
  - `InfoLinks`: as URLs de busca de cada site (Filmow `/buscar/?q=`, AdoroCinema `/pesquisar/?q=`, Letterboxd `/search/films/<q>/`, Wikipédia `pt.wikipedia.org/w/index.php?search=`, Metacritic, HowLongToBeat `/?q=`, IGDB `/search?q=`, Last.fm `/pt/search/albums?q=`, Discogs `/search/?q=&type=master`, Genius `/search?q=`, Skoob, Goodreads `/search?q=`, Google Livros `google.com/search?tbm=bks&q=`) devem ser **conferidas abrindo cada uma** (curl, se o host estiver liberado; senão, use o formato público conhecido e anote no README quais não foram conferidas). Os sufixos da busca de imagens são: FILME `poster`, SERIE `poster série`, JOGO `capa jogo`, ALBUM `capa do álbum`, LIVRO `capa do livro`. `maps(address)` = `geo:0,0?q=<endereço codificado>`.
- [ ] **Step 4:** Rodar os mesmos testes → PASS.
- [ ] **Step 5:** Commit: `feat: domain logic (categories, rating, birthday, links, article of the day)`.

---

### Task 3: Banco de dados e repositório

**Files:**
- Create: `data/db/{Entities,ArticleFull,Converters,ArticleDao,WikiDatabase}.kt`, `data/{WikiRepository,ArticleDraft}.kt`
- Modify: `PaulinWikiApp.kt` (`AppContainer.database`, `AppContainer.repository`)
- Test: `data/WikiRepositoryTest.kt` (Robolectric, banco em memória)

**Interfaces:**
- Consumes: os enums e `ArticleSummary` da Task 2; `ImageStore.delete(path: String)` da Task 4. Neste task, use um `fun interface ImageDeleter { fun delete(path: String) }` e o `ImageStore` implementa depois.
- Produces:
  - `@Serializable @Entity("articles") data class Article(id: Long = 0, category: Category, title: String, imagePath: String? = null, description: String = "", feelings: String = "", trivia: String = "", googlePhotosUrl: String? = null, fullName: String = "", nicknames: String = "", birthday: String = "", hometown: String = "", occupation: String = "", relationship: String = "", firstAppearance: String = "", parentId: Long? = null, address: String = "", firstVisit: String = "", originalTitle: String = "", year: String = "", genre: String = "", creator: String = "", platform: String = "", status: MediaStatus? = null, consumedAt: String = "", ratingTenths: Int? = null, favorites: String = "", favoriteMoment: String = "", tmdbId: Long? = null, createdAt: Long = 0, updatedAt: Long = 0)` — FK `parentId → articles.id` com `onDelete = SET_NULL, deferred = true`.
  - `@Serializable @Entity data class ArticleSubcategory(articleId: Long, subcategory: Subcategory)` (PK composta, FK CASCADE deferred)
  - `@Serializable @Entity data class GalleryImage(id: Long = 0, articleId: Long, path: String, position: Int)` (FK CASCADE deferred)
  - `@Serializable @Entity data class ArticleLink(fromId: Long, toId: Long, kind: LinkKind)` (PK composta; as duas FKs com CASCADE, deferred)
  - `data class ArticleFull(@Embedded article, @Relation subcategories: List<ArticleSubcategory>, @Relation gallery: List<GalleryImage>)` + `fun ArticleFull.toSummary(): ArticleSummary` (excerpt = os primeiros 160 caracteres da descrição, cortados numa palavra)
  - `data class ArticleDraft(val article: Article, val subcategories: Set<Subcategory>, val gallery: List<String>, val linkedPeople: List<Long>)`
  - `class WikiRepository(db: WikiDatabase, images: ImageDeleter, clock: () -> Long = System::currentTimeMillis)` com:
    `fun observeArticle(id: Long): Flow<ArticleFull?>` · `fun observeCategory(c: Category, sub: Subcategory?): Flow<List<ArticleSummary>>` · `fun observeRecent(limit: Int): Flow<List<ArticleSummary>>` · `fun observeCounts(): Flow<Map<Category, Int>>` · `fun observeAll(): Flow<List<ArticleSummary>>` · `fun observeLinkedPeople(mediaId: Long): Flow<List<ArticleSummary>>` · `fun observeAppearances(personId: Long): Flow<List<ArticleSummary>>` · `fun observeChildPlaces(placeId: Long): Flow<List<ArticleSummary>>` · `suspend fun placeTrail(placeId: Long): List<ArticleSummary>` (da raiz até o pai, sem incluir o próprio) · `suspend fun descendantPlaceIds(placeId: Long): Set<Long>` · `suspend fun search(query: String): List<ArticleSummary>` · `suspend fun loadDraft(id: Long): ArticleDraft?` · `suspend fun save(draft: ArticleDraft): Long` · `suspend fun delete(id: Long)`

- [ ] **Step 1: Testes que falham** (`WikiRepositoryTest`, `@RunWith(RobolectricTestRunner)`, `Room.inMemoryDatabaseBuilder(...).allowMainThreadQueries()`, `FakeDeleter` que registra os caminhos apagados):
  - `save_insertsAndSetsTimestamps`: `save` retorna id > 0; `createdAt == updatedAt == clock()`; um segundo `save` mantém `createdAt` e atualiza `updatedAt`.
  - `save_personWithTwoGroups_appearsInBothFilters`: pessoa com `{IFTM, UFU}` aparece em `observeCategory(PESSOA, IFTM)` e em `(PESSOA, UFU)`, mas não em `(PESSOA, FAMILIA)`.
  - `save_replacesGallery_andDeletesRemovedFiles`: galeria `[a,b]` → `[b,c]` ⇒ `deleted == [a]`, ordem `[b,c]`.
  - `save_changingProfileImage_deletesOldFile`.
  - `delete_person_removesLinksAndFiles`: mídia ligada a uma pessoa; apagar a pessoa ⇒ `observeLinkedPeople(media)` vazio; os arquivos de perfil e de galeria aparecem em `deleted`.
  - `delete_parentPlace_keepsChildrenWithNullParent`.
  - `appearances_returnsMediaLinkingPerson`.
  - `placeTrail_returnsRootFirst` (Brasil › MG › Uberaba ⇒ trilha de Uberaba = `[Brasil, MG]`) e `placeTrail_terminatesOnCycle` (A.parent = B, B.parent = A ⇒ retorna sem travar, com no máximo 2 itens).
  - `descendantPlaceIds_includesGrandchildren`.
  - `search_matchesTitleNicknamesOriginalTitleDescription_caseAndAccentInsensitive` ("joao" encontra "João"; a normalização é feita em Kotlin sobre `observeAll`, porque é pouco dado).
  - `counts_perCategory`.
- [ ] **Step 2:** Rodar `--tests "com.paulinwiki.data.WikiRepositoryTest"` → FAIL.
- [ ] **Step 3: Implementar.** `save` roda numa `withTransaction`: upsert do artigo, troca das subcategorias, da galeria (`position` = índice) e dos links `LEMBRA_PESSOA`; os arquivos são apagados **depois** do commit. `delete` junta os caminhos (perfil + galeria) antes de apagar o artigo. Os `Converters` guardam os enums pelo nome. `exportSchema = false`; versão 1.
- [ ] **Step 4:** Rodar → PASS.
- [ ] **Step 5:** Commit: `feat: Room database and WikiRepository`.

---

### Task 4: Armazenamento de imagens

**Files:**
- Create: `data/images/ImageStore.kt`
- Modify: `PaulinWikiApp.kt` (`AppContainer.images`; o repositório passa a receber o `ImageStore`)
- Test: `data/images/ImageStoreTest.kt` (Robolectric, `@GraphicsMode(NATIVE)`)

**Interfaces:**
- Consumes: `ImageDeleter` (Task 3).
- Produces: `class ImageStore(filesDir: File, resolver: ContentResolver) : ImageDeleter` com `suspend fun importUri(uri: Uri): String`, `suspend fun importBytes(bytes: ByteArray): String`, `fun file(path: String): File`, `override fun delete(path: String)`, e `const val MAX_SIDE = 1600`.

- [ ] **Step 1: Testes que falham:** `importBytes_downscalesTo1600` (PNG 4000×3000 ⇒ JPEG 1600×1200); `importBytes_keepsSmallImageSize` (800×600 continua 800×600); `importBytes_appliesExifRotation` (JPEG 400×200 com `ORIENTATION_ROTATE_90` ⇒ 200×400); `import_returnsRelativePath` (casa com `^images/[0-9a-f-]{36}\.jpg$` e o arquivo existe); `delete_removesFile_andIgnoresMissing`; `importBytes_rejectsNonImage` (bytes aleatórios ⇒ `IllegalArgumentException`).
- [ ] **Step 2:** Rodar → FAIL.
- [ ] **Step 3: Implementar** decodificando primeiro com `inJustDecodeBounds`, depois com `inSampleSize` e escala final; rotação lida com `ExifInterface`; tudo em `Dispatchers.IO`. Para HEIC, o `BitmapFactory` decodifica nativamente a partir do minSdk 28. Abaixo disso, use `ImageDecoder` quando disponível ou lance `IllegalArgumentException`, que a UI mostra como "Formato de imagem não suportado".
- [ ] **Step 4:** Rodar → PASS. **Step 5:** Commit: `feat: ImageStore with downscale and EXIF rotation`.

---

### Task 5: Busca de capas

**Files:**
- Create: `covers/*.kt`
- Modify: `PaulinWikiApp.kt` (`AppContainer.coverSearch`, `AppContainer.http`)
- Test: `covers/{TmdbSourceTest,ItunesSourceTest,WikipediaSourceTest,SteamSourceTest,GoogleBooksSourceTest,OpenLibrarySourceTest,CoverSearchTest}.kt`, `src/test/resources/covers/*.json`

**Interfaces:**
- Consumes: `Subcategory` (Task 2).
- Produces:
  - `data class CoverResult(val imageUrl: String, val title: String, val year: String?, val originalTitle: String?, val creator: String?, val source: String, val tmdbId: Long? = null)`
  - `interface CoverSource { val name: String; fun request(query: String): CoverRequest; fun parse(body: String): List<CoverResult> }` com `data class CoverRequest(val url: String, val headers: Map<String, String> = emptyMap())`
  - Fontes: `TmdbSource(kind: TmdbKind /* MOVIE, TV */, key: String)`, `ItunesSource(kind: ItunesKind /* MOVIE, TV_SEASON, ALBUM */)`, `WikipediaSource(lang: String /* "pt", "en" */)`, `SteamSource()`, `GoogleBooksSource()`, `OpenLibrarySource()`
  - `fun interface HttpFetcher { suspend fun get(request: CoverRequest): String }` (a implementação OkHttp lança `IOException` quando o status não é 2xx)
  - `class CoverSearch(fetcher: HttpFetcher, tmdbKey: suspend () -> String?)` com `suspend fun search(sub: Subcategory, query: String): CoverSearchResult` e `fun sourcesFor(sub: Subcategory, tmdbKey: String?): List<CoverSource>`
  - `data class CoverSearchResult(val results: List<CoverResult>, val failedSources: List<String>)`

**Fixtures:** se os hosts da Task 1 Step 1 foram liberados, salvar respostas reais com `curl` (consultas: "Cidade de Deus", "Breaking Bad", "Hollow Knight", "Clube da Esquina", "Dom Casmurro"); senão, escrever à mão seguindo o formato documentado de cada API e registrar isso no README.

- [ ] **Step 1: Testes que falham**
  - `TmdbSourceTest`: `request("Cidade de Deus").url == "https://api.themoviedb.org/3/search/movie?query=Cidade+de+Deus&language=pt-BR&include_adult=false"`; chave com mais de 40 caracteres ⇒ header `Authorization: Bearer <key>` e URL sem `api_key`; chave curta ⇒ `&api_key=<key>` e sem header. Com o fixture: primeiro resultado `title == "Cidade de Deus"`, `originalTitle == "Cidade de Deus"`, `year == "2002"`, `imageUrl` começando com `https://image.tmdb.org/t/p/w500/`, `tmdbId == 598`; itens com `poster_path` nulo são descartados; TV usa `name`/`original_name`/`first_air_date`.
  - `ItunesSourceTest`: a URL contém `country=BR`, `media=movie&entity=movie` / `media=tvShow&entity=tvSeason` / `media=music&entity=album`, e `limit=12`; `artworkUrl100` com `100x100bb` vira `600x600bb`; álbum: `title = collectionName`, `creator = artistName`, `year = releaseDate.take(4)`.
  - `WikipediaSourceTest`: a URL tem `generator=search`, `prop=pageimages`, `piprop=original`, `pilicense=any`, `gsrlimit=8` e `gsrsearch` = `hastemplate:"Infobox video game" <q>` (en) ou `hastemplate:"Info/Jogo eletrônico" <q>` (pt; conferir o nome real da predefinição); os resultados vêm ordenados pelo campo `index`; páginas sem `original` são descartadas.
  - `SteamSourceTest`: URL `https://store.steampowered.com/api/storesearch/?term=<q>&l=brazilian&cc=BR`; `imageUrl == "https://cdn.cloudflare.steamstatic.com/steam/apps/<id>/library_600x900.jpg"`.
  - `GoogleBooksSourceTest`: `http://` vira `https://`, `&edge=curl` é removido e `creator` = autores unidos por ", "; itens sem `imageLinks` são descartados.
  - `OpenLibrarySourceTest`: a URL tem `fields=title,author_name,first_publish_year,cover_i&limit=12`; `imageUrl == "https://covers.openlibrary.org/b/id/<cover_i>-L.jpg"`; docs sem `cover_i` são descartados.
  - `CoverSearchTest` (com um `HttpFetcher` falso):
    - `sourcesFor(FILME, null).map{it.name} == ["iTunes"]` e `sourcesFor(FILME,"k").map{it.name} == ["TMDB","iTunes"]`
    - `sourcesFor(JOGO, null).map{it.name} == ["Wikipédia (pt)","Wikipédia (en)","Steam"]`
    - `sourcesFor(ALBUM, null).map{it.name} == ["iTunes"]` e `sourcesFor(LIVRO, null).map{it.name} == ["Google Books","Open Library"]`
    - `oneSourceFails_othersStillReturned`: o falso lança `IOException` para o TMDB ⇒ `failedSources == ["TMDB"]` e os resultados do iTunes aparecem
    - `resultsKeepSourceOrder_andDedupeByImageUrl`
- [ ] **Step 2:** Rodar `--tests "com.paulinwiki.covers.*"` → FAIL.
- [ ] **Step 3: Implementar.** Parse com `Json { ignoreUnknownKeys = true }.parseToJsonElement`; as fontes rodam em paralelo (`async`); erros (`IOException`, `SerializationException`) entram em `failedSources`. `OkHttpFetcher` com timeout de 10 s e `User-Agent: PaulinWiki/1.0`.
- [ ] **Step 4:** Rodar → PASS. **Step 5:** Commit: `feat: cover search across TMDB, iTunes, Wikipedia, Steam, Google Books, Open Library`.

---

### Task 6: Backup e configurações

**Files:**
- Create: `data/backup/{BackupData,BackupManager}.kt`, `data/settings/SettingsStore.kt`
- Modify: `PaulinWikiApp.kt` (`AppContainer.backup`, `AppContainer.settings`); `CoverSearch` recebe `settings.tmdbKey.first()` como fornecedor da chave.
- Test: `data/backup/BackupManagerTest.kt`, `data/settings/SettingsStoreTest.kt` (Robolectric)

**Interfaces:**
- Consumes: entidades e `WikiDatabase` (Task 3), `ImageStore` (Task 4).
- Produces:
  - `@Serializable data class BackupData(val version: Int = 1, val exportedAt: Long, val articles: List<Article>, val subcategories: List<ArticleSubcategory>, val gallery: List<GalleryImage>, val links: List<ArticleLink>)`
  - `data class BackupInfo(val articles: Int, val images: Int, val exportedAt: Long)`
  - `class BackupException(message: String) : Exception(message)`
  - `class BackupManager(db: WikiDatabase, filesDir: File, cacheDir: File, clock: () -> Long)` com `suspend fun export(out: OutputStream)`, `suspend fun inspect(input: InputStream): BackupInfo` e `suspend fun import(input: InputStream)`
  - `fun backupFileName(date: LocalDate): String` → `"paulinwiki-backup-2026-11-24.zip"`
  - `class SettingsStore(context: Context)` com `val tmdbKey: Flow<String?>` e `suspend fun setTmdbKey(key: String?)` (string em branco ⇒ remove)

- [ ] **Step 1: Testes que falham** (`BackupManagerTest`):
  - `exportThenImport_roundTripsEverything`: 3 artigos (um de cada categoria, com subcategorias, galeria, link e `parentId`) + arquivos; exportar; apagar tudo; importar ⇒ tabelas iguais (comparar listas) e bytes das imagens iguais.
  - `import_replacesExistingData`: um artigo extra criado antes da importação deixa de existir depois.
  - `inspect_countsArticlesAndImages`.
  - `import_rejectsZipSlip` (entrada `../evil.jpg`) ⇒ `BackupException`; os dados anteriores continuam iguais e nenhum arquivo é criado fora do diretório de staging.
  - `import_rejectsUnknownVersion` (`version = 2`) e `import_rejectsMissingDataJson` e `import_rejectsInvalidJson` ⇒ `BackupException` e dados intactos.
  - `import_childBeforeParent_ok` (no JSON, o filho vem antes do pai).
  - `backupFileName_format`.
  - `SettingsStoreTest`: grava "abc" ⇒ lê "abc"; grava "  " ⇒ lê `null`.
- [ ] **Step 2:** Rodar → FAIL.
- [ ] **Step 3: Implementar.** Export: lê as 4 tabelas, escreve `data.json` e depois cada `images/*` referenciada. Import: extrai para `cacheDir/import-<ts>/` validando cada entrada (o caminho canônico tem que estar dentro do staging; só são aceitos `data.json` e `images/<nome>`), valida o JSON e a versão e, numa `withTransaction`, limpa as tabelas e insere tudo (as FKs `deferred` permitem qualquer ordem). Só depois do commit troca `filesDir/images` pelo diretório de staging. O staging é apagado no `finally`.
- [ ] **Step 4:** Rodar → PASS. **Step 5:** Commit: `feat: zip backup export/import and settings store`.

---

### Task 7: Base da interface — navegação e componentes da wiki

**Files:**
- Create: `ui/navigation/{Routes,WikiNavHost,WikiScaffold}.kt`, `ui/components/*.kt`
- Modify: `MainActivity.kt` (usa `WikiScaffold`)
- Test: `ui/components/ComponentsScreenshotTest.kt`

**Interfaces:**
- Consumes: tema (Task 1), `ImageStore.file` (Task 4), `Rating.format` (Task 2).
- Produces:
  - Rotas `@Serializable`: `HomeRoute`, `CategoryRoute(category: String, sub: String? = null)`, `ArticleRoute(id: Long)`, `EditRoute(id: Long = 0, category: String = "", sub: String? = null)` (id 0 = novo), `SearchRoute`, `SettingsRoute`
  - `WikiScaffold(navController)`: barra superior preta com o logo "PaulinWiki" (com "Paulin" em branco e "Wiki" em verde), lupa → `SearchRoute`, menu ⋮ → "Configurações". Barra inferior: Início · Pessoas · Lugares · Mídias (ícones `Home`, `People`, `Place`, `Movie`), que somem nas telas de edição e de busca.
  - `Infobox(title: String, image: String?, rows: List<InfoRow>, sectionTitle: String = "Informações básicas", extra: @Composable ColumnScope.() -> Unit = {})` com `data class InfoRow(val label: String, val value: String, val onClick: (() -> Unit)? = null)`; linhas com valor em branco não aparecem.
  - `WikiSection(title: String, content: @Composable () -> Unit)` (título + linha verde de 2 dp)
  - `TableOfContents(titles: List<String>, onClick: (Int) -> Unit)` (recolhível, começa aberto, numerado)
  - `CategoryFooter(chips: List<Pair<String, () -> Unit>>)`
  - `ArticleCard(summary: ArticleSummary, onClick: () -> Unit)` (imagem 3:4 em mídias e 1:1 nas outras categorias; selo da nota quando `ratingTenths != null`)
  - `RatingBar(tenths: Int)` ("8,7 / 10" + barra verde), `PhotoGrid(paths, onClick: (Int) -> Unit)`, `ImageViewer(paths, start, onDismiss)` (pager em tela cheia), `WikiImage(path: String?, placeholderIcon: ImageVector, modifier)`
- [ ] **Step 1: Teste que falha:** `ComponentsScreenshotTest.infoboxPerson` (com `SampleData`: infobox com 5 linhas, uma delas vazia ⇒ não aparece; `onNodeWithText("Aniversário").assertExists()`, e `onAllNodesWithText("Ocupação").assertCountEquals(0)` quando vazia) + captura; `sectionAndToc` + captura; `articleCardWithRating` (`onNodeWithText("8,7").assertExists()`) + captura.
- [ ] **Step 2:** Rodar → FAIL. **Step 3:** Implementar. **Step 4:** Rodar `:app:recordRoborazziDebug` → PASS; revisar as PNGs geradas (cores, contraste, nada cortado em 411 dp de largura).
- [ ] **Step 5:** Commit: `feat: navigation shell and Fandom-style components`.

---

### Task 8: Início

**Files:**
- Create: `ui/home/{HomeScreen,HomeViewModel}.kt`
- Test: `ui/home/HomeViewModelTest.kt`, `ui/home/HomeScreenshotTest.kt`

**Interfaces:**
- Consumes: `WikiRepository.observeAll/observeCounts/observeRecent` (Task 3), `ArticleOfTheDay.pick` (Task 2), componentes (Task 7).
- Produces: `HomeViewModel(repo: WikiRepository, today: () -> LocalDate)` com `val state: StateFlow<HomeState>`; `data class HomeState(val total: Int, val counts: Map<Category, Int>, val articleOfTheDay: ArticleSummary?, val recent: List<ArticleSummary>)`.

- [ ] **Step 1: Testes que falham:** `state_reflectsCountsAndRecent` (com o Turbine); `articleOfTheDay_matchesDomainPick`; `emptyWiki_hasNullArticleOfTheDay`. Capturas: `home_withData` (verifica os textos "Bem-vindo à PaulinWiki", "ARTIGO DO DIA", "NAVEGAR", "EDITADOS RECENTEMENTE", e os chips "IFTM" e "Família") e `home_empty` ("Crie sua primeira página").
- [ ] **Step 2:** FAIL. **Step 3:** Implementar o layout da seção 7.3 do spec. Tocar num card de categoria abre `CategoryRoute(c)`; um chip abre `CategoryRoute(c, sub)`; "Ler artigo →" abre `ArticleRoute`; "Editados recentemente" mostra tempo relativo ("há 2 dias", "hoje"). **Step 4:** PASS e revisar as PNGs. **Step 5:** Commit: `feat: home screen with article of the day`.

---

### Task 9: Lista de categoria

**Files:**
- Create: `ui/list/{CategoryListScreen,CategoryListViewModel}.kt`
- Test: `ui/list/CategoryListViewModelTest.kt`, `ui/list/CategoryListScreenshotTest.kt`

**Interfaces:**
- Consumes: `WikiRepository.observeCategory` (Task 3), `ArticleCard` (Task 7).
- Produces: `enum class SortOrder(val label: String) { AZ("A–Z"), NOTA("Maior nota"), RECENTES("Recentes") }`; `CategoryListViewModel(repo, category: Category, initialSub: Subcategory?)` com `state: StateFlow<ListState>`, `fun selectSub(s: Subcategory?)` e `fun setSort(o: SortOrder)`; `data class ListState(val category: Category, val sub: Subcategory?, val sort: SortOrder, val items: List<ArticleSummary>, val sortOptions: List<SortOrder>)`.

- [ ] **Step 1: Testes que falham:** `sortAZ_isAccentInsensitive` ("Ágata" vem antes de "Bruno"); `sortByRating_putsUnratedLast`; `sortOptions_onlyMediaHasRating` (PESSOA ⇒ `[AZ]`; MIDIA ⇒ `[AZ, NOTA, RECENTES]`); `selectSub_filters`. Capturas: `list_people`, `list_media` (com os selos de nota).
- [ ] **Step 2:** FAIL. **Step 3:** Implementar: chips "Todos" + subcategorias, grade adaptativa (mínimo de 150 dp por coluna), FAB "+ Nova página" → `EditRoute(category = c.name, sub = selecionada?.name)`, estado vazio "Nenhuma página aqui ainda". **Step 4:** PASS. **Step 5:** Commit: `feat: category list with subcategory filters`.

---

### Task 10: Página de artigo

**Files:**
- Create: `ui/article/{ArticleScreen,ArticleViewModel,PersonBody,PlaceBody,MediaBody}.kt`
- Test: `ui/article/ArticleViewModelTest.kt`, `ui/article/ArticleScreenshotTest.kt`

**Interfaces:**
- Consumes: repositório (Task 3: `observeArticle`, `observeLinkedPeople`, `observeAppearances`, `observeChildPlaces`, `placeTrail`, `delete`), `Birthday.age`, `MediaLabels`, `InfoLinks` (Task 2), componentes (Task 7).
- Produces: `ArticleViewModel(repo, id: Long, today: () -> LocalDate)` com `state: StateFlow<ArticleState?>` e `suspend fun delete()`; `data class ArticleState(val full: ArticleFull, val linkedPeople: List<ArticleSummary>, val appearances: List<ArticleSummary>, val childPlaces: List<ArticleSummary>, val trail: List<ArticleSummary>, val sections: List<String>)`.

- [ ] **Step 1: Testes que falham:**
  - `sections_skipEmpty`: pessoa só com descrição e curiosidades ⇒ `["Descrição","Curiosidades"]`; com galeria ⇒ inclui "Galeria"; com aparições ⇒ inclui "Aparições".
  - `sections_media`: mídia com nota, favoritos e um link ⇒ contém "Minha experiência" e "Saiba mais" ("Saiba mais" aparece sempre em mídias).
  - `sections_place`: com filhos ⇒ contém "Lugares aqui".
  - Capturas (com verificação de texto): `person_full` ("Aniversário", "12/03/2001 (25 anos)", "Primeira aparição", "Abrir álbum no Google Fotos", "Categorias:"), `place_full` (trilha "Brasil › Minas Gerais", "Abrir no Maps", "Lugares aqui"), `media_full` ("Direção", "8,7 / 10", "Personagens favoritos", "Pessoas que me lembram", botões "TMDB" e "Filmow"), `album_labels` ("Artista", "Faixas favoritas", "Trecho favorito").
- [ ] **Step 2:** FAIL.
- [ ] **Step 3: Implementar** o layout da seção 7.5 do spec. A barra superior mostra a trilha "Categoria › Subcategoria", o lápis → `EditRoute(id)` e o menu "Apagar página" (com diálogo de confirmação; depois de apagar, volta). Curiosidades: cada linha não vazia vira um item "•". O botão do Google Fotos só aparece se o link começar com `http`; abre com `Intent.ACTION_VIEW`. "Abrir no Maps" usa `InfoLinks.maps`. Os chips de pessoas ligadas e de aparições navegam para os artigos. Tocar num item do sumário rola até a seção (`LazyColumn` + `animateScrollToItem`). A galeria abre o `ImageViewer`.
- [ ] **Step 4:** PASS e revisar as quatro PNGs. **Step 5:** Commit: `feat: Fandom-style article pages for people, places and media`.

---

### Task 11: Edição

**Files:**
- Create: `ui/edit/{EditArticleScreen,EditArticleViewModel,RatingInput,PersonPickerDialog,PlacePickerDialog}.kt`
- Test: `ui/edit/EditArticleViewModelTest.kt`, `ui/edit/RatingInputTest.kt`, `ui/edit/EditScreenshotTest.kt`

**Interfaces:**
- Consumes: `WikiRepository.loadDraft/save/descendantPlaceIds/observeCategory` (Task 3), `ImageStore.importUri` (Task 4), `Rating`, `Birthday.isValid`, `MediaLabels` (Task 2), `CoverResult` (Task 5).
- Produces:
  - `EditArticleViewModel(repo, images, id: Long, category: Category?, initialSub: Subcategory?)` com `state: StateFlow<EditState>`, `fun update(transform: (Article) -> Article)`, `fun toggleSub(s: Subcategory)`, `fun setProfileImage(uri: Uri)`, `fun addGallery(uris: List<Uri>)`, `fun removeGallery(index: Int)`, `fun setLinkedPeople(ids: List<Long>)`, `fun applyCover(result: CoverResult, imagePath: String)` (usado na Task 12), `suspend fun save(): Long?` (null se inválido)
  - `data class EditState(val draft: ArticleDraft, val dirty: Boolean, val errors: Map<String, String>, val busy: Boolean, val excludedParentIds: Set<Long>)`
  - `RatingInput(tenths: Int?, onChange: (Int?) -> Unit)`

- [ ] **Step 1: Testes que falham:**
  - `newPerson_preselectsInitialSub` e `toggleSub_person_allowsMultiple`; `toggleSub_media_isSingle` (escolher SERIE depois de FILME ⇒ `{SERIE}`).
  - `save_requiresTitle` ⇒ `errors["title"] == "Dê um título à página"`; `save_personRequiresGroup` ⇒ `errors["subcategories"] == "Escolha pelo menos um grupo"`; `save_invalidBirthday` ⇒ `errors["birthday"] == "Use dd/mm/aaaa ou dd/mm"`.
  - `dirty_falseUntilChange_trueAfterUpdate`.
  - `excludedParentIds_containsSelfAndDescendants`.
  - `applyCover_fillsOnlyEmptyFields`: `year` já preenchido continua igual; `originalTitle` e `creator`, que estavam vazios, são preenchidos; `imagePath` e `tmdbId` são trocados.
  - `RatingInputTest`: começa com "Sem nota"; tocar "+" com 87 ⇒ 88; "+" com 100 continua 100; "−" com 0 continua 0; o slider em 0,0 ⇒ 0 (e não null); o botão "Remover nota" ⇒ null.
  - Capturas: `edit_person`, `edit_media_film` (rótulos "Direção", "Personagens favoritos", "Momento favorito", o número grande "8,7"), `edit_place` (campo "Localizado em").
- [ ] **Step 2:** FAIL.
- [ ] **Step 3: Implementar** o formulário da seção 7.6 do spec: Salvar/Cancelar na barra superior; o voltar com `dirty` pede confirmação ("Descartar alterações?"); fotos pelo `PickVisualMedia` (perfil) e pelo `PickMultipleVisualMedia` (galeria, com miniaturas e "×" para remover); `PersonPickerDialog` com busca, multi-seleção e foto; `PlacePickerDialog` com busca, opção "Nenhum" e sem os `excludedParentIds`; os campos de mídia mudam de rótulo com `MediaLabels`; "Plataforma" só em JOGO; status com chips; Curiosidades com a dica "Uma curiosidade por linha". O botão "Buscar capa" fica visível, mas desabilitado até a Task 12. Depois de salvar, vai para `ArticleRoute(id)`, tirando a edição da pilha.
- [ ] **Step 4:** PASS. **Step 5:** Commit: `feat: article editor with photos, links and rating`.

---

### Task 12: Tela de busca de capa

**Files:**
- Create: `ui/edit/{CoverSearchSheet,CoverSearchViewModel}.kt`
- Modify: `EditArticleScreen.kt` (habilita "Buscar capa", "Buscar no Google Imagens" e "Escolher da galeria")
- Test: `ui/edit/CoverSearchViewModelTest.kt`, captura `cover_sheet_results`

**Interfaces:**
- Consumes: `CoverSearch.search` (Task 5), `ImageStore.importBytes` (Task 4), um `HttpFetcher` para bytes (adicionar `suspend fun getBytes(url: String): ByteArray` ao `OkHttpFetcher`), `EditArticleViewModel.applyCover` (Task 11), `InfoLinks.imageSearch` (Task 2).
- Produces: `CoverSearchViewModel(search: CoverSearch, downloader: suspend (String) -> ByteArray, images: ImageStore)` com `state: StateFlow<CoverUiState>`, `fun query(sub: Subcategory, text: String)` e `suspend fun choose(result: CoverResult): String` (retorna o caminho salvo); `sealed interface CoverUiState { Idle; Loading; Results(items, failedSources); Error(message) }`.

- [ ] **Step 1: Testes que falham:** `query_showsResults`; `allSourcesFail_showsOfflineMessage` ⇒ `Error("Sem conexão; tente de novo ou escolha da galeria")`; `partialFailure_keepsResultsAndListsFailed`; `emptyResults_showsNothingFound` ⇒ `Results(emptyList(), …)`, que a UI mostra como "Nada encontrado"; `choose_downloadsAndStores` (o downloader falso devolve bytes PNG ⇒ o caminho combina com `images/…jpg`).
- [ ] **Step 2:** FAIL. **Step 3:** Implementar um `ModalBottomSheet` com o campo de busca preenchido com o título, a grade de resultados (imagem, título, ano, fonte) e a mensagem "Algumas fontes não responderam: …" quando necessário. Ao escolher, salva a imagem e chama `applyCover`. **Step 4:** PASS. **Step 5:** Commit: `feat: cover search sheet in media editor`.

---

### Task 13: Busca global

**Files:**
- Create: `ui/search/{SearchScreen,SearchViewModel}.kt`
- Test: `ui/search/SearchViewModelTest.kt`

**Interfaces:**
- Consumes: `WikiRepository.search` (Task 3).
- Produces: `SearchViewModel(repo)` com `fun onQuery(text: String)` e `results: StateFlow<Map<Category, List<ArticleSummary>>>` (com debounce de 250 ms; consulta em branco ⇒ mapa vazio).

- [ ] **Step 1: Testes que falham:** `blankQuery_empty`; `groupsByCategory_inCategoryOrder`; `debounce_onlyLastQueryRuns` (`runTest` + `advanceTimeBy`).
- [ ] **Step 2:** FAIL. **Step 3:** Implementar o campo com foco automático, os resultados agrupados com cabeçalho por categoria e o vazio "Nada encontrado para “x”". **Step 4:** PASS. **Step 5:** Commit: `feat: global search`.

---

### Task 14: Configurações (TMDB e backup)

**Files:**
- Create: `ui/settings/{SettingsScreen,SettingsViewModel}.kt`
- Test: `ui/settings/SettingsViewModelTest.kt`, captura `settings`

**Interfaces:**
- Consumes: `SettingsStore` e `BackupManager` + `backupFileName` (Task 6).
- Produces: `SettingsViewModel(settings, backup, open: (Uri) -> InputStream, create: (Uri) -> OutputStream, today: () -> LocalDate)` com `state: StateFlow<SettingsState>`, `fun saveKey(k: String)`, `fun export(uri: Uri)`, `fun inspect(uri: Uri)` e `fun confirmImport()`; `data class SettingsState(val tmdbKeySet: Boolean, val message: String?, val pendingImport: BackupInfo?, val busy: Boolean)`.

- [ ] **Step 1: Testes que falham:** `export_success_message` ⇒ "Backup salvo"; `inspect_setsPendingImport`; `confirmImport_success_message` ⇒ "Backup restaurado: N páginas"; `import_failure_showsMessageAndKeepsData` (`BackupException("Arquivo de backup inválido")` ⇒ `message` = essa mensagem).
- [ ] **Step 2:** FAIL.
- [ ] **Step 3: Implementar.** Campo da chave TMDB (mascarado, com o link "Como conseguir uma chave" → `https://www.themoviedb.org/settings/api`); "Exportar backup" com `CreateDocument("application/zip")` e o nome de `backupFileName`; "Importar backup" com `OpenDocument(arrayOf("application/zip"))` → diálogo "Substituir todos os dados por este backup? (N páginas, M fotos, de dd/mm/aaaa)"; "Sobre" com o `versionName`.
- [ ] **Step 4:** PASS. **Step 5:** Commit: `feat: settings with TMDB key and backup`.

---

### Task 15: Ícone, APK final e entrega

**Files:**
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`, `res/values/ic_launcher_background.xml`
- Modify: `README.md` (como compilar e instalar, onde está a chave, fontes de capa, URLs não conferidas)
- Test: `app/src/test/java/com/paulinwiki/FullAppScreenshotTest.kt`

- [ ] **Step 1:** Escrever `FullAppScreenshotTest`: sobe o `WikiScaffold` com o banco populado pelo `SampleData` e captura Início → Pessoas → artigo de pessoa → artigo de mídia → edição de mídia, navegando por cliques (`performClick`). Isso prova que a navegação funciona de ponta a ponta.
- [ ] **Step 2:** Ícone adaptativo: "PW" branco, com o "W" verde, sobre fundo preto.
- [ ] **Step 3:** Rodar `./gradlew :app:testDebugUnitTest :app:recordRoborazziDebug :app:assembleRelease`. Esperado: todos os testes passam, e `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` mostra o certificado `CN=PaulinWiki`.
- [ ] **Step 4:** Copiar o APK para `/home/user/PaulinWiki/dist/PaulinWiki-1.0.apk` e as capturas principais para `dist/screenshots/`; gerar `dist/PaulinWiki-source.zip` (repositório inteiro com `keystore/`, sem `build/` nem `local.properties`). Se Paulin tiver passado um repositório do GitHub, fazer push para ele.
- [ ] **Step 5:** Commit: `chore: launcher icon, release build and docs`. Enviar o APK, as capturas e o zip pelo SendUserFile.
