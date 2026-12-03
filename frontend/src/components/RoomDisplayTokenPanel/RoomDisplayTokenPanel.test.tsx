import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as api from '../../API/displayAdmin'
import { ApiError } from '../../API/client'
import { RoomDisplayTokenPanel } from './RoomDisplayTokenPanel'

vi.mock('../../API/displayAdmin')
const admin = vi.mocked(api)

beforeEach(() => {
  vi.resetAllMocks()
  admin.getDisplayToken.mockResolvedValue({ active: false })
})

describe('RoomDisplayTokenPanel', () => {
  it('shows that no access exists and offers to create one', async () => {
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    expect(await screen.findByText(/Kein Zugang eingerichtet/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Zugang erzeugen' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Zugang widerrufen' })).not.toBeInTheDocument()
  })

  it('creates a token and shows the secret and the kiosk address once, with a warning', async () => {
    const user = userEvent.setup()
    admin.createDisplayToken.mockResolvedValue({ active: true, createdAt: '2026-12-03T09:00:00Z', token: 'S3cret-Token' })
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang erzeugen' }))

    const secret = await screen.findByLabelText('Zugangstoken (nur jetzt sichtbar)')
    expect(secret).toHaveValue('S3cret-Token')
    expect(secret).toHaveAttribute('readonly')
    expect(screen.getByLabelText('Adresse für ein Display im Browser')).toHaveValue(`${window.location.origin}/display/sign#token=S3cret-Token`)
    expect(screen.getByText(/nur einmal angezeigt/i)).toBeInTheDocument()
    expect(admin.createDisplayToken).toHaveBeenCalledWith('r1')
  })

  it('forgets the secret when it is closed', async () => {
    const user = userEvent.setup()
    admin.createDisplayToken.mockResolvedValue({ active: true, token: 'S3cret-Token' })
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang erzeugen' }))
    await screen.findByLabelText('Zugangstoken (nur jetzt sichtbar)')
    await user.click(screen.getByRole('button', { name: 'Schließen' }))
    expect(screen.queryByLabelText('Zugangstoken (nur jetzt sichtbar)')).not.toBeInTheDocument()
    expect(screen.queryByDisplayValue('S3cret-Token')).not.toBeInTheDocument()
  })

  it('rotates an active token after a confirmation and shows the new secret', async () => {
    const user = userEvent.setup()
    admin.getDisplayToken.mockResolvedValue({ active: true, createdAt: '2026-12-01T09:00:00Z', lastUsedAt: '2026-12-03T08:00:00Z' })
    admin.createDisplayToken.mockResolvedValue({ active: true, token: 'Neu' })
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    expect(await screen.findByText(/Zugang aktiv/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Zugang erneuern' }))
    expect(screen.getByText(/alte Token.*ungültig/i)).toBeInTheDocument()
    expect(admin.createDisplayToken).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Ja, erneuern' }))
    expect(await screen.findByLabelText('Zugangstoken (nur jetzt sichtbar)')).toHaveValue('Neu')
  })

  it('revokes after a confirmation and says what happens to paired displays', async () => {
    const user = userEvent.setup()
    admin.getDisplayToken.mockResolvedValueOnce({ active: true, createdAt: '2026-12-01T09:00:00Z' })
    admin.revokeDisplayToken.mockResolvedValue()
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang widerrufen' }))
    expect(screen.getByText(/„Nicht autorisiert“/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Ja, widerrufen' }))
    await waitFor(() => expect(admin.revokeDisplayToken).toHaveBeenCalledWith('r1'))
    expect(await screen.findByText(/Kein Zugang eingerichtet/)).toBeInTheDocument()
  })

  it('can cancel a confirmation without any request', async () => {
    const user = userEvent.setup()
    admin.getDisplayToken.mockResolvedValue({ active: true })
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang widerrufen' }))
    await user.click(screen.getByRole('button', { name: 'Abbrechen' }))
    expect(admin.revokeDisplayToken).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: 'Zugang widerrufen' })).toBeInTheDocument()
  })

  it('shows errors in words', async () => {
    const user = userEvent.setup()
    admin.createDisplayToken.mockRejectedValue(new ApiError(403, { title: 'Forbidden', status: 403, detail: 'Administratorrechte erforderlich.' }))
    render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang erzeugen' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Administratorrechte erforderlich.')
  })

  it('has no structural accessibility violations', async () => {
    admin.createDisplayToken.mockResolvedValue({ active: true, token: 'x' })
    const user = userEvent.setup()
    const { container } = render(<RoomDisplayTokenPanel roomId="r1" roomName="Raum 2.14" />)
    await user.click(await screen.findByRole('button', { name: 'Zugang erzeugen' }))
    await screen.findByLabelText('Zugangstoken (nur jetzt sichtbar)')
    const result = await axe.run(container, { runOnly: { type: 'rule', values: ['label', 'button-name', 'aria-valid-attr', 'aria-roles', 'duplicate-id', 'heading-order', 'form-field-multiple-labels'] } })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })
})
