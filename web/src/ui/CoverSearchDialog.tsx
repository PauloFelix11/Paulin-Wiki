import { useEffect, useRef, useState } from 'react'
import { aiCovers, AiError } from '../ai'
import { fetchDetails, searchCovers, type CoverResult, type MediaDetails } from '../covers'
import { InfoLinks } from '../domain'
import type { Subcategory } from '../model'
import { hasAnthropicKey, settings } from '../settings'
import { AiWorking, Button, Sheet } from './common'
import { TextField } from './fields'
import { importImageUrl } from './hooks'

export interface Chosen { result: CoverResult; imagePath: string | null; details: MediaDetails | null; detailsFailed: boolean }

type State = { kind: 'idle' } | { kind: 'loading' } | { kind: 'ai' } | { kind: 'results'; items: CoverResult[]; failed: string[] } | { kind: 'error'; message: string }

export function CoverSearchDialog({ sub, initialQuery, onClose, onChosen }: { sub: Subcategory; initialQuery: string; onClose: () => void; onChosen: (c: Chosen) => void }) {
  const [query, setQuery] = useState(initialQuery)
  const [state, setState] = useState<State>({ kind: 'idle' })
  const [useCover, setUseCover] = useState(true)
  const [downloading, setDownloading] = useState(false)
  const abort = useRef<AbortController | null>(null)

  const search = async (q = query) => {
    if (!q.trim()) return
    setState({ kind: 'loading' })
    const r = await searchCovers(sub, q)
    if (r.results.length === 0 && r.failed.length === r.sources.length && r.sources.length) {
      setState({ kind: 'error', message: navigator.onLine ? `As fontes não responderam agora: ${r.failed.join(', ')}. Tente de novo em alguns segundos.` : 'Sem conexão com a internet' })
    } else setState({ kind: 'results', items: r.results, failed: r.failed })
  }
  useEffect(() => { if (initialQuery.trim()) search(initialQuery) }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const withAi = async () => {
    abort.current = new AbortController()
    setState({ kind: 'ai' })
    try {
      const r = await aiCovers(sub, query.trim(), abort.current.signal)
      setState({ kind: 'results', items: r.covers.map((c) => ({ ...c, originalTitle: null, creator: null, source: 'IA' })), failed: [] })
    } catch (e) {
      if ((e as Error).name === 'AbortError') { setState({ kind: 'idle' }); return }
      setState({ kind: 'error', message: e instanceof AiError ? e.message : `Erro na busca com IA: ${(e as Error).message}` })
    }
  }

  const choose = async (r: CoverResult) => {
    setDownloading(true)
    let imagePath: string | null = null
    if (useCover) {
      try { imagePath = await importImageUrl(r.imageUrl) } catch {
        setDownloading(false)
        setState({ kind: 'error', message: 'Este site não deixa o navegador baixar a imagem. Use "Buscar no Google Imagens", salve a capa e escolha pelo botão do computador.' })
        return
      }
    }
    let details: MediaDetails | null = null
    let failed = false
    try { details = await fetchDetails(r) } catch { failed = true }
    setDownloading(false)
    onChosen({ result: r, imagePath, details, detailsFailed: failed })
  }

  return (
    <Sheet label="Buscar capa e dados" onClose={() => { abort.current?.abort(); onClose() }}>
      <div className="col">
        <h2>Buscar capa e dados</h2>
        <span className="small dim">Escolha o item certo: os campos públicos vazios (sinopse, ano, gênero…) são preenchidos.</span>
        <label className="row"><input type="checkbox" checked={useCover} onChange={(e) => setUseCover(e.target.checked)} style={{ accentColor: 'var(--neon)', width: 20, height: 20 }} /> Usar esta capa</label>
        <form onSubmit={(e) => { e.preventDefault(); search() }} className="col">
          <TextField label="Nome em português ou inglês (livros: também ISBN)" value={query} onChange={setQuery} />
          <Button type="submit">Buscar</Button>
        </form>
        {state.kind === 'idle' && <span className="dim">Digite o nome e toque em Buscar.</span>}
        {state.kind === 'loading' && <div className="spinner" />}
        {state.kind === 'ai' && <AiWorking message="A IA está procurando capas na web…" onCancel={() => abort.current?.abort()} />}
        {state.kind === 'error' && <span className="error">{state.message}</span>}
        {state.kind === 'results' && (
          <>
            {state.failed.length > 0 && <span className="small dim">Algumas fontes não responderam: {state.failed.join(', ')}</span>}
            {state.items.length === 0 ? <span className="dim">Nada encontrado. Tente o nome original ou em inglês.</span> : (
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
                {state.items.map((r) => (
                  <button key={r.imageUrl} className="suggestion" style={{ flexDirection: 'column', alignItems: 'stretch', padding: 0 }} onClick={() => choose(r)} disabled={downloading}>
                    <img src={r.imageUrl} alt={r.title} loading="lazy" style={{ width: '100%', aspectRatio: '2 / 3', objectFit: 'cover' }} />
                    <b className="small">{r.title}</b>
                    <span className="label dim" style={{ color: 'var(--dim)' }}>{[r.year, r.source].filter(Boolean).join(' · ')}</span>
                  </button>
                ))}
              </div>
            )}
            {state.items.some((r) => r.source === 'RAWG') && <a className="small" href="https://rawg.io" target="_blank" rel="noreferrer">Dados e imagens de jogos: RAWG (rawg.io)</a>}
          </>
        )}
        {downloading && <div className="spinner" />}
        {hasAnthropicKey() && state.kind !== 'ai' && <Button kind={state.kind === 'error' ? 'primary' : 'outline'} block onClick={withAi}>✨ Buscar com IA</Button>}
        {sub === 'JOGO' && !settings.rawgKey() && <span className="small neon">Dica: com a chave grátis da RAWG (Configurações), a busca de jogos fica mais completa.</span>}
        {(sub === 'FILME' || sub === 'SERIE') && !settings.tmdbKey() && <span className="small neon">Dica: a chave grátis do TMDB (Configurações) deixa a busca de filmes e séries mais confiável.</span>}
        <Button block onClick={() => window.open(InfoLinks.imageSearch(sub, query), '_blank')}>Buscar no Google Imagens</Button>
      </div>
    </Sheet>
  )
}
