import { describe, expect, it } from 'vitest'
import { ArticleOfTheDay, Birthday, Birthdays, Genres, Mentions, Rating, folded } from './domain'
import type { ArticleSummary } from './model'

const today = new Date(2026, 10, 25)

describe('domínio (mesmas regras do Android)', () => {
  it('menções', () => {
    expect(Mentions.titles('Vi @[Ana Souza] em @[Uberaba]. a@b.com')).toEqual(['Ana Souza', 'Uberaba'])
    expect(Mentions.plain('Vi @[Ana] ontem')).toBe('Vi Ana ontem')
    expect(Mentions.rename('Vi @[ana souza] e @[Anaconda]', 'Ana Souza', 'Ana S.')).toBe('Vi @[Ana S.] e @[Anaconda]')
    expect(Mentions.activeQuery('Conheci @An', 11)).toEqual({ start: 8, text: 'An' })
    expect(Mentions.activeQuery('a@b', 3)).toBeNull()
    expect(Mentions.insert('Conheci @An hoje', { start: 8, text: 'An' }, 'Ana Souza')).toEqual({ text: 'Conheci @[Ana Souza] hoje', cursor: 21 })
  })

  it('gêneros', () => {
    expect(Genres.split(' RPG, Ação; acao / Mundo aberto ,, ')).toEqual(['RPG', 'Ação', 'Mundo aberto'])
    expect(Genres.collect(['Rock, MPB', 'rock', 'Ação'])).toEqual(['Ação', 'MPB', 'Rock'])
    expect(Genres.add('RPG, ', 'Ação')).toBe('RPG, Ação')
  })

  it('aniversários e idade', () => {
    expect(Birthday.upcoming('25/11/2000', today)).toEqual({ year: 2026, month: 11, day: 25, daysUntil: 0, turning: 26 })
    expect(Birthday.upcoming('24/11/1990', today)!.daysUntil).toBe(364)
    expect(Birthday.upcoming('29/02/2004', today)).toMatchObject({ year: 2027, month: 2, day: 28 })
    expect(Birthday.upcoming('31/02', today)).toBeNull()
    expect(Birthday.age('12/03/2001', today)).toBe(25)
    expect(Birthdays.countdown(1)).toBe('Amanhã')
  })

  it('digitar a data põe as barras', () => {
    const type = (keys: string) => keys.split('').reduce((acc, c) => Birthday.typed(acc, acc + c), '')
    expect(type('12032001')).toBe('12/03/2001')
    expect(type('1/3/2001')).toBe('1/3/2001')
    expect(Birthday.typed('12/', '12')).toBe('12')
  })

  it('nota', () => {
    expect(Rating.format(87)).toBe('8,7')
    expect(Rating.parse('8,5')).toBe(85)
    expect(Rating.parse('11')).toBeNull()
  })

  it('artigo do dia fica fixo no dia', () => {
    const s = (id: number): ArticleSummary => ({ id, category: 'PESSOA', title: `A${id}`, imagePath: null, subcategories: [], ratingTenths: null, excerpt: '', updatedAt: 0, genres: [], favorite: false, isOwner: false, birthday: '' })
    const first = ArticleOfTheDay.pick([s(1), s(2), s(3)], today)!
    const more = [s(1), s(2), s(3), s(4), s(5)]
    expect(ArticleOfTheDay.resolve(more, today, { date: '2026-11-25', id: first.id })!.id).toBe(first.id)
  })

  it('folded', () => expect(folded(' Ação ')).toBe('acao'))
})
