import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as doorSignApi from '../API/doorSign'
import type { DoorSignData } from '../types/doorSign'
import RoomDisplayPage from './RoomDisplayPage'

vi.mock('../API/doorSign')
const api = vi.mocked(doorSignApi)

const sign: DoorSignData = {
  house: 'Haus A', floor: '2. OG', room: { id: 'room-1', name: 'Raum 2.14' },
  current: { title: 'Statistik I, Übung', start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' },
  next: { title: 'Seminar B', start: '2026-12-03T12:00:00Z' }, day: [],
  neighbors: { left: { name: 'Raum 2.13', status: 'AVAILABLE' }, right: null },
  checkInUrl: 'https://d111111abcdef8.cloudfront.net/api/c/AbCdEf',
}

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/rooms/room-1/display']}>
      <Routes><Route path="/rooms/:roomId/display" element={<RoomDisplayPage />} /></Routes>
    </MemoryRouter>,
  )
}

beforeEach(() => vi.resetAllMocks())

describe('RoomDisplayPage (feature 026: new layout)', () => {
  it('shows the new door sign of the room from the session feed', async () => {
    api.getRoomDoorSign.mockResolvedValue(sign)
    renderPage()
    expect(await screen.findByRole('heading', { level: 1, name: 'Raum 2.14' })).toBeInTheDocument()
    expect(api.getRoomDoorSign).toHaveBeenCalledWith('room-1')
    expect(screen.getByText('Statistik I, Übung')).toBeInTheDocument()
    expect(screen.getByRole('complementary', { name: 'Nachbarraum links' })).toHaveTextContent('Raum 2.13')
  })

  it('has no back link, admin controls or device icons any more', async () => {
    api.getRoomDoorSign.mockResolvedValue(sign)
    renderPage()
    await screen.findByRole('heading', { level: 1 })
    expect(screen.queryByRole('link')).toBeNull()
    expect(screen.queryByRole('button')).toBeNull()
  })

  it('shows a clear message when the room data cannot be loaded', async () => {
    api.getRoomDoorSign.mockRejectedValue(new Error('boom'))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Rauminformationen sind nicht verfügbar.')
  })

  it('shows a loading note first', () => {
    api.getRoomDoorSign.mockReturnValue(new Promise(() => {}))
    renderPage()
    expect(screen.getByText('Raumanzeige wird geladen…')).toBeInTheDocument()
  })
})
