import { useRef, useState, useSyncExternalStore } from 'react'
import { backupFileName, exportZip, importZip, inspectZip } from '../backup'
import { AI_MODELS, settings, type AiModel } from '../settings'
import { sync } from '../syncController'
import { Button, Chip, Frame, Icon, Toast } from './common'
import { TextField } from './fields'

export function useSyncStatus() {
  return useSyncExternalStore(sync.subscribe, sync.status)
}

function KeyField({ label, isSet, onSave, help, helpUrl, about }: { label: string; isSet: boolean; onSave: (v: string | null) => void; help: string; helpUrl: string; about: string }) {
  const [v, setV] = useState('')
  return (
    <div className="col" style={{ gap: 8 }}>
      <span>{about}</span>
      <TextField label={label} type="password" autoCapitalize="off" value={v} onChange={setV} />
      <div className="wrap">
        <Button kind="primary" disabled={!v.trim()} onClick={() => { onSave(v); setV('') }}>Salvar chave</Button>
        {isSet && <Button kind="text" onClick={() => onSave(null)}>Remover chave</Button>}
        <Button kind="text" onClick={() => window.open(helpUrl, '_blank')}>{help}</Button>
      </div>
    </div>
  )
}

export function syncLabel(s: ReturnType<typeof sync.status>): string {
  switch (s.kind) {
    case 'desligado': return 'Desligada.'
    case 'precisa-entrar': return 'Conectada, mas o login do Google venceu: toque em “Entrar e sincronizar”.'
    case 'sincronizando': return 'Sincronizando…'
    case 'conflito': return 'Este navegador e o Drive mudaram ao mesmo tempo: escolha qual versão manter.'
    case 'erro': return `Erro: ${s.message}`
    case 'ok': return { 'em-dia': 'Tudo em dia ✓', baixado: 'Baixado do Drive ✓', enviado: 'Enviado para o Drive ✓', conflito: '' }[s.result] + ` (${new Date(s.at).toLocaleTimeString('pt-BR')})`
  }
}

export function ConflictChoice() {
  return (
    <div className="col" style={{ gap: 8 }}>
      <span>Este navegador e o Drive têm mudanças diferentes. Qual versão fica? A outra será substituída.</span>
      <div className="wrap">
        <Button kind="primary" onClick={() => sync.run('remote')}>Manter a do Drive</Button>
        <Button onClick={() => sync.run('local')}>Manter a deste navegador</Button>
      </div>
    </div>
  )
}

export function SettingsPage() {
  const [, force] = useState(0)
  const [toast, setToast] = useState<string | null>(null)
  const [pending, setPending] = useState<{ file: File; info: Awaited<ReturnType<typeof inspectZip>> } | null>(null)
  const [clientId, setClientId] = useState(settings.googleClientId() ?? '')
  const file = useRef<HTMLInputElement>(null)
  const status = useSyncStatus()
  const refresh = () => force((x) => x + 1)
  const say = (m: string) => { setToast(m); refresh() }

  return (
    <div className="col" style={{ gap: 18 }}>
      <h1 style={{ fontSize: 24 }}>Configurações</h1>

      <h2 className="section-title">Sincronizar com o Google Drive</h2>
      <span className="dim">
        O celular e o site guardam a wiki numa pasta “PaulinWiki” do seu Google Drive e se mantêm atualizados sozinhos:
        ao abrir, alguns segundos depois de cada mudança e ao sair. O site só enxerga os arquivos que o próprio PaulinWiki criou.
      </span>
      <Frame className="card" edge={status.kind === 'conflito' ? 'neon' : undefined}>
        <div className="col" style={{ gap: 8 }}>
          <div className="row"><Icon name="sync" style={{ color: 'var(--neon)' }} /><b>{syncLabel(status)}</b></div>
          {sync.lastSyncAt() && <span className="small dim">Última sincronização: {new Date(sync.lastSyncAt()!).toLocaleString('pt-BR')}</span>}
          {status.kind === 'conflito' && <ConflictChoice />}
          <div className="wrap">
            {!sync.enabled() || status.kind === 'precisa-entrar'
              ? <Button kind="primary" onClick={() => sync.connect()}>{sync.enabled() ? 'Entrar e sincronizar' : 'Conectar ao Google Drive'}</Button>
              : <Button kind="primary" onClick={() => sync.run()} disabled={status.kind === 'sincronizando'}>Sincronizar agora</Button>}
            {sync.enabled() && <Button kind="text" onClick={() => sync.disconnect()}>Desconectar</Button>}
          </div>
        </div>
      </Frame>
      <details>
        <summary className="dim" style={{ cursor: 'pointer' }}>ID de cliente do Google (configuração única)</summary>
        <div className="col" style={{ gap: 8, marginTop: 8 }}>
          <TextField label="ID de cliente OAuth (Aplicativo da Web)" autoCapitalize="off" value={clientId} onChange={setClientId} hint="Termina em .apps.googleusercontent.com" />
          <div><Button onClick={() => { settings.setGoogleClientId(clientId); say('ID de cliente salvo') }}>Salvar ID</Button></div>
        </div>
      </details>

      <h2 className="section-title">Busca de capas</h2>
      <KeyField label="Chave da API do TMDB" isSet={!!settings.tmdbKey()} onSave={(v) => { settings.setTmdbKey(v); say(v ? 'Chave salva' : 'Chave removida') }}
        about={settings.tmdbKey() ? 'Chave do TMDB configurada ✓ Filmes e séries usam o TMDB em português.' : 'Sem chave do TMDB: filmes usam a Wikipédia e séries usam TVmaze e Wikipédia.'}
        help="Como conseguir uma chave" helpUrl="https://www.themoviedb.org/settings/api" />
      <KeyField label="Chave da API da RAWG" isSet={!!settings.rawgKey()} onSave={(v) => { settings.setRawgKey(v); say(v ? 'Chave da RAWG salva' : 'Chave da RAWG removida') }}
        about={settings.rawgKey() ? 'Chave da RAWG configurada ✓ Jogos usam a RAWG e a Wikipédia.' : 'Sem chave da RAWG: no site, jogos usam só a Wikipédia (a Steam não permite acesso pelo navegador).'}
        help="Como conseguir a chave da RAWG" helpUrl="https://rawg.io/apidocs" />

      <h2 className="section-title">Assistente de IA (Claude)</h2>
      <KeyField label="Chave da API da Anthropic" isSet={!!settings.anthropicKey()} onSave={(v) => { settings.setAnthropicKey(v); say(v ? 'Chave da Anthropic salva' : 'Chave da Anthropic removida') }}
        about={settings.anthropicKey() ? 'Chave da Anthropic configurada ✓ Os botões “✨” estão disponíveis na edição.' : 'Com uma chave da API da Anthropic, os botões “✨” ajudam a preencher as páginas.'}
        help="Abrir o Console da Anthropic" helpUrl="https://console.anthropic.com/settings/keys" />
      <span className="small dim">As chaves ficam só neste navegador (não vão para o Drive). A IA recebe o texto da página e as suas anotações.</span>
      <div className="col" style={{ gap: 6 }}>
        <b>Modelo</b>
        <div className="wrap">{AI_MODELS.map((m) => <Chip key={m.id} on={settings.model() === m.id} onClick={() => { settings.setModel(m.id as AiModel); refresh() }}>{m.label}</Chip>)}</div>
      </div>

      <h2 className="section-title">Backup</h2>
      <span className="dim">O mesmo arquivo .zip do app do celular: um abre no outro. A importação também aceita o data.json da pasta PaulinWiki do Drive.</span>
      <div className="wrap">
        <Button onClick={async () => {
          const blob = await exportZip()
          const a = document.createElement('a')
          a.href = URL.createObjectURL(blob)
          a.download = backupFileName()
          a.click()
          say('Backup salvo')
        }}>Exportar backup</Button>
        <Button onClick={() => file.current?.click()}>Importar backup</Button>
        <input ref={file} type="file" accept=".zip,.json,application/zip,application/json" hidden onChange={async (e) => {
          const f = e.target.files?.[0]
          if (!f) return
          try { setPending({ file: f, info: await inspectZip(f) }) } catch (err) { say((err as Error).message) }
          e.target.value = ''
        }} />
      </div>
      {pending && (
        <Frame edge="neon" className="card">
          <div className="col" style={{ gap: 8 }}>
            <b>Substituir tudo pelo backup?</b>
            <span>
              {pending.info.onlyData
                ? <>{pending.info.articles} páginas, de {new Date(pending.info.exportedAt).toLocaleString('pt-BR')}. O arquivo .json traz só os textos, sem fotos.{' '}
                  {pending.info.missingImages === 0 ? 'Todas as fotos que ele usa já estão neste navegador.' : `${pending.info.missingImages} fotos não estão aqui: elas voltam do Google Drive na próxima sincronização (se ela estiver ligada).`}</>
                : <>{pending.info.articles} páginas e {pending.info.images} fotos, de {new Date(pending.info.exportedAt).toLocaleString('pt-BR')}.</>}
              {' '}O que está neste navegador será substituído.
            </span>
            <div className="wrap">
              <Button kind="primary" onClick={async () => { const f = pending.file; setPending(null); try { await importZip(f); say('Backup importado') } catch (err) { say((err as Error).message) } }}>Importar</Button>
              <Button kind="text" onClick={() => setPending(null)}>Cancelar</Button>
            </div>
          </div>
        </Frame>
      )}
      <span className="small dim">PaulinWiki Web · fontes Orbitron e Exo 2 (SIL Open Font License)</span>
      <Toast message={toast} onDone={() => setToast(null)} />
    </div>
  )
}
