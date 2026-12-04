import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as api from '../../API/directions'
import type { Directions } from '../../types/directions'
import { RoomDirections } from './RoomDirections'

vi.mock('../../API/directions')
const directions = vi.mocked(api)

const available: Directions = {
  roomId: 'r1',
  accessibleOnly: false,
  available: true,
  distanceMeters: 16,
  walkingSeconds: 125,
  steps: [
    { type: 'WALK', floorName: 'EG', direction: 'STRAIGHT', meters: 10 },
    { type: 'FLOOR_CHANGE', floorName: 'EG', connectionType: 'STAIRS', connectionName: 'Treppe A', targetFloorName: '1. OG' },
    { type: 'WALK', floorName: '1. OG', direction: 'LEFT', meters: 6.5 },
    { type: 'ARRIVE', floorName: '1. OG', roomName: 'B.201', doorSide: 'RIGHT' },
  ],
}

beforeEach(() => vi.resetAllMocks())

describe('RoomDirections', () => {
  it('shows ordered steps with total distance and time', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    render(<RoomDirections roomId="r1" buildingName="Haus A" />)

    expect(await screen.findByRole('heading', { name: 'Wegbeschreibung' })).toBeInTheDocument()
    const items = within(await screen.findByRole('list')).getAllByRole('listitem')
    expect(items.map((li) => li.textContent)).toEqual([
      'Haus A betreten',
      'Gehen Sie 10 m geradeaus.',
      'Nehmen Sie die Treppe „Treppe A“ in die Etage „1. OG“.',
      'Biegen Sie links ab und gehen Sie 7 m.',
      'Der Raum B.201 liegt rechts.',
    ])
    // total in the heading row, short form, without the old "Gesamtstrecke:" label
    const head = screen.getByRole('heading', { name: 'Wegbeschreibung' }).parentElement as HTMLElement
    expect(head).toHaveTextContent('16 m · ca. 3 Minuten')
    expect(screen.queryByText(/Gesamtstrecke/)).not.toBeInTheDocument()
    expect(directions.getRoomDirections).toHaveBeenCalledWith('r1', false)
  })

  it('shows the options as a button group with pressed states', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    render(<RoomDirections roomId="r1" />)
    await screen.findByRole('list')
    const group = screen.getByRole('group', { name: 'Darstellung der Wegbeschreibung' })
    expect(within(group).getAllByRole('button')).toHaveLength(2)
    expect(within(group).getByRole('button', { name: 'Kurzform (Stichworte)' })).toHaveAttribute('aria-pressed', 'false')
    await userEvent.click(within(group).getByRole('button', { name: 'Kurzform (Stichworte)' }))
    expect(within(group).getByRole('button', { name: 'Kurzform (Stichworte)' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('switches to keywords', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    render(<RoomDirections roomId="r1" buildingName="Haus A" />)
    await screen.findByRole('list')

    await userEvent.click(screen.getByRole('button', { name: 'Kurzform (Stichworte)' }))

    expect(within(screen.getByRole('list')).getAllByRole('listitem').map((li) => li.textContent)).toEqual([
      'Haus A betreten',
      '10 m geradeaus',
      'Treppe → 1. OG',
      'links, 7 m',
      'B.201 rechts',
    ])
  })

  it('reloads with the accessible-only option', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    render(<RoomDirections roomId="r1" />)
    await screen.findByRole('list')

    directions.getRoomDirections.mockResolvedValue({ ...available, accessibleOnly: true })
    await userEvent.click(screen.getByRole('button', { name: 'Barrierefrei (nur Aufzüge)' }))

    await vi.waitFor(() => expect(directions.getRoomDirections).toHaveBeenLastCalledWith('r1', true))
  })

  it('shows the concrete reason and no time when there are no directions', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    render(<RoomDirections roomId="r1" />)
    await screen.findByRole('list')

    directions.getRoomDirections.mockResolvedValue({
      roomId: 'r1', accessibleOnly: true, available: false, reason: 'NO_ACCESSIBLE_ROUTE', steps: [],
    })
    await userEvent.click(screen.getByRole('button', { name: 'Barrierefrei (nur Aufzüge)' }))

    expect(await screen.findByText('Kein barrierefreier Weg gefunden.')).toBeInTheDocument()
    expect(screen.queryByRole('list')).not.toBeInTheDocument()
    expect(screen.queryByText(/Minute/)).not.toBeInTheDocument()
    // the toggle stays so the visitor can switch back
    expect(screen.getByRole('button', { name: 'Barrierefrei (nur Aufzüge)' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('does not repeat "ca." when the time is already "unter 1 Minute"', async () => {
    directions.getRoomDirections.mockResolvedValue({ ...available, distanceMeters: 13.6, walkingSeconds: 11 })
    render(<RoomDirections roomId="r1" />)
    await screen.findByRole('list')
    const head = screen.getByRole('heading', { name: 'Wegbeschreibung' }).parentElement as HTMLElement
    expect(head).toHaveTextContent('14 m · unter 1 Minute')
  })

  it('shows an error when loading fails', async () => {
    directions.getRoomDirections.mockRejectedValue(new Error('Netzwerkfehler'))
    render(<RoomDirections roomId="r1" />)
    expect(await screen.findByRole('alert')).toHaveTextContent('Netzwerkfehler')
  })

  it('has no structural accessibility violations', async () => {
    directions.getRoomDirections.mockResolvedValue(available)
    const { container } = render(<RoomDirections roomId="r1" />)
    await screen.findByRole('list')
    const result = await axe.run(container, {
      runOnly: { type: 'rule', values: ['label', 'button-name', 'aria-valid-attr', 'aria-roles', 'duplicate-id', 'heading-order', 'list', 'listitem'] },
    })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })
})
