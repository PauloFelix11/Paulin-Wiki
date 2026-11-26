import { useEffect, type CSSProperties } from 'react'
import { Birthdays, CATEGORIES, CATEGORY_LABEL, subsOf } from '../domain'
import type { Category, Subcategory } from '../model'
import { store } from '../store'
import { sync } from '../syncController'
import { ArticlePage } from './ArticlePage'
import { CategoryList } from './CategoryList'
import { Frame, Icon, categoryIcon } from './common'
import { Editor } from './Editor'
import { Home, notifyBirthdaysToday } from './Home'
import { go, useRoute } from './hooks'
import { SearchPage } from './SearchPage'
import { ConflictChoice, SettingsPage, useSyncStatus } from './SettingsPage'

const isCategory = (c: string | null): c is Category => !!c && (CATEGORIES as string[]).includes(c)

function SyncBanner() {
  const s = useSyncStatus()
  if (s.kind === 'precisa-entrar') {
    return (
      <Frame className="card" style={{ marginBottom: 12, '--fill': 'var(--surface-high)' } as CSSProperties}>
        <div className="row"><span className="grow">O login do Google venceu: toque para sincronizar com o Drive.</span><button className="btn primary" onClick={() => sync.connect()}>Sincronizar</button></div>
      </Frame>
    )
  }
  if (s.kind === 'conflito') return <Frame edge="neon" className="card" style={{ marginBottom: 12 }}><ConflictChoice /></Frame>
  return null
}

export function App() {
  const route = useRoute()
  useEffect(() => {
    const today = new Date()
    notifyBirthdaysToday(Birthdays.upcoming(store.summaries().filter((s) => s.category === 'PESSOA'), today), today)
  }, [])
  const fullScreen = route.name === 'edit' || route.name === 'search'
  const tab = route.name === 'home' ? 'HOME' : route.name === 'category' ? route.category : null

  let page
  switch (route.name) {
    case 'home': page = <Home />; break
    case 'category': page = isCategory(route.category)
      ? <CategoryList key={`${route.category}-${route.sub}-${route.genre}`} category={route.category} initialSub={subsOf(route.category).includes(route.sub as Subcategory) ? (route.sub as Subcategory) : null} initialGenre={route.genre} />
      : <Home />
      break
    case 'article': page = <ArticlePage key={route.id} id={route.id} />; break
    case 'edit': {
      const draftCategory = route.id ? store.article(route.id)?.category ?? 'PESSOA' : isCategory(route.category) ? route.category : 'PESSOA'
      page = <Editor key={`${route.id}-${route.category}-${route.sub}-${route.owner}`} id={route.id} category={draftCategory} initialSub={(route.sub as Subcategory) ?? null} owner={route.owner} />
      break
    }
    case 'search': page = <SearchPage />; break
    case 'settings': page = <SettingsPage />; break
  }

  return (
    <>
      {!fullScreen && (
        <header className="topbar scanlines">
          <div className="topbar-inner">
            <div className="logo" onClick={go.home} role="link" aria-label="PaulinWiki">PAULIN<b>WIKI</b></div>
            <button className="icon-btn" aria-label="Buscar" onClick={go.search}><Icon name="search" /></button>
            <button className="icon-btn" aria-label="Configurações" onClick={go.settings}><Icon name="settings" /></button>
          </div>
        </header>
      )}
      <main>
        {!fullScreen && <SyncBanner />}
        {page}
      </main>
      {!fullScreen && (
        <nav className="bottomnav" aria-label="Categorias">
          <div className="bottomnav-inner">
            <button className={`tab ${tab === 'HOME' ? 'on' : ''}`} onClick={go.home} aria-current={tab === 'HOME'}>
              <span className="pill"><Icon name="home" /></span>Início
            </button>
            {CATEGORIES.map((c) => (
              <button key={c} className={`tab ${tab === c ? 'on' : ''}`} onClick={() => go.category(c)} aria-current={tab === c}>
                <span className="pill"><Icon name={categoryIcon(c)} /></span>{CATEGORY_LABEL[c]}
              </button>
            ))}
          </div>
        </nav>
      )}
    </>
  )
}
