import { useRef, useState } from 'react'
import { AiError, aiFill, type AiField } from '../ai'
import { aiNotesOnly } from '../domain'
import type { Article, ArticleDraft } from '../model'
import { formatUsd } from '../settings'
import { store } from '../store'
import { AiWorking, Button, Sheet } from './common'
import { TextField } from './fields'

interface Item { field: AiField; current: string; proposed: string; selected: boolean }
type State = { kind: 'input'; error?: string } | { kind: 'loading' } | { kind: 'preview'; items: Item[]; replace: boolean; cost: number; base: Article }

let savedNotes = ''

export function AiFillDialog({ draft, onClose, onApply }: { draft: ArticleDraft; onClose: () => void; onApply: (a: Article) => void }) {
  const [notes, setNotes] = useState(savedNotes)
  const [state, setState] = useState<State>({ kind: 'input' })
  const abort = useRef<AbortController | null>(null)
  const a = draft.article
  const cat = a.category

  const run = async () => {
    abort.current = new AbortController()
    setState({ kind: 'loading' })
    try {
      const titles = store.summaries().filter((s) => s.id !== a.id).map((s) => s.title).filter(Boolean).sort()
      const r = await aiFill(a, draft.subcategories[0], notes, titles, abort.current.signal)
      const items = r.fields.flatMap((f) => {
        const proposed = (r.values[f.key] ?? '').trim()
        const current = f.get(a)
        if (!proposed || proposed === current.trim() || f.set(a, proposed) === a) return []
        return [{ field: f, current, proposed, selected: !current.trim() }]
      })
      setState({ kind: 'preview', items, replace: false, cost: r.costUsd, base: a })
    } catch (e) {
      if ((e as Error).name === 'AbortError') { setState({ kind: 'input' }); return }
      setState({ kind: 'input', error: e instanceof AiError ? e.message : `Algo deu errado: ${(e as Error).message}` })
    }
  }

  const apply = (p: Extract<State, { kind: 'preview' }>) =>
    onApply(p.items.filter((i) => i.selected && i.field.get(a) === i.current).reduce((acc, i) => i.field.set(acc, i.proposed), a))

  return (
    <Sheet label="Preencher com IA" onClose={() => { if (state.kind !== 'loading') onClose() }}>
      <div className="col">
        <h2>✨ Preencher com IA</h2>
        {state.kind === 'input' && (
          <>
            <span className="dim">
              {cat === 'PESSOA' ? 'Escreva o que você lembra sobre a pessoa. A IA organiza nos campos e não inventa nada.'
                : cat === 'PET' ? 'Escreva o que você sabe do bichinho. A IA organiza nos campos e não inventa nada.'
                  : cat === 'STORY' ? 'Escreva sobre a sua história. A IA organiza nos campos e não inventa nada.'
                    : 'A IA completa os dados públicos (com busca na web). Os campos pessoais saem só das suas anotações.'}
            </span>
            <TextField label={aiNotesOnly(cat) ? 'Suas anotações' : 'Suas anotações (opcional)'} multiline minRows={6} value={notes} error={state.error}
              placeholder="Escreva ou dite o que você lembra…" onChange={(v) => { setNotes(v); savedNotes = v }} />
            <Button kind="primary" block onClick={run}>Preencher</Button>
          </>
        )}
        {state.kind === 'loading' && <AiWorking message="A IA está trabalhando… pode levar alguns segundos." onCancel={() => abort.current?.abort()} />}
        {state.kind === 'preview' && (
          <>
            {state.items.length === 0 ? <span style={{ fontSize: 17 }}>A IA não encontrou nada novo para preencher.</span> : (
              <>
                <span>Marque o que deve entrar no formulário:</span>
                <div className="col" style={{ gap: 0, maxHeight: '45vh', overflowY: 'auto' }}>
                  {state.items.map((it) => (
                    <label key={it.field.key} className="row" style={{ alignItems: 'flex-start', padding: '8px 0', borderBottom: '1px solid var(--green-mid)', cursor: 'pointer' }}>
                      <input type="checkbox" checked={it.selected} style={{ accentColor: 'var(--neon)', width: 20, height: 20, marginTop: 2 }}
                        onChange={() => setState({ ...state, items: state.items.map((x) => (x === it ? { ...x, selected: !x.selected } : x)) })} />
                      <div>
                        <b>{it.field.label}</b>
                        {it.current.trim() && <div className="small dim" style={{ textDecoration: 'line-through', whiteSpace: 'pre-wrap' }}>{it.current}</div>}
                        <div style={{ whiteSpace: 'pre-wrap' }}>{it.proposed}</div>
                      </div>
                    </label>
                  ))}
                </div>
                <label className="row">
                  <span className="grow">Também substituir campos já preenchidos</span>
                  <input type="checkbox" checked={state.replace} style={{ accentColor: 'var(--neon)', width: 20, height: 20 }}
                    onChange={(e) => setState({ ...state, replace: e.target.checked, items: state.items.map((x) => ({ ...x, selected: e.target.checked || !x.current.trim() })) })} />
                </label>
              </>
            )}
            <span className="small dim">Custo desta chamada: {formatUsd(state.cost)}</span>
            <div className="row">
              <Button onClick={() => setState({ kind: 'input' })}>Voltar</Button>
              <span className="grow" />
              <Button kind="primary" disabled={!state.items.some((i) => i.selected)} onClick={() => apply(state)}>Aplicar</Button>
            </div>
          </>
        )}
      </div>
    </Sheet>
  )
}
