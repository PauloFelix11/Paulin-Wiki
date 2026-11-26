// Chaves e preferências deste navegador (localStorage). Não vão para o Drive nem para o GitHub.
export type AiModel = 'claude-haiku-5-5' | 'claude-opus-5-5'

export const AI_MODELS: { id: AiModel; label: string; inUsd: number; outUsd: number }[] = [
  { id: 'claude-haiku-5-5', label: 'Haiku 5.5 (rápido e barato, recomendado)', inUsd: 0.10, outUsd: 0.50 },
  { id: 'claude-opus-5-5', label: 'Opus 5.5 (o mais capaz, bem mais caro)', inUsd: 4, outUsd: 20 },
]

const K = {
  anthropic: 'paulinwiki.key.anthropic',
  tmdb: 'paulinwiki.key.tmdb',
  rawg: 'paulinwiki.key.rawg',
  model: 'paulinwiki.ai.model',
  googleClientId: 'paulinwiki.google.clientId',
}

function read(key: string): string | null {
  try { return localStorage.getItem(key)?.trim() || null } catch { return null }
}
function write(key: string, value: string | null) {
  try { if (value?.trim()) localStorage.setItem(key, value.trim()); else localStorage.removeItem(key) } catch { /* sem armazenamento */ }
}

export const settings = {
  anthropicKey: () => read(K.anthropic),
  setAnthropicKey: (v: string | null) => write(K.anthropic, v),
  tmdbKey: () => read(K.tmdb),
  setTmdbKey: (v: string | null) => write(K.tmdb, v),
  rawgKey: () => read(K.rawg),
  setRawgKey: (v: string | null) => write(K.rawg, v),
  model: (): AiModel => (read(K.model) as AiModel) ?? 'claude-haiku-5-5',
  setModel: (m: AiModel) => write(K.model, m),
  /** ID de cliente OAuth (Aplicativo da Web) do Google Cloud. Pode vir do config.json publicado. */
  googleClientId: () => read(K.googleClientId),
  setGoogleClientId: (v: string | null) => write(K.googleClientId, v),
}

export const hasAnthropicKey = () => !!settings.anthropicKey()

export function costUsd(model: AiModel, input: number, output: number, searches: number): number {
  const m = AI_MODELS.find((x) => x.id === model) ?? AI_MODELS[0]
  return (input * m.inUsd) / 1e6 + (output * m.outUsd) / 1e6 + searches * 0.01
}

export const formatUsd = (v: number) => `US$ ${v < 0.01 ? v.toFixed(4) : v.toFixed(2)}`.replace('.', ',')
