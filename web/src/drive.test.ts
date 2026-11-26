import { describe, expect, it } from 'vitest'
import { DriveRest, DriveAuthError } from './drive'

function fakeFetch(handler: (url: string, init: RequestInit) => { status?: number; body: unknown }) {
  const calls: { url: string; init: RequestInit }[] = []
  const f = (async (url: string, init: RequestInit = {}) => {
    calls.push({ url, init })
    const r = handler(url, init)
    return new Response(typeof r.body === 'string' ? r.body : JSON.stringify(r.body), { status: r.status ?? 200 })
  }) as unknown as typeof fetch
  return { f, calls }
}

describe('DriveRest', () => {
  it('cria as pastas se não existirem e manda o token', async () => {
    const { f, calls } = fakeFetch((url, init) => {
      if (url.includes('?q=')) return { body: { files: [] } }
      if (init.method === 'POST') return { body: { id: JSON.parse(String(init.body)).name === 'images' ? 'IMG' : 'ROOT' } }
      return { body: {} }
    })
    const d = new DriveRest(async () => 'TOKEN', f)
    expect(await d.ensureFolders()).toEqual({ folderId: 'ROOT', imagesId: 'IMG' })
    expect(decodeURIComponent(calls[0].url)).toContain("name='PaulinWiki' and mimeType='application/vnd.google-apps.folder'")
    expect((calls[0].init.headers as Record<string, string>).Authorization).toBe('Bearer TOKEN')
    expect(JSON.parse(String(calls[3].init.body))).toEqual({ name: 'images', mimeType: 'application/vnd.google-apps.folder', parents: ['ROOT'] })
  })

  it('atualiza o data.json existente com PATCH e devolve a nova versão', async () => {
    const { f, calls } = fakeFetch(() => ({ body: { id: 'D', version: '7' } }))
    const d = new DriveRest(async () => 'T', f)
    expect(await d.uploadData('ROOT', 'D', '{"a":1}')).toEqual({ id: 'D', version: '7' })
    expect(calls[0].url).toBe('https://www.googleapis.com/upload/drive/v3/files/D?uploadType=media&fields=id,version')
    expect(calls[0].init.method).toBe('PATCH')
  })

  it('token vencido vira erro de login', async () => {
    const { f } = fakeFetch(() => ({ status: 401, body: {} }))
    await expect(new DriveRest(async () => 'T', f).version('X')).rejects.toBeInstanceOf(DriveAuthError)
  })
})
