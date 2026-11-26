import { useEffect, useRef, useState, type CSSProperties } from 'react'
import {
  Birthday, CATEGORY_LABEL, Genres, MEDIA_STATUS, MediaLabels, OwnerFields, PetFields, Rating, StoryFields, folded, hasSubcategories,
  multipleSubcategories, subLabel, subsOf, type ExtraField,
} from '../domain'
import { newArticle, type Article, type ArticleDraft, type Category, type StoryCharacter, type Subcategory } from '../model'
import { store, referencedImages } from '../store'
import { imageStore } from '../idb'
import { Button, Chip, Frame, Icon, Sheet, WikiImage, categoryIcon } from './common'
import { BirthdayField, MentionField, TextField } from './fields'
import { go, importImage, useStoreVersion } from './hooks'
import { AiFillDialog } from './AiFillDialog'
import { CaptionDialog } from './CaptionDialog'
import { CoverSearchDialog, type Chosen } from './CoverSearchDialog'
import { hasAnthropicKey } from '../settings'

function newDraft(category: Category, sub: Subcategory | null, owner: boolean): ArticleDraft {
  return {
    article: owner ? newArticle('PESSOA', { title: OwnerFields.DEFAULT_TITLE, isOwner: true }) : newArticle(category),
    subcategories: sub && !owner ? [sub] : [],
    gallery: [], linkedPeople: [], captions: {},
  }
}

export function validate(d: ArticleDraft): Record<string, string> {
  const a = d.article
  const e: Record<string, string> = {}
  if (!a.title.trim()) e.title = 'Dê um título à página'
  if (d.subcategories.length === 0 && !a.isOwner && hasSubcategories(a.category)) e.subcategories = multipleSubcategories(a.category) ? 'Escolha pelo menos um grupo' : 'Escolha o tipo'
  if (!Birthday.isValid(a.birthday)) e.birthday = 'Use dd/mm/aaaa ou dd/mm'
  if (a.googlePhotosUrl?.trim() && !/^https?:\/\/\S+$/i.test(a.googlePhotosUrl.trim())) e.googlePhotosUrl = 'Cole o link do álbum (começa com https://)'
  return e
}

/** Aplica o item escolhido na busca de capa: troca a imagem, o nome e preenche só os campos públicos vazios. */
export function applyChoice(d: ArticleDraft, c: Chosen): ArticleDraft {
  const a = d.article
  const fill = (cur: string, ...cands: (string | null | undefined)[]) => (cur.trim() ? cur : cands.find((x) => x && x.trim())?.trim() ?? '')
  const isGame = d.subcategories.includes('JOGO')
  const det = c.details
  return {
    ...d,
    article: {
      ...a,
      title: c.result.title.trim() || a.title,
      imagePath: c.imagePath ?? a.imagePath,
      originalTitle: fill(a.originalTitle, det?.originalTitle, c.result.originalTitle),
      year: fill(a.year, det?.year, c.result.year),
      genre: fill(a.genre, det?.genre),
      creator: fill(a.creator, det?.creator, c.result.creator),
      platform: isGame ? fill(a.platform, det?.platform) : a.platform,
      description: d.subcategories.includes('ALBUM') ? a.description : fill(a.description, det?.description),
      tmdbId: c.result.tmdbId ?? a.tmdbId,
    },
  }
}

const SectionTitle = ({ children }: { children: string }) => <h2 className="section-title" style={{ marginTop: 8 }}>{children}</h2>

function RatingInput({ value, onChange }: { value: number | null; onChange: (v: number | null) => void }) {
  const v = value ?? 0
  return (
    <div className="col" style={{ gap: 6 }}>
      <div className="row">
        <Button onClick={() => onChange(Math.max(0, v - 1))} title="Diminuir">−</Button>
        <span className="score-num" style={{ minWidth: 70, textAlign: 'center' }}>{value === null ? '–' : Rating.format(v)}</span>
        <Button onClick={() => onChange(Math.min(100, v + 1))} title="Aumentar">+</Button>
        {value !== null && <Button kind="text" onClick={() => onChange(null)}>Remover nota</Button>}
      </div>
      <input type="range" min={0} max={100} value={v} aria-label="Nota" onChange={(e) => onChange(Number(e.target.value))} style={{ accentColor: 'var(--neon)' }} />
    </div>
  )
}

export function Editor({ id, category, initialSub, owner }: { id: number; category: Category; initialSub: Subcategory | null; owner: boolean }) {
  useStoreVersion()
  const [draft, setDraft] = useState<ArticleDraft | null>(() => (id ? store.loadDraft(id) : newDraft(category, initialSub, owner)))
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [message, setMessage] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [dialog, setDialog] = useState<null | 'cover' | 'ai' | 'people' | 'place' | { caption: string; index: number }>(null)
  const unsaved = useRef(new Set<string>())
  const files = useRef<HTMLInputElement>(null)
  const pendingTarget = useRef<'profile' | 'gallery' | { character: string }>('profile')

  // Fotos trazidas e não salvas somem ao sair sem salvar.
  useEffect(() => () => {
    const used = referencedImages(store.data)
    unsaved.current.forEach((p) => !used.has(p) && imageStore.delete(p))
  }, [])

  if (!draft) return <div className="col center" style={{ padding: 32 }}><h2>Página não encontrada</h2></div>
  const a = draft.article
  const cat = a.category
  const sub = draft.subcategories[0]
  const all = store.summaries()
  const people = all.filter((s) => s.category === 'PESSOA')
  const places = all.filter((s) => s.category === 'LUGAR')

  const update = (f: (a: Article) => Article) => setDraft((d) => (d ? { ...d, article: f(d.article) } : d))
  const setExtra = (key: string, v: string) => update((x) => ({ ...x, extras: { ...x.extras, [key]: v } }))
  const drop = (p: string | null | undefined) => {
    if (p && unsaved.current.has(p)) { unsaved.current.delete(p); imageStore.delete(p) }
  }
  const toggleSub = (s: Subcategory) =>
    setDraft((d) => d && { ...d, subcategories: multipleSubcategories(d.article.category) ? (d.subcategories.includes(s) ? d.subcategories.filter((x) => x !== s) : [...d.subcategories, s]) : [s] })

  const pickFiles = (target: typeof pendingTarget.current, multiple: boolean) => {
    pendingTarget.current = target
    if (files.current) { files.current.multiple = multiple; files.current.value = ''; files.current.click() }
  }

  const onFiles = async (list: FileList | null) => {
    if (!list || list.length === 0) return
    setBusy(true)
    try {
      const target = pendingTarget.current
      let chosen = [...list]
      if (target === 'gallery' && cat === 'PET') {
        const room = Math.max(0, PetFields.MAX_PHOTOS - draft.gallery.length)
        if (chosen.length > room) setMessage(`Limite de ${PetFields.MAX_PHOTOS} fotos no carrossel: ${chosen.length - room} ficaram de fora`)
        chosen = chosen.slice(0, room)
      }
      const paths: string[] = []
      for (const f of chosen) { const p = await importImage(f); unsaved.current.add(p); paths.push(p) }
      if (target === 'profile') { drop(a.imagePath); update((x) => ({ ...x, imagePath: paths[0] })) }
      else if (target === 'gallery') setDraft((d) => d && { ...d, gallery: [...d.gallery, ...paths] })
      else {
        const old = a.characters.find((c) => c.id === target.character)?.imagePath
        update((x) => ({ ...x, characters: x.characters.map((c) => (c.id === target.character ? { ...c, imagePath: paths[0] } : c)) }))
        if (old !== paths[0]) drop(old)
      }
    } catch {
      setMessage('Não foi possível ler a imagem')
    } finally {
      setBusy(false)
    }
  }

  const save = async () => {
    const e = validate(draft)
    setErrors(e)
    if (Object.keys(e).length) { setMessage(Object.values(e)[0]); return }
    setBusy(true)
    try {
      const clean = { ...draft, article: { ...a, title: a.title.trim(), googlePhotosUrl: a.googlePhotosUrl?.trim() || null } }
      const saved = await store.save(clean)
      unsaved.current.clear()
      if (id) go.back()
      else window.location.replace(`#/a/${saved}`)
    } catch (err) {
      setMessage(`Não foi possível salvar: ${(err as Error).message}`)
    } finally {
      setBusy(false)
    }
  }

  const genresUsed = sub && Genres.appliesTo(sub)
    ? Genres.collect(all.filter((s) => s.subcategories.includes(sub)).map((s) => s.genres.join(', '))).filter((g) => !Genres.matches(a.genre, g))
    : []
  const mention = (label: string, value: string, onChange: (v: string) => void, opts: { hint?: string; showHint?: boolean; minRows?: number } = {}) => (
    <MentionField label={label} value={value} onChange={onChange} articles={all} excludeId={a.id} {...opts} />
  )
  const extraMention = (f: ExtraField, label = f.label, opts = {}) => mention(label, a.extras[f.key] ?? '', (v) => setExtra(f.key, v), opts)
  const aiOn = hasAnthropicKey()

  return (
    <div className="col" style={{ gap: 14 }}>
      <input ref={files} type="file" accept="image/*" hidden onChange={(e) => onFiles(e.target.files)} />
      <div className="row scanlines" style={{ margin: '-16px -16px 0', padding: '8px 12px', position: 'sticky', top: 0, zIndex: 25, borderBottom: '1px solid var(--neon)' }}>
        <button className="icon-btn" aria-label="Cancelar" onClick={go.back}><Icon name="close" /></button>
        <h2 className="grow">{id ? 'Editar página' : 'Nova página'}</h2>
        <Button kind="text" onClick={save} disabled={busy}>Salvar</Button>
      </div>
      {message && <span className="error" role="alert">{message}</span>}

      <TextField label={cat === 'PESSOA' ? 'Nome (título da página)' : 'Título'} value={a.title} error={errors.title} onChange={(v) => update((x) => ({ ...x, title: v }))} />
      <Button block onClick={() => (aiOn ? setDialog('ai') : setMessage('Para usar a IA, cadastre a chave da Anthropic em Configurações.'))}>✨ Preencher com IA</Button>

      {!a.isOwner && hasSubcategories(cat) && (
        <div className="col" style={{ gap: 6 }}>
          <h3>{cat === 'PESSOA' ? 'Grupos' : 'Tipo'}</h3>
          {multipleSubcategories(cat) ? <GroupPicker selected={draft.subcategories} all={subsOf(cat)} onToggle={toggleSub} /> : (
            <div className="wrap">{subsOf(cat).map((s) => <Chip key={s} on={draft.subcategories.includes(s)} onClick={() => toggleSub(s)}>{subLabel(s)}</Chip>)}</div>
          )}
          {errors.subcategories && <span className="error">{errors.subcategories}</span>}
        </div>
      )}

      {cat !== 'PET' && (
        <div className="row" style={{ gap: 12, alignItems: 'center' }}>
          <WikiImage path={a.imagePath} icon={categoryIcon(cat)} style={{ width: 96, aspectRatio: cat === 'MIDIA' || cat === 'STORY' ? '2 / 3' : '1', flexShrink: 0 }} />
          <div className="col" style={{ gap: 6 }}>
            <Button onClick={() => pickFiles('profile', false)}>{({ PESSOA: 'Escolher foto de perfil', MIDIA: 'Escolher do computador', STORY: 'Escolher capa' } as Partial<Record<Category, string>>)[cat] ?? 'Escolher foto'}</Button>
            {cat === 'MIDIA' && <Button onClick={() => setDialog('cover')}><Icon name="search" size={18} /> Buscar capa e dados</Button>}
            {a.imagePath && <Button kind="text" onClick={() => { drop(a.imagePath); update((x) => ({ ...x, imagePath: null })) }}>Remover imagem</Button>}
          </div>
        </div>
      )}

      {cat === 'PESSOA' && (
        <>
          <SectionTitle>Informações básicas</SectionTitle>
          <TextField label="Nome completo" value={a.fullName} onChange={(v) => update((x) => ({ ...x, fullName: v }))} />
          <TextField label="Apelido(s)" value={a.nicknames} onChange={(v) => update((x) => ({ ...x, nicknames: v }))} />
          <BirthdayField value={a.birthday} error={errors.birthday} onChange={(v) => update((x) => ({ ...x, birthday: v }))} />
          <TextField label="Cidade natal" value={a.hometown} onChange={(v) => update((x) => ({ ...x, hometown: v }))} />
          <TextField label="Ocupação" value={a.occupation} onChange={(v) => update((x) => ({ ...x, occupation: v }))} />
          {!a.isOwner && (
            <>
              <TextField label="Relação comigo" placeholder="amigo, prima, colega…" value={a.relationship} onChange={(v) => update((x) => ({ ...x, relationship: v }))} />
              <TextField label="Primeira aparição" hint="Quando e onde vocês se conheceram" multiline minRows={2} value={a.firstAppearance} onChange={(v) => update((x) => ({ ...x, firstAppearance: v }))} />
            </>
          )}
        </>
      )}
      {cat === 'LUGAR' && (
        <>
          <SectionTitle>Informações</SectionTitle>
          <h3>Localizado em</h3>
          <Button block onClick={() => setDialog('place')}>{places.find((p) => p.id === a.parentId)?.title ?? 'Nenhum'}</Button>
          <TextField label="Endereço" hint="Usado no botão “Abrir no Maps”" value={a.address} onChange={(v) => update((x) => ({ ...x, address: v }))} />
          <TextField label="Primeira visita" value={a.firstVisit} onChange={(v) => update((x) => ({ ...x, firstVisit: v }))} />
        </>
      )}
      {cat === 'MIDIA' && (
        <>
          <SectionTitle>Informações</SectionTitle>
          <TextField label="Título original" value={a.originalTitle} onChange={(v) => update((x) => ({ ...x, originalTitle: v }))} />
          <TextField label="Ano" inputMode="numeric" value={a.year} onChange={(v) => update((x) => ({ ...x, year: v }))} />
          <TextField label="Gênero" hint={Genres.appliesTo(sub) ? 'Separe por vírgula: cada gênero vira uma categoria' : undefined} value={a.genre} onChange={(v) => update((x) => ({ ...x, genre: v }))} />
          {genresUsed.length > 0 && <div className="wrap">{genresUsed.map((g) => <Chip key={g} onClick={() => update((x) => ({ ...x, genre: Genres.add(x.genre, g) }))}>+ {g}</Chip>)}</div>}
          <TextField label={MediaLabels.creator(sub)} value={a.creator} onChange={(v) => update((x) => ({ ...x, creator: v }))} />
          {MediaLabels.hasPlatform(sub) && <TextField label="Plataforma" hint="Onde joguei" value={a.platform} onChange={(v) => update((x) => ({ ...x, platform: v }))} />}
          <h3>Status</h3>
          <div className="wrap">{MEDIA_STATUS.map((s) => <Chip key={s.id} on={a.status === s.id} onClick={() => update((x) => ({ ...x, status: x.status === s.id ? null : s.id }))}>{s.label}</Chip>)}</div>
          <TextField label="Consumido em" placeholder="ex.: março de 2023" value={a.consumedAt} onChange={(v) => update((x) => ({ ...x, consumedAt: v }))} />
          <h3>Nota</h3>
          <RatingInput value={a.ratingTenths} onChange={(v) => update((x) => ({ ...x, ratingTenths: v }))} />
        </>
      )}
      {cat === 'PET' && (
        <>
          <SectionTitle>Informações</SectionTitle>
          <TextField label={PetFields.species.label} placeholder="cachorro, gata, calopsita…" value={a.extras[PetFields.species.key] ?? ''} onChange={(v) => setExtra(PetFields.species.key, v)} />
          <TextField label="Apelido(s)" value={a.nicknames} onChange={(v) => update((x) => ({ ...x, nicknames: v }))} />
          <TextField label={PetFields.age.label} placeholder="ex.: uns 3 anos" value={a.extras[PetFields.age.key] ?? ''} onChange={(v) => setExtra(PetFields.age.key, v)} />
        </>
      )}
      {cat === 'STORY' && (
        <>
          <SectionTitle>Informações</SectionTitle>
          <TextField label="Gênero" placeholder="fantasia, ficção científica…" value={a.genre} onChange={(v) => update((x) => ({ ...x, genre: v }))} />
          <TextField label={StoryFields.since.label} placeholder="ex.: desde 2019" hint="Desde quando a história é desenvolvida" value={a.extras[StoryFields.since.key] ?? ''} onChange={(v) => setExtra(StoryFields.since.key, v)} />
          <h3>{StoryFields.published.label}</h3>
          <div className="wrap">
            {StoryFields.publishedOptions.map((o) => {
              const on = a.extras[StoryFields.published.key] === o
              return <Chip key={o} on={on} onClick={() => setExtra(StoryFields.published.key, on ? '' : o)}>{o}</Chip>
            })}
          </div>
        </>
      )}

      {/* Textos */}
      {a.isOwner ? (
        <>
          <SectionTitle>Quem eu sou</SectionTitle>
          {mention('Quem eu sou', a.description, (v) => update((x) => ({ ...x, description: v })))}
          <SectionTitle>Autoavaliação</SectionTitle>
          {OwnerFields.selfAssessment.map((f) => <div key={f.key}>{extraMention(f)}</div>)}
          <SectionTitle>Favoritos</SectionTitle>
          {extraMention(OwnerFields.favoritePeople)}
          {OwnerFields.favoriteMedia.map((f) => <div key={f.key}>{extraMention(f, `${f.label} favoritos`, { showHint: false, minRows: 2 })}</div>)}
          <SectionTitle>Anotações e curiosidades</SectionTitle>
          {extraMention(OwnerFields.notes)}
          {mention('Curiosidades', a.trivia, (v) => update((x) => ({ ...x, trivia: v })), { hint: 'Uma curiosidade por linha' })}
        </>
      ) : cat === 'STORY' ? (
        <>
          <SectionTitle>A história</SectionTitle>
          {mention('Resumo da história', a.description, (v) => update((x) => ({ ...x, description: v })))}
          <CharactersEditor
            characters={a.characters} articles={all} excludeId={a.id}
            onChange={(chars) => update((x) => ({ ...x, characters: chars }))}
            onPhoto={(cid) => pickFiles({ character: cid }, false)}
            onRemovePhoto={(cid) => { const old = a.characters.find((c) => c.id === cid)?.imagePath; update((x) => ({ ...x, characters: x.characters.map((c) => (c.id === cid ? { ...c, imagePath: null } : c)) })); drop(old) }}
            onRemove={(cid) => { const old = a.characters.find((c) => c.id === cid)?.imagePath; update((x) => ({ ...x, characters: x.characters.filter((c) => c.id !== cid) })); drop(old) }}
          />
          {StoryFields.texts.map((f) => <div key={f.key}>{extraMention(f, f.label, { hint: f.key === 'temporadas' ? 'Se a história for uma saga' : undefined })}</div>)}
        </>
      ) : cat === 'PET' ? (
        <>
          <SectionTitle>Sobre o bichinho</SectionTitle>
          {mention('Apresentação', a.description, (v) => update((x) => ({ ...x, description: v })))}
          {PetFields.texts.map((f) => <div key={f.key}>{extraMention(f)}</div>)}
        </>
      ) : (
        <>
          <SectionTitle>Texto</SectionTitle>
          {(cat !== 'MIDIA' || MediaLabels.hasSynopsis(sub)) &&
            mention(({ PESSOA: 'Descrição', LUGAR: 'Descrição geral', MIDIA: 'Sinopse / descrição' } as Record<string, string>)[cat], a.description, (v) => update((x) => ({ ...x, description: v })))}
          {mention('Sentimentos', a.feelings, (v) => update((x) => ({ ...x, feelings: v })))}
          {mention('Curiosidades', a.trivia, (v) => update((x) => ({ ...x, trivia: v })), { hint: 'Uma curiosidade por linha' })}
        </>
      )}

      {cat === 'MIDIA' && sub && (
        <>
          <SectionTitle>Minha experiência</SectionTitle>
          {mention(MediaLabels.favorites(sub), a.favorites, (v) => update((x) => ({ ...x, favorites: v })))}
          {MediaLabels.hasMoment(sub) && mention(MediaLabels.moment(sub), a.favoriteMoment, (v) => update((x) => ({ ...x, favoriteMoment: v })))}
          <h3>Pessoas que me lembram</h3>
          <div className="wrap">
            {draft.linkedPeople.map((pid) => people.find((p) => p.id === pid)).filter(Boolean).map((p) => (
              <Chip key={p!.id} onClick={() => setDraft((d) => d && { ...d, linkedPeople: d.linkedPeople.filter((x) => x !== p!.id) })}>{p!.title} ✕</Chip>
            ))}
          </div>
          <div><Button onClick={() => setDialog('people')}><Icon name="add" size={18} /> Escolher pessoas</Button></div>
        </>
      )}

      {cat !== 'MIDIA' && cat !== 'STORY' && (
        <>
          {cat === 'PET' ? (
            <>
              <SectionTitle>{`Carrossel de fotos (${draft.gallery.length}/${PetFields.MAX_PHOTOS})`}</SectionTitle>
              <span className="small dim">Até {PetFields.MAX_PHOTOS} fotos. A primeira é a capa do bichinho.</span>
            </>
          ) : <SectionTitle>Galeria</SectionTitle>}
          {draft.gallery.map((p, i) => (
            <div key={p} className="row" style={{ alignItems: 'flex-start', gap: 10 }}>
              <div style={{ position: 'relative' }}>
                <WikiImage path={p} icon="person" style={{ width: 96, height: 96 }} />
                <button className="icon-btn" aria-label={`Remover foto ${i + 1}`} style={{ position: 'absolute', top: 0, right: 0, background: 'rgba(0,0,0,.6)' }}
                  onClick={() => { setDraft((d) => { if (!d) return d; const { [p]: _, ...rest } = d.captions; void _; return { ...d, gallery: d.gallery.filter((x) => x !== p), captions: rest } }); drop(p) }}>
                  <Icon name="close" size={16} />
                </button>
                {i > 0 && <button className="btn text small" onClick={() => setDraft((d) => { if (!d) return d; const g = [...d.gallery]; [g[i - 1], g[i]] = [g[i], g[i - 1]]; return { ...d, gallery: g } })}>◂ mover</button>}
              </div>
              <div className="grow">
                {mention(`Legenda da foto ${i + 1}`, draft.captions[p] ?? '', (v) => setDraft((d) => d && { ...d, captions: { ...d.captions, [p]: v } }), { showHint: i === 0, minRows: 2 })}
                <Button kind="text" onClick={() => (aiOn ? setDialog({ caption: p, index: i }) : setMessage('Para usar a IA, cadastre a chave da Anthropic em Configurações.'))}>✨ Legenda com IA</Button>
              </div>
            </div>
          ))}
          <div><Button disabled={cat === 'PET' && draft.gallery.length >= PetFields.MAX_PHOTOS} onClick={() => pickFiles('gallery', true)}><Icon name="add" size={18} /> Adicionar fotos</Button></div>
          {cat !== 'PET' && (
            <TextField label="Álbum no Google Fotos" hint="Cole o link de um álbum compartilhado" error={errors.googlePhotosUrl} inputMode="url" autoCapitalize="off"
              value={a.googlePhotosUrl ?? ''} onChange={(v) => update((x) => ({ ...x, googlePhotosUrl: v }))} />
          )}
        </>
      )}
      {busy && <div className="spinner" />}
      <div style={{ height: 48 }} />

      {dialog === 'cover' && sub && (
        <CoverSearchDialog sub={sub} initialQuery={a.title} onClose={() => setDialog(null)}
          onChosen={(c) => { if (c.imagePath) { unsaved.current.add(c.imagePath); drop(a.imagePath) } setDraft((d) => d && applyChoice(d, c)); setDialog(null); if (c.detailsFailed) setMessage('Não foi possível buscar os detalhes') }} />
      )}
      {dialog === 'ai' && <AiFillDialog draft={draft} onClose={() => setDialog(null)} onApply={(next) => { setDraft((d) => d && { ...d, article: next }); setDialog(null) }} />}
      {typeof dialog === 'object' && dialog !== null && 'caption' in dialog && (
        <CaptionDialog draft={draft} path={dialog.caption} index={dialog.index} onClose={() => setDialog(null)}
          onUse={(text) => { setDraft((d) => d && { ...d, captions: { ...d.captions, [dialog.caption]: text } }); setDialog(null) }} />
      )}
      {dialog === 'people' && (
        <PickerDialog title="Pessoas que me lembram" multi items={people} selected={draft.linkedPeople}
          onDone={(ids) => { setDraft((d) => d && { ...d, linkedPeople: ids }); setDialog(null) }} onClose={() => setDialog(null)} />
      )}
      {dialog === 'place' && (
        <PickerDialog title="Localizado em" items={places.filter((p) => p.id !== a.id && !(a.id && store.descendantPlaceIds(a.id).has(p.id)))}
          selected={a.parentId ? [a.parentId] : []}
          onDone={(ids) => { update((x) => ({ ...x, parentId: ids[0] ?? null })); setDialog(null) }} onClose={() => setDialog(null)} />
      )}
    </div>
  )
}

function GroupPicker({ selected, all, onToggle }: { selected: Subcategory[]; all: Subcategory[]; onToggle: (s: Subcategory) => void }) {
  const [open, setOpen] = useState(false)
  const remaining = all.filter((s) => !selected.includes(s))
  return (
    <div className="col" style={{ gap: 6 }}>
      <div className="wrap" style={{ alignItems: 'center' }}>
        {all.filter((s) => selected.includes(s)).map((s) => <Chip key={s} on onClick={() => onToggle(s)}>{subLabel(s)} ✕</Chip>)}
        {remaining.length > 0 && (
          <span style={{ position: 'relative' }}>
            <Chip onClick={() => setOpen(!open)}>{selected.length === 0 ? '+ Escolher grupo' : '+ Adicionar outro grupo'}</Chip>
            {open && (
              <Frame className="card" style={{ position: 'absolute', top: 42, left: 0, zIndex: 10, minWidth: 180, '--fill': 'var(--surface-highest)' } as CSSProperties}>
                {remaining.map((s) => <button key={s} className="suggestion" onClick={() => { setOpen(false); onToggle(s) }}>{subLabel(s)}</button>)}
              </Frame>
            )}
          </span>
        )}
      </div>
      {selected.length > 1 && <span className="small dim">A página aparece em {selected.map(subLabel).join(' e ')}.</span>}
    </div>
  )
}

function CharactersEditor({ characters, articles, excludeId, onChange, onPhoto, onRemovePhoto, onRemove }: {
  characters: StoryCharacter[]; articles: ReturnType<typeof store.summaries>; excludeId: number
  onChange: (c: StoryCharacter[]) => void; onPhoto: (id: string) => void; onRemovePhoto: (id: string) => void; onRemove: (id: string) => void
}) {
  const set = (id: string, patch: Partial<StoryCharacter>) => onChange(characters.map((c) => (c.id === id ? { ...c, ...patch } : c)))
  return (
    <>
      <SectionTitle>Personagens</SectionTitle>
      {characters.map((c, i) => (
        <div key={c.id} className="row" style={{ alignItems: 'flex-start', gap: 10 }}>
          <div className="col center" style={{ gap: 4 }}>
            <button className="icon-btn" style={{ padding: 0, borderRadius: 0 }} aria-label={`Foto do personagem ${i + 1}`} onClick={() => onPhoto(c.id)}>
              <WikiImage path={c.imagePath} icon="person" style={{ width: 88, height: 88 }} />
            </button>
            {c.imagePath ? <Button kind="text" onClick={() => onRemovePhoto(c.id)}>Tirar foto</Button> : <span className="label dim" style={{ color: 'var(--dim)' }}>Tocar: foto</span>}
          </div>
          <div className="grow col" style={{ gap: 6 }}>
            <TextField label={`Nome do personagem ${i + 1}`} autoCapitalize="words" value={c.name} onChange={(v) => set(c.id, { name: v })} />
            <MentionField label="Descrição" value={c.description} onChange={(v) => set(c.id, { description: v })} articles={articles} excludeId={excludeId} showHint={i === 0} minRows={2} />
            <div><Button kind="text" onClick={() => onRemove(c.id)}>Remover personagem</Button></div>
          </div>
        </div>
      ))}
      <div><Button onClick={() => onChange([...characters, { id: crypto.randomUUID(), name: '', description: '', imagePath: null }])}><Icon name="add" size={18} /> Adicionar personagem</Button></div>
    </>
  )
}

function PickerDialog({ title, items, selected, multi, onDone, onClose }: {
  title: string; items: ReturnType<typeof store.summaries>; selected: number[]; multi?: boolean; onDone: (ids: number[]) => void; onClose: () => void
}) {
  const [chosen, setChosen] = useState<number[]>(selected)
  const [q, setQ] = useState('')
  const shown = items.filter((i) => folded(i.title).includes(folded(q))).sort((a, b) => folded(a.title).localeCompare(folded(b.title)))
  return (
    <Sheet label={title} onClose={onClose}>
      <div className="col">
        <h2>{title}</h2>
        <TextField label="Filtrar" value={q} onChange={setQ} />
        {!multi && <Button kind="text" onClick={() => onDone([])}>Nenhum</Button>}
        <div className="col" style={{ gap: 0, maxHeight: '50vh', overflowY: 'auto' }}>
          {shown.map((i) => (
            <label key={i.id} className="row" style={{ padding: '8px 4px', cursor: 'pointer' }}>
              <input type={multi ? 'checkbox' : 'radio'} name="pick" checked={chosen.includes(i.id)} style={{ accentColor: 'var(--neon)', width: 20, height: 20 }}
                onChange={() => (multi ? setChosen((c) => (c.includes(i.id) ? c.filter((x) => x !== i.id) : [...c, i.id])) : onDone([i.id]))} />
              <WikiImage path={i.imagePath} icon={categoryIcon(i.category)} style={{ width: 36, height: 36 }} />
              <span>{i.title}</span>
            </label>
          ))}
          {shown.length === 0 && <span className="dim">Nenhuma página de {CATEGORY_LABEL[items[0]?.category ?? 'PESSOA']} ainda.</span>}
        </div>
        {multi && <Button kind="primary" onClick={() => onDone(chosen)}>Confirmar</Button>}
      </div>
    </Sheet>
  )
}
