import { describe, expect, it } from 'vitest'
import { driveErrorMessage, googleLoginMessage } from './drive'

describe('mensagens de erro do Google', () => {
  it('API do Drive desligada', () => {
    expect(driveErrorMessage(403, '{"error":{"errors":[{"reason":"accessNotConfigured"}]}}')).toContain('não está ativada')
  })
  it('permissão do Drive desmarcada', () => {
    expect(driveErrorMessage(403, '{"error":{"status":"PERMISSION_DENIED","details":[{"reason":"ACCESS_TOKEN_SCOPE_INSUFFICIENT"}]}}')).toContain('marque a permissão')
  })
  it('outros', () => {
    expect(driveErrorMessage(500, '')).toContain('problemas')
    expect(driveErrorMessage(404, '')).toBe('O Drive recusou o pedido (erro 404).')
  })
  it('login', () => {
    expect(googleLoginMessage('popup_closed')).toBe('Login cancelado.')
    expect(googleLoginMessage('popup_failed_to_open')).toContain('pop-ups')
    expect(googleLoginMessage('no_drive_scope')).toContain('permissão do Google Drive')
    expect(googleLoginMessage('invalid_client')).toContain('Origens JavaScript')
  })
})
