import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as api from '../../API/floorDisplayAdmin'
import { FloorDisplayTokenPanel } from './FloorDisplayTokenPanel'

vi.mock('../../API/floorDisplayAdmin')

describe('FloorDisplayTokenPanel', () => {
  beforeEach(() => {
    vi.mocked(api.getFloorDisplayToken).mockResolvedValue({ active: false })
  })

  it('creates a token, shows the secret and the fragment address once, then hides it', async () => {
    vi.mocked(api.createFloorDisplayToken).mockResolvedValue({ active: true, createdAt: '2026-10-06T10:00:00Z', secret: 'geheim123' })
    render(<FloorDisplayTokenPanel displayId="d1" displayName="Aufzugsflur" />)
    await userEvent.click(await screen.findByRole('button', { name: 'Zugang erzeugen' }))
    expect(await screen.findByDisplayValue('geheim123')).toBeInTheDocument()
    expect(screen.getByDisplayValue(/\/display\/floor#token=geheim123$/)).toBeInTheDocument()
    expect(screen.getByText('Das Token wird nur einmal angezeigt.')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Schließen' }))
    expect(screen.queryByDisplayValue('geheim123')).not.toBeInTheDocument()
    expect(screen.getByText(/Zugang aktiv/)).toBeInTheDocument()
  })

  it('asks before rotating and before revoking', async () => {
    vi.mocked(api.getFloorDisplayToken).mockResolvedValue({ active: true, createdAt: '2026-10-06T10:00:00Z' })
    vi.mocked(api.revokeFloorDisplayToken).mockResolvedValue()
    render(<FloorDisplayTokenPanel displayId="d1" displayName="Aufzugsflur" />)
    await userEvent.click(await screen.findByRole('button', { name: 'Zugang erneuern' }))
    expect(screen.getByText(/alte Token wird sofort ungültig/)).toBeInTheDocument()
    expect(api.createFloorDisplayToken).not.toHaveBeenCalled()
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }))
    await userEvent.click(screen.getByRole('button', { name: 'Zugang widerrufen' }))
    await userEvent.click(screen.getByRole('button', { name: 'Ja, widerrufen' }))
    expect(api.revokeFloorDisplayToken).toHaveBeenCalledWith('d1')
    expect(await screen.findByText('Kein Zugang eingerichtet.')).toBeInTheDocument()
  })
})
