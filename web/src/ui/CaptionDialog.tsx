import { useRef, useState } from 'react'
import { AiError, aiCaption } from '../ai'
import type { ArticleDraft } from '../model'
import { formatUsd } from '../settings'
import { store } from '../store'
import { AiWorking, Button, Sheet, WikiImage } from './common'
import { MentionField, TextField } from './fields'
import { imageBase64ForAi } from './hooks'

type State = { kind: 'input'; error?: string } | { kind: 'loading' } | { kind: 'result'; text: string; cost: number }

export function CaptionDialog({ draft, path, index, onClose, onUse }: { draft: ArticleDraft; path: string; index: number; onClose: () => void; onUse: (t: string) => void }) {
  const [instruction, setInstruction] = useState('')
  const [usePhoto, setUsePhoto] = useState(true)
  const [state, setState] = useState<State>({ kind: 'input' })
  const abort = useRef<AbortController | null>(null)
  const all = store.summaries()

  const run = async () => {
    if (!usePhoto && !instruction.trim()) { setState({ kind: 'input', error: 'Escreva uma instrução ou deixe a IA ver a foto' }); return }
    abort.current = new AbortController()
    setState({ kind: 'loading' })
    try {
      const image = usePhoto ? await imageBase64ForAi(path) : null
      const titles = all.filter((s) => s.id !== draft.article.id).map((s) => s.title).filter(Boolean).sort()
      const others = draft.gallery.filter((p) => p !== path).map((p) => draft.captions[p] ?? '').filter(Boolean)
      const r = await aiCaption(draft.article, image, instruction, titles, others, abort.current.signal)
      setState({ kind: 'result', text: r.text, cost: r.costUsd })
    } catch (e) {
      if ((e as Error).name === 'AbortError') { setState({ kind: 'input' }); return }
      setState({ kind: 'input', error: e instanceof AiError ? e.message : `Algo deu errado: ${(e as Error).message}` })
    }
  }

  return (
    <Sheet label="Legenda com IA" onClose={() => { if (state.kind !== 'loading') onClose() }}>
      <div className="col">
        <h2>✨ Legenda com IA</h2>
        <div className="row"><WikiImage path={path} icon="person" style={{ width: 72, height: 72 }} /><h3>Foto {index + 1}</h3></div>
        {state.kind === 'input' && (
          <>
            <TextField label={usePhoto ? 'Instrução (opcional)' : 'Instrução'} multiline minRows={2} value={instruction} error={state.error}
              placeholder="ex.: foi na formatura do IFTM, com a Ana" onChange={setInstruction} />
            <label className="row"><input type="checkbox" checked={usePhoto} onChange={(e) => setUsePhoto(e.target.checked)} style={{ accentColor: 'var(--neon)', width: 20, height: 20 }} /> Deixar a IA ver a foto</label>
            <span className="small dim">{usePhoto ? 'A foto (reduzida) é enviada à Anthropic junto com o contexto da página.' : 'Só a instrução e o contexto da página são enviados; a foto fica no seu aparelho.'}</span>
            <Button kind="primary" block onClick={run}>Gerar legenda</Button>
          </>
        )}
        {state.kind === 'loading' && <AiWorking message="A IA está escrevendo a legenda…" onCancel={() => abort.current?.abort()} />}
        {state.kind === 'result' && (
          <>
            <MentionField label="Legenda proposta" value={state.text} onChange={(v) => setState({ ...state, text: v })} articles={all} excludeId={draft.article.id} showHint={false} minRows={2} />
            <span className="small dim">Custo desta chamada: {formatUsd(state.cost)}</span>
            <div className="row">
              <Button onClick={() => setState({ kind: 'input' })}>Voltar</Button>
              <span className="grow" />
              <Button kind="primary" disabled={!state.text.trim()} onClick={() => onUse(state.text)}>Usar legenda</Button>
            </div>
          </>
        )}
      </div>
    </Sheet>
  )
}
