import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import CheckInPage from './CheckInPage'
import { ApiError } from '../API/client'
import * as checkInApi from '../API/checkIn'
import type { CheckInPreview } from '../types/checkIn'
import { formatTime } from '../utils/date'

vi.mock('../API/checkIn')
const api = vi.mocked(checkInApi)

const booking = {
  id: 'b1',
  startTime: '2026-10-09T08:00:00Z',
  endTime: '2026-10-09T09:00:00Z',
  reservedFor: 'Projektgruppe',
}

function preview(overrides: Partial<CheckInPreview>): CheckInPreview {
  return { roomId: 'r1', roomName: 'Seminarraum 1', outcome: 'READY', reservation: booking, checkInOpensAt: null, ...overrides }
}

function renderAt(url: string) {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <Routes><Route path="/rooms/:roomId/check-in" element={<CheckInPage />} /></Routes>
    </MemoryRouter>,
  )
}

describe('CheckInPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.checkIn.mockResolvedValue({
      reservationId: 'b1', status: 'ACTIVE', alreadyActive: false, checkInMethod: 'QR',
      checkedInAt: '2026-10-09T08:01:00Z', devices: null, failedDevices: [],
    })
  })

  it('shows the matching booking and confirms it only after the button is pressed', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in?method=qr')

    expect(await screen.findByRole('heading', { name: /seminarraum 1/i })).toBeInTheDocument()
    expect(screen.getByText(/projektgruppe/i)).toBeInTheDocument()
    const start = formatTime(new Date(booking.startTime))
    const end = formatTime(new Date(booking.endTime))
    expect(screen.getByText(new RegExp(`${start}\\s*–\\s*${end}`))).toBeInTheDocument()
    expect(screen.getByText(new RegExp(`${start}\\s*–\\s*${end}`))).toHaveClass('mono')
    expect(api.checkIn).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Anwesenheit bestätigen' }))

    expect(api.checkIn).toHaveBeenCalledWith('r1', 'QR')
    expect(await screen.findByRole('status')).toHaveTextContent('Anwesenheit bestätigt')
  })

  it('sends NFC when opened through the NFC link', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in?method=nfc')
    await user.click(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' }))
    expect(api.checkIn).toHaveBeenCalledWith('r1', 'NFC')
  })

  it('defaults to QR for a missing or unknown method', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in?method=bluetooth')
    await user.click(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' }))
    expect(api.checkIn).toHaveBeenCalledWith('r1', 'QR')
  })

  it('tells the user when check-in opens', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'TOO_EARLY', checkInOpensAt: booking.startTime }))
    renderAt('/rooms/r1/check-in')
    expect(await screen.findByText(`Check-in ab ${formatTime(new Date(booking.startTime))} möglich`)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Anwesenheit bestätigen' })).not.toBeInTheDocument()
  })

  it('explains that the room is still occupied', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({
      outcome: 'TOO_EARLY', checkInOpensAt: booking.startTime,
      detail: 'Der Raum ist noch belegt. Der Check-in ist ab 10:00 Uhr möglich.',
    }))
    renderAt('/rooms/r1/check-in')
    expect(await screen.findByText('Der Raum ist noch belegt. Der Check-in ist ab 10:00 Uhr möglich.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Anwesenheit bestätigen' })).not.toBeInTheDocument()
  })

  it.each([
    ['EXPIRED', /abgelaufen/i],
    ['NO_MATCH', /keine passende buchung/i],
    ['ALREADY_ACTIVE', /bereits in nutzung/i],
  ] as const)('explains the %s outcome without a confirm button', async (outcome, text) => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome, reservation: outcome === 'NO_MATCH' ? null : booking }))
    renderAt('/rooms/r1/check-in')
    expect(await screen.findByText(text)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Anwesenheit bestätigen' })).not.toBeInTheDocument()
  })

  it('shows the server explanation when the check-in is rejected', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    api.checkIn.mockRejectedValue(new ApiError(409, { title: 'Check-in nicht möglich', status: 409, detail: 'Die Buchung ist abgelaufen.', code: 'EXPIRED' }))
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in')
    await user.click(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Die Buchung ist abgelaufen.')
  })

  it('shows an error when the room cannot be loaded', async () => {
    api.getCheckInPreview.mockRejectedValue(new ApiError(404, { title: 'Not Found', status: 404, detail: 'Raum nicht gefunden.' }))
    renderAt('/rooms/r1/check-in')
    expect(await screen.findByRole('alert')).toHaveTextContent('Raum nicht gefunden.')
  })

  it('shows the prepared room after confirming', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    api.checkIn.mockResolvedValue({
      reservationId: 'b1', status: 'ACTIVE', alreadyActive: false, checkInMethod: 'QR', checkedInAt: '2026-10-09T08:01:00Z',
      devices: { lighting: true, ventilation: true, door: 'UNLOCKED' }, failedDevices: [],
    })
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in')
    await user.click(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' }))

    expect(await screen.findByText('Licht an')).toBeInTheDocument()
    expect(screen.getByText('Lüftung an')).toBeInTheDocument()
    expect(screen.getByText('Tür entriegelt')).toBeInTheDocument()
    expect(screen.queryByText(/konnten nicht geschaltet werden/)).not.toBeInTheDocument()
  })

  it('names devices that could not be switched', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({}))
    api.checkIn.mockResolvedValue({
      reservationId: 'b1', status: 'ACTIVE', alreadyActive: false, checkInMethod: 'QR', checkedInAt: '2026-10-09T08:01:00Z',
      devices: { lighting: true, ventilation: true, door: 'LOCKED' }, failedDevices: ['DOOR'],
    })
    const user = userEvent.setup()
    renderAt('/rooms/r1/check-in')
    await user.click(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' }))

    expect(await screen.findByText('Folgende Geräte konnten nicht geschaltet werden: Tür')).toBeInTheDocument()
  })
})

describe('CheckInPage without a matching booking', () => {
  it('offers a link to book the room', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'NO_MATCH', reservation: null }))
    renderAt('/rooms/room-1/check-in?method=qr')
    expect(await screen.findByRole('link', { name: 'Raum jetzt buchen' })).toHaveAttribute('href', '/rooms/room-1')
  })
})

describe('CheckInPage room status and spontaneous booking (feature 029)', () => {
  const START = '2026-10-09T08:01:00.000Z'
  const END = '2026-10-09T09:01:00.000Z'
  const free = { free: true, busyUntil: null, bookable: true, suggestedStart: START, suggestedEnd: END }
  const busy = { free: false, busyUntil: '2026-10-09T08:40:00Z', bookable: false, suggestedStart: null, suggestedEnd: null }
  const bookingUrl = (via: string) =>
    `/rooms/r1?start=${encodeURIComponent(START)}&end=${encodeURIComponent(END)}&via=${via}`

  it('says the room is free and offers "Jetzt buchen" with the suggested times', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'NO_MATCH', reservation: null, spontaneous: free }))
    renderAt('/rooms/r1/check-in?method=qr')

    expect(await screen.findByText('Der Raum ist frei')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Jetzt buchen' })).toHaveAttribute('href', bookingUrl('qr'))
    expect(screen.queryByRole('link', { name: 'Raum jetzt buchen' })).not.toBeInTheDocument()
  })

  it('passes NFC on to the booking page', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'NO_MATCH', reservation: null, spontaneous: free }))
    renderAt('/rooms/r1/check-in?method=nfc')
    expect(await screen.findByRole('link', { name: 'Jetzt buchen' })).toHaveAttribute('href', bookingUrl('nfc'))
  })

  it('states until when the room is occupied and keeps the way to the normal booking', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'NO_MATCH', reservation: null, spontaneous: busy }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByText(`Belegt bis ${formatTime(new Date(busy.busyUntil as string))}`)).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Jetzt buchen' })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Raum jetzt buchen' })).toHaveAttribute('href', '/rooms/r1')
  })

  it('keeps the own-booking message and offers "Jetzt buchen" when check-in is too early', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({
      outcome: 'TOO_EARLY', checkInOpensAt: booking.startTime, spontaneous: free,
    }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByText(`Check-in ab ${formatTime(new Date(booking.startTime))} möglich`)).toBeInTheDocument()
    expect(screen.getByText('Der Raum ist frei')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Jetzt buchen' })).toBeInTheDocument()
  })

  it('keeps the expired message and offers "Jetzt buchen"', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'EXPIRED', spontaneous: free }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByText(/abgelaufen/i)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Jetzt buchen' })).toBeInTheDocument()
  })

  it.each(['TOO_EARLY', 'EXPIRED'] as const)('offers no "Jetzt buchen" for %s while the room is occupied', async (outcome) => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome, checkInOpensAt: booking.startTime, spontaneous: busy }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByText(/^Belegt bis /)).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Jetzt buchen' })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Raum jetzt buchen' })).toBeInTheDocument()
  })

  it('keeps the check-in button as the main action when the own booking can be checked in', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ spontaneous: free }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByRole('button', { name: 'Anwesenheit bestätigen' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Jetzt buchen' })).not.toBeInTheDocument()
  })

  it('does not offer "Jetzt buchen" when the next booking leaves no time, but still the normal booking', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({
      outcome: 'NO_MATCH', reservation: null,
      spontaneous: { free: true, busyUntil: null, bookable: false, suggestedStart: null, suggestedEnd: null },
    }))
    renderAt('/rooms/r1/check-in')

    expect(await screen.findByText('Der Raum ist gleich belegt')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Jetzt buchen' })).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Raum jetzt buchen' })).toHaveAttribute('href', '/rooms/r1')
  })

  it('never books or checks in by merely opening the page', async () => {
    api.getCheckInPreview.mockResolvedValue(preview({ outcome: 'NO_MATCH', reservation: null, spontaneous: free }))
    renderAt('/rooms/r1/check-in')

    await screen.findByRole('link', { name: 'Jetzt buchen' })
    expect(api.checkIn).not.toHaveBeenCalled()
  })
})
