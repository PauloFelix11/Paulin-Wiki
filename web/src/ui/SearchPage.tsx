import { useState } from 'react'
import { CATEGORIES, CATEGORY_LABEL, breadcrumb } from '../domain'
import { store } from '../store'
import { Icon, WikiImage, categoryIcon } from './common'
import { go, useStoreVersion } from './hooks'

export function SearchPage() {
  useStoreVersion()
  const [q, setQ] = useState('')
  const results = store.search(q)
  return (
    <div className="col">
      <div className="row">
        <button className="icon-btn" aria-label="Voltar" onClick={go.back}><Icon name="back" /></button>
        <label className="field grow"><span className="sr-only">Buscar</span>
          <input autoFocus placeholder="Buscar na PaulinWiki" value={q} onChange={(e) => setQ(e.target.value)} />
        </label>
      </div>
      {q.trim() && results.length === 0 && <p className="dim center">Nada encontrado.</p>}
      {CATEGORIES.map((c) => {
        const list = results.filter((r) => r.category === c)
        if (!list.length) return null
        return (
          <div key={c} className="col" style={{ gap: 6 }}>
            <span className="label">{CATEGORY_LABEL[c]}</span>
            {list.map((a) => (
              <div key={a.id} className="row" style={{ cursor: 'pointer' }} onClick={() => go.article(a.id)}>
                <WikiImage path={a.imagePath} icon={categoryIcon(a.category)} style={{ width: 48, height: 48 }} />
                <div><div style={{ fontWeight: 700 }}>{a.title}</div><div className="small dim">{breadcrumb(a)}</div></div>
              </div>
            ))}
          </div>
        )
      })}
    </div>
  )
}
