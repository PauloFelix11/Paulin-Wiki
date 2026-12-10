import { beforeEach, describe, expect, it } from 'vitest'
import { WikiStore, normalizeData } from './store'
import { imageStore, kv, resetForTests } from './idb'
import { newArticle, type ArticleDraft, type BackupData } from './model'
import android from './__fixtures__/android-data.json'

const draft = (a: ReturnType<typeof newArticle>, patch: Partial<ArticleDraft> = {}): ArticleDraft => ({
  article: a, subcategories: [], gallery: [], linkedPeople: [], captions: {}, ...patch,
})

describe('WikiStore', () => {
  let s: WikiStore
  beforeEach(async () => {
    await resetForTests()
    s = new WikiStore()
    s.now = () => 1000
    await s.load()
  })

  it('lê um backup real do app Android', async () => {
    await s.replaceAll(normalizeData(android as unknown as BackupData))
    expect(s.data.articles.length).toBe(8)
    const ana = s.summaries().find((x) => x.title === 'Ana Souza')!
    expect(ana.subcategories).toEqual(['IFTM', 'UFU'])
    expect(s.galleryOf(ana.id).length).toBe(3)
    expect(s.summaries().find((x) => x.title === 'Cidade de Deus')!.favorite).toBe(true)
    expect(s.appearances(ana.id).map((x) => x.title)).toContain('Cidade de Deus')
  })

  it('salva, grava no IndexedDB e menciona', async () => {
    const ana = await s.save(draft(newArticle('PESSOA', { title: 'Ana' }), { subcategories: ['IFTM'] }))
    const game = await s.save(draft(newArticle('MIDIA', { title: 'Zelda', description: 'Com @[ana].' }), { subcategories: ['JOGO'] }))
    expect(s.mentionTargets(game).map((x) => x.id)).toEqual([ana])
    expect(s.mentionedIn(ana).map((x) => x.title)).toEqual(['Zelda'])
    expect(((await kv.get<BackupData>('data'))!.articles.length)).toBe(2)
  })

  it('renomear atualiza as menções (texto, extras, personagens e legendas)', async () => {
    const ana = await s.save(draft(newArticle('PESSOA', { title: 'Ana' })))
    const st = await s.save(draft(newArticle('STORY', {
      title: 'Crônicas', extras: { planos: 'Com @[Ana]' },
      characters: [{ id: 'c1', name: 'Lia', description: 'Igual @[Ana]', imagePath: null }],
    }), { gallery: ['images/x.jpg'], captions: { 'images/x.jpg': 'Foto com @[Ana]' } }))
    const d = s.loadDraft(ana)!
    await s.save({ ...d, article: { ...d.article, title: 'Ana Souza' } })
    const story = s.article(st)!
    expect(story.extras.planos).toBe('Com @[Ana Souza]')
    expect(story.characters[0].description).toBe('Igual @[Ana Souza]')
    expect(s.galleryOf(st)[0].caption).toBe('Foto com @[Ana Souza]')
  })

  it('pet: capa é a 1ª foto e reordenar não apaga fotos', async () => {
    await imageStore.put('images/p1.jpg', new Blob(['1']))
    await imageStore.put('images/p2.jpg', new Blob(['2']))
    const id = await s.save(draft(newArticle('PET', { title: 'Mel' }), { gallery: ['images/p1.jpg', 'images/p2.jpg'] }))
    expect(s.article(id)!.imagePath).toBe('images/p1.jpg')
    await s.save({ ...s.loadDraft(id)!, gallery: ['images/p2.jpg', 'images/p1.jpg'] })
    expect(s.article(id)!.imagePath).toBe('images/p2.jpg')
    expect((await imageStore.keys()).sort()).toEqual(['images/p1.jpg', 'images/p2.jpg'])
    await s.save({ ...s.loadDraft(id)!, gallery: ['images/p1.jpg'] })
    expect(await imageStore.keys()).toEqual(['images/p1.jpg'])
  })

  it('favorito não muda a data; página de Paulo é única; apagar limpa ligações', async () => {
    const a = await s.save(draft(newArticle('PESSOA', { title: 'Ana' })))
    s.now = () => 9999
    await s.setFavorite(a, true)
    expect(s.summary(a)).toMatchObject({ favorite: true, updatedAt: 1000 })
    await s.save(draft(newArticle('PESSOA', { title: 'Paulo', isOwner: true })))
    await expect(s.save(draft(newArticle('PESSOA', { title: 'Outro', isOwner: true })))).rejects.toThrow('Sua página já existe')
    const m = await s.save(draft(newArticle('MIDIA', { title: 'Filme' }), { linkedPeople: [a] }))
    await s.delete(a)
    expect(s.linkedPeople(m)).toEqual([])
  })

  it('avisa a sincronização a cada mudança local, mas não ao importar', async () => {
    let n = 0
    s.onLocalChange = () => n++
    await s.save(draft(newArticle('PESSOA', { title: 'Ana' })))
    await s.replaceAll(normalizeData({}))
    expect(n).toBe(1)
  })
})

describe('importar só o data.json', () => {
  it('aceita o data.json do Drive e mantém as fotos que já estão aqui', async () => {
    await resetForTests()
    const { store } = await import('./store')
    const { importZip, inspectZip } = await import('./backup')
    await store.load()
    await imageStore.put('images/a.jpg', new Blob(['A']))
    const data = normalizeData({ version: 1, exportedAt: 5, articles: [{ ...newArticle('PESSOA', { title: 'Ana' }), id: 1, imagePath: 'images/a.jpg' }, { ...newArticle('PESSOA', { title: 'Bia' }), id: 2, imagePath: 'images/b.jpg' }] } as unknown as BackupData)
    const file = new Blob(['﻿' + JSON.stringify(data)], { type: 'application/json' })
    const info = await inspectZip(file)
    expect(info).toMatchObject({ onlyData: true, articles: 2, missingImages: 1 })
    await importZip(file)
    expect(store.summaries().map((x) => x.title).sort()).toEqual(['Ana', 'Bia'])
    expect(await imageStore.get('images/a.jpg')).toBeTruthy()
    await expect(inspectZip(new Blob(['não é backup']))).rejects.toThrow('Arquivo de backup inválido')
  })
})
