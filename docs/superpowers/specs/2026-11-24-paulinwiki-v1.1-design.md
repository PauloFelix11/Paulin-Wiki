# PaulinWiki 1.1 — Design

Data: 2026-11-24 · Status: **aprovado** (Haiku 5.5 como padrão, decisão de Paulin) · Base: `2026-11-24-paulinwiki-design.md` (v1.0)

## 1. Intenção

Três pedidos de Paulin depois de usar a versão 1.0.1:

1. **Bug:** buscar a capa de uma mídia pelos dados móveis mostra "Sem conexão".
2. **Preencher os dados públicos das mídias** a partir de um repositório de informação,
   deixando para Paulin só as partes pessoais.
3. **Claude dentro do app** para ajudar a preencher os campos dos artigos.
   Decisão de Paulin (opção c): em **Pessoas**, a IA só organiza as anotações que Paulin
   escrever, sem inventar nada; em **Mídias e Lugares**, ela também completa o que é público,
   com busca na web.

## 2. Objetivos, não-objetivos e anti-objetivos

**Objetivos**
- A busca de capas funciona nos dados móveis sempre que houver uma fonte que responda, e quando
  nenhuma responder, a mensagem diz o motivo real.
- Escolher um item na busca de capa preenche também os campos públicos vazios.
- Um botão "Preencher com IA" em toda página em edição, com prévia do que vai mudar.
- O Claude também busca capas quando as fontes gratuitas recusarem.

**Não-objetivos**
- Conversar com a wiki ou fazer perguntas sobre ela (chat).
- Servidor próprio, conta, login.
- Gravar áudio. O teclado do Android já tem ditado por voz para escrever as anotações.
- A IA agir sozinha, sem Paulin tocar no botão.

**Anti-objetivos**
- **A IA inventar coisas sobre pessoas reais.** Em Pessoas ela só usa o que está nas anotações.
- **Sobrescrever em silêncio o que Paulin escreveu.** Por padrão só os campos vazios são
  preenchidos, e tudo passa por uma prévia antes de entrar no formulário. Nada é salvo sem
  "Salvar".
- **Custo surpresa.** A IA só roda quando Paulin toca no botão, e as Configurações mostram uma
  estimativa de custo.

## 3. Restrições

- A chave da API da Anthropic é **paga por uso** e separada da assinatura do Claude. Ela é criada
  em console.anthropic.com e guardada só no celular (DataStore, como a chave do TMDB), fora do
  backup.
- Usar a IA envia à Anthropic o texto do artigo e as anotações.
- O SDK oficial (`com.anthropic:anthropic-java`) traz Jackson, kotlin-reflect e OpenTelemetry;
  o APK deve crescer alguns MB. Não há emulador aqui: o teste contra a API real fica para o
  celular (ou para uma chave de teste, se Paulin quiser fornecer).
- Neste ambiente a Wikipédia (api.php e REST) e o Google Books respondem 429 o tempo todo, o
  mesmo sintoma dos dados móveis. Isso serve para reproduzir o bug.

## 4. Causa do bug (investigada)

Sem chave do TMDB, a **única** fonte de filmes é a Wikipédia. Nas operadoras móveis o IP é
compartilhado (CGNAT), e a Wikimedia limita requisições anônimas por IP. Medido daqui, de um IP
também compartilhado:

| Fonte | Resposta |
|---|---|
| pt.wikipedia.org / en.wikipedia.org (api.php e REST) | 429 sempre, `retry-after` de 20–34 s |
| www.googleapis.com (Books) | 429 "Quota exceeded" |
| openlibrary.org | 200 em 4–8 s, às vezes 500 |
| itunes.apple.com, store.steampowered.com | 200 rápido |

Quando todas as fontes de um tipo falham, `CoverSearchViewModel` mostra
"Sem conexão; tente de novo ou escolha da galeria", qualquer que seja o motivo.

## 5. Abordagens consideradas

| Decisão | Opções | Escolha |
|---|---|---|
| Onde roda a IA | SDK oficial no celular · servidor intermediário · compartilhar com o app do Claude | **SDK oficial no celular**: sem servidor nem custo fixo; a chave no aparelho é aceitável num app pessoal |
| Dados públicos | bancos gratuitos por tipo · só IA | **Bancos por tipo, com IA como reserva**: gratuitos e factuais |
| Saída estruturada da IA | JSON output (`output_config.format`) · ferramenta própria com `strict: true` | **Ferramenta `preencher_campos` com `strict: true`**: a busca na web gera citações, e a documentação diz que o JSON output é incompatível com citações |

## 6. Parte A — Correção da busca de capas

1. **Classificar a falha de cada fonte** (`SourceFailure`): `OFFLINE` (sem rede ativa no
   `ConnectivityManager`, `UnknownHostException`, `ConnectException`), `LIMITE` (HTTP 429 ou 403),
   `DEMOROU` (`SocketTimeoutException`), `ERRO` (5xx, resposta ilegível). A falha guarda o
   `Retry-After` quando houver.
2. **Mensagens verdadeiras.** "Sem conexão com a internet" só quando o motivo é `OFFLINE`. Nos
   outros casos: "As fontes não responderam agora: Wikipédia (limite de acesso), …". E, conforme
   o caso:
   - sem chave do TMDB, em filmes e séries: "A chave grátis do TMDB deixa a busca de filmes e
     séries mais confiável";
   - com chave da Anthropic: botão "Buscar com IA".
3. **Uma nova tentativa** por fonte em `DEMOROU`, ou em `LIMITE` com `Retry-After` ≤ 3 s.
4. **Tempos de espera:** conexão 15 s, leitura 20 s (o Open Library chegou a 8 s).
5. **Wikimedia:** a identificação do app (`User-Agent`) ganha a página do projeto quando houver
   repositório; sem isso, fica como está. **[decisão minha]**

## 7. Parte B — "Buscar capa e dados" (bancos públicos)

- A janela de busca de capa passa a se chamar **"Buscar capa e dados"**. Ao escolher um item, o
  app baixa a capa (se a opção "Usar esta capa" estiver marcada) **e busca os detalhes do item**
  para preencher só os campos públicos **vazios**: Título original, Ano, Gênero, Criador
  (Direção/Criação/Desenvolvedora/Artista/Autor(a)), Plataforma (jogos) e Sinopse/descrição.
- "Usar esta capa" vem marcada quando a mídia não tem imagem e desmarcada quando já tem.
  **[decisão minha]**
- Campos pessoais (nota, status, consumido em, sentimentos, favoritos, momento, pessoas)
  **nunca** são tocados.

| Fonte do item escolhido | Detalhes (todos sem chave, exceto TMDB) |
|---|---|
| TMDB filme/série | `movie/{id}` ou `tv/{id}` em pt-BR com créditos: sinopse, gêneros, direção (crew "Director") ou criadores, título original, ano |
| Steam | `appdetails?appids={id}&l=brazilian`: descrição curta em português, gêneros, desenvolvedora, plataformas (Windows/Mac/Linux), ano |
| iTunes (álbum) | `lookup?id={collectionId}&country=BR`: gênero, artista, ano |
| Google Books | `volumes/{id}`: descrição, autores, ano, categorias |
| Open Library | `works/{key}.json`: descrição, assuntos (gênero) |
| TVmaze | `shows/{id}`: gêneros, estreia. A sinopse vem em inglês, por isso não entra |
| Wikipédia | resumo REST da página pt (`page/summary`): o primeiro parágrafo vira sinopse/descrição |

- Os resultados de busca passam a guardar o identificador do item na fonte (`sourceId`), para
  buscar os detalhes depois.
- Se a busca de detalhes falhar, a capa e os dados que vieram na lista continuam valendo, com o
  aviso "Não foi possível buscar os detalhes".

## 8. Parte C — Claude no app

### 8.1 Configurações
- Seção "Assistente de IA (Claude)":
  - campo da chave da API (mascarado) e link "Como conseguir uma chave"
    (`https://console.anthropic.com/settings/keys`);
  - escolha do modelo: **Claude Haiku 5.5** (`claude-haiku-5-5`, **padrão**, decisão de Paulin:
    muito mais barato) ou **Claude Opus 5.5** (`claude-opus-5-5`, melhor qualidade);
  - estimativa de custo: "Cada preenchimento custa cerca de US$ 0,04 a US$ 0,15 com o Opus 5.5 e
    menos de US$ 0,01 com o Haiku 5.5" (preços: Opus 5.5 US$ 4/US$ 20 e Haiku 5.5
    US$ 0,10/US$ 0,50 por milhão de tokens de entrada/saída; busca na web US$ 10 por mil).
- A chave e o modelo não vão no backup.

### 8.2 Edição: "✨ Preencher com IA"
- Aparece em toda página em edição quando há chave configurada; sem chave, leva às
  Configurações.
- Abre uma janela com "Suas anotações" (texto livre, obrigatório em Pessoas e opcional nas outras
  categorias) e o botão "Preencher".
- **Pessoas:** sem busca na web. A IA distribui nos campos (infobox, Descrição, Sentimentos,
  Curiosidades) **apenas** o que as anotações dizem; o que não estiver nelas fica vazio.
- **Lugares:** busca na web (no máximo 3) para Descrição geral, Curiosidades e Endereço. Primeira
  visita e Sentimentos só saem das anotações.
- **Mídias:** busca na web (no máximo 3) para os campos públicos (os mesmos da Parte B, mais
  Curiosidades públicas). Os campos pessoais (favoritos, momento, sentimentos, consumido em,
  status, nota) só saem das anotações.
- **Prévia:** uma lista "campo → valor proposto" com uma caixa de seleção por campo. Vêm marcados
  os campos que estavam vazios. A opção "Também substituir campos já preenchidos" fica desligada
  por padrão. "Aplicar" leva os valores para o formulário; nada é salvo sem "Salvar".
- Também mostra o custo daquela chamada (tokens × preço do modelo + US$ 0,01 por busca na web),
  em dólares, que é como a Anthropic cobra, num rodapé discreto. **[decisão minha]**
- A IA **não** mexe nas ligações (Localizado em, Pessoas que me lembram), na foto nem nos grupos
  ou tipo: só nos campos de texto. **[decisão minha]**

### 8.3 Buscar capa com IA
- Na janela "Buscar capa e dados", o botão "Buscar com IA" (quando há chave) pede ao Claude, com
  busca na web, até 6 imagens de capa (URL direta da imagem, título, ano, página de origem). Elas
  aparecem na mesma grade; escolher uma baixa a imagem como hoje.

### 8.4 Implementação
- SDK oficial `com.anthropic:anthropic-java` (versão estável mais recente) com
  `AnthropicOkHttpClient.builder().apiKey(chave)`; chamada não-streaming `messages().create`,
  `maxTokens` 16000, modelo das Configurações, raciocínio adaptativo (padrão do modelo; não enviar
  `budget_tokens` nem `disabled`).
- Ferramentas da chamada: busca na web (maxUses 3; só em Lugares, Mídias e busca de capa) na
  versão que o modelo aceita: `WebSearchTool20260209` no Opus 5.5 e a básica
  `WebSearchTool20250305` no Haiku 5.5, que não aparece na lista da versão nova) e a ferramenta própria **`preencher_campos`** (ou `propor_capas`) com `strict: true` e um
  esquema por categoria, em que todos os campos são strings anuláveis. `tool_choice` automático: a
  instrução diz para chamar a ferramenta exatamente uma vez no final. Se não houver chamada, o app
  tenta uma vez de novo e depois mostra um erro.
- Prompt de sistema em português com as regras: nunca inventar informação pessoal; dados públicos
  só se confirmados pela busca ou se tiver certeza; responder em português do Brasil; datas no
  formato do app; chamar a ferramenta uma vez.
- Tratar `pause_turn` (continuar a conversa, até 3 vezes), `refusal` ("A IA recusou este pedido"),
  `max_tokens` e erros tipados do SDK: 401 "Chave inválida", 429 "Limite de uso da sua conta
  Anthropic", 529/5xx "Serviço sobrecarregado, tente de novo", rede.
- Fallback do lado do servidor em caso de recusa: **só com o Opus 5.5** (`fallbacks: "default"`,
  beta `server-side-fallback-2026-07-01`), se o SDK expuser no builder do endpoint beta. O Haiku
  5.5 não tem fallback de servidor, e o parâmetro não deve ser enviado com ele.
- O raciocínio adaptativo vem ligado por padrão nos dois modelos: a resposta pode começar com
  blocos `thinking`, então os blocos são lidos pelo tipo, e na continuação de `pause_turn` o
  conteúdo do assistente volta inteiro, sem alterações.
- O cliente HTTP usa OkHttp, como o resto do app; tudo roda fora da thread principal.

## 9. Testes e verificação
- **Parte A:** testes de classificação de falhas (fetcher falso lançando cada exceção e cada
  status) e das mensagens; teste reproduzindo o bug: todas as fontes com 429 → a mensagem não
  pode ser "Sem conexão com a internet".
- **Parte B:** parsers de detalhes com respostas reais capturadas (Steam, iTunes, Open Library) e
  escritas à mão (TMDB, Google Books, TVmaze, Wikipédia REST); preenche só campos vazios; nunca
  toca nos campos pessoais.
- **Parte C:** o SDK apontado para um servidor local (MockWebServer) com respostas da Messages API
  salvas como exemplo:
  - verificar o formato da requisição (modelo, ferramentas, `strict`, sem `budget_tokens`);
  - extrair os campos da ferramenta;
  - tratar `pause_turn`, recusa, 401, 429 e ausência de chamada;
  - a regra de Pessoas: sem ferramenta de busca na web e só campos das anotações;
  - o ViewModel da prévia (seleção padrão, "substituir preenchidos").
  - Sem chamadas reais à API: elas custam dinheiro de Paulin.
- Capturas das telas novas (janela da IA, prévia, Configurações).

## 10. Entrega
- Versão **1.1.0** (versionCode 3), com a mesma chave de assinatura, instalando por cima da 1.0.1.
- README: como criar a chave da Anthropic, custos, privacidade.

## 11. O que fica a critério do construtor
- Nomes de classes e a divisão em arquivos; o texto exato dos prompts, dentro das regras de 8.4.
- Os nomes exatos dos builders do SDK Java, conferidos no jar.
- O layout das janelas novas, no padrão visual atual.
