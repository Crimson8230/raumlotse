import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import RoomDeviceControlPage from './RoomDeviceControlPage'
import { ApiError } from '../API/client'
import * as deviceApi from '../API/roomDevices'
import * as statusApi from '../API/roomStatus'

vi.mock('../API/roomDevices')
vi.mock('../API/roomStatus')
let canControl = true
vi.mock('../auth/useCurrentRoles', () => ({ useCurrentRoles: () => ({
  loading: false, failed: false, permissions: canControl ? ['READ', 'OWN_ACTIVE_DEVICE_CONTROL'] : ['READ'],
}) }))
const api = vi.mocked(deviceApi)
const status = vi.mocked(statusApi)

function renderPage() {
  render(<MemoryRouter initialEntries={['/rooms/r1/devices']}><Routes>
    <Route path="/rooms/:roomId/devices" element={<RoomDeviceControlPage />} />
  </Routes></MemoryRouter>)
}

describe('RoomDeviceControlPage', () => {
  beforeEach(() => {
    canControl = true
    status.getRoomStatus.mockResolvedValue({
      roomId: 'r1', status: 'AVAILABLE', devices: { lighting: true, ventilation: false, door: 'LOCKED' }, lastPresenceAt: null,
    })
  })

  it('offers switching during the own active booking', async () => {
    api.getRoomDeviceControls.mockResolvedValue({
      roomId: 'r1', reservationId: 'b1', devices: [{ kind: 'LIGHTING', enabled: true, state: true, updatedAt: '2026-10-01T10:00:00Z' }],
    })
    renderPage()
    expect(await screen.findByRole('button', { name: 'Beleuchtung ausschalten' })).toBeInTheDocument()
    expect(api.getRoomDeviceControls).toHaveBeenCalledWith('r1')
  })

  it('falls back to the read-only status when there is no active booking', async () => {
    api.getRoomDeviceControls.mockRejectedValue(new ApiError(403, { title: 'Forbidden', status: 403, detail: 'no booking' }))
    renderPage()
    expect(await screen.findByRole('heading', { name: 'Gerätestatus' })).toBeInTheDocument()
    expect(screen.getByText(/nur während Ihrer aktiven Reservierung/i)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /ein|aus|ent|verriegeln/i })).not.toBeInTheDocument()
  })

  it('shows only the status without the control right and never asks for the controls', async () => {
    canControl = false
    renderPage()
    expect(await screen.findByRole('heading', { name: 'Gerätestatus' })).toBeInTheDocument()
    expect(screen.getByText('Verriegelt')).toBeInTheDocument()
    expect(api.getRoomDeviceControls).not.toHaveBeenCalled()
  })

  it('links back to the room page', async () => {
    canControl = false
    renderPage()
    const back = await screen.findByRole('link', { name: 'Zurück zum Raum' })
    expect(back).toHaveAttribute('href', '/rooms/r1')
    expect(back.parentElement).toHaveClass('page-back')
  })
})
