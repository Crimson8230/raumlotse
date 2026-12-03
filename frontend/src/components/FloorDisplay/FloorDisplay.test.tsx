import { act, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { FloorDisplayFeed, FloorRoom } from '../../types/floorDisplay'
import { FloorDisplay } from './FloorDisplay'

function room(name: string, extra: Partial<FloorRoom> = {}): FloorRoom {
  return { roomId: name, name, status: 'AVAILABLE', ...extra }
}
const feed = (rooms: FloorRoom[], pathStatus: FloorDisplayFeed['display']['pathStatus'] = 'OK'): FloorDisplayFeed => ({
  buildingName: 'Haus A', floorName: 'EG', generatedAt: '2026-10-06T10:00:00Z',
  display: { name: 'Aufzugsflur', pathStatus }, rooms,
})

describe('FloorDisplay', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    // jsdom has no layout: give the list a height for ten rows
    vi.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(1000)
  })
  afterEach(() => {
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  it('shows status in words, title, direction with distance and the footer', () => {
    render(<FloorDisplay intervalSeconds={12} offline={false} feed={feed([
      room('A.2', { status: 'OCCUPIED', current: { title: 'Statistik I', start: '2026-10-06T08:00:00Z', end: '2026-10-06T10:00:00Z' },
        route: { direction: 'LEFT', meters: 14.2, seconds: 12 } }),
      room('A.1', { route: { direction: 'RIGHT', meters: 90, seconds: 75 } }),
    ])} />)
    expect(screen.getByText('Haus A · EG')).toBeInTheDocument()
    expect(screen.getByText('belegt')).toBeInTheDocument()
    expect(screen.getByText('frei')).toBeInTheDocument()
    expect(screen.getByText('Statistik I')).toBeInTheDocument()
    expect(screen.getByText('links')).toBeInTheDocument()
    expect(screen.getByText('14 m · ca. 10 Sek.')).toBeInTheDocument()
    expect(screen.getByText('90 m · ca. 1 Min.')).toBeInTheDocument()
    expect(screen.getByText(/Stand/)).toBeInTheDocument()
    expect(screen.getByText(/Aufzugsflur/)).toBeInTheDocument()
    expect(screen.queryByText(/Seite \d von/)).not.toBeInTheDocument()
    const rows = screen.getAllByRole('listitem')
    expect(rows[0]).toHaveTextContent('A.1')
  })

  it('hides the way column without a usable location and warns when offline', () => {
    render(<FloorDisplay intervalSeconds={12} offline feed={feed([room('A.1')], 'NOT_PLACED')} />)
    expect(screen.queryByText('–')).not.toBeInTheDocument()
    expect(screen.getByText('Verbindung unterbrochen')).toBeInTheDocument()
  })

  it('says so when the floor has no rooms', () => {
    render(<FloorDisplay intervalSeconds={12} offline={false} feed={feed([])} />)
    expect(screen.getByText('Auf dieser Etage sind keine Räume eingerichtet.')).toBeInTheDocument()
  })

  it('turns pages in a circle with "Seite x von y" and keeps one page when everything fits', () => {
    const rooms = Array.from({ length: 25 }, (_, i) => room(`A.${i + 1}`))
    render(<FloorDisplay intervalSeconds={10} offline={false} feed={feed(rooms)} />)
    expect(screen.getByText('Seite 1 von 3')).toBeInTheDocument()
    expect(screen.getByText('A.1')).toBeInTheDocument()
    act(() => { vi.advanceTimersByTime(10_000) })
    expect(screen.getByText('Seite 2 von 3')).toBeInTheDocument()
    expect(screen.queryByText('A.1')).not.toBeInTheDocument()
    act(() => { vi.advanceTimersByTime(20_000) })
    expect(screen.getByText('Seite 1 von 3')).toBeInTheDocument()
  })

  it('does not turn pages when everything fits', () => {
    render(<FloorDisplay intervalSeconds={5} offline={false} feed={feed([room('A.1')])} />)
    act(() => { vi.advanceTimersByTime(20_000) })
    expect(screen.getByText('A.1')).toBeInTheDocument()
  })
})
