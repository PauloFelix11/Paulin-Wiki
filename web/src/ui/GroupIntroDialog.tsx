import { useEffect, useRef, useState } from 'react'
import { AiError, aiDescribeGroup, aiPlacePhotos, type AiCover } from '../ai'
import { InfoLinks, subLabel } from '../domain'
import type { Subcategory } from '../model'
import { formatUsd, hasAnthropicKey } from '../settings'
import { referencedImages, store } from '../store'
import { imageStore } from '../idb'
import { AiWorking, Button, Sheet, WikiImage } from './common'
import { MentionField, TextField } from './fields'
import { importImage, importImageUrl } from './hooks'

export function GroupIntroDialog({ sub, onClose }: { sub: Subcategory; onClose: () => void }) {
  const saved = store.groupIntro(sub)
  const [imagePath, setImagePath] = useState<string | null>(saved?.imagePath ?? null)
  const [description, setDescription] = useState(saved?.description ?? '')
  const [instruction, setInstruction] = useState('')
  const [photos, setPhotos] = useState<AiCover[] | null>(null)
  const [busy, setBusy] = useState<null | 'photos' | 'describe' | 'save'>(null)
  const [error, setError] = useState<string | null>(null)
  const [cost, setCost] = useState<number | null>(null)
  const abort = useRef<AbortController | null>(null)
  const unsaved = useRef(new Set<string>())
  const file = useRef<HTMLInputElement>(null)
  const label = subLabel(sub)
  const ai = hasAnthropicKey()

  const discard = () => { const used = referencedImages(store.data); unsaved.current.forEach((p) => !used.has(p) && imageStore.delete(p)); unsaved.current.clear() }
  useEffect(() => discard, []) // eslint-disable-line react-hooks/exhaustive-deps

  const useImage = (p: string) => {
    if (imagePath && unsaved.current.has(imagePath)) { unsaved.current.delete(imagePath); imageStore.delete(imagePath) }
    unsaved.current.add(p)
    setImagePath(p)
  }

  const call = async <T,>(kind: 'photos' | 'describe', f: (s: AbortSignal) => Promise<T>, done: (r: T) => void) => {
    abort.current = new AbortController()
    setBusy(kind); setError(null)
    try { done(await f(abort.current.signal)) } catch (e) {
      if ((e as Error).name !== 'AbortError') setError(e instanceof AiError ? e.message : `Algo deu errado: ${(e as Error).message}`)
    } finally { setBusy(null) }
  }

  return (
    <Sheet label={`Apresentação: ${label}`} onClose={() => { abort.current?.abort(); discard(); onClose() }}>
      <div className="col">
        <input ref={file} type="file" accept="image/*" hidden onChange={async (e) => { const f = e.target.files?.[0]; if (f) useImage(await importImage(f)) }} />
        <h2>Apresentação: {label}</h2>
        <TextField label={`O que é o ${label}? (para a busca e a IA)`} placeholder="ex.: campus de Uberaba, loja de Uberlândia, minha banda de rock" value={instruction} onChange={setInstruction} />
        <h3>Foto do lugar</h3>
        <WikiImage path={imagePath} icon="place" style={{ width: '100%', aspectRatio: '16 / 9' }} />
        <div className="wrap">
          <Button onClick={() => file.current?.click()}>Do computador</Button>
          <Button onClick={() => window.open(InfoLinks.groupImageSearch(label, instruction), '_blank')}>Google Imagens</Button>
          {imagePath && <Button kind="text" onClick={() => setImagePath(null)}>Remover foto</Button>}
        </div>
        {ai && busy !== 'photos' && <Button block disabled={busy !== null} onClick={() => call('photos', (s) => aiPlacePhotos(label, instruction, s), (r) => { setPhotos(r.covers); setCost(r.costUsd); if (!r.covers.length) setError('A IA não encontrou fotos. Tente uma instrução mais específica.') })}>✨ Buscar foto com IA</Button>}
        {busy === 'photos' && <AiWorking message="A IA está procurando fotos na web…" onCancel={() => abort.current?.abort()} />}
        {photos && photos.length > 0 && (
          <>
            <span>Toque numa foto para usar:</span>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
              {photos.map((p) => (
                <img key={p.imageUrl} src={p.imageUrl} alt={p.title} style={{ width: '100%', aspectRatio: '16 / 9', objectFit: 'cover', cursor: 'pointer' }}
                  onClick={async () => { try { useImage(await importImageUrl(p.imageUrl)); setPhotos(null) } catch { setError('Este site não deixa o navegador baixar a foto. Salve-a pelo Google Imagens e use "Do computador".') } }} />
              ))}
            </div>
          </>
        )}
        <h3>Descrição breve</h3>
        <MentionField label={`Descrição do ${label}`} value={description} onChange={setDescription} articles={store.summaries()} excludeId={0} />
        {ai && busy !== 'describe' && <Button block disabled={busy !== null} onClick={() => call('describe', (s) => aiDescribeGroup(label, instruction, store.summaries().map((x) => x.title).sort(), s), (r) => { setDescription(r.text); setCost(r.costUsd) })}>✨ Gerar descrição com IA</Button>}
        {busy === 'describe' && <AiWorking message="A IA está escrevendo a descrição…" onCancel={() => abort.current?.abort()} />}
        {error && <span className="error">{error}</span>}
        {cost !== null && <span className="small dim">Custo da última chamada: {formatUsd(cost)}</span>}
        <Button kind="primary" block disabled={busy !== null} onClick={async () => {
          setBusy('save')
          await store.saveGroupIntro({ subcategory: sub, imagePath, description, updatedAt: 0 })
          unsaved.current.clear()
          onClose()
        }}>Salvar apresentação</Button>
      </div>
    </Sheet>
  )
}
