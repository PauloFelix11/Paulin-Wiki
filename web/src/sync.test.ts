import { beforeEach, describe, expect, it } from 'vitest'
import { SyncEngine, type DriveApi, type SyncState, type SyncStateStore } from './sync'
import { WikiStore } from './store'
import { imageStore, resetForTests } from './idb'
import { newArticle, type ArticleDraft } from './model'

/** Drive falso: guarda arquivos em memória e aumenta a versão a cada envio. */
class FakeDrive implements DriveApi {
  data: { id: string; version: number; text: string } | null = null
  images = new Map<string, Blob>()
  calls: string[] = []
  async ensureFolders() { return { folderId: 'f', imagesId: 'i' } }
  async findData() { return this.data ? { id: this.data.id, version: String(this.data.version) } : null }
  async version() { return this.data ? String(this.data.version) : null }
  async downloadText() { this.calls.push('baixar dados'); return this.data!.text }
  async uploadData(_f: string, _id: string | null, json: string) {
    this.calls.push('enviar dados')
    this.data = { id: 'd', version: (this.data?.version ?? 0) + 1, text: json }
    return { id: 'd', version: String(this.data.version) }
  }
  async listImages() { return new Map([...this.images.keys()].map((n) => [n, `img:${n}`])) }
  async downloadBlob(id: string) { this.calls.push(`baixar ${id}`); return this.images.get(id.slice(4))! }
  async uploadImage(_i: string, name: string, blob: Blob) { this.calls.push(`enviar ${name}`); this.images.set(name, blob) }
  async deleteFile(id: string) { this.calls.push(`apagar ${id}`); this.images.delete(id.slice(4)) }
}

class MemState implements SyncStateStore {
  s: SyncState = { lastVersion: null, lastHash: null, lastSyncAt: null }
  load() { return this.s }
  save(s: SyncState) { this.s = s }
}

const draft = (title: string, patch: Partial<ArticleDraft> = {}): ArticleDraft => ({
  article: newArticle('PESSOA', { title }), subcategories: ['IFTM'], gallery: [], linkedPeople: [], captions: {}, ...patch,
})

describe('sincronização pelo Drive', () => {
  let drive: FakeDrive
  beforeEach(async () => { await resetForTests(); drive = new FakeDrive() })

  async function device() {
    const s = new WikiStore()
    await s.load()
    return { store: s, engine: new SyncEngine(drive, s, new MemState(), () => 42) }
  }

  it('Drive vazio: envia; nada mudou: em dia; mudou aqui: envia de novo', async () => {
    const a = await device()
    await imageStore.put('images/a.jpg', new Blob(['A']))
    await a.store.save(draft('Ana', { gallery: ['images/a.jpg'] }))
    expect(await a.engine.sync()).toBe('enviado')
    expect(drive.images.has('a.jpg')).toBe(true)
    expect(JSON.parse(drive.data!.text).articles[0].title).toBe('Ana')
    expect(await a.engine.sync()).toBe('em-dia')
    await a.store.save(draft('Bia'))
    expect(await a.engine.sync()).toBe('enviado')
    expect(drive.data!.version).toBe(2)
  })

  it('outro aparelho mudou: baixa dados e fotos que faltam', async () => {
    const phone = await device()
    await imageStore.put('images/p.jpg', new Blob(['P']))
    await phone.store.save(draft('Ana', { gallery: ['images/p.jpg'] }))
    await phone.engine.sync()

    await resetForTests() // "outro navegador": IndexedDB vazio
    const web = await device()
    expect(await web.engine.sync()).toBe('baixado')
    expect(web.store.data.articles.map((x) => x.title)).toEqual(['Ana'])
    expect(await imageStore.get('images/p.jpg')).toBeTruthy()
    expect(await web.engine.sync()).toBe('em-dia')
  })

  it('os dois mudaram: avisa conflito e respeita a escolha', async () => {
    const a = await device()
    await a.store.save(draft('Ana'))
    await a.engine.sync()
    // Outro aparelho envia uma versão nova.
    drive.data = { ...drive.data!, version: drive.data!.version + 1, text: drive.data!.text.replace('"Ana"', '"Ana do Drive"') }
    await a.store.save(draft('Bia'))
    expect(await a.engine.sync()).toBe('conflito')
    expect(await a.engine.sync('remote')).toBe('baixado')
    expect(a.store.data.articles.map((x) => x.title)).toEqual(['Ana do Drive'])
  })

  it('primeira vez com dados dos dois lados: pergunta; com aparelho vazio: baixa', async () => {
    const a = await device()
    await a.store.save(draft('Ana'))
    await a.engine.sync()
    await resetForTests()
    const b = await device()
    await b.store.save(draft('Outra'))
    expect(await b.engine.sync()).toBe('conflito')
    expect(await b.engine.sync('local')).toBe('enviado')
    expect(JSON.parse(drive.data!.text).articles.map((x: { title: string }) => x.title)).toEqual(['Outra'])
  })

  it('apaga do Drive as fotos que nenhum dado usa', async () => {
    const a = await device()
    await imageStore.put('images/x.jpg', new Blob(['X']))
    const id = await a.store.save(draft('Ana', { gallery: ['images/x.jpg'] }))
    await a.engine.sync()
    await a.store.save({ ...a.store.loadDraft(id)!, gallery: [] })
    await a.engine.sync()
    expect(drive.images.size).toBe(0)
  })
})
