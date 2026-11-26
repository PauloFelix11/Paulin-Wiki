// Espelho exato do backup do app Android (data.json). Os nomes dos campos são os mesmos
// das classes Kotlin; enums vão pelo nome. Assim o mesmo arquivo serve para os dois lados.

export type Category = 'PESSOA' | 'LUGAR' | 'MIDIA' | 'PET' | 'STORY'

export type Subcategory =
  | 'IFTM' | 'FAMILIA' | 'UFU' | 'BAND' | 'OBRAMAX' | 'OUTROS'
  | 'LOCAL' | 'BAIRRO' | 'CIDADE' | 'ESTADO' | 'PAIS'
  | 'FILME' | 'SERIE' | 'JOGO' | 'ALBUM' | 'LIVRO'

export type MediaStatus = 'QUERO_VER' | 'EM_ANDAMENTO' | 'CONCLUIDO' | 'ABANDONADO'
export type LinkKind = 'LEMBRA_PESSOA' | 'MENCIONA'

export interface StoryCharacter {
  id: string
  name: string
  description: string
  imagePath: string | null
}

export interface Article {
  id: number
  category: Category
  title: string
  imagePath: string | null
  description: string
  feelings: string
  trivia: string
  googlePhotosUrl: string | null
  fullName: string
  nicknames: string
  birthday: string
  hometown: string
  occupation: string
  relationship: string
  firstAppearance: string
  parentId: number | null
  address: string
  firstVisit: string
  originalTitle: string
  year: string
  genre: string
  creator: string
  platform: string
  status: MediaStatus | null
  consumedAt: string
  ratingTenths: number | null
  favorites: string
  favoriteMoment: string
  tmdbId: number | null
  createdAt: number
  updatedAt: number
  favorite: boolean
  isOwner: boolean
  extras: Record<string, string>
  characters: StoryCharacter[]
}

export interface ArticleSubcategory { articleId: number; subcategory: Subcategory }
export interface GalleryImage { id: number; articleId: number; path: string; position: number; caption: string }
export interface ArticleLink { fromId: number; toId: number; kind: LinkKind }
export interface GroupIntro { subcategory: Subcategory; imagePath: string | null; description: string; updatedAt: number }

export const BACKUP_VERSION = 1

export interface BackupData {
  version: number
  exportedAt: number
  articles: Article[]
  subcategories: ArticleSubcategory[]
  gallery: GalleryImage[]
  links: ArticleLink[]
  groupIntros: GroupIntro[]
}

export function emptyData(): BackupData {
  return { version: BACKUP_VERSION, exportedAt: 0, articles: [], subcategories: [], gallery: [], links: [], groupIntros: [] }
}

export function newArticle(category: Category, patch: Partial<Article> = {}): Article {
  return {
    id: 0, category, title: '', imagePath: null, description: '', feelings: '', trivia: '', googlePhotosUrl: null,
    fullName: '', nicknames: '', birthday: '', hometown: '', occupation: '', relationship: '', firstAppearance: '',
    parentId: null, address: '', firstVisit: '', originalTitle: '', year: '', genre: '', creator: '', platform: '',
    status: null, consumedAt: '', ratingTenths: null, favorites: '', favoriteMoment: '', tmdbId: null,
    createdAt: 0, updatedAt: 0, favorite: false, isOwner: false, extras: {}, characters: [],
    ...patch,
  }
}

/** Completa um artigo vindo de um backup antigo (campos novos com o valor padrão). */
export function normalizeArticle(a: Partial<Article> & { id: number; category: Category; title: string }): Article {
  const base = newArticle(a.category)
  const merged = { ...base, ...a } as Article
  merged.extras = { ...(a.extras ?? {}) }
  merged.characters = (a.characters ?? []).map((c) => ({ id: c.id, name: c.name ?? '', description: c.description ?? '', imagePath: c.imagePath ?? null }))
  return merged
}

/** Tudo o que a tela de edição salva de uma vez (como ArticleDraft no Android). */
export interface ArticleDraft {
  article: Article
  subcategories: Subcategory[]
  gallery: string[]
  linkedPeople: number[]
  captions: Record<string, string>
}

/** O mínimo de um artigo para listas e cartões. */
export interface ArticleSummary {
  id: number
  category: Category
  title: string
  imagePath: string | null
  subcategories: Subcategory[]
  ratingTenths: number | null
  excerpt: string
  updatedAt: number
  genres: string[]
  favorite: boolean
  isOwner: boolean
  birthday: string
}
