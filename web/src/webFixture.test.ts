// @ts-nocheck — roda no Node (vitest), fora do código do site.
import { writeFileSync, existsSync } from 'node:fs'
import { resolve } from 'node:path'
import { it } from 'vitest'
import { resetForTests } from './idb'
import { newArticle } from './model'
import { WikiStore } from './store'

// Gera um data.json feito pelo site para o teste do app Android (app/src/test/resources/web-data.json).
it('gera o data.json do site para o app', async () => {
  await resetForTests()
  const s = new WikiStore()
  s.now = () => 2000
  await s.load()
  const d = { subcategories: [], gallery: [], linkedPeople: [], captions: {} }
  const ana = await s.save({ ...d, article: newArticle('PESSOA', { title: 'Ana Web', birthday: '03-15' }), subcategories: ['IFTM', 'BAND'] })
  await s.save({ ...d, article: newArticle('MIDIA', { title: 'Zelda', description: 'Jogado com @[Ana Web].', ratingTenths: 90, genre: 'Aventura' }), subcategories: ['JOGO'], linkedPeople: [ana] })
  await s.save({ ...d, article: newArticle('PET', { title: 'Rex', extras: { species: 'Cachorro' } }) })
  await s.setFavorite(ana, true)
  const dir = resolve(__dirname, '../../app/src/test/resources')
  if (existsSync(dir)) writeFileSync(resolve(dir, 'web-data.json'), JSON.stringify({ ...s.data, exportedAt: 3000 }, null, 1))
})
