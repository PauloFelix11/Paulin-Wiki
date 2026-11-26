// Busca de capa e dados no navegador. Só fontes que permitem acesso direto do navegador (CORS):
// a Steam não permite, então no site os jogos usam RAWG e Wikipédia.
import type { Subcategory } from './model'
import { settings } from './settings'

export interface CoverResult {
  imageUrl: string
  title: string
  year: string | null
  originalTitle: string | null
  creator: string | null
  source: string
  tmdbId?: number | null
  sourceId?: string | null
}

export interface MediaDetails {
  description?: string | null; genre?: string | null; creator?: string | null; originalTitle?: string | null; year?: string | null; platform?: string | null
}

type J = Record<string, any> // eslint-disable-line @typescript-eslint/no-explicit-any
type Fetch = (url: string, init?: RequestInit) => Promise<Response>

const enc = encodeURIComponent
const yearOf = (d?: string | null) => (d && /^\d{4}/.test(d) ? d.slice(0, 4) : null)
const yearIn = (t?: string | number | null) => (t === null || t === undefined ? null : /\d{4}/.exec(String(t))?.[0] ?? null)
const names = (list: J[] | undefined, key?: string) => (list ?? []).map((x) => (key ? x?.[key] : x)).filter(Boolean).join(', ') || null

export function plainText(html: string): string {
  const ent: Record<string, string> = { '&amp;': '&', '&quot;': '"', '&#39;': "'", '&apos;': "'", '&lt;': '<', '&gt;': '>', '&nbsp;': ' ' }
  let t = html.replace(/<br\s*\/?>|<\/p>/gi, '\n').replace(/<[^>]+>/g, '')
  Object.entries(ent).forEach(([k, v]) => { t = t.split(k).join(v) })
  return t.split('\n').map((l) => l.replace(/[ \t]+/g, ' ').trim()).filter(Boolean).join('\n')
}

export const Isbn = {
  clean: (t: string) => t.replace(/[^0-9Xx]/g, '').toUpperCase(),
  looksLike(t: string) {
    const s = t.trim()
    if (!s || /[^0-9xX\- ]/.test(s)) return false
    const c = Isbn.clean(s)
    return c.length === 10 || c.length === 13
  },
}

const RAWG_PT: Record<string, string> = {
  action: 'Ação', adventure: 'Aventura', rpg: 'RPG', shooter: 'Tiro', strategy: 'Estratégia', puzzle: 'Quebra-cabeça', racing: 'Corrida',
  sports: 'Esportes', simulation: 'Simulação', platformer: 'Plataforma', fighting: 'Luta', family: 'Família', 'board games': 'Jogos de tabuleiro',
  educational: 'Educativo', card: 'Cartas', casual: 'Casual', indie: 'Indie', arcade: 'Arcade', 'massively multiplayer': 'MMO',
}

const tmdbUrl = (url: string, key: string) => (key.length > 40 ? { url, init: { headers: { Authorization: `Bearer ${key}` } } } : { url: `${url}&api_key=${enc(key)}`, init: {} })

async function json(f: Fetch, url: string, init?: RequestInit): Promise<J> {
  const r = await f(url, init)
  if (!r.ok) { const e = new Error(`HTTP ${r.status}`) as Error & { status: number }; e.status = r.status; throw e }
  return r.json()
}

interface Source { name: string; search: (q: string, f: Fetch) => Promise<CoverResult[]> }

const WIKI_KIND: Partial<Record<Subcategory, [string, string]>> = {
  FILME: ['Info/Filme', 'Infobox film'], SERIE: ['Info/Televisão', 'Infobox television'], JOGO: ['Info/Jogo eletrônico', 'Infobox video game'],
  ALBUM: ['Info/Álbum', 'Infobox album'], LIVRO: ['Info/Livro', 'Infobox book'],
}

function wikipedia(sub: Subcategory): Source {
  const [ptT, enT] = WIKI_KIND[sub]!
  const api = (lang: string, params: string) => `https://${lang}.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&origin=*&${params}`
  const clean = (t: string) => t.replace(/\s*\([^)]*\)$/, '').trim()
  const toResult = (p: J | undefined, title: string, id: string): CoverResult | null => {
    const img = p?.original?.source
    if (!img) return null
    const d: string | undefined = p.description
    return { imageUrl: img, title: clean(title), year: d ? /\b(1[89]\d{2}|20\d{2})\b/.exec(d)?.[0] ?? null : null, originalTitle: null, creator: d?.split(' by ')[1]?.trim() || null, source: 'Wikipédia', sourceId: id }
  }
  return {
    name: 'Wikipédia',
    async search(q, f) {
      const pt = (async () => {
        const pages: J[] = (await json(f, api('pt', `generator=search&gsrsearch=${enc(`hastemplate:"${ptT}" ${q}`)}&gsrlimit=6&prop=langlinks&lllang=en`)))?.query?.pages ?? []
        const matches = pages.sort((a, b) => (a.index ?? 99) - (b.index ?? 99)).map((p) => [p.title as string, p.langlinks?.[0]?.title as string | undefined]).filter((m): m is [string, string] => !!m[1])
        if (!matches.length) return []
        const en: J[] = (await json(f, api('en', `titles=${enc(matches.map((m) => m[1]).join('|'))}&prop=pageimages%7Cdescription&piprop=original&pilicense=any`)))?.query?.pages ?? []
        const byTitle = new Map(en.map((p) => [p.title, p]))
        return matches.map(([ptTitle, enTitle]) => toResult(byTitle.get(enTitle), ptTitle, `pt:${ptTitle}`)).filter(Boolean) as CoverResult[]
      })()
      const en = (async () => {
        const pages: J[] = (await json(f, api('en', `generator=search&gsrsearch=${enc(`hastemplate:"${enT}" ${q}`)}&gsrlimit=6&prop=pageimages%7Cdescription&piprop=original&pilicense=any`)))?.query?.pages ?? []
        return pages.sort((a, b) => (a.index ?? 99) - (b.index ?? 99)).map((p) => toResult(p, p.title, `en:${p.title}`)).filter(Boolean) as CoverResult[]
      })()
      const [a, b] = await Promise.allSettled([pt, en])
      if (a.status === 'rejected' && b.status === 'rejected') throw a.reason
      return [...(a.status === 'fulfilled' ? a.value : []), ...(b.status === 'fulfilled' ? b.value : [])]
    },
  }
}

const tmdb = (kind: 'movie' | 'tv', key: string): Source => ({
  name: 'TMDB',
  async search(q, f) {
    const { url, init } = tmdbUrl(`https://api.themoviedb.org/3/search/${kind}?query=${enc(q)}&language=pt-BR&include_adult=false`, key)
    const tv = kind === 'tv'
    return ((await json(f, url, init)).results ?? []).filter((r: J) => r.poster_path).map((r: J) => ({
      imageUrl: `https://image.tmdb.org/t/p/w500${r.poster_path}`, title: tv ? r.name : r.title, year: yearOf(tv ? r.first_air_date : r.release_date),
      originalTitle: tv ? r.original_name : r.original_title, creator: null, source: 'TMDB', tmdbId: r.id, sourceId: `${kind}:${r.id}`,
    }))
  },
})

const tvmaze: Source = {
  name: 'TVmaze',
  async search(q, f) {
    return ((await json(f, `https://api.tvmaze.com/search/shows?q=${enc(q)}`)) as unknown as J[]).map((i) => i.show).filter((s: J) => s?.image).map((s: J) => ({
      imageUrl: s.image.original ?? s.image.medium, title: s.name, year: yearOf(s.premiered), originalTitle: null, creator: null, source: 'TVmaze', sourceId: String(s.id),
    }))
  },
}

const itunes: Source = {
  name: 'iTunes',
  async search(q, f) {
    return ((await json(f, `https://itunes.apple.com/search?term=${enc(q)}&country=BR&media=music&entity=album&limit=12`)).results ?? []).filter((r: J) => r.artworkUrl100).map((r: J) => ({
      imageUrl: String(r.artworkUrl100).replace('100x100bb', '600x600bb'), title: r.collectionName, year: yearOf(r.releaseDate), originalTitle: null, creator: r.artistName ?? null, source: 'iTunes', sourceId: String(r.collectionId),
    }))
  },
}

const rawg = (key: string): Source => ({
  name: 'RAWG',
  async search(q, f) {
    return ((await json(f, `https://api.rawg.io/api/games?key=${enc(key)}&search=${enc(q)}&page_size=12&search_precise=true`)).results ?? []).filter((g: J) => g.background_image).map((g: J) => ({
      imageUrl: g.background_image, title: g.name, year: yearOf(g.released), originalTitle: null, creator: null, source: 'RAWG', sourceId: String(g.id),
    }))
  },
})

const googleBooks: Source = {
  name: 'Google Books',
  async search(q, f) {
    return ((await json(f, `https://www.googleapis.com/books/v1/volumes?q=${enc(q)}&maxResults=12&printType=books`)).items ?? []).map((it: J) => {
      const info = it.volumeInfo ?? {}
      const thumb = info.imageLinks?.thumbnail ?? info.imageLinks?.smallThumbnail
      return thumb ? { imageUrl: String(thumb).replace('http://', 'https://').replace('&edge=curl', ''), title: info.title, year: yearOf(info.publishedDate), originalTitle: null, creator: names(info.authors), source: 'Google Books', sourceId: it.id } : null
    }).filter(Boolean)
  },
}

const openLibrary: Source = {
  name: 'Open Library',
  async search(q, f) {
    return ((await json(f, `https://openlibrary.org/search.json?q=${enc(q)}&fields=key,title,author_name,first_publish_year,cover_i&limit=12`)).docs ?? []).filter((d: J) => d.cover_i).map((d: J) => ({
      imageUrl: `https://covers.openlibrary.org/b/id/${d.cover_i}-L.jpg`, title: d.title, year: d.first_publish_year ? String(d.first_publish_year) : null, originalTitle: null, creator: names(d.author_name), source: 'Open Library', sourceId: d.key,
    }))
  },
}

const brasilApi: Source = {
  name: 'BrasilAPI',
  async search(q, f) {
    try {
      const j = await json(f, `https://brasilapi.com.br/api/isbn/v1/${Isbn.clean(q)}`)
      if (!j.isbn || !j.title) return []
      return [{ imageUrl: j.cover_url ?? `https://covers.openlibrary.org/b/isbn/${j.isbn}-L.jpg?default=false`, title: [j.title, j.subtitle].filter(Boolean).join(': '), year: j.year ? String(j.year) : null, originalTitle: null, creator: j.authors?.[0] ?? null, source: 'BrasilAPI', sourceId: j.isbn }]
    } catch (e) {
      if ([400, 404].includes((e as { status?: number }).status ?? 0)) return []
      throw e
    }
  },
}

export function sourcesFor(sub: Subcategory, query: string): Source[] {
  const tk = settings.tmdbKey()
  const rk = settings.rawgKey()
  switch (sub) {
    case 'FILME': return [...(tk ? [tmdb('movie', tk)] : []), wikipedia('FILME')]
    case 'SERIE': return [...(tk ? [tmdb('tv', tk)] : []), tvmaze, wikipedia('SERIE')]
    case 'JOGO': return [...(rk ? [rawg(rk)] : []), wikipedia('JOGO')]
    case 'ALBUM': return [itunes, wikipedia('ALBUM')]
    case 'LIVRO': return Isbn.looksLike(query) ? [brasilApi, googleBooks, openLibrary] : [googleBooks, wikipedia('LIVRO'), openLibrary]
    default: return []
  }
}

export interface SearchOutcome { results: CoverResult[]; failed: string[]; sources: string[] }

/** Consulta as fontes em paralelo; uma fonte com erro não derruba as outras. */
export async function searchCovers(sub: Subcategory, query: string, f: Fetch = fetch): Promise<SearchOutcome> {
  const sources = sourcesFor(sub, query)
  const outcomes = await Promise.allSettled(sources.map((s) => s.search(query.trim(), f)))
  const seen = new Set<string>()
  const results = outcomes.flatMap((o) => (o.status === 'fulfilled' ? o.value : [])).filter((r) => r.title && !seen.has(r.imageUrl) && (seen.add(r.imageUrl), true))
  return { results, failed: sources.filter((_, i) => outcomes[i].status === 'rejected').map((s) => s.name), sources: sources.map((s) => s.name) }
}

/** Detalhes do item escolhido, na mesma fonte de onde ele veio. */
export async function fetchDetails(r: CoverResult, f: Fetch = fetch): Promise<MediaDetails | null> {
  const id = r.sourceId
  if (!id) return null
  switch (r.source) {
    case 'TMDB': {
      const key = settings.tmdbKey()
      if (!key) return null
      const [kind, tid] = id.split(':')
      const { url, init } = tmdbUrl(`https://api.themoviedb.org/3/${kind}/${tid}?language=pt-BR&append_to_response=credits`, key)
      const j = await json(f, url, init)
      const tv = kind === 'tv'
      return {
        description: j.overview ? plainText(j.overview) : null, genre: names(j.genres, 'name'),
        creator: tv ? names(j.created_by, 'name') : names((j.credits?.crew ?? []).filter((c: J) => c.job === 'Director'), 'name'),
        originalTitle: tv ? j.original_name : j.original_title, year: yearIn(tv ? j.first_air_date : j.release_date),
      }
    }
    case 'RAWG': {
      const key = settings.rawgKey()
      if (!key) return null
      const j = await json(f, `https://api.rawg.io/api/games/${enc(id)}?key=${enc(key)}`)
      return {
        originalTitle: j.name_original ?? j.name, genre: (j.genres ?? []).map((g: J) => RAWG_PT[String(g.name).toLowerCase()] ?? g.name).join(', ') || null,
        creator: names(j.developers, 'name'), year: yearIn(j.released), platform: (j.platforms ?? []).map((p: J) => p.platform?.name).filter(Boolean).join(', ') || null,
      }
    }
    case 'iTunes': {
      const r0 = (await json(f, `https://itunes.apple.com/lookup?id=${enc(id)}&country=BR`)).results?.[0]
      return r0 ? { genre: r0.primaryGenreName, creator: r0.artistName, year: yearIn(r0.releaseDate) } : null
    }
    case 'Google Books': {
      const v = (await json(f, `https://www.googleapis.com/books/v1/volumes/${enc(id)}`)).volumeInfo ?? {}
      return { description: v.description ? plainText(v.description) : null, genre: names(v.categories), creator: names(v.authors), year: yearIn(v.publishedDate) }
    }
    case 'Open Library': {
      const j = await json(f, `https://openlibrary.org${id}.json`)
      const raw = typeof j.description === 'string' ? j.description : j.description?.value
      return { description: raw ? plainText(String(raw).replace(/\*\*/g, '')) : null }
    }
    case 'TVmaze': {
      const j = await json(f, `https://api.tvmaze.com/shows/${enc(id)}`)
      return { genre: names(j.genres), year: yearIn(j.premiered) }
    }
    case 'BrasilAPI': {
      const j = await json(f, `https://brasilapi.com.br/api/isbn/v1/${enc(id)}`)
      return { description: j.synopsis ? plainText(String(j.synopsis).trim()) : null, creator: j.authors?.[0] ?? null, year: yearIn(j.year), genre: [...new Set((j.subjects ?? []).map((s: string) => s.trim()))].join(', ') || null }
    }
    case 'Wikipédia': {
      if (!id.startsWith('pt:')) return null
      const j = await json(f, `https://pt.wikipedia.org/api/rest_v1/page/summary/${enc(id.slice(3).replace(/ /g, '_'))}`)
      return { description: j.extract ?? null }
    }
    default:
      return null
  }
}
