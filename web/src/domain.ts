// Regras da wiki, portadas do app Android (pacote domain). Mesmos rótulos, mesmos cálculos.
import type { Article, ArticleSummary, Category, MediaStatus, Subcategory } from './model'

export const CATEGORIES: Category[] = ['PESSOA', 'LUGAR', 'MIDIA', 'PET', 'STORY']

export const CATEGORY_LABEL: Record<Category, string> = {
  PESSOA: 'Pessoas', LUGAR: 'Lugares', MIDIA: 'Mídias', PET: 'Pets', STORY: 'Histórias',
}

export const SUBCATEGORIES: { id: Subcategory; category: Category; label: string }[] = [
  { id: 'IFTM', category: 'PESSOA', label: 'IFTM' },
  { id: 'FAMILIA', category: 'PESSOA', label: 'Família' },
  { id: 'UFU', category: 'PESSOA', label: 'UFU' },
  { id: 'BAND', category: 'PESSOA', label: 'Band' },
  { id: 'OBRAMAX', category: 'PESSOA', label: 'Obramax' },
  { id: 'OUTROS', category: 'PESSOA', label: 'Outros' },
  { id: 'LOCAL', category: 'LUGAR', label: 'Lugar' },
  { id: 'BAIRRO', category: 'LUGAR', label: 'Bairro' },
  { id: 'CIDADE', category: 'LUGAR', label: 'Cidade' },
  { id: 'ESTADO', category: 'LUGAR', label: 'Estado' },
  { id: 'PAIS', category: 'LUGAR', label: 'País' },
  { id: 'FILME', category: 'MIDIA', label: 'Filmes' },
  { id: 'SERIE', category: 'MIDIA', label: 'Séries' },
  { id: 'JOGO', category: 'MIDIA', label: 'Jogos' },
  { id: 'ALBUM', category: 'MIDIA', label: 'Álbuns musicais' },
  { id: 'LIVRO', category: 'MIDIA', label: 'Livros' },
]

export const subLabel = (s: Subcategory) => SUBCATEGORIES.find((x) => x.id === s)!.label
export const subsOf = (c: Category) => SUBCATEGORIES.filter((s) => s.category === c).map((s) => s.id)

/** Só pessoas podem estar em mais de um grupo. */
export const multipleSubcategories = (c: Category) => c === 'PESSOA'
/** Pets e histórias não têm subcategorias. */
export const hasSubcategories = (c: Category) => c !== 'PET' && c !== 'STORY'
/** Categorias pessoais: a IA usa só as anotações. */
export const aiNotesOnly = (c: Category) => c === 'PESSOA' || c === 'PET' || c === 'STORY'
/** Grupos com apresentação (foto larga e descrição). */
export const hasIntro = (s: Subcategory | null | undefined) => s === 'IFTM' || s === 'UFU' || s === 'OBRAMAX' || s === 'BAND'

export const MEDIA_STATUS: { id: MediaStatus; label: string }[] = [
  { id: 'QUERO_VER', label: 'Quero ver' },
  { id: 'EM_ANDAMENTO', label: 'Em andamento' },
  { id: 'CONCLUIDO', label: 'Concluído' },
  { id: 'ABANDONADO', label: 'Abandonado' },
]
export const statusLabel = (s: MediaStatus | null) => MEDIA_STATUS.find((x) => x.id === s)?.label ?? ''

/** Texto sem acentos, minúsculo e sem espaços nas pontas (como String.folded no Android). */
export const folded = (s: string) => s.normalize('NFD').replace(/\p{Mn}+/gu, '').toLowerCase().trim()

// ---------- Mídias ----------
export const MediaLabels = {
  creator(s: Subcategory | undefined): string {
    switch (s) {
      case 'FILME': return 'Direção'
      case 'SERIE': return 'Criação'
      case 'JOGO': return 'Desenvolvedora'
      case 'ALBUM': return 'Artista'
      case 'LIVRO': return 'Autor(a)'
      default: return 'Criador'
    }
  },
  favorites: (s: Subcategory | undefined) => (s === 'ALBUM' ? 'Faixas favoritas' : 'Personagens favoritos'),
  moment: (s: Subcategory | undefined) => (s === 'LIVRO' ? 'Trecho favorito' : 'Momento favorito'),
  hasPlatform: (s: Subcategory | undefined) => s === 'JOGO',
  hasSynopsis: (s: Subcategory | undefined) => s !== 'ALBUM',
  hasMoment: (s: Subcategory | undefined) => s !== 'ALBUM',
}

// ---------- Nota ----------
export const Rating = {
  MAX: 100,
  format: (t: number) => `${Math.floor(t / 10)},${t % 10}`,
  parse(text: string): number | null {
    const n = Number(text.trim().replace(',', '.'))
    if (text.trim() === '' || Number.isNaN(n)) return null
    const t = Math.round(n * 10)
    return t >= 0 && t <= 100 ? t : null
  },
}

// ---------- Aniversário ----------
const birthdayRe = /^(\d{1,2})\/(\d{1,2})(?:\/(\d{4}))?$/

function parseBirthday(text: string): { d: number; m: number; y: number | null } | null {
  const m = birthdayRe.exec(text.trim())
  if (!m) return null
  const d = +m[1], mo = +m[2], y = m[3] ? +m[3] : null
  const check = new Date(Date.UTC(y ?? 2000, mo - 1, d))
  if (check.getUTCMonth() !== mo - 1 || check.getUTCDate() !== d) return null
  return { d, m: mo, y }
}

const isLeap = (y: number) => (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0
const dayNumber = (y: number, m: number, d: number) => Date.UTC(y, m - 1, d) / 86_400_000

export interface Upcoming { year: number; month: number; day: number; daysUntil: number; turning: number | null }

export const Birthday = {
  isValid: (t: string) => t.trim() === '' || parseBirthday(t) !== null,
  age(text: string, today: Date): number | null {
    const p = parseBirthday(text)
    if (!p || p.y === null) return null
    const ty = today.getFullYear(), tm = today.getMonth() + 1, td = today.getDate()
    if (dayNumber(p.y, p.m, p.d) > dayNumber(ty, tm, td)) return null
    let age = ty - p.y
    if (tm < p.m || (tm === p.m && td < p.d)) age--
    return age
  },
  upcoming(text: string, today: Date): Upcoming | null {
    const p = parseBirthday(text)
    if (!p) return null
    const ty = today.getFullYear()
    const on = (y: number) => (p.m === 2 && p.d === 29 && !isLeap(y) ? { y, m: 2, d: 28 } : { y, m: p.m, d: p.d })
    const t = dayNumber(ty, today.getMonth() + 1, today.getDate())
    let o = on(ty)
    if (dayNumber(o.y, o.m, o.d) < t) o = on(ty + 1)
    const days = Math.round(dayNumber(o.y, o.m, o.d) - t)
    const turning = p.y !== null && o.y - p.y > 0 ? o.y - p.y : null
    return { year: o.y, month: o.m, day: o.d, daysUntil: days, turning }
  },
  /** Formata enquanto digita: só números e barras; a barra entra sozinha depois do dia e do mês. */
  typed(old: string, next: string): string {
    const clean = next.replace(/[^\d/]/g, '').replace(/\/{2,}/g, '/').slice(0, 10)
    if (clean.length <= old.length) return clean
    if (!clean.includes('/')) {
      let out = ''
      clean.slice(0, 8).split('').forEach((c, i) => { out += c; if (i === 1 || i === 3) out += '/' })
      return out
    }
    return /^\d{2}$|^\d{1,2}\/\d{2}$/.test(clean) ? clean + '/' : clean
  },
}

export interface BirthdayEntry { person: ArticleSummary; upcoming: Upcoming }

export const Birthdays = {
  upcoming(people: ArticleSummary[], today: Date): BirthdayEntry[] {
    return people
      .map((p) => ({ person: p, upcoming: Birthday.upcoming(p.birthday, today) }))
      .filter((e): e is BirthdayEntry => e.upcoming !== null)
      .sort((a, b) => a.upcoming.daysUntil - b.upcoming.daysUntil || folded(a.person.title).localeCompare(folded(b.person.title)))
  },
  countdown: (d: number) => (d === 0 ? 'Hoje!' : d === 1 ? 'Amanhã' : `em ${d} dias`),
}

// ---------- Gêneros (Jogos e Álbuns) ----------
export const Genres = {
  appliesTo: (s: Subcategory | null | undefined) => s === 'JOGO' || s === 'ALBUM',
  split(field: string): string[] {
    const seen = new Set<string>()
    return field.split(/[,;/]/).map((s) => s.trim()).filter((s) => {
      if (!s || seen.has(folded(s))) return false
      seen.add(folded(s))
      return true
    })
  },
  collect(fields: string[]): string[] {
    const seen = new Map<string, string>()
    fields.flatMap(Genres.split).forEach((g) => { if (!seen.has(folded(g))) seen.set(folded(g), g) })
    return [...seen.values()].sort((a, b) => folded(a).localeCompare(folded(b)))
  },
  matches: (field: string, g: string) => Genres.split(field).some((x) => folded(x) === folded(g)),
  add(field: string, g: string): string {
    if (Genres.matches(field, g)) return field
    const base = field.trim().replace(/[,;/ ]+$/, '')
    return base ? `${base}, ${g}` : g
  },
}

// ---------- Menções @[Título] ----------
const TOKEN = /@\[([^[\]\n]{1,120})\]/g

export type Segment = { kind: 'plain'; text: string } | { kind: 'mention'; title: string }

export const Mentions = {
  format: (title: string) => `@[${title.replace(/\[/g, '(').replace(/]/g, ')').trim()}]`,
  titles: (text: string) => [...text.matchAll(TOKEN)].map((m) => m[1].trim()),
  plain: (text: string) => text.replace(TOKEN, (_, t: string) => t),
  rename(text: string, old: string, next: string): string {
    const target = folded(old)
    return text.replace(TOKEN, (whole, t: string) => (folded(t) === target ? Mentions.format(next) : whole))
  },
  segments(text: string): Segment[] {
    const out: Segment[] = []
    let last = 0
    for (const m of text.matchAll(TOKEN)) {
      if (m.index! > last) out.push({ kind: 'plain', text: text.slice(last, m.index) })
      out.push({ kind: 'mention', title: m[1].trim() })
      last = m.index! + m[0].length
    }
    if (last < text.length) out.push({ kind: 'plain', text: text.slice(last) })
    return out
  },
  /** O "@algo" sendo digitado antes do cursor. */
  activeQuery(text: string, cursor: number): { start: number; text: string } | null {
    if (cursor < 1 || cursor > text.length) return null
    const before = text.slice(0, cursor)
    const at = before.lastIndexOf('@')
    if (at < 0) return null
    if (at > 0 && !/\s|\(/.test(before[at - 1])) return null
    const q = before.slice(at + 1)
    if (q.length > 30 || /[[\]\n@]/.test(q)) return null
    return { start: at, text: q }
  },
  insert(text: string, q: { start: number; text: string }, title: string): { text: string; cursor: number } {
    const end = q.start + 1 + q.text.length
    const rest = text.slice(end)
    const token = Mentions.format(title) + (rest.startsWith(' ') ? '' : ' ')
    return { text: text.slice(0, q.start) + token + rest, cursor: q.start + token.length + (rest.startsWith(' ') ? 1 : 0) }
  },
}

// ---------- Campos extras (página de Paulo, pets, histórias) ----------
export interface ExtraField { key: string; label: string; sub?: Subcategory }

export const OwnerFields = {
  DEFAULT_TITLE: 'Paulo',
  selfAssessment: [
    { key: 'qualidades', label: 'Qualidades' },
    { key: 'pontos_a_melhorar', label: 'Pontos a melhorar' },
    { key: 'sonhos', label: 'Sonhos e objetivos' },
    { key: 'fase_atual', label: 'Fase atual' },
  ] as ExtraField[],
  favoritePeople: { key: 'pessoas_favoritas', label: 'Pessoas favoritas' } as ExtraField,
  favoriteMedia: [
    { key: 'filmes_favoritos', label: 'Filmes', sub: 'FILME' },
    { key: 'series_favoritas', label: 'Séries', sub: 'SERIE' },
    { key: 'jogos_favoritos', label: 'Jogos', sub: 'JOGO' },
    { key: 'albuns_favoritos', label: 'Álbuns musicais', sub: 'ALBUM' },
    { key: 'livros_favoritos', label: 'Livros', sub: 'LIVRO' },
  ] as ExtraField[],
  notes: { key: 'anotacoes', label: 'Anotações' } as ExtraField,
  get all(): ExtraField[] {
    return [...this.selfAssessment, this.favoritePeople, ...this.favoriteMedia, this.notes]
  },
}

export const PetFields = {
  MAX_PHOTOS: 15,
  species: { key: 'especie', label: 'Espécie' } as ExtraField,
  age: { key: 'idade', label: 'Idade aproximada' } as ExtraField,
  texts: [
    { key: 'historia', label: 'História' },
    { key: 'gostos', label: 'Gostos' },
    { key: 'manias', label: 'Manias e particularidades' },
  ] as ExtraField[],
}

export const StoryFields = {
  since: { key: 'desde', label: 'Desde quando' } as ExtraField,
  published: { key: 'publicada', label: 'Já foi publicada?' } as ExtraField,
  publishedOptions: ['Sim', 'Não'],
  texts: [
    { key: 'temporadas', label: 'Temporadas ou livros' },
    { key: 'planos', label: 'Planos futuros' },
  ] as ExtraField[],
}

// ---------- Resumos ----------
const EXCERPT_MAX = 160
export function excerptOf(text: string): string {
  const clean = text.replace(/\s+/g, ' ').trim()
  if (clean.length <= EXCERPT_MAX) return clean
  const cut = clean.slice(0, EXCERPT_MAX)
  const sp = cut.lastIndexOf(' ')
  return (sp > 0 ? cut.slice(0, sp) : cut).trimEnd() + '…'
}

export function toSummary(a: Article, subs: Subcategory[]): ArticleSummary {
  return {
    id: a.id, category: a.category, title: a.title, imagePath: a.imagePath, subcategories: subs,
    ratingTenths: a.ratingTenths, excerpt: excerptOf(Mentions.plain(a.description)), updatedAt: a.updatedAt,
    genres: Genres.split(a.genre), favorite: a.favorite, isOwner: a.isOwner,
    birthday: a.category === 'PESSOA' ? a.birthday : '',
  }
}

export const breadcrumb = (s: ArticleSummary) =>
  s.subcategories.length === 0 ? CATEGORY_LABEL[s.category] : `${CATEGORY_LABEL[s.category]} › ${s.subcategories.map(subLabel).join(' · ')}`

// ---------- Artigo do dia ----------
/** Gerador determinístico pela data (o mesmo artigo o dia todo, neste navegador). */
function seeded(seed: number) {
  let s = seed >>> 0
  return (n: number) => {
    s = (s * 1664525 + 1013904223) >>> 0
    return s % n
  }
}

export const ArticleOfTheDay = {
  pick(all: ArticleSummary[], date: Date): ArticleSummary | null {
    if (all.length === 0) return null
    const rnd = seeded(Math.floor(dayNumber(date.getFullYear(), date.getMonth() + 1, date.getDate())))
    const cats = CATEGORIES.filter((c) => all.some((a) => a.category === c))
    const cat = cats[rnd(cats.length)]
    const pool = all.filter((a) => a.category === cat).sort((a, b) => a.id - b.id)
    return pool[rnd(pool.length)]
  },
  /** O sorteado de hoje continua até amanhã, mesmo com páginas novas. */
  resolve(all: ArticleSummary[], date: Date, saved: { date: string; id: number } | null): ArticleSummary | null {
    const key = isoDate(date)
    if (saved && saved.date === key) {
      const found = all.find((a) => a.id === saved.id)
      if (found) return found
    }
    return ArticleOfTheDay.pick(all, date)
  },
}

export const isoDate = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

// ---------- Links ----------
const enc = (t: string) => encodeURIComponent(t.trim())
const wiki = (q: string) => ({ site: 'Wikipédia', url: `https://pt.wikipedia.org/w/index.php?search=${q}` })
const tmdb = (kind: string, q: string, id: number | null) => ({
  site: 'TMDB',
  url: id ? `https://www.themoviedb.org/${kind}/${id}?language=pt-BR` : `https://www.themoviedb.org/search/${kind}?query=${q}&language=pt-BR`,
})

export const InfoLinks = {
  forMedia(s: Subcategory, title: string, tmdbId: number | null): { site: string; url: string }[] {
    const q = enc(title)
    switch (s) {
      case 'FILME': return [tmdb('movie', q, tmdbId), { site: 'Filmow', url: `https://filmow.com/buscar/?q=${q}` }, { site: 'AdoroCinema', url: `https://www.adorocinema.com/pesquisar/?q=${q}` }, { site: 'Letterboxd', url: `https://letterboxd.com/search/films/${q}/` }, wiki(q)]
      case 'SERIE': return [tmdb('tv', q, tmdbId), { site: 'Filmow', url: `https://filmow.com/buscar/?q=${q}` }, { site: 'AdoroCinema', url: `https://www.adorocinema.com/pesquisar/?q=${q}` }, wiki(q)]
      case 'JOGO': return [{ site: 'RAWG', url: `https://rawg.io/search?query=${q}` }, wiki(q), { site: 'Metacritic', url: `https://www.metacritic.com/search/${q}/?category=13` }, { site: 'HowLongToBeat', url: `https://howlongtobeat.com/?q=${q}` }, { site: 'IGDB', url: `https://www.igdb.com/search?q=${q}` }]
      case 'ALBUM': return [{ site: 'Last.fm', url: `https://www.last.fm/pt/search/albums?q=${q}` }, wiki(q), { site: 'Discogs', url: `https://www.discogs.com/search/?q=${q}&type=master` }, { site: 'Genius', url: `https://genius.com/search?q=${q}` }]
      case 'LIVRO': return [{ site: 'Skoob', url: `https://www.google.com/search?q=site%3Askoob.com.br+${q}` }, { site: 'Goodreads', url: `https://www.goodreads.com/search?q=${q}` }, { site: 'Google Livros', url: `https://www.google.com/search?tbm=bks&q=${q}` }, wiki(q)]
      default: return []
    }
  },
  imageSearch(s: Subcategory, title: string): string {
    const suffix: Partial<Record<Subcategory, string>> = { FILME: 'poster', SERIE: 'poster série', JOGO: 'capa jogo', ALBUM: 'capa do álbum', LIVRO: 'capa do livro' }
    return 'https://www.google.com/search?tbm=isch&q=' + enc(`${title.trim()} ${suffix[s] ?? ''}`)
  },
  groupImageSearch: (group: string, extra: string) => 'https://www.google.com/search?tbm=isch&q=' + enc(`${group} ${extra.trim() || 'fachada'}`),
  maps: (address: string) => 'https://www.google.com/maps/search/?api=1&query=' + enc(address),
}
