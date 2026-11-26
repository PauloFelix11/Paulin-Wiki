import { useEffect, useState, type CSSProperties, type ReactNode } from 'react'
import { Mentions, Rating, folded } from '../domain'
import type { Category } from '../model'
import { store } from '../store'
import { go, useImageUrl } from './hooks'

// ---------- Ícones (mesmos desenhos do app) ----------
const P: Record<string, string> = {
  person: 'M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z',
  place: 'M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z',
  play: 'M8 5v14l11-7z',
  paw: 'M4.5 9.5m-2.5 0a2.5 2.5 0 1 1 5 0a2.5 2.5 0 1 1-5 0M9 5.5m-2.5 0a2.5 2.5 0 1 1 5 0a2.5 2.5 0 1 1-5 0M15 5.5m-2.5 0a2.5 2.5 0 1 1 5 0a2.5 2.5 0 1 1-5 0M19.5 9.5m-2.5 0a2.5 2.5 0 1 1 5 0a2.5 2.5 0 1 1-5 0M17.34 14.86c-.87-1.02-1.6-1.89-2.48-2.91-.46-.54-1.05-1.08-1.75-1.32-.11-.04-.22-.07-.33-.09-.25-.04-.52-.04-.78-.04s-.53 0-.79.05c-.11.02-.22.05-.33.09-.7.24-1.28.78-1.75 1.32-.87 1.02-1.6 1.89-2.48 2.91-1.31 1.31-2.92 2.76-2.62 4.79.29 1.02 1.02 2.03 2.33 2.32.73.15 3.06-.44 5.54-.44h.18c2.48 0 4.81.58 5.54.44 1.31-.29 2.04-1.31 2.33-2.32.31-2.04-1.3-3.49-2.61-4.8z',
  book: 'M18 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 4h5v8l-2.5-1.5L6 12V4z',
  home: 'M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z',
  search: 'M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z',
  star: 'M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z',
  starOutline: 'M22 9.24l-7.19-.62L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21 12 17.27 18.18 21l-1.63-7.03L22 9.24zM12 15.4l-3.76 2.27 1-4.28-3.32-2.88 4.38-.38L12 6.1l1.71 4.04 4.38.38-3.32 2.88 1 4.28L12 15.4z',
  edit: 'M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z',
  more: 'M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z',
  close: 'M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  add: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
  back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  settings: 'M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58a.49.49 0 00.12-.61l-1.92-3.32a.488.488 0 00-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54a.484.484 0 00-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58a.49.49 0 00-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z',
  sync: 'M12 4V1L8 5l4 4V6c3.31 0 6 2.69 6 6 0 1.01-.25 1.97-.7 2.8l1.46 1.46A7.93 7.93 0 0020 12c0-4.42-3.58-8-8-8zm0 14c-3.31 0-6-2.69-6-6 0-1.01.25-1.97.7-2.8L5.24 7.74A7.93 7.93 0 004 12c0 4.42 3.58 8 8 8v3l4-4-4-4v3z',
}

export function Icon({ name, size = 24, style }: { name: keyof typeof P | string; size?: number; style?: CSSProperties }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" style={style}>
      <path d={P[name] ?? ''} />
    </svg>
  )
}

export const categoryIcon = (c: Category) => ({ PESSOA: 'person', LUGAR: 'place', MIDIA: 'play', PET: 'paw', STORY: 'book' })[c]

// ---------- Imagens ----------
export function WikiImage({ path, icon, alt = '', style, className, onClick }: {
  path: string | null | undefined; icon: string; alt?: string; style?: CSSProperties; className?: string; onClick?: () => void
}) {
  const url = useImageUrl(path)
  if (!url) {
    return (
      <div className={`placeholder ${className ?? ''}`} style={style} onClick={onClick} role={alt ? 'img' : undefined} aria-label={alt || undefined}>
        <Icon name={icon} size={Math.min(64, Number(style?.width ?? 48) / 2 || 32)} />
      </div>
    )
  }
  return <img src={url} alt={alt} className={`thumb ${className ?? ''}`} style={style} onClick={onClick} />
}

// ---------- Botões e chips ----------
export function Button({ kind = 'outline', children, onClick, disabled, block, type = 'button', title }: {
  kind?: 'primary' | 'outline' | 'text'; children: ReactNode; onClick?: () => void; disabled?: boolean; block?: boolean; type?: 'button' | 'submit'; title?: string
}) {
  return (
    <button type={type} title={title} className={`btn ${kind} ${kind === 'outline' ? 'cut' : ''} ${block ? 'block' : ''}`} onClick={onClick} disabled={disabled}>
      {children}
    </button>
  )
}

export function Chip({ on, children, onClick }: { on?: boolean; children: ReactNode; onClick?: () => void }) {
  return (
    <button type="button" className={`chip cut ${on ? 'on' : ''}`} aria-pressed={on} onClick={onClick}>
      {children}
    </button>
  )
}

export function Frame({ children, className = '', style, onClick, edge }: {
  children: ReactNode; className?: string; style?: CSSProperties; onClick?: () => void; edge?: 'neon' | 'dim'
}) {
  return (
    <div className={`cut ${edge === 'neon' ? 'neon-edge thick' : edge === 'dim' ? 'dim-edge' : ''} ${className}`} style={style} onClick={onClick}>
      {children}
    </div>
  )
}

// ---------- Texto com menções ----------
/** As menções @[Título] viram link (se o artigo existe) ou só o título. */
export function MentionText({ text, className = 'body-text', italic }: { text: string; className?: string; italic?: boolean }) {
  const byTitle = new Map(store.data.articles.map((a) => [folded(a.title), a.id]))
  return (
    <p className={className} style={italic ? { fontStyle: 'italic' } : undefined}>
      {Mentions.segments(text).map((s, i) => {
        if (s.kind === 'plain') return <span key={i}>{s.text}</span>
        const id = byTitle.get(folded(s.title))
        return id === undefined ? <span key={i}>{s.title}</span> : (
          <button key={i} className="mention" onClick={(e) => { e.stopPropagation(); go.article(id) }}>{s.title}</button>
        )
      })}
    </p>
  )
}

export function BulletList({ text }: { text: string }) {
  return (
    <div className="col" style={{ gap: 4 }}>
      {text.split('\n').map((l) => l.trim()).filter(Boolean).map((l, i) => <MentionText key={i} text={`▪  ${l}`} />)}
    </div>
  )
}

export function Section({ title, children, id }: { title: string; children: ReactNode; id?: string }) {
  return (
    <section id={id} style={{ scrollMarginTop: 70 }}>
      <h2 className="section-title">{title}</h2>
      {children}
    </section>
  )
}

export const SubHeading = ({ children }: { children: ReactNode }) => <div className="subheading">{children}</div>

// ---------- Infobox ----------
export interface InfoRow { label: string; value: string; onClick?: () => void }

export function Infobox({ title, image, icon, rows, band = 'Informações', aspect = 1, imageContent, extra }: {
  title: string; image: string | null; icon: string; rows: InfoRow[]; band?: string; aspect?: number; imageContent?: ReactNode; extra?: ReactNode
}) {
  const visible = rows.filter((r) => r.value.trim())
  return (
    <Frame className="infobox" style={{ '--fill': 'var(--surface)', '--c': '12px' } as CSSProperties}>
      <div className="infobox-head scanlines"><h2>{title}</h2></div>
      {imageContent ?? (
        <div className="infobox-image">
          <WikiImage path={image} icon={icon} alt={title} style={{ width: aspect < 1 ? '72%' : '100%', aspectRatio: String(aspect) }} />
        </div>
      )}
      {visible.length > 0 && <div className="infobox-band">{band}</div>}
      {visible.map((r) => (
        <div className="infobox-row" key={r.label}>
          <span className="k">{r.label}</span>
          {r.onClick ? <button className="mention" style={{ textAlign: 'left' }} onClick={r.onClick}>{r.value}</button> : <span style={{ whiteSpace: 'pre-wrap' }}>{r.value}</span>}
        </div>
      ))}
      {extra}
    </Frame>
  )
}

export function TableOfContents({ titles, onClick }: { titles: string[]; onClick: (i: number) => void }) {
  const [open, setOpen] = useState(true)
  return (
    <Frame className="card" style={{ '--fill': 'var(--surface-high)' } as CSSProperties}>
      <div className="row">
        <h3>Conteúdo</h3>
        <button className="mention small" style={{ textDecoration: 'none' }} onClick={() => setOpen(!open)}>[{open ? 'ocultar' : 'mostrar'}]</button>
      </div>
      {open && titles.map((t, i) => (
        <button key={t} className="mention" style={{ display: 'block', textDecoration: 'none', fontSize: 17, padding: '4px 0' }} onClick={() => onClick(i)}>{i + 1} {t}</button>
      ))}
    </Frame>
  )
}

// ---------- Nota ----------
export function EnergyBar({ fraction }: { fraction: number }) {
  const filled = Math.max(0, Math.min(1, fraction)) * 10
  return (
    <div className="energy" aria-hidden="true">
      {Array.from({ length: 10 }, (_, i) => <span key={i}><i style={{ width: `${Math.max(0, Math.min(1, filled - i)) * 100}%` }} /></span>)}
    </div>
  )
}

export function RatingBar({ tenths }: { tenths: number }) {
  return (
    <div className="col" style={{ gap: 6 }} aria-label={`${Rating.format(tenths)} / 10`}>
      <span className="label dim" style={{ color: 'var(--dim)' }}>SCORE</span>
      <div className="row" style={{ alignItems: 'flex-end', gap: 4 }}>
        <span className="score-num">{Rating.format(tenths)}</span>
        <span className="display dim" style={{ paddingBottom: 6 }}>/ 10</span>
      </div>
      <EnergyBar fraction={tenths / 100} />
    </div>
  )
}

export const RatingBadge = ({ tenths }: { tenths: number }) => <span className="badge">{Rating.format(tenths)}</span>

// ---------- Janelas ----------
export function Sheet({ children, onClose, label }: { children: ReactNode; onClose: () => void; label: string }) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', k)
    return () => window.removeEventListener('keydown', k)
  }, [onClose])
  return (
    <div className="backdrop" onClick={onClose}>
      <div className="sheet cut neon-edge" role="dialog" aria-label={label} onClick={(e) => e.stopPropagation()} style={{ '--fill': '#0C100E' } as CSSProperties}>
        {children}
      </div>
    </div>
  )
}

export function AiWorking({ message, onCancel }: { message: string; onCancel: () => void }) {
  return (
    <div className="col center" style={{ padding: '16px 0' }}>
      <div className="spinner" />
      <span>{message}</span>
      <div><Button onClick={onCancel}>Cancelar</Button></div>
      <span className="small dim">Se a IA já começou, a Anthropic pode cobrar esta chamada mesmo cancelada.</span>
    </div>
  )
}

// ---------- Fotos ----------
export function ImageViewer({ paths, captions = [], start, onClose }: { paths: string[]; captions?: string[]; start: number; onClose: () => void }) {
  const [i, setI] = useState(start)
  const url = useImageUrl(paths[i])
  useEffect(() => {
    const k = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose()
      if (e.key === 'ArrowRight') setI((x) => Math.min(paths.length - 1, x + 1))
      if (e.key === 'ArrowLeft') setI((x) => Math.max(0, x - 1))
    }
    window.addEventListener('keydown', k)
    return () => window.removeEventListener('keydown', k)
  }, [paths.length, onClose])
  return (
    <div className="viewer" role="dialog" aria-label="Foto em tela cheia">
      <div className="row" style={{ justifyContent: 'flex-end', padding: 8 }}>
        <button className="icon-btn" aria-label="Fechar" onClick={onClose}><Icon name="close" /></button>
      </div>
      <div style={{ flex: 1, display: 'flex', position: 'relative', minHeight: 0 }}>
        {url && <img src={url} alt={Mentions.plain(captions[i] ?? '') || `Foto ${i + 1}`} />}
        {i > 0 && <button className="carousel nav" style={{ position: 'absolute', left: 8 }} aria-label="Anterior" onClick={() => setI(i - 1)}>‹</button>}
        {i < paths.length - 1 && <button className="carousel nav" style={{ position: 'absolute', right: 8 }} aria-label="Próxima" onClick={() => setI(i + 1)}>›</button>}
      </div>
      <div className="center" style={{ padding: 16, background: 'rgba(0,0,0,.6)' }}>
        {captions[i]?.trim() && <MentionText text={captions[i]} className="body-text" />}
        <div className="display">{i + 1} / {paths.length}</div>
      </div>
    </div>
  )
}

export function PhotoGrid({ paths, captions, onOpen }: { paths: string[]; captions: string[]; onOpen: (i: number) => void }) {
  return (
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 6 }}>
      {paths.map((p, i) => (
        <div key={p} style={{ cursor: 'pointer' }} onClick={() => onOpen(i)}>
          <WikiImage path={p} icon="person" alt={Mentions.plain(captions[i] ?? '') || `Foto ${i + 1}`} style={{ width: '100%', aspectRatio: '1', clipPath: 'polygon(4px 0,calc(100% - 4px) 0,100% 4px,100% calc(100% - 4px),calc(100% - 4px) 100%,4px 100%,0 calc(100% - 4px),0 4px)' }} />
          {captions[i]?.trim() && <MentionText text={captions[i]} className="small dim" />}
        </div>
      ))}
    </div>
  )
}

/** Carrossel dos pets: desliza, pontinhos embaixo, legenda da foto; tocar amplia. */
export function PhotoCarousel({ paths, captions, icon, onOpen }: { paths: string[]; captions: string[]; icon: string; onOpen: (i: number) => void }) {
  const [i, setI] = useState(0)
  const [touchX, setTouchX] = useState<number | null>(null)
  if (paths.length === 0) return <WikiImage path={null} icon={icon} style={{ width: '100%', aspectRatio: '1' }} />
  const cur = Math.min(i, paths.length - 1)
  return (
    <div>
      <div
        className="carousel" data-testid="photo-carousel"
        onTouchStart={(e) => setTouchX(e.touches[0].clientX)}
        onTouchEnd={(e) => {
          if (touchX === null) return
          const dx = e.changedTouches[0].clientX - touchX
          if (dx < -40) setI(Math.min(paths.length - 1, cur + 1))
          if (dx > 40) setI(Math.max(0, cur - 1))
          setTouchX(null)
        }}
      >
        <WikiImage path={paths[cur]} icon={icon} alt={Mentions.plain(captions[cur] ?? '') || `Foto ${cur + 1} de ${paths.length}`} style={{ width: '100%', height: '100%' }} onClick={() => onOpen(cur)} />
        {cur > 0 && <button className="nav" style={{ left: 6 }} aria-label="Foto anterior" onClick={() => setI(cur - 1)}>‹</button>}
        {cur < paths.length - 1 && <button className="nav" style={{ right: 6 }} aria-label="Próxima foto" onClick={() => setI(cur + 1)}>›</button>}
      </div>
      {captions[cur]?.trim() && <MentionText text={captions[cur]} className="small dim center" />}
      {paths.length > 1 && <div className="dots">{paths.map((p, k) => <i key={p} className={k === cur ? 'on' : ''} />)}</div>}
    </div>
  )
}

export function CategoryFooter({ chips }: { chips: { label: string; onClick: () => void }[] }) {
  return (
    <Frame className="card" style={{ '--fill': 'var(--surface-high)' } as CSSProperties}>
      <div className="wrap" style={{ alignItems: 'center' }}>
        <b className="small">Categorias:</b>
        {chips.map((c) => <Chip key={c.label} onClick={c.onClick}>{c.label}</Chip>)}
      </div>
    </Frame>
  )
}

export function Toast({ message, onDone }: { message: string | null; onDone: () => void }) {
  useEffect(() => {
    if (!message) return
    const t = setTimeout(onDone, 3500)
    return () => clearTimeout(t)
  }, [message, onDone])
  if (!message) return null
  return <div className="toast cut neon-edge" role="status" style={{ '--fill': 'var(--surface-highest)' } as CSSProperties}>{message}</div>
}
