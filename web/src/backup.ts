// Backup .zip no MESMO formato do app Android: data.json + images/<nome>. Um abre no outro.
import JSZip from 'jszip'
import { imageStore } from './idb'
import { BACKUP_VERSION, type BackupData } from './model'
import { normalizeData, referencedImages, store } from './store'

export const IMAGE_ENTRY = /^images\/[A-Za-z0-9][A-Za-z0-9._-]*$/
export const INVALID = 'Arquivo de backup inválido'

/** Recusa backups com referências quebradas ou caminhos de imagem fora de images/ (as mesmas regras do app). */
export function validateData(raw: unknown): BackupData {
  const d = raw as Partial<BackupData>
  if (!d || typeof d !== 'object' || !Array.isArray(d.articles)) throw new Error(INVALID)
  if (d.version !== BACKUP_VERSION) throw new Error(`Versão de backup não suportada (${d.version})`)
  const data = normalizeData(d)
  const ids = data.articles.map((a) => a.id)
  const idSet = new Set(ids)
  const ok = ids.length === idSet.size &&
    data.articles.every((a) => a.parentId === null || idSet.has(a.parentId)) &&
    data.subcategories.every((s) => idSet.has(s.articleId)) &&
    data.gallery.every((g) => idSet.has(g.articleId) && IMAGE_ENTRY.test(g.path)) &&
    data.links.every((l) => idSet.has(l.fromId) && idSet.has(l.toId)) &&
    data.articles.every((a) => (a.imagePath === null || IMAGE_ENTRY.test(a.imagePath)) && a.characters.every((c) => c.imagePath === null || IMAGE_ENTRY.test(c.imagePath))) &&
    data.groupIntros.every((g) => g.imagePath === null || IMAGE_ENTRY.test(g.imagePath))
  if (!ok) throw new Error(INVALID)
  return data
}

export async function exportZip(): Promise<Blob> {
  const data: BackupData = { ...store.data, exportedAt: Date.now() }
  const zip = new JSZip()
  zip.file('data.json', JSON.stringify(data))
  for (const p of referencedImages(data)) {
    const b = await imageStore.get(p)
    if (b && IMAGE_ENTRY.test(p)) zip.file(p, b)
  }
  return zip.generateAsync({ type: 'blob' })
}

/** Backup .zip começa com "PK"; o resto é tratado como o data.json sozinho (ex.: baixado da pasta PaulinWiki do Drive). */
function readAs(file: Blob, kind: 'buffer' | 'text'): Promise<ArrayBuffer | string> {
  return new Promise((resolve, reject) => {
    const r = new FileReader()
    r.onload = () => resolve(r.result as ArrayBuffer | string)
    r.onerror = () => reject(new Error(INVALID))
    if (kind === 'buffer') r.readAsArrayBuffer(file); else r.readAsText(file, 'utf-8')
  })
}

async function isZip(file: Blob): Promise<boolean> {
  const b = new Uint8Array((await readAs(file.slice(0, 2), 'buffer')) as ArrayBuffer)
  return b.length === 2 && b[0] === 0x50 && b[1] === 0x4b
}

async function readJsonFile(file: Blob): Promise<BackupData> {
  let text = (await readAs(file, 'text')) as string
  if (text.charCodeAt(0) === 0xfeff) text = text.slice(1)
  try { return validateData(JSON.parse(text)) } catch (e) { throw e instanceof SyntaxError ? new Error(INVALID) : e }
}

export interface ImportInfo { articles: number; images: number; exportedAt: number; onlyData: boolean; missingImages: number }

export async function inspectZip(file: Blob): Promise<ImportInfo> {
  if (!(await isZip(file))) {
    const d = await readJsonFile(file)
    const have = new Set(await imageStore.keys())
    const missingImages = [...referencedImages(d)].filter((p) => !have.has(p)).length
    return { articles: d.articles.length, images: 0, exportedAt: d.exportedAt, onlyData: true, missingImages }
  }
  const zip = await JSZip.loadAsync(file)
  const json = zip.file('data.json')
  if (!json) throw new Error(INVALID)
  const d = validateData(JSON.parse(await json.async('string')))
  return { articles: d.articles.length, images: Object.keys(zip.files).filter((n) => IMAGE_ENTRY.test(n)).length, exportedAt: d.exportedAt, onlyData: false, missingImages: 0 }
}

export async function importZip(file: Blob) {
  if (!(await isZip(file))) {
    // Só o data.json: as fotos que já estão aqui continuam; as que faltam voltam do Drive na próxima sincronização.
    await store.replaceAll(await readJsonFile(file))
    return
  }
  const zip = await JSZip.loadAsync(file)
  for (const name of Object.keys(zip.files)) {
    if (zip.files[name].dir) { if (name !== 'images/') throw new Error(INVALID); continue }
    if (name !== 'data.json' && !IMAGE_ENTRY.test(name)) throw new Error(INVALID)
  }
  const d = validateData(JSON.parse(await zip.file('data.json')!.async('string')))
  for (const name of Object.keys(zip.files).filter((n) => IMAGE_ENTRY.test(n))) {
    await imageStore.put(name, new Blob([await zip.files[name].async('arraybuffer')], { type: 'image/jpeg' }))
  }
  await store.replaceAll(d)
}

export const backupFileName = (d = new Date()) =>
  `paulinwiki-backup-${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}.zip`
