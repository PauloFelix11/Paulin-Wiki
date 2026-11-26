// Quando sincronizar (ao abrir, uns segundos depois de cada mudança, ao esconder a aba) e o estado para a tela.
import { DriveAuthError, DriveRest, googleAuth } from './drive'
import { settings } from './settings'
import { store } from './store'
import { SyncEngine, localSyncState, type SyncResult } from './sync'

export type SyncStatus =
  | { kind: 'desligado' }
  | { kind: 'precisa-entrar' }
  | { kind: 'sincronizando' }
  | { kind: 'ok'; result: SyncResult; at: number }
  | { kind: 'conflito' }
  | { kind: 'erro'; message: string }

const ENABLED = 'paulinwiki.sync.enabled'
let status: SyncStatus = { kind: 'desligado' }
const listeners = new Set<() => void>()
let timer: ReturnType<typeof setTimeout> | null = null
let running: Promise<void> | null = null

function set(s: SyncStatus) { status = s; listeners.forEach((l) => l()) }

export const sync = {
  subscribe(l: () => void) { listeners.add(l); return () => listeners.delete(l) },
  status: () => status,
  enabled: () => { try { return localStorage.getItem(ENABLED) === '1' } catch { return false } },
  clientId: () => settings.googleClientId(),

  /** Lê o ID de cliente do config.json publicado junto com o site (se houver). */
  async loadConfig() {
    if (settings.googleClientId()) return
    try {
      const r = await fetch('./config.json', { cache: 'no-store' })
      if (r.ok) { const j = await r.json(); if (j.googleClientId) settings.setGoogleClientId(j.googleClientId) }
    } catch { /* sem config: o usuário cola o ID em Configurações */ }
  },

  /** Toque em "Conectar ao Google Drive" (o navegador exige um toque para abrir o login). */
  async connect() {
    const id = sync.clientId()
    if (!id) { set({ kind: 'erro', message: 'Falta o ID de cliente do Google (Configurações).' }); return }
    try {
      await googleAuth.signIn(id)
      try { localStorage.setItem(ENABLED, '1') } catch { /* nada */ }
      await sync.run()
    } catch (e) {
      set({ kind: 'erro', message: (e as Error).message })
    }
  },

  disconnect() {
    googleAuth.signOut()
    try { localStorage.removeItem(ENABLED) } catch { /* nada */ }
    set({ kind: 'desligado' })
  },

  async run(prefer?: 'local' | 'remote') {
    if (!sync.enabled()) { set({ kind: 'desligado' }); return }
    if (running) return running
    const token = googleAuth.cached()
    if (!token) { set({ kind: 'precisa-entrar' }); return }
    running = (async () => {
      set({ kind: 'sincronizando' })
      try {
        const engine = new SyncEngine(new DriveRest(async () => googleAuth.cached() ?? Promise.reject(new DriveAuthError('Entre de novo na conta Google'))), store, localSyncState)
        const r = await engine.sync(prefer)
        set(r === 'conflito' ? { kind: 'conflito' } : { kind: 'ok', result: r, at: Date.now() })
      } catch (e) {
        set(e instanceof DriveAuthError ? { kind: 'precisa-entrar' } : { kind: 'erro', message: (e as Error).message })
      } finally {
        running = null
      }
    })()
    return running
  },

  /** Depois de uma mudança: espera uns segundos (várias mudanças viram um envio só). */
  soon(ms = 5000) {
    if (!sync.enabled()) return
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => { timer = null; sync.run() }, ms)
  },

  lastSyncAt: () => localSyncState.load().lastSyncAt,
}

export function startAutoSync() {
  store.onLocalChange = () => sync.soon()
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'hidden' && timer) { clearTimeout(timer); timer = null; sync.run() } })
  window.addEventListener('online', () => sync.soon(1000))
  sync.run()
}
