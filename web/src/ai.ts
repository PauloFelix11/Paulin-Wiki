// Claude no navegador (mesmos campos, regras e ferramentas do app). Cancelar = AbortController.
import { CATEGORY_LABEL, MEDIA_STATUS, MediaLabels, Mentions, OwnerFields, PetFields, Rating, StoryFields, aiNotesOnly, folded, subLabel, type ExtraField } from './domain'
import type { Article, StoryCharacter, Subcategory } from './model'
import { costUsd, settings, type AiModel } from './settings'

export interface AiField { key: string; label: string; personal: boolean; get: (a: Article) => string; set: (a: Article, v: string) => Article; hint?: string }

const text = (key: string, label: string, personal: boolean, get: (a: Article) => string, set: (a: Article, v: string) => Article): AiField => ({ key, label, personal, get, set })
const extra = (f: ExtraField, label = f.label): AiField =>
  text(f.key, label, true, (a) => a.extras[f.key] ?? '', (a, v) => ({ ...a, extras: { ...a.extras, [f.key]: v } }))

const status: AiField = {
  key: 'status', label: 'Status', personal: true,
  get: (a) => MEDIA_STATUS.find((s) => s.id === a.status)?.label ?? '',
  set: (a, v) => { const s = MEDIA_STATUS.find((x) => folded(x.label) === folded(v)); return s ? { ...a, status: s.id } : a },
  hint: 'Status: exatamente um destes: ' + MEDIA_STATUS.map((s) => s.label).join(', '),
}
const rating: AiField = {
  key: 'nota', label: 'Nota (0 a 10)', personal: true,
  get: (a) => (a.ratingTenths === null ? '' : Rating.format(a.ratingTenths)),
  set: (a, v) => { const t = Rating.parse(v); return t === null ? a : { ...a, ratingTenths: t } },
  hint: 'Nota de 0 a 10 com no máximo uma casa decimal, só o número (ex.: 8,5)',
}
const published: AiField = {
  key: 'publicada', label: StoryFields.published.label, personal: true,
  get: (a) => a.extras[StoryFields.published.key] ?? '',
  set: (a, v) => { const o = StoryFields.publishedOptions.find((x) => folded(x) === folded(v)); return o ? { ...a, extras: { ...a.extras, [StoryFields.published.key]: o } } : a },
  hint: 'Já foi publicada? Exatamente Sim ou Não',
}

export function mergeCharacters(current: StoryCharacter[], value: string): StoryCharacter[] {
  const result = [...current]
  for (const raw of value.split('\n')) {
    const line = raw.trim().replace(/^[-•]/, '').trim()
    if (!line) continue
    const m = /\s*(:|—|–|\s-\s)\s*/.exec(line)
    const name = (m ? line.slice(0, m.index) : line).trim()
    const desc = m ? line.slice(m.index + m[0].length).trim() : ''
    if (!name) continue
    const i = result.findIndex((c) => folded(c.name) === folded(name))
    if (i >= 0) { if (desc) result[i] = { ...result[i], description: desc } }
    else result.push({ id: crypto.randomUUID(), name, description: desc, imagePath: null })
  }
  return result
}

const characters: AiField = {
  key: 'personagens', label: 'Personagens', personal: true,
  get: (a) => a.characters.filter((c) => c.name.trim()).map((c) => (c.description.trim() ? `${c.name}: ${c.description}` : c.name)).join('\n'),
  set: (a, v) => ({ ...a, characters: mergeCharacters(a.characters, v) }),
  hint: 'Personagens, um por linha, no formato Nome: descrição',
}

export const AiFields = {
  forOwner(): AiField[] {
    return [
      text('nome_completo', 'Nome completo', true, (a) => a.fullName, (a, v) => ({ ...a, fullName: v })),
      text('apelidos', 'Apelido(s)', true, (a) => a.nicknames, (a, v) => ({ ...a, nicknames: v })),
      text('aniversario', 'Aniversário (dd/mm/aaaa ou dd/mm)', true, (a) => a.birthday, (a, v) => ({ ...a, birthday: v })),
      text('cidade_natal', 'Cidade natal', true, (a) => a.hometown, (a, v) => ({ ...a, hometown: v })),
      text('ocupacao', 'Ocupação', true, (a) => a.occupation, (a, v) => ({ ...a, occupation: v })),
      text('descricao', 'Quem eu sou', true, (a) => a.description, (a, v) => ({ ...a, description: v })),
      ...OwnerFields.all.map((f) => extra(f, f.sub ? `${f.label} favoritos` : f.label)),
      text('curiosidades', 'Curiosidades (uma por linha)', true, (a) => a.trivia, (a, v) => ({ ...a, trivia: v })),
    ]
  },
  forArticle(a: Article, sub?: Subcategory): AiField[] {
    if (a.isOwner) return AiFields.forOwner()
    const s = sub ?? 'FILME'
    switch (a.category) {
      case 'STORY': return [
        text('genero', 'Gênero', true, (x) => x.genre, (x, v) => ({ ...x, genre: v })), extra(StoryFields.since), published,
        text('resumo', 'Resumo da história', true, (x) => x.description, (x, v) => ({ ...x, description: v })), characters,
        ...StoryFields.texts.map((f) => extra(f)),
      ]
      case 'PET': return [
        extra(PetFields.species), text('apelidos', 'Apelido(s)', true, (x) => x.nicknames, (x, v) => ({ ...x, nicknames: v })), extra(PetFields.age),
        text('apresentacao', 'Apresentação do bichinho', true, (x) => x.description, (x, v) => ({ ...x, description: v })),
        ...PetFields.texts.map((f) => extra(f)),
      ]
      case 'PESSOA': return [
        text('nome_completo', 'Nome completo', true, (x) => x.fullName, (x, v) => ({ ...x, fullName: v })),
        text('apelidos', 'Apelido(s)', true, (x) => x.nicknames, (x, v) => ({ ...x, nicknames: v })),
        text('aniversario', 'Aniversário (dd/mm/aaaa ou dd/mm)', true, (x) => x.birthday, (x, v) => ({ ...x, birthday: v })),
        text('cidade_natal', 'Cidade natal', true, (x) => x.hometown, (x, v) => ({ ...x, hometown: v })),
        text('ocupacao', 'Ocupação', true, (x) => x.occupation, (x, v) => ({ ...x, occupation: v })),
        text('relacao', 'Relação comigo', true, (x) => x.relationship, (x, v) => ({ ...x, relationship: v })),
        text('primeira_aparicao', 'Primeira aparição', true, (x) => x.firstAppearance, (x, v) => ({ ...x, firstAppearance: v })),
        text('descricao', 'Descrição', true, (x) => x.description, (x, v) => ({ ...x, description: v })),
        text('sentimentos', 'Sentimentos', true, (x) => x.feelings, (x, v) => ({ ...x, feelings: v })),
        text('curiosidades', 'Curiosidades (uma por linha)', true, (x) => x.trivia, (x, v) => ({ ...x, trivia: v })),
      ]
      case 'LUGAR': return [
        text('descricao', 'Descrição geral', false, (x) => x.description, (x, v) => ({ ...x, description: v })),
        text('curiosidades', 'Curiosidades (uma por linha)', false, (x) => x.trivia, (x, v) => ({ ...x, trivia: v })),
        text('endereco', 'Endereço', false, (x) => x.address, (x, v) => ({ ...x, address: v })),
        text('primeira_visita', 'Primeira visita', true, (x) => x.firstVisit, (x, v) => ({ ...x, firstVisit: v })),
        text('sentimentos', 'Sentimentos', true, (x) => x.feelings, (x, v) => ({ ...x, feelings: v })),
      ]
      case 'MIDIA': return [
        text('titulo_original', 'Título original', false, (x) => x.originalTitle, (x, v) => ({ ...x, originalTitle: v })),
        text('ano', 'Ano', false, (x) => x.year, (x, v) => ({ ...x, year: v })),
        text('genero', 'Gênero', false, (x) => x.genre, (x, v) => ({ ...x, genre: v })),
        text('criador', MediaLabels.creator(s), false, (x) => x.creator, (x, v) => ({ ...x, creator: v })),
        ...(MediaLabels.hasPlatform(s) ? [text('plataforma', 'Plataforma', false, (x) => x.platform, (x, v) => ({ ...x, platform: v }))] : []),
        ...(MediaLabels.hasSynopsis(s) ? [text('descricao', 'Sinopse / descrição', false, (x) => x.description, (x, v) => ({ ...x, description: v }))] : []),
        text('curiosidades', 'Curiosidades (uma por linha)', false, (x) => x.trivia, (x, v) => ({ ...x, trivia: v })),
        text('favoritos', MediaLabels.favorites(s), true, (x) => x.favorites, (x, v) => ({ ...x, favorites: v })),
        ...(MediaLabels.hasMoment(s) ? [text('momento_favorito', MediaLabels.moment(s), true, (x) => x.favoriteMoment, (x, v) => ({ ...x, favoriteMoment: v }))] : []),
        text('sentimentos', 'Sentimentos', true, (x) => x.feelings, (x, v) => ({ ...x, feelings: v })),
        text('consumido_em', 'Consumido em', true, (x) => x.consumedAt, (x, v) => ({ ...x, consumedAt: v })),
        status, rating,
      ]
    }
  },
}

// ---------- Textos para a IA (os mesmos do app) ----------
const OWNER = 'Paulin, o dono da wiki, é homem: sempre que se referir a ele, use o masculino (ex.: "amigo de Paulin", "ele conheceu", "o autor"). ' +
  'As anotações estão em primeira pessoa: "eu" é Paulin. Não deduza o gênero das outras pessoas pelo nome; use o que as anotações disserem ou uma forma neutra.'
const EMPTY = '"" (string vazia)'

export const Prompts = {
  fill(a: Article, fields: AiField[]): string {
    const personal = fields.filter((f) => f.personal).map((f) => f.key).join(', ')
    const rules = a.isOwner
      ? `Esta é a página do próprio Paulin (Paulo): autoavaliação, pessoas e mídias favoritas, anotações. Use apenas o que está nas anotações dele, escrevendo sobre ele em terceira pessoa. Não invente nem deduza nada. Campo sem informação nas anotações = ${EMPTY}.`
      : a.category === 'STORY'
        ? `Esta é uma história de ficção escrita por Paulin. Use apenas o que está nas anotações dele (enredo, personagens, andamento). Não invente nada da história. Personagens: um por linha, no formato Nome: descrição. Campo sem informação nas anotações = ${EMPTY}.`
        : a.category === 'PET'
          ? `Este é um bichinho de estimação da vida de Paulin. Use apenas o que está nas anotações. Não invente nem deduza nada sobre o animal. Campo sem informação nas anotações = ${EMPTY}.`
          : a.category === 'PESSOA'
            ? `Esta é uma pessoa real da vida de Paulin. Use apenas o que está nas anotações. Não invente nem deduza nada sobre a pessoa. Campo sem informação nas anotações = ${EMPTY}.`
            : `Campos pessoais (${personal}) só podem vir das anotações de Paulin; sem informação, ${EMPTY}. Campos públicos: pesquise na web quando não tiver certeza; se não conseguir confirmar, ${EMPTY}.`
    return [
      'Você ajuda a preencher uma página da PaulinWiki, a wiki pessoal de Paulin.', OWNER, rules,
      'Escreva em português do Brasil, em tom de enciclopédia, sem markdown.',
      'Datas no formato dd/mm/aaaa. Curiosidades: uma por linha, sem marcadores.',
      'Para citar um artigo da wiki num texto, escreva exatamente @[Título] usando só os títulos da lista enviada; cite apenas o que as anotações ou a pesquisa mencionarem.',
      'Ao terminar, chame a ferramenta preencher_campos exatamente uma vez.',
    ].join('\n')
  },
  fillUser(a: Article, sub: Subcategory | undefined, notes: string, fields: AiField[], titles: string[]): string {
    const current = fields.map((f) => [f, f.get(a)] as const).filter(([, v]) => v.trim()).map(([f, v]) => `- ${f.label}: ${v}`)
    return [
      `Página: ${CATEGORY_LABEL[a.category]}${sub ? ` · ${subLabel(sub)}` : ''}`,
      `Título: ${a.title}`,
      current.length ? `Valores atuais:\n${current.join('\n')}` : null,
      titles.length ? `Artigos que podem ser citados: ${titles.slice(0, 300).map((t) => `@[${t}]`).join(', ')}` : null,
      `Anotações de Paulin:\n${notes.trim() || '(nenhuma)'}`,
    ].filter(Boolean).join('\n')
  },
  covers: () => 'Você encontra imagens de capa para a PaulinWiki.\nUse a busca na web e devolva até 6 imagens: URL direta do arquivo de imagem (jpg, png ou webp),\nde preferência de upload.wikimedia.org, image.tmdb.org, m.media-amazon.com ou do site oficial.\nTítulos em português do Brasil quando existirem. Ao terminar, chame a ferramenta propor_capas exatamente uma vez.',
  caption: (withPhoto: boolean) => [
    'Você escreve legendas para fotos da galeria da PaulinWiki, a wiki pessoal de Paulin.', OWNER,
    withPhoto
      ? 'Olhe a foto e descreva o momento (lugar, ocasião, o que acontece). Não tente reconhecer pessoas pelo rosto: nomes só se vierem da instrução, da página ou de outras legendas.'
      : 'Você não vê a foto: escreva a legenda a partir da instrução e do contexto da página.',
    'Siga a instrução de Paulin, se houver.',
    'Legenda curta (até 140 caracteres), em português do Brasil, sem aspas, sem hashtags, sem emoji.',
    'Para citar um artigo da wiki, escreva exatamente @[Título] usando só os títulos da lista; cite apenas quando o artigo fizer parte da cena.',
    'Ao terminar, chame a ferramenta propor_legenda exatamente uma vez.',
  ].join('\n'),
  placePhotos: () => 'Você encontra fotos do lugar ligado a um grupo de pessoas da vida de Paulin (escola, faculdade, empresa ou outro).\nUse a busca na web e devolva até 6 fotos: URL direta do arquivo de imagem (jpg, png ou webp), de preferência\npaisagem (horizontal) mostrando a fachada, o campus ou a sede, de upload.wikimedia.org ou do site oficial.\nUse a instrução de Paulin para saber exatamente qual lugar é (cidade, unidade). Não devolva logotipos.\nAo terminar, chame a ferramenta propor_capas exatamente uma vez.',
  groupDescription: () => [
    'Você escreve a apresentação breve de um grupo de pessoas da vida de Paulin, na wiki pessoal dele (PaulinWiki).', OWNER,
    'O grupo tem o nome de um lugar (escola, faculdade, empresa ou outro). Use a instrução de Paulin para saber exatamente qual é, e a busca na web para os fatos públicos (o que é, onde fica). Se não tiver certeza de algo, deixe de fora.',
    'De 2 a 4 frases, em português do Brasil, tom de enciclopédia, sem markdown.',
    'Para citar um artigo da wiki, escreva exatamente @[Título] usando só os títulos da lista; cite apenas o que fizer parte do lugar.',
    'Ao terminar, chame a ferramenta propor_descricao exatamente uma vez.',
  ].join('\n'),
  groupUser: (group: string, instruction: string, titles: string[]) => [
    `Grupo: ${group}`,
    titles.length ? `Artigos que podem ser citados: ${titles.slice(0, 300).map((t) => `@[${t}]`).join(', ')}` : null,
    `Instrução de Paulin: ${instruction.trim() || '(nenhuma)'}`,
  ].filter(Boolean).join('\n'),
}

// ---------- Erros ----------
export class AiError extends Error {}
const ERR = {
  noKey: 'Configure a chave da Anthropic em Configurações',
  invalidKey: 'Chave da Anthropic inválida',
  noCredits: 'Sem créditos na sua conta Anthropic. Compre créditos no Console (Cobrança)',
  rateLimited: 'Limite de uso da sua conta Anthropic. Confira seus créditos',
  overloaded: 'O serviço está sobrecarregado; tente de novo',
  network: 'Sem conexão com a internet',
  refused: 'A IA recusou este pedido',
  noAnswer: 'A IA não devolveu os campos; tente de novo',
  missingNotes: 'Escreva suas anotações (a IA usa só o que você escrever)',
  missingCaption: 'Escreva uma instrução ou deixe a IA ver a foto',
}
export const AI_ERRORS = ERR

// ---------- Chamada ----------
type Block = Record<string, unknown>
interface ToolDef { name: string; description: string; input_schema: Block; strict: true }

/** Só "string" (vazia = sem informação): "texto ou nulo" conta como união e a API limita a 16. */
function stringsTool(name: string, description: string, fields: Record<string, string>): ToolDef {
  return {
    name, description, strict: true,
    input_schema: {
      type: 'object',
      properties: Object.fromEntries(Object.entries(fields).map(([k, label]) => [k, { type: 'string', description: `${label} (string vazia se não houver informação)` }])),
      required: Object.keys(fields),
      additionalProperties: false,
    },
  }
}

const coversTool = (): ToolDef => ({
  name: 'propor_capas', description: 'Devolve até 6 imagens de capa encontradas.', strict: true,
  input_schema: {
    type: 'object', additionalProperties: false, required: ['capas'],
    properties: {
      capas: {
        type: 'array',
        items: {
          type: 'object', additionalProperties: false, required: ['url_imagem', 'titulo', 'ano', 'pagina'],
          properties: {
            url_imagem: { type: 'string', description: 'URL direta do arquivo de imagem' },
            titulo: { type: 'string' },
            ano: { type: 'string', description: 'string vazia se não souber' },
            pagina: { type: 'string', description: 'string vazia se não souber' },
          },
        },
      },
    },
  },
})

export interface AiResult { input: Record<string, unknown>; costUsd: number }

/** Uma conversa: trata pause_turn, recusa e a falta da chamada da ferramenta (uma nova tentativa). */
export async function runTool(opts: { system: string; user: string | Block[]; tool: ToolDef; webSearch: boolean; signal?: AbortSignal; fetchImpl?: typeof fetch }): Promise<AiResult> {
  const key = settings.anthropicKey()
  if (!key) throw new AiError(ERR.noKey)
  const model: AiModel = settings.model()
  const f = opts.fetchImpl ?? fetch
  let cost = 0
  for (let attempt = 0; attempt < 2; attempt++) {
    const history: Block[] = []
    for (let pauses = 0; pauses <= 3; pauses++) {
      const tools: Block[] = [opts.tool as unknown as Block]
      if (opts.webSearch) tools.push({ type: model === 'claude-opus-5-5' ? 'web_search_20260209' : 'web_search_20250305', name: 'web_search', max_uses: 3 })
      const body = {
        model, max_tokens: 16000, system: opts.system, tools,
        messages: [{ role: 'user', content: opts.user }, ...history],
      }
      let res: Response
      try {
        res = await f('https://api.anthropic.com/v1/messages', {
          method: 'POST', signal: opts.signal,
          headers: {
            'content-type': 'application/json', 'x-api-key': key, 'anthropic-version': '2026-10-21',
            'anthropic-dangerous-direct-browser-access': 'true',
          },
          body: JSON.stringify(body),
        })
      } catch (e) {
        if ((e as Error).name === 'AbortError') throw e
        throw new AiError(ERR.network)
      }
      const json = await res.json().catch(() => ({}))
      if (!res.ok) {
        const msg: string = json?.error?.message ?? `HTTP ${res.status}`
        if (res.status === 401 || res.status === 403) throw new AiError(ERR.invalidKey)
        if (res.status === 402 || /credit balance/i.test(msg)) throw new AiError(ERR.noCredits)
        if (res.status === 429) throw new AiError(ERR.rateLimited)
        if (res.status === 529 || res.status >= 500) throw new AiError(ERR.overloaded)
        throw new AiError(`Erro da API da Anthropic: ${msg}`)
      }
      const u = json.usage ?? {}
      cost += costUsd(model, u.input_tokens ?? 0, u.output_tokens ?? 0, u.server_tool_use?.web_search_requests ?? 0)
      if (json.stop_reason === 'refusal') throw new AiError(ERR.refused)
      if (json.stop_reason === 'pause_turn') { history.push({ role: 'assistant', content: json.content }); continue }
      const use = (json.content ?? []).find((b: Block) => b.type === 'tool_use' && b.name === opts.tool.name)
      if (use) return { input: use.input as Record<string, unknown>, costUsd: cost }
      break
    }
  }
  throw new AiError(ERR.noAnswer)
}

export async function aiFill(a: Article, sub: Subcategory | undefined, notes: string, titles: string[], signal?: AbortSignal, fetchImpl?: typeof fetch) {
  if (aiNotesOnly(a.category) && !notes.trim()) throw new AiError(ERR.missingNotes)
  const fields = AiFields.forArticle(a, sub)
  const r = await runTool({
    system: Prompts.fill(a, fields), user: Prompts.fillUser(a, sub, notes, fields, titles),
    tool: stringsTool('preencher_campos', 'Devolve os valores propostos para os campos da página (string vazia quando não houver).', Object.fromEntries(fields.map((f) => [f.key, f.hint ?? f.label]))),
    webSearch: !aiNotesOnly(a.category) && !a.isOwner, signal, fetchImpl,
  })
  const allowed = new Set(fields.map((f) => f.key))
  const values = Object.fromEntries(Object.entries(r.input).filter(([k, v]) => allowed.has(k) && typeof v === 'string' && v.trim()).map(([k, v]) => [k, (v as string).trim()]))
  return { values, costUsd: r.costUsd, fields }
}

export interface AiCover { imageUrl: string; title: string; year: string | null }

function parseCovers(input: Record<string, unknown>, fallback: string): AiCover[] {
  const seen = new Set<string>()
  return ((input.capas as Block[]) ?? [])
    .map((c) => ({ imageUrl: String(c.url_imagem ?? '').trim(), title: String(c.titulo ?? '').trim() || fallback, year: String(c.ano ?? '').trim() || null }))
    .filter((c) => c.imageUrl.startsWith('http') && !seen.has(c.imageUrl) && (seen.add(c.imageUrl), true))
    .slice(0, 6)
}

export async function aiCovers(sub: Subcategory, title: string, signal?: AbortSignal) {
  const r = await runTool({ system: Prompts.covers(), user: `Tipo: ${subLabel(sub)}\nNome: ${title}`, tool: coversTool(), webSearch: true, signal })
  return { covers: parseCovers(r.input, title), costUsd: r.costUsd }
}

export async function aiPlacePhotos(group: string, instruction: string, signal?: AbortSignal) {
  const r = await runTool({ system: Prompts.placePhotos(), user: Prompts.groupUser(group, instruction, []), tool: coversTool(), webSearch: true, signal })
  return { covers: parseCovers(r.input, group), costUsd: r.costUsd }
}

export async function aiDescribeGroup(group: string, instruction: string, titles: string[], signal?: AbortSignal) {
  const r = await runTool({
    system: Prompts.groupDescription(), user: Prompts.groupUser(group, instruction, titles),
    tool: stringsTool('propor_descricao', 'Devolve a descrição breve do lugar.', { descricao: 'Descrição breve do lugar, de 2 a 4 frases' }), webSearch: true, signal,
  })
  const t = String(r.input.descricao ?? '').trim()
  if (!t) throw new AiError(ERR.noAnswer)
  return { text: t, costUsd: r.costUsd }
}

export async function aiCaption(a: Article, imageBase64: string | null, instruction: string, titles: string[], otherCaptions: string[], signal?: AbortSignal) {
  if (!imageBase64 && !instruction.trim()) throw new AiError(ERR.missingCaption)
  const textPart = [
    `Página: ${CATEGORY_LABEL[a.category]} · ${a.title}`,
    Mentions.plain(a.description).slice(0, 600).trim() ? `Sobre a página: ${Mentions.plain(a.description).slice(0, 600)}` : null,
    otherCaptions.filter((c) => c.trim()).length ? `Outras legendas desta galeria: ${otherCaptions.filter((c) => c.trim()).join(' | ')}` : null,
    titles.length ? `Artigos que podem ser citados: ${titles.slice(0, 300).map((t) => `@[${t}]`).join(', ')}` : null,
    `Instrução de Paulin: ${instruction.trim() || '(nenhuma)'}`,
  ].filter(Boolean).join('\n')
  const content: Block[] = [
    ...(imageBase64 ? [{ type: 'image', source: { type: 'base64', media_type: 'image/jpeg', data: imageBase64 } }] : []),
    { type: 'text', text: textPart },
  ]
  const r = await runTool({
    system: Prompts.caption(!!imageBase64), user: content,
    tool: stringsTool('propor_legenda', 'Devolve a legenda da foto.', { legenda: 'A legenda, em uma ou duas frases curtas' }), webSearch: false, signal,
  })
  const t = String(r.input.legenda ?? '').trim()
  if (!t) throw new AiError(ERR.noAnswer)
  return { text: t, costUsd: r.costUsd }
}
