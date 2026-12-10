// Sincronização com o Google Drive (o mesmo algoritmo do app Android).
// No Drive: pasta "PaulinWiki" com data.json (o JSON do backup) e a subpasta "images" (uma foto por arquivo).
import { validateData, IMAGE_ENTRY } from './backup'
import { imageStore } from './idb'
import type { BackupData } from './model'
import { referencedImages, type WikiStore } from './store'

export interface DriveFile { id: string; version: string }

/** O que a sincronização precisa do Drive (a versão real usa a API REST; os testes usam uma falsa). */
export interface DriveApi {
  ensureFolders(): Promise<{ folderId: string; imagesId: string }>
  findData(folderId: string): Promise<DriveFile | null>
  version(fileId: string): Promise<string | null>
  downloadText(fileId: string): Promise<string>
  uploadData(folderId: string, fileId: string | null, json: string): Promise<DriveFile>
  listImages(imagesId: string): Promise<Map<string, string>>
  downloadBlob(fileId: string): Promise<Blob>
  uploadImage(imagesId: string, name: string, blob: Blob): Promise<void>
  deleteFile(fileId: string): Promise<void>
}

export interface SyncState { lastVersion: string | null; lastHash: string | null; lastSyncAt: number | null }
export interface SyncStateStore { load(): SyncState; save(s: SyncState): void }

export type SyncResult = 'em-dia' | 'baixado' | 'enviado' | 'conflito'

/** Dados sem a data da exportação: o "conteúdo" que importa para saber se mudou. */
export async function contentHash(d: BackupData): Promise<string> {
  const { exportedAt: _ignored, ...rest } = d
  void _ignored
  const bytes = new TextEncoder().encode(JSON.stringify(rest))
  const digest = await crypto.subtle.digest('SHA-256', bytes)
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, '0')).join('')
}

export class SyncEngine {
  constructor(private drive: DriveApi, private store: WikiStore, private state: SyncStateStore, private now: () => number = Date.now) {}

  /**
   * Uma rodada. Em conflito (os dois lados mudaram), não faz nada e devolve 'conflito':
   * a tela pergunta e chama de novo com `prefer`.
   */
  async sync(prefer?: 'local' | 'remote'): Promise<SyncResult> {
    const { folderId, imagesId } = await this.drive.ensureFolders()
    const result = await this.round(prefer, folderId, imagesId)
    if (result === 'em-dia' || result === 'enviado') await this.fetchMissingImages(imagesId)
    return result
  }

  /** Fotos que os dados usam mas não estão neste navegador (ex.: depois de importar só o data.json) e que existem no Drive. */
  private async fetchMissingImages(imagesId: string) {
    const have = new Set(await imageStore.keys())
    const missing = [...referencedImages(this.store.data)].filter((p) => !have.has(p))
    if (missing.length === 0) return
    const remoteImages = await this.drive.listImages(imagesId)
    for (const path of missing) {
      const id = remoteImages.get(path.slice('images/'.length))
      if (id) await imageStore.put(path, await this.drive.downloadBlob(id))
    }
  }

  private async round(prefer: 'local' | 'remote' | undefined, folderId: string, imagesId: string): Promise<SyncResult> {
    const st = this.state.load()
    const remote = await this.drive.findData(folderId)
    const localHash = await contentHash(this.store.data)

    if (!remote) return this.push(folderId, imagesId, null, localHash)

    const remoteChanged = remote.version !== st.lastVersion
    const localChanged = localHash !== st.lastHash

    if (st.lastVersion === null) {
      // Primeira vez neste aparelho.
      if (prefer === 'local') return this.push(folderId, imagesId, remote.id, localHash)
      if (prefer === 'remote' || this.store.data.articles.length === 0) return this.pull(imagesId, remote)
      const remoteData = validateData(JSON.parse(await this.drive.downloadText(remote.id)))
      if (remoteData.articles.length === 0) return this.push(folderId, imagesId, remote.id, localHash)
      if ((await contentHash(remoteData)) === localHash) { this.mark(remote.version, localHash); return 'em-dia' }
      return 'conflito'
    }
    if (!remoteChanged && !localChanged) return 'em-dia'
    if (remoteChanged && !localChanged) return this.pull(imagesId, remote)
    if (!remoteChanged && localChanged) return this.push(folderId, imagesId, remote.id, localHash)
    if (prefer === 'local') return this.push(folderId, imagesId, remote.id, localHash)
    if (prefer === 'remote') return this.pull(imagesId, remote)
    return 'conflito'
  }

  private mark(version: string, hash: string) {
    this.state.save({ lastVersion: version, lastHash: hash, lastSyncAt: this.now() })
  }

  private async pull(imagesId: string, remote: DriveFile): Promise<SyncResult> {
    const data = validateData(JSON.parse(await this.drive.downloadText(remote.id)))
    const remoteImages = await this.drive.listImages(imagesId)
    const have = new Set(await imageStore.keys())
    for (const path of referencedImages(data)) {
      if (have.has(path)) continue
      const id = remoteImages.get(path.slice('images/'.length))
      if (id) await imageStore.put(path, await this.drive.downloadBlob(id))
    }
    await this.store.replaceAll(data)
    this.mark(remote.version, await contentHash(this.store.data))
    return 'baixado'
  }

  private async push(folderId: string, imagesId: string, fileId: string | null, localHash: string): Promise<SyncResult> {
    const data: BackupData = { ...this.store.data, exportedAt: this.now() }
    const used = referencedImages(data)
    const remoteImages = await this.drive.listImages(imagesId)
    for (const path of used) {
      const name = path.slice('images/'.length)
      if (remoteImages.has(name) || !IMAGE_ENTRY.test(path)) continue
      const blob = await imageStore.get(path)
      if (blob) await this.drive.uploadImage(imagesId, name, blob)
    }
    const saved = await this.drive.uploadData(folderId, fileId, JSON.stringify(data))
    // Fotos no Drive que nenhum dado usa mais.
    for (const [name, id] of remoteImages) if (!used.has(`images/${name}`)) await this.drive.deleteFile(id)
    this.mark(saved.version, localHash)
    return 'enviado'
  }
}

export const localSyncState: SyncStateStore = {
  load() {
    try { return { lastVersion: null, lastHash: null, lastSyncAt: null, ...JSON.parse(localStorage.getItem('paulinwiki.sync') ?? '{}') } }
    catch { return { lastVersion: null, lastHash: null, lastSyncAt: null } }
  },
  save(s) { try { localStorage.setItem('paulinwiki.sync', JSON.stringify(s)) } catch { /* sem armazenamento */ } },
}
