import { useState, type CSSProperties } from 'react'
import {
  Birthday, CATEGORY_LABEL, Genres, InfoLinks, MediaLabels, OwnerFields, PetFields, StoryFields, breadcrumb, statusLabel, subLabel,
} from '../domain'
import type { Article, ArticleSummary, Subcategory } from '../model'
import { store } from '../store'
import {
  BulletList, Button, CategoryFooter, Chip, Frame, Icon, ImageViewer, Infobox, MentionText, PhotoCarousel, PhotoGrid, RatingBar,
  Section, SubHeading, TableOfContents, WikiImage, categoryIcon, type InfoRow,
} from './common'
import { go, useStoreVersion } from './hooks'

const S = {
  DESCRICAO: 'Descrição', DESCRICAO_GERAL: 'Descrição geral', SINOPSE: 'Sinopse', SENTIMENTOS: 'Sentimentos', CURIOSIDADES: 'Curiosidades',
  GALERIA: 'Galeria', APARICOES: 'Aparições', LUGARES_AQUI: 'Lugares aqui', EXPERIENCIA: 'Minha experiência', SAIBA_MAIS: 'Saiba mais',
  MENCIONADO_EM: 'Mencionado em', QUEM_EU_SOU: 'Quem eu sou', AUTOAVALIACAO: 'Autoavaliação', PESSOAS_FAVORITAS: 'Pessoas favoritas',
  MIDIAS_FAVORITAS: 'Mídias favoritas', ANOTACOES: 'Anotações', APRESENTACAO: 'Apresentação', RESUMO: 'Resumo', PERSONAGENS: 'Personagens',
}

const isHttp = (u: string | null) => !!u && /^https?:\/\/\S+$/i.test(u.trim())

export function sectionsFor(a: Article, ctx: { gallery: boolean; appearances: number; children: number; linked: number; mentionedIn: number; favMedia: number }): string[] {
  const x = a.extras
  const sub = store.subsOf(a.id)[0]
  const mentioned = ctx.mentionedIn > 0 ? [S.MENCIONADO_EM] : []
  if (a.isOwner) {
    return [
      a.description.trim() && S.QUEM_EU_SOU,
      OwnerFields.selfAssessment.some((f) => x[f.key]?.trim()) && S.AUTOAVALIACAO,
      x[OwnerFields.favoritePeople.key]?.trim() && S.PESSOAS_FAVORITAS,
      (OwnerFields.favoriteMedia.some((f) => x[f.key]?.trim()) || ctx.favMedia > 0) && S.MIDIAS_FAVORITAS,
      x[OwnerFields.notes.key]?.trim() && S.ANOTACOES,
      a.trivia.trim() && S.CURIOSIDADES,
      ctx.gallery && S.GALERIA,
      ...mentioned,
    ].filter(Boolean) as string[]
  }
  if (a.category === 'PET') {
    return [a.description.trim() && S.APRESENTACAO, ...PetFields.texts.filter((f) => x[f.key]?.trim()).map((f) => f.label), ...mentioned].filter(Boolean) as string[]
  }
  if (a.category === 'STORY') {
    return [a.description.trim() && S.RESUMO, a.characters.some((c) => c.name.trim()) && S.PERSONAGENS, ...StoryFields.texts.filter((f) => x[f.key]?.trim()).map((f) => f.label), ...mentioned].filter(Boolean) as string[]
  }
  const common = [a.feelings.trim() && S.SENTIMENTOS, a.trivia.trim() && S.CURIOSIDADES]
  if (a.category === 'PESSOA') return [a.description.trim() && S.DESCRICAO, ...common, ctx.gallery && S.GALERIA, ctx.appearances > 0 && S.APARICOES, ...mentioned].filter(Boolean) as string[]
  if (a.category === 'LUGAR') return [a.description.trim() && S.DESCRICAO_GERAL, ...common, ctx.gallery && S.GALERIA, ctx.children > 0 && S.LUGARES_AQUI, ...mentioned].filter(Boolean) as string[]
  return [
    a.description.trim() && MediaLabels.hasSynopsis(sub) && S.SINOPSE,
    ...common,
    (a.favorites.trim() || (a.favoriteMoment.trim() && MediaLabels.hasMoment(sub)) || ctx.linked > 0) && S.EXPERIENCIA,
    ...mentioned,
    S.SAIBA_MAIS,
  ].filter(Boolean) as string[]
}

function infoRows(a: Article, subs: Subcategory[], trail: ArticleSummary[]): InfoRow[] {
  const sub = subs[0]
  const today = new Date()
  switch (a.category) {
    case 'PESSOA': {
      const age = Birthday.age(a.birthday, today)
      return [
        { label: 'Nome completo', value: a.fullName }, { label: 'Apelido(s)', value: a.nicknames },
        { label: 'Aniversário', value: age !== null ? `${a.birthday} (${age} anos)` : a.birthday },
        { label: 'Cidade natal', value: a.hometown }, { label: 'Ocupação', value: a.occupation },
        { label: 'Relação comigo', value: a.relationship }, { label: 'Primeira aparição', value: a.firstAppearance },
      ]
    }
    case 'LUGAR': {
      const parent = trail[trail.length - 1]
      return [
        { label: 'Tipo', value: subs.map(subLabel).join(', ') },
        { label: 'Localizado em', value: trail.map((t) => t.title).join(' › '), onClick: parent ? () => go.article(parent.id) : undefined },
        { label: 'Endereço', value: a.address }, { label: 'Primeira visita', value: a.firstVisit },
      ]
    }
    case 'MIDIA':
      return [
        { label: 'Tipo', value: subs.map(subLabel).join(', ') },
        { label: 'Título original', value: a.originalTitle.trim() !== a.title.trim() ? a.originalTitle : '' },
        { label: 'Ano', value: a.year }, { label: 'Gênero', value: a.genre },
        { label: MediaLabels.creator(sub), value: a.creator },
        { label: 'Plataforma', value: MediaLabels.hasPlatform(sub) ? a.platform : '' },
        { label: 'Status', value: statusLabel(a.status) }, { label: 'Consumido em', value: a.consumedAt },
      ]
    case 'PET':
      return [
        { label: 'Nome', value: a.title }, { label: PetFields.species.label, value: a.extras[PetFields.species.key] ?? '' },
        { label: 'Apelido(s)', value: a.nicknames }, { label: PetFields.age.label, value: a.extras[PetFields.age.key] ?? '' },
      ]
    case 'STORY':
      return [
        { label: 'Gênero', value: a.genre }, { label: StoryFields.since.label, value: a.extras[StoryFields.since.key] ?? '' },
        { label: 'Publicada', value: a.extras[StoryFields.published.key] ?? '' },
      ]
  }
}

function LinkList({ items }: { items: ArticleSummary[] }) {
  return (
    <div className="col" style={{ gap: 0 }}>
      {items.map((it) => (
        <div key={it.id} className="row" style={{ padding: '8px 0', borderTop: '1px solid var(--divider)', cursor: 'pointer' }} onClick={() => go.article(it.id)}>
          <WikiImage path={it.imagePath} icon={categoryIcon(it.category)} style={{ width: 48, height: 48 }} />
          <div><div className="neon display" style={{ fontSize: 14 }}>{it.title}</div><div className="small dim">{breadcrumb(it)}</div></div>
        </div>
      ))}
    </div>
  )
}

export function ArticlePage({ id }: { id: number }) {
  useStoreVersion()
  const [viewer, setViewer] = useState<{ paths: string[]; captions: string[]; start: number } | null>(null)
  const [menu, setMenu] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const a = store.article(id)
  if (!a) {
    return (
      <div className="col center" style={{ padding: 32 }}>
        <h2>Página não encontrada</h2>
        <span className="dim">Ela pode ter sido apagada.</span>
        <div><Button kind="text" onClick={go.back}>Voltar</Button></div>
      </div>
    )
  }
  const subs = store.subsOf(id)
  const sub = subs[0]
  const summary = store.summary(id)!
  const g = store.galleryOf(id)
  const gallery = g.map((x) => x.path)
  const captions = g.map((x) => x.caption)
  const trail = a.category === 'LUGAR' ? store.placeTrail(id) : []
  const linked = store.linkedPeople(id)
  const appearances = store.appearances(id)
  const children = store.childPlaces(id)
  const mentionedIn = store.mentionedIn(id)
  const favMedia = a.isOwner
    ? Object.fromEntries(OwnerFields.favoriteMedia.map((f) => [f.key, store.category('MIDIA', f.sub!).filter((m) => m.favorite)]))
    : {}
  const favCount = Object.values(favMedia).reduce((n, l) => n + l.length, 0)
  const sections = sectionsFor(a, {
    gallery: a.category !== 'PET' && (gallery.length > 0 || isHttp(a.googlePhotosUrl)),
    appearances: appearances.length, children: children.length, linked: linked.length, mentionedIn: mentionedIn.length, favMedia: favCount,
  })
  const extraText = (key: string) => <MentionText text={a.extras[key] ?? ''} />

  const body = (title: string) => {
    switch (title) {
      case S.DESCRICAO: case S.DESCRICAO_GERAL: case S.SINOPSE: case S.QUEM_EU_SOU: case S.APRESENTACAO: case S.RESUMO: return <MentionText text={a.description.trim()} />
      case S.SENTIMENTOS: return <MentionText text={a.feelings.trim()} />
      case S.CURIOSIDADES: return <BulletList text={a.trivia} />
      case S.GALERIA:
        return (
          <div className="col">
            {gallery.length > 0 && <PhotoGrid paths={gallery} captions={captions} onOpen={(i) => setViewer({ paths: gallery, captions, start: i })} />}
            {isHttp(a.googlePhotosUrl) && <Button block onClick={() => window.open(a.googlePhotosUrl!.trim(), '_blank')}>Abrir álbum no Google Fotos</Button>}
          </div>
        )
      case S.APARICOES: return <LinkList items={appearances} />
      case S.LUGARES_AQUI: return <LinkList items={children} />
      case S.MENCIONADO_EM: return <LinkList items={mentionedIn} />
      case S.EXPERIENCIA:
        return (
          <div>
            {a.favorites.trim() && <><SubHeading>{MediaLabels.favorites(sub)}</SubHeading><MentionText text={a.favorites.trim()} /></>}
            {a.favoriteMoment.trim() && MediaLabels.hasMoment(sub) && <><SubHeading>{MediaLabels.moment(sub)}</SubHeading><MentionText text={a.favoriteMoment.trim()} italic /></>}
            {linked.length > 0 && (
              <>
                <SubHeading>Pessoas que me lembram</SubHeading>
                <div className="wrap">{linked.map((p) => <Chip key={p.id} onClick={() => go.article(p.id)}>{p.title}</Chip>)}</div>
              </>
            )}
          </div>
        )
      case S.SAIBA_MAIS:
        return sub ? (
          <div className="col" style={{ gap: 8 }}>
            <span className="dim small">Abrir "{a.title}" em:</span>
            <div className="wrap">{InfoLinks.forMedia(sub, a.title, a.tmdbId).map((l) => <Chip key={l.site} onClick={() => window.open(l.url, '_blank')}>{l.site}</Chip>)}</div>
          </div>
        ) : null
      case S.AUTOAVALIACAO:
        return <div>{OwnerFields.selfAssessment.filter((f) => a.extras[f.key]?.trim()).map((f) => <div key={f.key}><SubHeading>{f.label}</SubHeading>{extraText(f.key)}</div>)}</div>
      case S.PESSOAS_FAVORITAS: return extraText(OwnerFields.favoritePeople.key)
      case S.ANOTACOES: return extraText(OwnerFields.notes.key)
      case S.MIDIAS_FAVORITAS:
        return (
          <div>
            {OwnerFields.favoriteMedia.map((f) => {
              const marked = favMedia[f.key] ?? []
              if (!a.extras[f.key]?.trim() && marked.length === 0) return null
              return (
                <div key={f.key}>
                  <SubHeading>{f.label}</SubHeading>
                  {a.extras[f.key]?.trim() && extraText(f.key)}
                  <div className="wrap">{marked.map((m) => <Chip key={m.id} onClick={() => go.article(m.id)}>★ {m.title}</Chip>)}</div>
                </div>
              )
            })}
          </div>
        )
      case S.PERSONAGENS: {
        const withPhoto = a.characters.filter((c) => c.imagePath)
        return (
          <div className="col">
            {a.characters.filter((c) => c.name.trim()).map((c) => (
              <div key={c.id} className="row" style={{ alignItems: 'flex-start', gap: 12 }}>
                <WikiImage
                  path={c.imagePath} icon="person" alt={`Foto de ${c.name}`} style={{ width: 72, height: 72, flexShrink: 0, cursor: c.imagePath ? 'zoom-in' : undefined }}
                  onClick={c.imagePath ? () => setViewer({ paths: withPhoto.map((x) => x.imagePath!), captions: withPhoto.map((x) => x.name), start: withPhoto.indexOf(c) }) : undefined}
                />
                <div className="grow"><h3 className="neon">{c.name}</h3>{c.description.trim() && <MentionText text={c.description} />}</div>
              </div>
            ))}
          </div>
        )
      }
      default: {
        const f = [...PetFields.texts, ...StoryFields.texts].find((x) => x.label === title)
        return f ? extraText(f.key) : null
      }
    }
  }

  const footer = [
    { label: CATEGORY_LABEL[a.category], onClick: () => go.category(a.category) },
    ...subs.map((s) => ({ label: subLabel(s), onClick: () => go.category(a.category, s) })),
    ...(Genres.appliesTo(sub) ? Genres.split(a.genre).map((gn) => ({ label: gn, onClick: () => go.category('MIDIA', sub, gn) })) : []),
  ]
  const aspect = a.category === 'STORY' || (a.category === 'MIDIA' && sub !== 'ALBUM') ? 2 / 3 : 1

  return (
    <div className="col" style={{ gap: 16 }}>
      <div>
        <div className="row" style={{ gap: 2 }}>
          <button className="icon-btn" aria-label="Voltar" onClick={go.back}><Icon name="back" /></button>
          <button className="mention grow" style={{ textDecoration: 'none', textAlign: 'left', fontSize: 15 }} onClick={() => go.category(a.category)}>{breadcrumb(summary)}</button>
          <button className="icon-btn" aria-label={a.favorite ? 'Remover dos favoritos' : 'Favoritar'} onClick={() => store.setFavorite(id, !a.favorite)}>
            <Icon name={a.favorite ? 'star' : 'starOutline'} style={{ color: a.favorite ? 'var(--neon)' : 'var(--dim)' }} />
          </button>
          <button className="icon-btn" aria-label="Editar" onClick={() => go.edit(id)}><Icon name="edit" /></button>
          <div style={{ position: 'relative' }}>
            <button className="icon-btn" aria-label="Mais opções" onClick={() => setMenu(!menu)}><Icon name="more" /></button>
            {menu && (
              <Frame className="card" style={{ position: 'absolute', right: 0, top: 40, zIndex: 10, '--fill': 'var(--surface-highest)', minWidth: 170 } as CSSProperties}>
                <button className="btn text" onClick={() => { setMenu(false); setConfirmDelete(true) }}>Apagar página</button>
              </Frame>
            )}
          </div>
        </div>
        <h1>{a.title}</h1>
        <hr style={{ border: 0, borderTop: '1px solid var(--green-mid)', margin: '4px 0 0' }} />
      </div>

      <Infobox
        title={a.title} image={a.imagePath} icon={categoryIcon(a.category)} rows={infoRows(a, subs, trail)} aspect={aspect}
        band={a.category === 'PESSOA' ? 'Informações básicas' : 'Informações'}
        imageContent={a.category === 'PET' ? <PhotoCarousel paths={gallery} captions={captions} icon="paw" onOpen={(i) => setViewer({ paths: gallery, captions, start: i })} /> : undefined}
        extra={
          <>
            {a.category === 'MIDIA' && a.ratingTenths !== null && (
              <div className="card" style={{ borderTop: '1px solid var(--green-mid)' }}>
                <div className="dim small">Minha nota</div>
                <RatingBar tenths={a.ratingTenths} />
              </div>
            )}
            {a.category === 'LUGAR' && a.address.trim() && (
              <div className="card"><Button block onClick={() => window.open(InfoLinks.maps(a.address), '_blank')}><Icon name="place" size={20} /> Abrir no Maps</Button></div>
            )}
          </>
        }
      />

      {sections.length > 0 && <TableOfContents titles={sections} onClick={(i) => document.getElementById(`sec-${i}`)?.scrollIntoView({ behavior: 'smooth' })} />}
      {sections.map((t, i) => <Section key={t} id={`sec-${i}`} title={t}>{body(t)}</Section>)}
      <CategoryFooter chips={footer} />

      {viewer && <ImageViewer paths={viewer.paths} captions={viewer.captions} start={viewer.start} onClose={() => setViewer(null)} />}
      {confirmDelete && (
        <div className="backdrop" onClick={() => setConfirmDelete(false)}>
          <Frame edge="neon" className="card" style={{ maxWidth: 420, margin: 'auto', '--fill': 'var(--surface-highest)' } as CSSProperties}>
            <div className="col" onClick={(e) => e.stopPropagation()}>
              <h2>Apagar página?</h2>
              <span>“{a.title}” e as fotos dela serão apagadas. Isso não pode ser desfeito.</span>
              <div className="row" style={{ justifyContent: 'flex-end' }}>
                <Button kind="text" onClick={() => setConfirmDelete(false)}>Cancelar</Button>
                <Button kind="text" onClick={async () => { setConfirmDelete(false); await store.delete(id); go.back() }}>Apagar</Button>
              </div>
            </div>
          </Frame>
        </div>
      )}
    </div>
  )
}
