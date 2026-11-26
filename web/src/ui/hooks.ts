import { useEffect, useState, useSyncExternalStore } from 'react'
import { store } from '../store'
import { imageStore } from '../idb'

/** Re-renderiza quando os dados mudam. */
export function useStoreVersion(): number {
  return useSyncExternalStore(store.subscribe, store.getVersion)
}

// ---------- Rotas (hash: funciona no GitHub Pages sem configuração) ----------
export type Route =
  | { name: 'home' }
  | { name: 'category'; category: string; sub: string | null; genre: string | null }
  | { name: 'article'; id: number }
  | { name: 'edit'; id: number; category: string | null; sub: string | null; owner: boolean }
  | { name: 'search' }
  | { name: 'settings' }

export function parseRoute(hash: string): Route {
  const [path, query = ''] = hash.replace(/^#/, '').split('?')
  const q = new URLSearchParams(query)
  const parts = path.split('/').filter(Boolean)
  switch (parts[0]) {
    case 'c': return { name: 'category', category: parts[1], sub: q.get('sub'), genre: q.get('genre') }
    case 'a': return { name: 'article', id: Number(parts[1]) }
    case 'edit': return { name: 'edit', id: Number(parts[1] ?? 0), category: q.get('category'), sub: q.get('sub'), owner: q.get('owner') === '1' }
    case 'search': return { name: 'search' }
    case 'settings': return { name: 'settings' }
    default: return { name: 'home' }
  }
}

export function useRoute(): Route {
  const [hash, setHash] = useState(window.location.hash)
  useEffect(() => {
    const on = () => { setHash(window.location.hash); window.scrollTo(0, 0) }
    window.addEventListener('hashchange', on)
    return () => window.removeEventListener('hashchange', on)
  }, [])
  return parseRoute(hash)
}

export const go = {
  home: () => { window.location.hash = '#/' },
  category: (c: string, sub?: string | null, genre?: string | null) => {
    const q = new URLSearchParams()
    if (sub) q.set('sub', sub)
    if (genre) q.set('genre', genre)
    window.location.hash = `#/c/${c}${q.toString() ? '?' + q : ''}`
  },
  article: (id: number) => { window.location.hash = `#/a/${id}` },
  edit: (id: number) => { window.location.hash = `#/edit/${id}` },
  create: (category: string, sub?: string | null, owner = false) => {
    const q = new URLSearchParams({ category })
    if (sub) q.set('sub', sub)
    if (owner) q.set('owner', '1')
    window.location.hash = `#/edit/0?${q}`
  },
  search: () => { window.location.hash = '#/search' },
  settings: () => { window.location.hash = '#/settings' },
  back: () => { if (window.history.length > 1) window.history.back(); else go.home() },
}

// ---------- Fotos ----------
const urlCache = new Map<string, string>()

/** URL de uma foto guardada (images/…) ou null enquanto carrega / se não existir. */
export function useImageUrl(path: string | null | undefined): string | null {
  const [url, setUrl] = useState<string | null>(path ? urlCache.get(path) ?? null : null)
  useEffect(() => {
    let alive = true
    if (!path) { setUrl(null); return }
    if (/^https?:/.test(path)) { setUrl(path); return }
    const cached = urlCache.get(path)
    if (cached) { setUrl(cached); return }
    imageStore.get(path).then((blob) => {
      if (!alive || !blob) return
      const u = URL.createObjectURL(blob)
      urlCache.set(path, u)
      setUrl(u)
    })
    return () => { alive = false }
  }, [path])
  return url
}

export const MAX_SIDE = 1600

/** Reduz para no máximo 1600 px, em pé (EXIF), JPEG 85 — igual ao app. Devolve "images/<id>.jpg". */
export async function importImage(source: Blob, maxSide = MAX_SIDE): Promise<string> {
  const bitmap = await createImageBitmap(source, { imageOrientation: 'from-image' } as ImageBitmapOptions)
  const ratio = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height))
  const w = Math.max(1, Math.round(bitmap.width * ratio))
  const h = Math.max(1, Math.round(bitmap.height * ratio))
  const canvas = document.createElement('canvas')
  canvas.width = w
  canvas.height = h
  canvas.getContext('2d')!.drawImage(bitmap, 0, 0, w, h)
  const blob = await new Promise<Blob>((resolve, reject) => canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('Formato de imagem não suportado'))), 'image/jpeg', 0.85))
  const path = `images/${crypto.randomUUID()}.jpg`
  await imageStore.put(path, blob)
  return path
}

/** Baixa uma imagem da internet (o site de origem precisa permitir: CORS). */
export async function importImageUrl(url: string): Promise<string> {
  const r = await fetch(url)
  if (!r.ok) throw new Error(`HTTP ${r.status}`)
  return importImage(await r.blob())
}

/** Base64 (sem prefixo) de uma foto reduzida, para mandar à IA. */
export async function imageBase64ForAi(path: string, maxSide = 1024): Promise<string> {
  const blob = await imageStore.get(path)
  if (!blob) throw new Error('Não foi possível abrir a foto')
  const bitmap = await createImageBitmap(blob)
  const ratio = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bitmap.width * ratio)
  canvas.height = Math.round(bitmap.height * ratio)
  canvas.getContext('2d')!.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  return canvas.toDataURL('image/jpeg', 0.8).split(',')[1]
}
