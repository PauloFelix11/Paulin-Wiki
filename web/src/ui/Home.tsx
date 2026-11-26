import { useEffect, useState, type CSSProperties } from 'react'
import { ArticleOfTheDay, Birthdays, CATEGORIES, CATEGORY_LABEL, breadcrumb, isoDate, subLabel, subsOf, type BirthdayEntry } from '../domain'
import { store } from '../store'
import { Button, Chip, Frame, Icon, WikiImage, categoryIcon } from './common'
import { go, useStoreVersion } from './hooks'

const AOTD_KEY = 'paulinwiki.aotd'

function dailyPick() {
  try { return JSON.parse(localStorage.getItem(AOTD_KEY) ?? 'null') as { date: string; id: number } | null } catch { return null }
}

export function relativeTime(then: number, now: number): string {
  const day = (t: number) => { const d = new Date(t); return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86_400_000 }
  const days = Math.round(day(now) - day(then))
  if (days <= 0) return 'hoje'
  if (days === 1) return 'ontem'
  if (days < 30) return `há ${days} dias`
  const months = Math.floor(days / 30)
  if (days < 365) return months === 1 ? 'há 1 mês' : `há ${months} meses`
  const years = Math.floor(days / 365)
  return years === 1 ? 'há 1 ano' : `há ${years} anos`
}

export function Home({ today = new Date() }: { today?: Date }) {
  useStoreVersion()
  const [tab, setTab] = useState(0)
  const all = store.summaries()
  const birthdays = Birthdays.upcoming(all.filter((a) => a.category === 'PESSOA'), today)
  const todayCount = birthdays.filter((b) => b.upcoming.daysUntil === 0).length
  return (
    <>
      <div className="tabs" role="tablist">
        <button role="tab" aria-selected={tab === 0} className={tab === 0 ? 'on' : ''} onClick={() => setTab(0)}>Visão geral</button>
        <button role="tab" aria-selected={tab === 1} className={tab === 1 ? 'on' : ''} onClick={() => setTab(1)}>
          🎂 Aniversários{todayCount > 0 ? ` (${todayCount} hoje)` : ''}
        </button>
      </div>
      {tab === 0 ? <Overview today={today} birthdays={birthdays} /> : <BirthdaysTab entries={birthdays} />}
    </>
  )
}

function Overview({ today, birthdays }: { today: Date; birthdays: BirthdayEntry[] }) {
  const all = store.summaries()
  const saved = dailyPick()
  const aotd = ArticleOfTheDay.resolve(all, today, saved)
  useEffect(() => {
    if (aotd && (saved?.date !== isoDate(today) || saved?.id !== aotd.id)) {
      try { localStorage.setItem(AOTD_KEY, JSON.stringify({ date: isoDate(today), id: aotd.id })) } catch { /* sem armazenamento: sorteia de novo */ }
    }
  }, [aotd, saved, today])
  const owner = birthdays.find((b) => b.person.isOwner && b.upcoming.daysUntil === 0)
  const recent = [...all].sort((a, b) => b.updatedAt - a.updatedAt || b.id - a.id).slice(0, 5)
  const now = Date.now()

  return (
    <div className="col" style={{ gap: 20 }}>
      {owner && <OwnerBanner e={owner} />}
      <div>
        <h1 style={{ fontSize: 24 }}>Bem-vindo à PaulinWiki</h1>
        <div className="dim">a enciclopédia da vida de Paulin · {all.length === 1 ? '1 artigo' : `${all.length} artigos`}</div>
      </div>

      <Frame edge="neon" className="card" style={{ '--fill': 'var(--black)' } as CSSProperties}>
        <div className="col">
          <div className="row" style={{ gap: 6 }}><Icon name="star" size={16} style={{ color: 'var(--neon)' }} /><span className="label">ARTIGO DO DIA</span></div>
          {aotd === null ? (
            <>
              <span style={{ fontSize: 17 }}>A wiki ainda está vazia.</span>
              <div><Button kind="primary" onClick={() => go.create('PESSOA')}><Icon name="add" size={20} /> Crie sua primeira página</Button></div>
            </>
          ) : (
            <>
              <div className="row" style={{ alignItems: 'flex-start', gap: 12, cursor: 'pointer' }} onClick={() => go.article(aotd.id)}>
                <WikiImage path={aotd.imagePath} icon={categoryIcon(aotd.category)} style={{ width: 96, height: aotd.category === 'MIDIA' || aotd.category === 'STORY' ? 144 : 96, flexShrink: 0 }} />
                <div className="col grow" style={{ gap: 4 }}>
                  <h2>{aotd.title}</h2>
                  <span className="neon">{breadcrumb(aotd)}</span>
                  {aotd.excerpt && <i style={{ display: '-webkit-box', WebkitLineClamp: 4, WebkitBoxOrient: 'vertical', overflow: 'hidden' }}>“{aotd.excerpt}”</i>}
                </div>
              </div>
              <div style={{ textAlign: 'right' }}><Button kind="text" onClick={() => go.article(aotd.id)}>Ler artigo →</Button></div>
            </>
          )}
        </div>
      </Frame>

      <span className="label">NAVEGAR</span>
      {CATEGORIES.map((c) => {
        const count = all.filter((a) => a.category === c).length
        return (
          <Frame key={c} className="card" edge="dim" style={{ '--fill': 'var(--surface-high)', cursor: 'pointer' } as CSSProperties} onClick={() => go.category(c)}>
            <div className="row" style={{ marginBottom: subsOf(c).length ? 10 : 0 }}>
              <Icon name={categoryIcon(c)} style={{ color: 'var(--neon)' }} />
              <h2 className="grow">{CATEGORY_LABEL[c]}</h2>
              <span className="dim">{count === 1 ? '1 artigo' : `${count} artigos`}</span>
            </div>
            <div className="wrap">
              {subsOf(c).map((s) => <Chip key={s} onClick={() => go.category(c, s)}>{subLabel(s)}</Chip>)}
            </div>
          </Frame>
        )
      })}

      {recent.length > 0 && <span className="label">EDITADOS RECENTEMENTE</span>}
      {recent.map((a) => (
        <div key={a.id} className="row" style={{ cursor: 'pointer' }} onClick={() => go.article(a.id)}>
          <WikiImage path={a.imagePath} icon={categoryIcon(a.category)} style={{ width: 48, height: 48 }} />
          <div className="grow">
            <div style={{ fontWeight: 700 }}>{a.title}</div>
            <div className="small dim">{breadcrumb(a)} · {relativeTime(a.updatedAt, now)}</div>
          </div>
        </div>
      ))}
    </div>
  )
}

function OwnerBanner({ e }: { e: BirthdayEntry }) {
  return (
    <Frame edge="neon" className="card center" style={{ '--fill': 'var(--green-deep)', '--c': '14px', cursor: 'pointer' } as CSSProperties} onClick={() => go.article(e.person.id)}>
      <div style={{ fontSize: 30 }}>🎉🎂🎮</div>
      <h2 className="neon glow">FELIZ ANIVERSÁRIO, {e.person.title.toUpperCase()}!</h2>
      <div className="display" style={{ fontSize: 13, marginTop: 6 }}>
        {[e.upcoming.turning ? `LEVEL ${e.upcoming.turning} DESBLOQUEADO` : null, 'Hoje o dia é todo seu!'].filter(Boolean).join(' · ')}
      </div>
    </Frame>
  )
}

function notificationsGranted() {
  return typeof Notification !== 'undefined' && Notification.permission === 'granted'
}

export function BirthdaysTab({ entries }: { entries: BirthdayEntry[] }) {
  const [granted, setGranted] = useState(notificationsGranted())
  const supported = typeof Notification !== 'undefined'
  return (
    <div className="col" style={{ gap: 10 }}>
      {supported && !granted && (
        <Frame className="card">
          <div className="col" style={{ gap: 8 }}>
            <h3>Avisos de aniversário</h3>
            <span className="dim">
              Permita as notificações para o site avisar no dia do aniversário quando estiver aberto. Com o site fechado, quem avisa é o app do celular.
            </span>
            <div><Button kind="primary" onClick={() => Notification.requestPermission().then((p) => setGranted(p === 'granted'))}>Ativar avisos</Button></div>
          </div>
        </Frame>
      )}
      {entries.length === 0 && <p className="dim" style={{ fontSize: 17 }}>Nenhum aniversário registrado ainda. Preencha o campo Aniversário nas páginas de Pessoas.</p>}
      {entries.map((e) => {
        const today = e.upcoming.daysUntil === 0
        const age = e.upcoming.turning ? ` · faz ${e.upcoming.turning} anos` : ''
        return (
          <Frame key={e.person.id} edge={today || e.person.isOwner ? 'neon' : 'dim'} className="card" style={{ cursor: 'pointer' } as CSSProperties} onClick={() => go.article(e.person.id)}>
            <div className="row" style={{ gap: 12 }}>
              <WikiImage path={e.person.imagePath} icon="person" style={{ width: 52, height: 52 }} />
              <div className="grow">
                {e.person.isOwner && <div className="label">★ VOCÊ</div>}
                <h3 style={{ fontSize: 16 }}>{e.person.title}</h3>
                <div className="small dim">{String(e.upcoming.day).padStart(2, '0')}/{String(e.upcoming.month).padStart(2, '0')}{age}</div>
              </div>
              <div className="center">
                <div className="score-num" style={{ fontSize: 26 }}>{today ? '🎂' : e.upcoming.daysUntil}</div>
                <div className="label" style={{ color: today ? 'var(--neon)' : 'var(--dim)' }}>{today ? 'Hoje!' : e.upcoming.daysUntil === 1 ? 'dia' : 'dias'}</div>
              </div>
            </div>
          </Frame>
        )
      })}
    </div>
  )
}

/** Com o site aberto no dia: um aviso por pessoa (e o extraespecial de Paulo). */
export function notifyBirthdaysToday(entries: BirthdayEntry[], today: Date) {
  if (!notificationsGranted()) return
  const key = `paulinwiki.notified.${isoDate(today)}`
  let done: number[] = []
  try { done = JSON.parse(localStorage.getItem(key) ?? '[]') } catch { /* nada */ }
  for (const e of entries.filter((x) => x.upcoming.daysUntil === 0 && !done.includes(x.person.id))) {
    const title = e.person.isOwner ? `🎉 FELIZ ANIVERSÁRIO, ${e.person.title.toUpperCase()}! 🎉` : `🎂 Hoje é aniversário de ${e.person.title}!`
    const body = e.person.isOwner
      ? `Hoje o dia é todo seu! ${e.upcoming.turning ? `${e.upcoming.turning} anos de uma história que a PaulinWiki tem orgulho de contar. ` : ''}Aproveite cada momento. 🎂✨🎮`
      : e.upcoming.turning ? `${e.person.title} faz ${e.upcoming.turning} anos hoje. Que tal mandar uma mensagem? 🎈` : 'Que tal mandar uma mensagem? 🎈'
    const n = new Notification(title, { body, tag: `aniversario-${e.person.id}` })
    n.onclick = () => { window.focus(); go.article(e.person.id) }
    done.push(e.person.id)
  }
  try { localStorage.setItem(key, JSON.stringify(done)) } catch { /* nada */ }
}
