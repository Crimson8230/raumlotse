import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { RoomAlternatives } from './RoomAlternatives'
import type { Room } from '../../types/room'

const searchRooms = vi.hoisted(() => vi.fn())
vi.mock('../../API/rooms', () => ({ searchRooms }))

function room(id: string, name: string, buildingId: string): Room {
  return {
    id, name, status: 'ACTIVE', version: 0, seatingArrangements: [], equipmentTypeIds: [],
    notBarrierFree: false, barrierFreeReachable: true,
    building: { id: buildingId, name: `Haus ${buildingId}` },
    floor: { id: 'f', name: 'EG' },
  } as unknown as Room
}

const current = room('r0', 'Raum 0', 'A')
const START = '2026-10-01T08:00:00.000Z'
const END = '2026-10-01T09:30:00.000Z'

function renderIt() {
  return render(
    <MemoryRouter>
      <RoomAlternatives room={current} startTime={START} endTime={END} attendees={12} />
    </MemoryRouter>,
  )
}

describe('RoomAlternatives', () => {
  beforeEach(() => searchRooms.mockReset())

  it('suggests other free rooms, same building first, never the current room, at most three', async () => {
    searchRooms.mockResolvedValue([
      room('r1', 'Raum B1', 'B'), room('r0', 'Raum 0', 'A'), room('r2', 'Raum A2', 'A'),
      room('r3', 'Raum B3', 'B'), room('r4', 'Raum B4', 'B'),
    ])
    renderIt()
    const links = await screen.findAllByRole('link')
    expect(links.map((l) => l.textContent)).toEqual(['Raum A2', 'Raum B1', 'Raum B3'])
    expect(links[0]).toHaveAttribute('href', `/rooms/r2?start=${encodeURIComponent(START)}&end=${encodeURIComponent(END)}`)
    const query = searchRooms.mock.calls[0][0] as URLSearchParams
    expect(query.get('minPersons')).toBe('12')
    expect(query.get('from')).toBe(START)
  })

  it('says so when no other room is free', async () => {
    searchRooms.mockResolvedValue([current])
    renderIt()
    expect(await screen.findByText(/kein anderer passender raum frei/i)).toBeInTheDocument()
  })

  it('falls back to the empty hint when the search fails', async () => {
    searchRooms.mockRejectedValueOnce(new Error('x'))
    renderIt()
    expect(await screen.findByText(/kein anderer passender raum frei/i)).toBeInTheDocument()
  })
})
