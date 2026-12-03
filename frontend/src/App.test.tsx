import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import * as roomsApi from './API/rooms'
import * as reservationsApi from './API/reservations'
import * as roleApi from './API/userRoles'
import * as doorSignApi from './API/doorSign'
import type { Room } from './types/room'

vi.mock('./API/rooms')
vi.mock('./API/reservations')
vi.mock('./API/userRoles')
vi.mock('./API/doorSign')
const auth = vi.hoisted(() => ({ me: vi.fn(), login: vi.fn(), refreshCsrfToken: vi.fn() }))
const theme = vi.hoisted(() => ({ getThemePreference: vi.fn() }))
vi.mock('./API/auth', () => ({ authApi: auth }))
vi.mock('./API/themePreference', () => ({ ...theme }))
vi.mock('./API/health', () => ({ getHealth: vi.fn().mockResolvedValue({ status: 'ok' }) }))

const rooms = vi.mocked(roomsApi)
const reservations = vi.mocked(reservationsApi)

const sampleRoom: Room = {
  id: 'room-1',
  name: 'Room 101',
  building: { id: 'b1', name: 'Main Building', status: 'ACTIVE', hasElevator: false },
  floor: { id: 'f1', buildingId: 'b1', name: '1st Floor', status: 'ACTIVE', groundFloor: false, position: 0 },
  status: 'ACTIVE',
  version: 0,
  seatingArrangements: [],
  equipmentTypeIds: [],
  notBarrierFree: false,
  barrierFreeReachable: false,
}

beforeEach(() => {
  vi.resetAllMocks()
  auth.me.mockResolvedValue({ userId: 'admin', displayName: 'Administration' })
  auth.refreshCsrfToken.mockResolvedValue(undefined)
  theme.getThemePreference.mockResolvedValue({ effectiveTheme: 'LIGHT', selectedTheme: null, onboardingPending: false })
  vi.mocked(roleApi.getCurrentRoles).mockResolvedValue({ roles: ['VIEWER'], ready: true, adminMode: false,
    permissions: ['READ'], canUseAdminMode: false })
  rooms.getRoom.mockResolvedValue(sampleRoom)
  reservations.listRoomReservations.mockResolvedValue([])
  reservations.getAvailableEquipment.mockResolvedValue([])
  vi.mocked(doorSignApi.getRoomDoorSign).mockResolvedValue({
    house: 'Main Building', floor: '1st Floor', room: { id: 'room-1', name: 'Room 101' }, current: null, next: null, day: [],
    neighbors: null, checkInUrl: 'https://d111111abcdef8.cloudfront.net/api/c/AbCdEf',
  })
})

describe('App display routing', () => {
  it('keeps the room display light even when the account chose dark', async () => {
    theme.getThemePreference.mockResolvedValue({ effectiveTheme: 'DARK', selectedTheme: 'DARK', onboardingPending: false })
    render(<MemoryRouter initialEntries={['/rooms/room-1/display']}><App /></MemoryRouter>)
    expect(await screen.findByRole('heading', { name: 'Room 101' })).toBeInTheDocument()
    expect(document.documentElement).not.toHaveAttribute('data-theme', 'dark')
  })
  it('renders the room display route without changing the existing app shell', async () => {
    render(
      <MemoryRouter initialEntries={['/rooms/room-1/display']}>
        <App />
      </MemoryRouter>,
    )

    expect(await screen.findByRole('heading', { name: 'Room 101' })).toBeInTheDocument()
    expect(screen.getByText('Frei')).toBeInTheDocument()
  })

  it('preserves the existing room detail route', async () => {
    render(
      <MemoryRouter initialEntries={['/rooms/room-1']}>
        <App />
      </MemoryRouter>,
    )

    expect(await screen.findByRole('heading', { name: 'Room 101' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Meine Buchungen' })).toBeInTheDocument()
  })
})

describe('Help route (feature 020)', () => {
  it('is reachable without signing in', async () => {
    auth.me.mockRejectedValue(new Error('unauthenticated'))
    render(
      <MemoryRouter initialEntries={['/hilfe']}>
        <App />
      </MemoryRouter>,
    )

    expect(await screen.findByRole('heading', { level: 1, name: 'Hilfe' })).toBeInTheDocument()
  })

  it('shows the navigation on the help page for signed-in users', async () => {
    render(
      <MemoryRouter initialEntries={['/hilfe']}>
        <App />
      </MemoryRouter>,
    )

    expect(await screen.findByRole('heading', { level: 1, name: 'Hilfe' })).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: 'Räume' })).toBeInTheDocument()
  })
})
