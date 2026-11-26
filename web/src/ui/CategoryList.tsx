import { useState, type CSSProperties } from 'react'
import { CATEGORY_LABEL, Genres, folded, hasIntro, subLabel, subsOf } from '../domain'
import type { ArticleSummary, Category, Subcategory } from '../model'
import { store } from '../store'
import { Chip, Frame, Icon, MentionText, RatingBadge, WikiImage, categoryIcon } from './common'
import { go, useStoreVersion } from './hooks'
import { GroupIntroDialog } from './GroupIntroDialog'

type Sort = 'AZ' | 'NOTA' | 'RECENTES'
const SORT_LABEL: Record<Sort, string> = { AZ: 'A–Z', NOTA: 'Maior nota', RECENTES: 'Recentes' }

export function sortedFor(items: ArticleSummary[], order: Sort): ArticleSummary[] {
  const byTitle = (a: ArticleSummary, b: ArticleSummary) => folded(a.title).localeCompare(folded(b.title))
  const list = [...items]
  if (order === 'AZ') return list.sort(byTitle)
  if (order === 'NOTA') return list.sort((a, b) => Number(a.ratingTenths === null) - Number(b.ratingTenths === null) || (b.ratingTenths ?? 0) - (a.ratingTenths ?? 0) || byTitle(a, b))
  return list.sort((a, b) => b.updatedAt - a.updatedAt || byTitle(a, b))
}

export function ArticleCard({ s }: { s: ArticleSummary }) {
  const tall = s.category === 'MIDIA' || s.category === 'STORY'
  return (
    <div className="acard cut" onClick={() => go.article(s.id)} role="link" aria-label={s.title}>
      <div style={{ position: 'relative' }}>
        <WikiImage path={s.imagePath} icon={categoryIcon(s.category)} alt="" style={{ width: '100%', aspectRatio: tall ? '2 / 3' : '1' }} />
        {s.ratingTenths !== null && <RatingBadge tenths={s.ratingTenths} />}
        {s.favorite && <span className="favbadge" aria-label="Favorito"><Icon name="star" size={18} /></span>}
      </div>
      <div className="meta">
        <div className="t">{s.title}</div>
        {s.subcategories.length > 0 && <div className="small dim" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{s.subcategories.map(subLabel).join(' · ')}</div>}
      </div>
    </div>
  )
}

export function CategoryList({ category, initialSub, initialGenre }: { category: Category; initialSub: Subcategory | null; initialGenre: string | null }) {
  useStoreVersion()
  const [sub, setSub] = useState<Subcategory | null>(initialSub)
  const [genre, setGenre] = useState<string | null>(Genres.appliesTo(initialSub) ? initialGenre : null)
  const [favs, setFavs] = useState(false)
  const [sort, setSort] = useState<Sort>('AZ')
  const [editIntro, setEditIntro] = useState<Subcategory | null>(null)

  const all = store.category(category, sub).filter((s) => !s.isOwner)
  const genres = Genres.appliesTo(sub) ? Genres.collect(all.map((s) => s.genres.join(', '))) : []
  const shown = sortedFor(
    all.filter((s) => !genre || s.genres.some((g) => folded(g) === folded(genre))).filter((s) => !favs || s.favorite),
    sort,
  )
  const owner = category === 'PESSOA' ? store.summaries().find((s) => s.isOwner) ?? null : null
  const intro = sub && hasIntro(sub) ? store.groupIntro(sub) : null
  const chooseSub = (s: Subcategory | null) => { if (s !== sub) setGenre(null); setSub(s) }

  return (
    <div className="col">
      <h1 style={{ fontSize: 24 }}>{CATEGORY_LABEL[category]}</h1>
      <div className="chips">
        <Chip on={favs} onClick={() => setFavs(!favs)}>★ Favoritos</Chip>
        <Chip on={sub === null} onClick={() => chooseSub(null)}>Todos</Chip>
        {subsOf(category).map((s) => <Chip key={s} on={sub === s} onClick={() => chooseSub(s)}>{subLabel(s)}</Chip>)}
      </div>
      {genres.length > 0 && (
        <div className="chips" style={{ alignItems: 'center' }}>
          <span className="dim">Gênero:</span>
          <Chip on={genre === null} onClick={() => setGenre(null)}>Todos</Chip>
          {genres.map((g) => <Chip key={g} on={genre !== null && folded(genre) === folded(g)} onClick={() => setGenre(g)}>{g}</Chip>)}
        </div>
      )}
      {category === 'MIDIA' && (
        <div className="chips" style={{ alignItems: 'center' }}>
          <span className="dim">Ordenar:</span>
          {(Object.keys(SORT_LABEL) as Sort[]).map((o) => <Chip key={o} on={sort === o} onClick={() => setSort(o)}>{SORT_LABEL[o]}</Chip>)}
        </div>
      )}

      {category === 'PESSOA' && sub === null && !favs && (
        <Frame edge="neon" className="card" style={{ cursor: 'pointer' } as CSSProperties} onClick={() => (owner ? go.article(owner.id) : go.create('PESSOA', null, true))}>
          <div className="row" style={{ gap: 12 }}>
            <WikiImage path={owner?.imagePath} icon="person" style={{ width: 64, height: 64 }} />
            <div className="grow">
              <div className="label">★ SUA PÁGINA</div>
              <h2>{owner?.title ?? 'Criar sua página'}</h2>
              <div className="small dim">Autoavaliação, pessoas e mídias favoritas</div>
            </div>
          </div>
        </Frame>
      )}

      {sub && hasIntro(sub) && (
        <Frame className="infobox" style={{ '--c': '12px' } as CSSProperties}>
          <WikiImage path={intro?.imagePath} icon="place" alt={`Foto do ${subLabel(sub)}`} style={{ width: '100%', aspectRatio: '16 / 9' }} />
          <div className="col card" style={{ gap: 6 }}>
            <h2>{subLabel(sub)}</h2>
            {intro?.description.trim()
              ? <MentionText text={intro.description} />
              : <span className="dim">Adicione uma foto do lugar e uma descrição breve do {subLabel(sub)}.</span>}
            <div style={{ textAlign: 'right' }}>
              <button className="btn text" onClick={() => setEditIntro(sub)}>{intro ? 'Editar apresentação' : 'Criar apresentação'}</button>
            </div>
          </div>
        </Frame>
      )}

      {shown.length === 0 ? (
        <p className="dim center" style={{ padding: 32, fontFamily: 'var(--display)' }}>
          {favs ? 'Nenhum favorito aqui ainda. Toque na ★ de uma página.' : 'Nenhuma página aqui ainda'}
        </p>
      ) : (
        <div className="grid">{shown.map((s) => <ArticleCard key={s.id} s={s} />)}</div>
      )}

      <button className="btn primary" style={{ position: 'fixed', right: 16, bottom: 96, zIndex: 15 }} onClick={() => go.create(category, sub)}>
        <Icon name="add" size={20} /> Nova página
      </button>
      {editIntro && <GroupIntroDialog sub={editIntro} onClose={() => setEditIntro(null)} />}
    </div>
  )
}
