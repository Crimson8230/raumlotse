import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as api from '../API/displayAdmin'
import * as roomsApi from '../API/rooms'
import { ApiError } from '../API/client'
import type { DisplayDevice } from '../types/displayAdmin'
import type { Room } from '../types/room'
import DisplayDevicesPage from './DisplayDevicesPage'

vi.mock('../API/displayAdmin')
vi.mock('../API/rooms')
const admin = vi.mocked(api)
const rooms = vi.mocked(roomsApi)

function room(id: string, name: string): Room {
  return {
    id, name, status: 'ACTIVE', version: 0, seatingArrangements: [], equipmentTypeIds: [], notBarrierFree: false, barrierFreeReachable: false,
    building: { id: 'b1', name: 'Haus A', status: 'ACTIVE', hasElevator: false },
    floor: { id: 'f1', buildingId: 'b1', name: '2. OG', status: 'ACTIVE', groundFloor: false, position: 0 },
  } as Room
}

const unpaired: DisplayDevice = { friendlyId: 'A1B2C3', deviceId: 'AA:BB:CC:00:00:01', state: 'UNPAIRED', createdAt: '2026-12-03T08:00:00Z', lastSeenAt: '2026-12-03T09:00:00Z', batteryVoltage: 3.95 }
const paired: DisplayDevice = { friendlyId: 'D4E5F6', deviceId: 'AA:BB:CC:00:00:02', state: 'PAIRED', roomId: 'r1', roomName: 'Raum 2.14', house: 'Haus A', floor: '2. OG', createdAt: '2026-12-02T08:00:00Z' }

beforeEach(() => {
  vi.resetAllMocks()
  rooms.listRooms.mockResolvedValue([room('r1', 'Raum 2.14'), room('r2', 'Raum 2.15')])
  admin.listDisplayDevices.mockResolvedValue([unpaired, paired])
})

describe('DisplayDevicesPage', () => {
  it('lists devices with friendly ID, room, state, last contact and battery', async () => {
    render(<DisplayDevicesPage />)
    const list = await screen.findByRole('table', { name: 'Displays' })
    const rows = within(list).getAllByRole('row')
    expect(rows[1]).toHaveTextContent('A1B2C3')
    expect(rows[1]).toHaveTextContent('Nicht zugeordnet')
    expect(rows[1]).toHaveTextContent('3,95 V')
    expect(rows[2]).toHaveTextContent('D4E5F6')
    expect(rows[2]).toHaveTextContent('Haus A · 2. OG · Raum 2.14')
    expect(rows[2]).toHaveTextContent('Zugeordnet')
  })

  it('says so when no display has registered yet', async () => {
    admin.listDisplayDevices.mockResolvedValue([])
    render(<DisplayDevicesPage />)
    expect(await screen.findByText(/Noch kein Display angemeldet/)).toBeInTheDocument()
  })

  it('pairs a device by its friendly ID with a room and reloads the list', async () => {
    const user = userEvent.setup()
    admin.pairDisplayDevice.mockResolvedValue()
    render(<DisplayDevicesPage />)
    await screen.findByRole('table', { name: 'Displays' })
    await user.type(screen.getByLabelText('Kennung'), 'a1b2c3')
    await user.selectOptions(screen.getByLabelText('Raum'), 'r2')
    await user.click(screen.getByRole('button', { name: 'Zuordnen' }))
    await waitFor(() => expect(admin.pairDisplayDevice).toHaveBeenCalledWith('A1B2C3', 'r2'))
    expect(admin.listDisplayDevices).toHaveBeenCalledTimes(2)
  })

  it('requires both fields before it sends anything', async () => {
    const user = userEvent.setup()
    render(<DisplayDevicesPage />)
    await screen.findByRole('table', { name: 'Displays' })
    await user.click(screen.getByRole('button', { name: 'Zuordnen' }))
    expect(screen.getByText('Kennung ist ein Pflichtfeld.')).toBeInTheDocument()
    expect(screen.getByText('Raum ist ein Pflichtfeld.')).toBeInTheDocument()
    expect(admin.pairDisplayDevice).not.toHaveBeenCalled()
  })

  it('the row button prefills the friendly ID of an unpaired device', async () => {
    const user = userEvent.setup()
    render(<DisplayDevicesPage />)
    await user.click(await screen.findByRole('button', { name: 'Raum zuordnen für A1B2C3' }))
    expect(screen.getByLabelText('Kennung')).toHaveValue('A1B2C3')
  })

  it('shows an unknown friendly ID as an error in words', async () => {
    const user = userEvent.setup()
    admin.pairDisplayDevice.mockRejectedValue(new ApiError(404, { title: 'Not Found', status: 404, detail: 'Display nicht gefunden.' }))
    render(<DisplayDevicesPage />)
    await screen.findByRole('table', { name: 'Displays' })
    await user.type(screen.getByLabelText('Kennung'), 'ZZZZZZ')
    await user.selectOptions(screen.getByLabelText('Raum'), 'r1')
    await user.click(screen.getByRole('button', { name: 'Zuordnen' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Display nicht gefunden.')
  })

  it('unpairs after a confirmation', async () => {
    const user = userEvent.setup()
    admin.unpairDisplayDevice.mockResolvedValue()
    render(<DisplayDevicesPage />)
    await user.click(await screen.findByRole('button', { name: 'Zuordnung lösen für D4E5F6' }))
    expect(admin.unpairDisplayDevice).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Ja, lösen' }))
    await waitFor(() => expect(admin.unpairDisplayDevice).toHaveBeenCalledWith('D4E5F6'))
  })

  it('names a device whose room has no access any more', async () => {
    admin.listDisplayDevices.mockResolvedValue([{ ...paired, state: 'NOT_AUTHORIZED' }])
    render(<DisplayDevicesPage />)
    expect(await screen.findByText('Nicht autorisiert (Zugang des Raums widerrufen)')).toBeInTheDocument()
  })

  it('has no structural accessibility violations', async () => {
    const { container } = render(<DisplayDevicesPage />)
    await screen.findByRole('table', { name: 'Displays' })
    const result = await axe.run(container, { runOnly: { type: 'rule', values: ['label', 'button-name', 'th-has-data-cells', 'td-headers-attr', 'scope-attr-valid', 'aria-valid-attr', 'aria-roles', 'duplicate-id', 'heading-order', 'landmark-one-main', 'form-field-multiple-labels'] } })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })
})
