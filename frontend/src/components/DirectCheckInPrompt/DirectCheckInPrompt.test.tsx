import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { DirectCheckInPrompt } from './DirectCheckInPrompt'
import * as reservationsApi from '../../API/reservations'
import * as roomStatusApi from '../../API/roomStatus'
import { ApiError } from '../../API/client'
import { formatTime } from '../../utils/date'
import type { Reservation } from '../../types/reservation'

vi.mock('../../API/reservations')
vi.mock('../../API/roomStatus')
const reservations = vi.mocked(reservationsApi)
const roomStatus = vi.mocked(roomStatusApi)

const booking = { id: 'res-1', roomId: 'room-1' } as Reservation
const OPENS_AT = '2026-10-09T08:00:00Z'

beforeEach(() => {
  vi.resetAllMocks()
  reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })
  reservations.activateReservation.mockResolvedValue({ ...booking, status: 'ACTIVE' } as Reservation)
  roomStatus.getRoomStatus.mockResolvedValue({
    roomId: 'room-1', status: 'OCCUPIED', lastPresenceAt: null,
    devices: { lighting: true, ventilation: true, door: 'UNLOCKED' },
  })
})

describe('DirectCheckInPrompt', () => {
  it('asks "Direkt einchecken?" and moves the focus to the question', async () => {
    render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)

    const heading = await screen.findByRole('heading', { name: 'Direkt einchecken?' })
    expect(heading).toHaveFocus()
    expect(screen.getByRole('button', { name: 'Jetzt einchecken' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Später' })).toBeEnabled()
    expect(reservations.activateReservation).not.toHaveBeenCalled()
  })

  it('has no accessibility violations', async () => {
    const { container } = render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)
    await screen.findByRole('heading', { name: 'Direkt einchecken?' })
    const result = await axe.run(container, {
      runOnly: { type: 'rule', values: ['label', 'button-name', 'aria-valid-attr', 'aria-roles', 'duplicate-id', 'heading-order'] },
    })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })

  it('checks in with the in-app method and shows the room devices', async () => {
    const user = userEvent.setup()
    render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)
    await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))

    expect(reservations.activateReservation).toHaveBeenCalledWith('res-1', undefined)
    expect(await screen.findByRole('status')).toHaveTextContent('Anwesenheit bestätigt')
    expect(await screen.findByText('Licht an')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Jetzt einchecken' })).not.toBeInTheDocument()
  })

  it.each(['QR', 'NFC'] as const)('passes %s on when the booking came from the check-in page', async (method) => {
    const user = userEvent.setup()
    render(<DirectCheckInPrompt reservation={booking} method={method} onDismiss={vi.fn()} />)
    await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))
    expect(reservations.activateReservation).toHaveBeenCalledWith('res-1', method)
  })

  it('names devices that could not be switched', async () => {
    reservations.activateReservation.mockResolvedValue({ ...booking, status: 'ACTIVE', failedDevices: ['DOOR'] } as Reservation)
    const user = userEvent.setup()
    render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)
    await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Folgende Geräte konnten nicht geschaltet werden: Tür')
  })

  it('"Später" dismisses the question and leaves the booking alone', async () => {
    const onDismiss = vi.fn()
    const user = userEvent.setup()
    render(<DirectCheckInPrompt reservation={booking} onDismiss={onDismiss} />)
    await user.click(await screen.findByRole('button', { name: 'Später' }))

    expect(onDismiss).toHaveBeenCalled()
    expect(reservations.activateReservation).not.toHaveBeenCalled()
  })

  it('shows the server message as an alert when the check-in is rejected and allows a retry', async () => {
    reservations.activateReservation.mockRejectedValue(
      new ApiError(409, { detail: 'Der Raum ist noch belegt. Der Check-in ist ab 10:00 Uhr möglich.' } as never))
    const user = userEvent.setup()
    render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)
    await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Der Raum ist noch belegt.')
    expect(screen.getByRole('button', { name: 'Jetzt einchecken' })).toBeEnabled()
  })

  it('states from when check-in is possible instead of asking, when the start is outside the window', async () => {
    reservations.getReservationCheckInState.mockResolvedValue({
      canCheckInNow: false, opensAt: OPENS_AT, detail: 'Der Check-in ist ab 10:00 Uhr möglich.',
    })
    render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)

    expect(await screen.findByRole('status')).toHaveTextContent(`Check-in ab ${formatTime(new Date(OPENS_AT))} möglich`)
    expect(screen.queryByRole('heading', { name: 'Direkt einchecken?' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Jetzt einchecken' })).not.toBeInTheDocument()
  })

  it('shows nothing when the state cannot be determined', async () => {
    reservations.getReservationCheckInState.mockRejectedValue(new ApiError(500))
    const { container } = render(<DirectCheckInPrompt reservation={booking} onDismiss={vi.fn()} />)

    await vi.waitFor(() => expect(reservations.getReservationCheckInState).toHaveBeenCalled())
    expect(screen.queryByRole('button', { name: 'Jetzt einchecken' })).not.toBeInTheDocument()
    expect(container).toBeEmptyDOMElement()
  })
})
