import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './styles.css'
import { store } from './store'
import { startAutoSync, sync } from './syncController'
import { App } from './ui/App'

async function boot() {
  await store.load()
  await sync.loadConfig()
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <App />
    </StrictMode>,
  )
  startAutoSync()
}

boot()
