// O "repositório" do site: os dados da wiki em memória, gravados no IndexedDB a cada mudança.
// As regras são as mesmas do WikiRepository do Android (menções, renomeação, capa dos pets…).
import { imageStore, kv } from './idb'
import type { Article, ArticleDraft, ArticleSummary, BackupData, Category, GroupIntro, Subcategory } from './model'
import { emptyData, normalizeArticle } from './model'
import { Mentions, folded, toSummary } from './domain'

type Listener = () => void

/** Campos de texto em que dá para citar artigos com @. */
export function mentionText(a: Article): string[] {
  return [a.description, a.feelings, a.trivia, a.favorites, a.favoriteMoment, ...Object.values(a.extras), ...a.characters.map((c) => c.description)]
}

export function normalizeData(d: Partial<BackupData>): BackupData {
  const base = emptyData()
  return {
    ...base,
    ...d,
    articles: (d.articles ?? []).map((a) => normalizeArticle(a)),
    gallery: (d.gallery ?? []).map((g) => ({ ...g, caption: g.caption ?? '' })),
    subcategories: d.subcategories ?? [],
    links: d.links ?? [],
    groupIntros: d.groupIntros ?? [],
  }
}

/** Todas as fotos que os dados usam. */
export function referencedImages(d: BackupData): Set<string> {
  const s = new Set<string>()
  d.articles.forEach((a) => {
    if (a.imagePath) s.add(a.imagePath)
    a.characters.forEach((c) => c.imagePath && s.add(c.imagePath))
  })
  d.gallery.forEach((g) => s.add(g.path))
  d.groupIntros.forEach((g) => g.imagePath && s.add(g.imagePath))
  return s
}

export class WikiStore {
  data: BackupData = emptyData()
  private listeners = new Set<Listener>()
  private version = 0
  private summariesCache: { v: number; list: ArticleSummary[] } | null = null
  /** Chamado depois de cada mudança feita pelo usuário (para a sincronização). */
  onLocalChange: () => void = () => {}
  now: () => number = () => Date.now()

  async load() {
    const saved = await kv.get<BackupData>('data')
    this.data = normalizeData(saved ?? {})
    this.emit()
  }

  subscribe = (l: Listener) => {
    this.listeners.add(l)
    return () => this.listeners.delete(l)
  }

  getVersion = () => this.version

  private emit() {
    this.version++
    this.listeners.forEach((l) => l())
  }

  private async commit(local = true) {
    await kv.set('data', this.data)
    this.emit()
    if (local) this.onLocalChange()
  }

  /** Troca tudo (importação de backup ou sincronização). */
  async replaceAll(d: BackupData) {
    this.data = normalizeData(d)
    await this.commit(false)
    await this.removeUnreferencedImages()
  }

  async removeUnreferencedImages() {
    const used = referencedImages(this.data)
    for (const k of await imageStore.keys()) if (!used.has(k)) await imageStore.delete(k)
  }

  // ---------- Leituras ----------
  article = (id: number) => this.data.articles.find((a) => a.id === id) ?? null
  subsOf = (id: number) => this.data.subcategories.filter((s) => s.articleId === id).map((s) => s.subcategory)
  galleryOf = (id: number) => this.data.gallery.filter((g) => g.articleId === id).sort((a, b) => a.position - b.position)

  summaries(): ArticleSummary[] {
    if (this.summariesCache?.v === this.version) return this.summariesCache.list
    const list = this.data.articles.map((a) => toSummary(a, this.subsOf(a.id)))
    this.summariesCache = { v: this.version, list }
    return list
  }

  summary = (id: number) => this.summaries().find((s) => s.id === id) ?? null

  category(c: Category, sub: Subcategory | null): ArticleSummary[] {
    return this.summaries().filter((s) => s.category === c && (sub === null || s.subcategories.includes(sub)))
  }

  private linkTargets = (from: number, kind: 'LEMBRA_PESSOA' | 'MENCIONA') =>
    this.data.links.filter((l) => l.fromId === from && l.kind === kind).map((l) => this.summary(l.toId)).filter(Boolean) as ArticleSummary[]
  private linkSources = (to: number, kind: 'LEMBRA_PESSOA' | 'MENCIONA') =>
    this.data.links.filter((l) => l.toId === to && l.kind === kind).map((l) => this.summary(l.fromId)).filter(Boolean) as ArticleSummary[]

  linkedPeople = (mediaId: number) => this.linkTargets(mediaId, 'LEMBRA_PESSOA').sort(byTitle)
  appearances = (personId: number) => this.linkSources(personId, 'LEMBRA_PESSOA').sort(byTitle)
  mentionTargets = (id: number) => this.linkTargets(id, 'MENCIONA')
  mentionedIn = (id: number) => this.linkSources(id, 'MENCIONA').sort(byTitle)
  childPlaces = (id: number) => this.data.articles.filter((a) => a.parentId === id).map((a) => this.summary(a.id)!).sort(byTitle)
  ownerId = () => this.data.articles.find((a) => a.isOwner)?.id ?? null
  groupIntro = (s: Subcategory) => this.data.groupIntros.find((g) => g.subcategory === s) ?? null

  placeTrail(id: number): ArticleSummary[] {
    const trail: ArticleSummary[] = []
    const seen = new Set([id])
    let parent = this.article(id)?.parentId ?? null
    while (parent !== null && !seen.has(parent)) {
      seen.add(parent)
      const p = this.article(parent)
      if (!p) break
      trail.push(this.summary(p.id)!)
      parent = p.parentId
    }
    return trail.reverse()
  }

  descendantPlaceIds(id: number): Set<number> {
    const out = new Set<number>()
    const queue = [id]
    while (queue.length) {
      const cur = queue.shift()!
      this.data.articles.filter((a) => a.parentId === cur).forEach((c) => {
        if (c.id !== id && !out.has(c.id)) { out.add(c.id); queue.push(c.id) }
      })
    }
    return out
  }

  search(query: string): ArticleSummary[] {
    const q = folded(query)
    if (!q) return []
    const order = ['PESSOA', 'LUGAR', 'MIDIA', 'PET', 'STORY']
    return this.data.articles
      .filter((a) => [a.title, a.nicknames, a.fullName, a.originalTitle, a.description].some((t) => folded(t).includes(q)))
      .map((a) => this.summary(a.id)!)
      .sort((a, b) => order.indexOf(a.category) - order.indexOf(b.category) || folded(a.title).localeCompare(folded(b.title)))
  }

  loadDraft(id: number): ArticleDraft | null {
    const a = this.article(id)
    if (!a) return null
    const g = this.galleryOf(id)
    return {
      article: structuredClone(a),
      subcategories: this.subsOf(id),
      gallery: g.map((x) => x.path),
      linkedPeople: this.data.links.filter((l) => l.fromId === id && l.kind === 'LEMBRA_PESSOA').map((l) => l.toId),
      captions: Object.fromEntries(g.filter((x) => x.caption.trim()).map((x) => [x.path, x.caption])),
    }
  }

  // ---------- Escritas ----------
  async save(draft: ArticleDraft): Promise<number> {
    const now = this.now()
    const d = this.data
    let a: Article = structuredClone(draft.article)
    // Pets: a capa é a primeira foto do carrossel.
    if (a.category === 'PET') a.imagePath = draft.gallery[0] ?? null
    if (a.isOwner && a.id === 0 && this.ownerId() !== null) throw new Error('Sua página já existe')

    const obsolete: string[] = []
    let renamedFrom: string | null = null
    let id = a.id
    if (id === 0) {
      id = d.articles.reduce((m, x) => Math.max(m, x.id), 0) + 1
      a = { ...a, id, createdAt: now, updatedAt: now }
      d.articles.push(a)
    } else {
      const i = d.articles.findIndex((x) => x.id === id)
      const old = d.articles[i]
      if (old) {
        if (old.title.trim() !== a.title.trim()) renamedFrom = old.title
        if (old.imagePath && old.imagePath !== a.imagePath) obsolete.push(old.imagePath)
        const keptChars = new Set(a.characters.map((c) => c.imagePath).filter(Boolean))
        old.characters.forEach((c) => c.imagePath && !keptChars.has(c.imagePath) && obsolete.push(c.imagePath))
        a = { ...a, createdAt: old.createdAt || now, updatedAt: now }
        d.articles[i] = a
      } else {
        a = { ...a, createdAt: now, updatedAt: now }
        d.articles.push(a)
      }
    }

    d.subcategories = d.subcategories.filter((s) => s.articleId !== id).concat(draft.subcategories.map((s) => ({ articleId: id, subcategory: s })))

    const kept = new Set([...draft.gallery, ...(a.imagePath ? [a.imagePath] : []), ...a.characters.map((c) => c.imagePath).filter((p): p is string => !!p)])
    d.gallery.filter((g) => g.articleId === id && !kept.has(g.path)).forEach((g) => obsolete.push(g.path))
    let nextGalleryId = d.gallery.reduce((m, g) => Math.max(m, g.id), 0) + 1
    d.gallery = d.gallery.filter((g) => g.articleId !== id).concat(
      draft.gallery.map((path, position) => ({ id: nextGalleryId++, articleId: id, path, position, caption: (draft.captions[path] ?? '').trim() })),
    )

    d.links = d.links.filter((l) => !(l.fromId === id && l.kind === 'LEMBRA_PESSOA'))
    ;[...new Set(draft.linkedPeople)].filter((p) => p !== id).forEach((p) => d.links.push({ fromId: id, toId: p, kind: 'LEMBRA_PESSOA' }))

    if (renamedFrom !== null) this.renameMentions(id, renamedFrom, a.title)

    const byTitle = new Map<string, number>()
    d.articles.forEach((x) => { if (!byTitle.has(folded(x.title))) byTitle.set(folded(x.title), x.id) })
    const captions = draft.gallery.map((p) => draft.captions[p]).filter(Boolean) as string[]
    const mentioned = [...new Set([...mentionText(a), ...captions].flatMap(Mentions.titles).map((t) => byTitle.get(folded(t))).filter((x): x is number => x !== undefined && x !== id))]
    d.links = d.links.filter((l) => !(l.fromId === id && l.kind === 'MENCIONA')).concat(mentioned.map((t) => ({ fromId: id, toId: t, kind: 'MENCIONA' as const })))

    await this.commit()
    const still = referencedImages(d)
    for (const p of new Set(obsolete)) if (!still.has(p)) await imageStore.delete(p)
    return id
  }

  private renameMentions(id: number, old: string, next: string) {
    const fix = (t: string) => Mentions.rename(t, old, next)
    const sources = new Set(this.data.links.filter((l) => l.toId === id && l.kind === 'MENCIONA').map((l) => l.fromId))
    this.data.articles = this.data.articles.map((src) =>
      sources.has(src.id)
        ? {
            ...src,
            description: fix(src.description), feelings: fix(src.feelings), trivia: fix(src.trivia),
            favorites: fix(src.favorites), favoriteMoment: fix(src.favoriteMoment),
            extras: Object.fromEntries(Object.entries(src.extras).map(([k, v]) => [k, fix(v)])),
            characters: src.characters.map((c) => ({ ...c, description: fix(c.description) })),
          }
        : src,
    )
    this.data.gallery = this.data.gallery.map((g) => (sources.has(g.articleId) ? { ...g, caption: fix(g.caption) } : g))
  }

  async delete(id: number) {
    const a = this.article(id)
    if (!a) return
    const files = [a.imagePath, ...this.galleryOf(id).map((g) => g.path), ...a.characters.map((c) => c.imagePath)].filter((p): p is string => !!p)
    const d = this.data
    d.articles = d.articles.filter((x) => x.id !== id).map((x) => (x.parentId === id ? { ...x, parentId: null } : x))
    d.subcategories = d.subcategories.filter((s) => s.articleId !== id)
    d.gallery = d.gallery.filter((g) => g.articleId !== id)
    d.links = d.links.filter((l) => l.fromId !== id && l.toId !== id)
    await this.commit()
    const still = referencedImages(d)
    for (const p of files) if (!still.has(p)) await imageStore.delete(p)
  }

  /** ★: não muda a data de edição. */
  async setFavorite(id: number, favorite: boolean) {
    this.data.articles = this.data.articles.map((a) => (a.id === id ? { ...a, favorite } : a))
    await this.commit()
  }

  async saveGroupIntro(intro: GroupIntro) {
    const old = this.groupIntro(intro.subcategory)
    this.data.groupIntros = this.data.groupIntros.filter((g) => g.subcategory !== intro.subcategory)
      .concat({ ...intro, description: intro.description.trim(), updatedAt: this.now() })
    await this.commit()
    if (old?.imagePath && old.imagePath !== intro.imagePath && !referencedImages(this.data).has(old.imagePath)) await imageStore.delete(old.imagePath)
  }
}

const byTitle = (a: ArticleSummary, b: ArticleSummary) => folded(a.title).localeCompare(folded(b.title))

export const store = new WikiStore()
