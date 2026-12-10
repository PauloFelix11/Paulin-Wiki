// Google Drive no navegador: login com Google Identity Services (escopo drive.file: o site só vê
// os arquivos que o próprio PaulinWiki criou) e a API REST v3.
import type { DriveApi, DriveFile } from './sync'

export const DRIVE_SCOPE = 'https://www.googleapis.com/auth/drive.file'
const API = 'https://www.googleapis.com/drive/v3/files'
const UPLOAD = 'https://www.googleapis.com/upload/drive/v3/files'
const FOLDER = 'application/vnd.google-apps.folder'
export const FOLDER_NAME = 'PaulinWiki'
export const IMAGES_FOLDER = 'images'
export const DATA_NAME = 'data.json'

export class DriveAuthError extends Error {}

/** Explica em português uma resposta de erro da API do Drive. */
export function driveErrorMessage(code: number, body: string): string {
  const reasons = new Set([...body.matchAll(/"(?:reason|status)"\s*:\s*"([A-Za-z_]+)"/g)].map((m) => m[1]))
  if (reasons.has('accessNotConfigured') || reasons.has('SERVICE_DISABLED'))
    return 'A Google Drive API não está ativada no projeto do Google Cloud (APIs e serviços → Biblioteca → Google Drive API → Ativar).'
  if (reasons.has('insufficientPermissions') || reasons.has('ACCESS_TOKEN_SCOPE_INSUFFICIENT') || (reasons.has('PERMISSION_DENIED') && code === 403))
    return 'O Google não deu acesso ao Drive. Toque em Desconectar, conecte de novo e marque a permissão do Google Drive.'
  if (reasons.has('storageQuotaExceeded')) return 'Seu Google Drive está cheio.'
  if (code === 429 || reasons.has('rateLimitExceeded') || reasons.has('userRateLimitExceeded'))
    return 'O Drive pediu uma pausa. Tente de novo daqui a pouco.'
  if (code >= 500) return `O Google Drive está com problemas agora (erro ${code}). Tente de novo mais tarde.`
  return `O Drive recusou o pedido (erro ${code}).`
}

/** Explica um erro do login do Google no navegador. */
export function googleLoginMessage(error: string | undefined): string {
  switch (error) {
    case 'popup_closed': case 'access_denied': return 'Login cancelado.'
    case 'popup_failed_to_open': return 'O navegador bloqueou a janela do Google. Permita pop-ups deste site e tente de novo.'
    case 'no_drive_scope': return 'O Google não deu acesso ao Drive: na janela do Google, deixe marcada a permissão do Google Drive.'
    case 'idpiframe_initialization_failed': case 'invalid_client': case 'unauthorized_client':
      return 'O Google recusou este site. Confira o ID de cliente e se https://paulofelix11.github.io está em "Origens JavaScript autorizadas".'
    default: return error ? `O Google recusou o login (${error}).` : 'Login cancelado.'
  }
}

type Fetch = typeof fetch

/** Chamadas REST ao Drive. `token()` devolve um token válido (ou lança DriveAuthError). */
export class DriveRest implements DriveApi {
  constructor(private token: () => Promise<string>, private f: Fetch = (...a) => fetch(...a)) {}

  private async req(url: string, init: RequestInit = {}): Promise<Response> {
    const t = await this.token()
    const r = await this.f(url, { ...init, headers: { ...(init.headers ?? {}), Authorization: `Bearer ${t}` } })
    if (r.status === 401) { googleAuth.forget(); throw new DriveAuthError('Entre de novo na conta Google') }
    if (!r.ok) throw new Error(driveErrorMessage(r.status, await r.text().catch(() => '')))
    return r
  }

  private async list(q: string, fields = 'files(id,name,version)'): Promise<{ id: string; name: string; version: string }[]> {
    const out: { id: string; name: string; version: string }[] = []
    let page: string | undefined
    do {
      const url = `${API}?q=${encodeURIComponent(q)}&spaces=drive&pageSize=1000&fields=nextPageToken,${fields}${page ? `&pageToken=${page}` : ''}`
      const j = await (await this.req(url)).json()
      out.push(...(j.files ?? []))
      page = j.nextPageToken
    } while (page)
    return out
  }

  private async folder(name: string, parent: string | null): Promise<string> {
    const q = `name='${name}' and mimeType='${FOLDER}' and trashed=false${parent ? ` and '${parent}' in parents` : ''}`
    const found = await this.list(q)
    if (found.length) return found[0].id
    const r = await this.req(`${API}?fields=id`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name, mimeType: FOLDER, ...(parent ? { parents: [parent] } : {}) }),
    })
    return (await r.json()).id
  }

  async ensureFolders() {
    const folderId = await this.folder(FOLDER_NAME, null)
    const imagesId = await this.folder(IMAGES_FOLDER, folderId)
    return { folderId, imagesId }
  }

  async findData(folderId: string): Promise<DriveFile | null> {
    const found = await this.list(`name='${DATA_NAME}' and '${folderId}' in parents and trashed=false`)
    return found.length ? { id: found[0].id, version: String(found[0].version) } : null
  }

  async version(fileId: string) {
    const j = await (await this.req(`${API}/${fileId}?fields=version,trashed`)).json()
    return j.trashed ? null : String(j.version)
  }

  async downloadText(fileId: string) { return (await this.req(`${API}/${fileId}?alt=media`)).text() }
  async downloadBlob(fileId: string) { return (await this.req(`${API}/${fileId}?alt=media`)).blob() }

  private async multipart(meta: object, body: Blob): Promise<Response> {
    const boundary = `pw${Math.random().toString(36).slice(2)}`
    const payload = new Blob([
      `--${boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify(meta)}\r\n`,
      `--${boundary}\r\nContent-Type: ${body.type || 'application/octet-stream'}\r\n\r\n`, body, `\r\n--${boundary}--`,
    ])
    return this.req(`${UPLOAD}?uploadType=multipart&fields=id,version`, { method: 'POST', headers: { 'Content-Type': `multipart/related; boundary=${boundary}` }, body: payload })
  }

  async uploadData(folderId: string, fileId: string | null, json: string): Promise<DriveFile> {
    const blob = new Blob([json], { type: 'application/json' })
    const r = fileId
      ? await this.req(`${UPLOAD}/${fileId}?uploadType=media&fields=id,version`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: blob })
      : await this.multipart({ name: DATA_NAME, parents: [folderId], mimeType: 'application/json' }, blob)
    const j = await r.json()
    return { id: j.id, version: String(j.version) }
  }

  async listImages(imagesId: string) {
    return new Map((await this.list(`'${imagesId}' in parents and trashed=false`, 'files(id,name,version)')).map((f) => [f.name, f.id]))
  }

  async uploadImage(imagesId: string, name: string, blob: Blob) {
    await this.multipart({ name, parents: [imagesId] }, blob.type ? blob : new Blob([blob], { type: 'image/jpeg' }))
  }

  async deleteFile(fileId: string) {
    await this.req(`${API}/${fileId}`, { method: 'DELETE' })
  }
}

// ---------- Login (Google Identity Services) ----------
interface TokenResponse { access_token?: string; expires_in?: number; error?: string; scope?: string }
interface TokenClient { requestAccessToken(o?: { prompt?: string }): void; callback: (r: TokenResponse) => void }
declare global {
  interface Window { google?: { accounts: { oauth2: { initTokenClient(c: { client_id: string; scope: string; callback: (r: TokenResponse) => void; error_callback?: (e: { type?: string; message?: string }) => void }): TokenClient; revoke(t: string, done?: () => void): void } } } }
}

const TOKEN_KEY = 'paulinwiki.google.token'

function loadGis(): Promise<void> {
  if (window.google?.accounts?.oauth2) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const s = document.createElement('script')
    s.src = 'https://accounts.google.com/gsi/client'
    s.async = true
    s.onload = () => resolve()
    s.onerror = () => reject(new Error('Não foi possível carregar o login do Google'))
    document.head.appendChild(s)
  })
}

export const googleAuth = {
  /** Token guardado (dura 1 hora), ou null. */
  cached(): string | null {
    try {
      const t = JSON.parse(localStorage.getItem(TOKEN_KEY) ?? 'null') as { token: string; until: number } | null
      return t && t.until > Date.now() + 60_000 ? t.token : null
    } catch { return null }
  },
  /** Abre o login do Google (precisa de um toque do usuário: o navegador bloqueia a janela sem isso). */
  async signIn(clientId: string): Promise<string> {
    await loadGis()
    return new Promise((resolve, reject) => {
      const client = window.google!.accounts.oauth2.initTokenClient({
        client_id: clientId, scope: DRIVE_SCOPE,
        error_callback: (e) => reject(new Error(googleLoginMessage(e.type))),
        callback: (r) => {
          if (!r.access_token) { reject(new Error(googleLoginMessage(r.error))); return }
          // Na tela do Google dá para desmarcar o acesso ao Drive.
          if (r.scope !== undefined && !r.scope.split(' ').includes(DRIVE_SCOPE)) { reject(new Error(googleLoginMessage('no_drive_scope'))); return }
          try { localStorage.setItem(TOKEN_KEY, JSON.stringify({ token: r.access_token, until: Date.now() + (r.expires_in ?? 3600) * 1000 })) } catch { /* nada */ }
          resolve(r.access_token)
        },
      })
      // Sem isto, fechar a janela do Google deixava o botão esperando para sempre.
      client.requestAccessToken({ prompt: '' })
    })
  },
  forget() {
    try { localStorage.removeItem(TOKEN_KEY) } catch { /* nada */ }
  },
  signOut() {
    const t = googleAuth.cached()
    try { localStorage.removeItem(TOKEN_KEY) } catch { /* nada */ }
    if (t && window.google?.accounts?.oauth2) window.google.accounts.oauth2.revoke(t)
  },
}
