import { render, screen, within } from '@testing-library/react'
import axe from 'axe-core'
import { describe, expect, it } from 'vitest'
import type { DoorSignData } from '../../types/doorSign'
import { DoorSign } from './DoorSign'

const LINK = 'https://d111111abcdef8.cloudfront.net/api/c/AbCdEf'

function sign(overrides: Partial<DoorSignData> = {}): DoorSignData {
  return {
    house: 'Haus A',
    floor: '2. OG',
    room: { id: 'r1', name: 'Raum 2.14' },
    current: { title: 'Statistik I, Übung', start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' },
    next: { title: 'Seminar B', start: '2026-12-03T12:00:00Z' },
    day: [{ start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' }, { start: '2026-12-03T12:00:00Z', end: '2026-12-03T13:00:00Z' }],
    neighbors: {
      left: { name: 'Raum 2.13', status: 'AVAILABLE', eventTitle: null },
      right: { name: 'Raum 2.15', status: 'OCCUPIED', eventTitle: 'Mathematik' },
    },
    checkInUrl: LINK,
    nextChangeAt: '2026-12-03T10:30:00Z',
    ...overrides,
  }
}

const NOW = new Date('2026-12-03T09:00:00Z')

describe('DoorSign', () => {
  it('shows house and floor, the room name, JETZT with title and time range, and the next event', () => {
    render(<DoorSign sign={sign()} now={NOW} />)
    expect(screen.getByText('Haus A · 2. OG')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Raum 2.14' })).toBeInTheDocument()
    const now = screen.getByRole('region', { name: 'Jetzt' })
    expect(within(now).getByText('JETZT')).toBeInTheDocument()
    expect(within(now).getByText('Statistik I, Übung')).toBeInTheDocument()
    expect(within(now).getByText('09:30–11:30')).toBeInTheDocument()
    const next = screen.getByTestId('door-sign-next')
    expect(next).toHaveTextContent('Danach')
    expect(next).toHaveTextContent('13:00')
    expect(next).toHaveTextContent('Seminar B')
  })

  it('shows no clock, date or "Stand" text', () => {
    const { container } = render(<DoorSign sign={sign()} now={NOW} />)
    expect(container.textContent).not.toMatch(/Stand|Aktualisierung/)
    expect(container.textContent).not.toMatch(/\d{1,2}\.\s?\d{1,2}\.\s?\d{2,4}/)
    expect(screen.queryByLabelText(/Datum und Uhrzeit/)).not.toBeInTheDocument()
  })

  it('says "Belegt" without a title and "Frei" without a current event', () => {
    const { rerender } = render(<DoorSign sign={sign({ current: { title: null, start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' } })} now={NOW} />)
    expect(within(screen.getByRole('region', { name: 'Jetzt' })).getByText('Belegt')).toBeInTheDocument()
    rerender(<DoorSign sign={sign({ current: null })} now={NOW} />)
    expect(within(screen.getByRole('region', { name: 'Jetzt' })).getByText('Frei')).toBeInTheDocument()
    rerender(<DoorSign sign={sign({ current: null, next: null })} now={NOW} />)
    expect(screen.getByTestId('door-sign-next')).toHaveTextContent('keine weitere Buchung')
  })

  it('renders event titles as plain text, never as markup', () => {
    const { container } = render(<DoorSign sign={sign({ current: { title: '<b>fett</b>', start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' } })} now={NOW} />)
    expect(screen.getByText('<b>fett</b>')).toBeInTheDocument()
    expect(container.querySelector('b')).toBeNull()
  })

  it('draws the day strip from 08 to 20 with one hatched block per busy period and no now marker', () => {
    render(<DoorSign sign={sign()} now={NOW} />)
    const strip = screen.getByRole('img', { name: /Tagesverlauf/ })
    const blocks = strip.querySelectorAll('[data-busy]')
    expect(blocks).toHaveLength(2)
    expect((blocks[0] as HTMLElement).style.left).toBe('12.5%')
    expect(strip.querySelector('[data-now]')).toBeNull()
    expect(screen.getByTestId('door-sign-hours')).toHaveTextContent('08')
    expect(screen.getByTestId('door-sign-hours')).toHaveTextContent('20')
  })

  it('shows both neighbors with arrow, name, status as text and event title', () => {
    render(<DoorSign sign={sign()} now={NOW} />)
    const left = screen.getByRole('complementary', { name: 'Nachbarraum links' })
    expect(left).toHaveTextContent('Raum 2.13')
    expect(left).toHaveTextContent('Frei')
    const right = screen.getByRole('complementary', { name: 'Nachbarraum rechts' })
    expect(right).toHaveTextContent('Raum 2.15')
    expect(right).toHaveTextContent('Belegt')
    expect(right).toHaveTextContent('Mathematik')
    expect(right.querySelector('[data-status="OCCUPIED"]')).not.toBeNull()
    expect(within(left).queryAllByRole('button')).toHaveLength(0)
    expect(within(left).queryAllByRole('link')).toHaveLength(0)
  })

  it('keeps an empty strip when a side has no neighbor', () => {
    render(<DoorSign sign={sign({ neighbors: null })} now={NOW} />)
    expect(screen.getByRole('complementary', { name: 'Nachbarraum links' })).toBeInTheDocument()
    expect(screen.getByRole('complementary', { name: 'Nachbarraum rechts' }).textContent).toBe('')
  })

  it('places the QR code next to the room name', () => {
    render(<DoorSign sign={sign()} now={NOW} />)
    const row = screen.getByTestId('door-sign-title-row')
    expect(within(row).getByRole('heading', { level: 1 })).toBeInTheDocument()
    expect(within(row).getByRole('img', { name: /QR-Code/ })).toBeInTheDocument()
  })

  it('shrinks and wraps long room names', () => {
    const { rerender } = render(<DoorSign sign={sign()} now={NOW} />)
    expect(screen.getByRole('heading', { level: 1 })).toHaveStyle({ fontSize: '64px' })
    rerender(<DoorSign sign={sign({ room: { id: 'r1', name: 'Seminarraum Informatik Nordflügel' } })} now={NOW} />)
    const h1 = screen.getByRole('heading', { level: 1 })
    expect(h1).toHaveStyle({ fontSize: '36px' })
    expect(h1).toHaveClass('door-sign__title--wrap')
  })

  it('contains no person data, device icons, admin controls or back link', () => {
    const { container } = render(<DoorSign sign={sign()} now={NOW} />)
    expect(container.textContent).not.toMatch(/Gebucht von|Reserviert für|Notiz/)
    expect(screen.queryByRole('link')).toBeNull()
    expect(screen.queryByRole('button')).toBeNull()
  })

  it('has no structural accessibility violations', async () => {
    const { container } = render(<DoorSign sign={sign()} now={NOW} />)
    const result = await axe.run(container, {
      runOnly: { type: 'rule', values: ['label', 'list', 'aria-valid-attr', 'aria-valid-attr-value', 'aria-roles', 'image-alt', 'heading-order', 'empty-heading', 'landmark-one-main', 'duplicate-id'] },
    })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })
})
