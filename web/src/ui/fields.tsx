import { useRef, useState, type CSSProperties } from 'react'
import { Birthday, Mentions, breadcrumb, folded } from '../domain'
import type { ArticleSummary } from '../model'
import { WikiImage, categoryIcon } from './common'

let idSeq = 0
const useId = (prefix: string) => useRef(`${prefix}-${++idSeq}`).current

export function TextField({ label, value, onChange, placeholder, hint, error, type = 'text', multiline, minRows = 3, inputMode, autoCapitalize = 'sentences' }: {
  label: string; value: string; onChange: (v: string) => void; placeholder?: string; hint?: string; error?: string | null
  type?: string; multiline?: boolean; minRows?: number; inputMode?: 'text' | 'numeric' | 'url'; autoCapitalize?: string
}) {
  const id = useId('f')
  return (
    <label className={`field ${error ? 'invalid' : ''}`} htmlFor={id}>
      <span className="flabel">{label}</span>
      {multiline ? (
        <textarea id={id} value={value} rows={minRows} placeholder={placeholder} onChange={(e) => onChange(e.target.value)} autoCapitalize={autoCapitalize} />
      ) : (
        <input id={id} type={type} value={value} placeholder={placeholder} inputMode={inputMode} onChange={(e) => onChange(e.target.value)} autoCapitalize={autoCapitalize} />
      )}
      {(error || hint) && <span className={error ? 'error' : 'hint'}>{error ?? hint}</span>}
    </label>
  )
}

export const MENTION_HINT = 'Digite @ para citar outro artigo'

/** Artigos que combinam com o que foi digitado depois do @ (começa com antes de contém). */
export function mentionSuggestions(articles: ArticleSummary[], query: string, excludeId: number, max = 5): ArticleSummary[] {
  const q = folded(query)
  return articles
    .filter((a) => a.id !== excludeId && a.title.trim() && folded(a.title).includes(q))
    .sort((a, b) => Number(!folded(a.title).startsWith(q)) - Number(!folded(b.title).startsWith(q)) || folded(a.title).localeCompare(folded(b.title)))
    .slice(0, max)
}

/** Texto longo em que "@" abre sugestões de artigos para citar. */
export function MentionField({ label, value, onChange, articles, excludeId, hint, showHint = true, minRows = 3 }: {
  label: string; value: string; onChange: (v: string) => void; articles: ArticleSummary[]; excludeId: number
  hint?: string; showHint?: boolean; minRows?: number
}) {
  const id = useId('m')
  const ref = useRef<HTMLTextAreaElement>(null)
  const [cursor, setCursor] = useState<number | null>(null)
  const query = cursor !== null ? Mentions.activeQuery(value, cursor) : null
  const suggestions = query ? mentionSuggestions(articles, query.text, excludeId) : []
  const hints = [hint, showHint ? MENTION_HINT : null].filter(Boolean).join(' · ')

  const pick = (title: string) => {
    if (!query) return
    const r = Mentions.insert(value, query, title)
    onChange(r.text)
    setCursor(r.cursor)
    requestAnimationFrame(() => {
      ref.current?.focus()
      ref.current?.setSelectionRange(r.cursor, r.cursor)
    })
  }

  return (
    <div className="field">
      <label className="flabel" htmlFor={id}>{label}</label>
      <textarea
        id={id} ref={ref} value={value} rows={minRows} autoCapitalize="sentences"
        onChange={(e) => { onChange(e.target.value); setCursor(e.target.selectionStart) }}
        onSelect={(e) => setCursor((e.target as HTMLTextAreaElement).selectionStart)}
        onBlur={() => setTimeout(() => setCursor(null), 200)}
      />
      {hints && <span className="hint">{hints}</span>}
      {suggestions.length > 0 && (
        <div className="suggestions cut" style={{ '--fill': 'var(--surface-high)', '--c': '6px' } as CSSProperties} role="listbox" aria-label="Sugestões de artigos">
          {suggestions.map((a) => (
            <button key={a.id} type="button" role="option" aria-selected="false" className="suggestion" onMouseDown={(e) => e.preventDefault()} onClick={() => pick(a.title)}>
              <WikiImage path={a.imagePath} icon={categoryIcon(a.category)} style={{ width: 32, height: 32 }} />
              <span>
                <span className="neon">@{a.title}</span>
                <br />
                <span className="small dim">{breadcrumb(a)}</span>
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  )
}

/** Aniversário: a barra entra sozinha depois do dia e do mês. */
export function BirthdayField({ value, onChange, error }: { value: string; onChange: (v: string) => void; error?: string | null }) {
  return (
    <TextField
      label="Aniversário" value={value} placeholder="dd/mm/aaaa" inputMode="numeric" error={error}
      hint="O ano é opcional. Digite só os números: a barra entra sozinha"
      onChange={(v) => onChange(Birthday.typed(value, v))}
    />
  )
}
