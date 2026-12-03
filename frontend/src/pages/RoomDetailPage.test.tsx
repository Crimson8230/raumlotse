import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import RoomDetailPage from './RoomDetailPage'
import * as roomsApi from '../API/rooms'
import * as reservationsApi from '../API/reservations'
import * as roomStatusApi from '../API/roomStatus'
import * as roomDevicesApi from '../API/roomDevices'
import * as favoriteRoomsApi from '../API/favoriteRooms'
import * as equipmentTypesApi from '../API/equipmentTypes'
import * as directionsApi from '../API/directions'
import type { Room } from '../types/room'

const mode = vi.hoisted(() => ({ adminMode: false, permissions: ['READ', 'RESERVE', 'OWN_ACTIVE_DEVICE_CONTROL'] as string[] }))
vi.mock('../auth/useAdminMode', () => ({
  useAdminMode: () => ({ loading: false, failed: false, admin: mode.adminMode, adminMode: mode.adminMode,
    permissions: mode.permissions,
    setMode: vi.fn() }),
}))
vi.mock('../API/rooms')
vi.mock('../API/reservations')
vi.mock('../API/roomStatus')
vi.mock('../API/roomDevices')
vi.mock('../API/favoriteRooms')
vi.mock('../API/equipmentTypes')
vi.mock('../API/directions')

vi.mock('../auth/useAuth', () => ({
  useAuth: () => ({
    state: 'authenticated',
    user: { userId: 'user-1', displayName: 'Jane Doe' },
  }),
}))

const rooms = vi.mocked(roomsApi)
const reservations = vi.mocked(reservationsApi)
const roomStatus = vi.mocked(roomStatusApi)
const roomDevices = vi.mocked(roomDevicesApi)
const favoriteRooms = vi.mocked(favoriteRoomsApi)
const equipmentTypes = vi.mocked(equipmentTypesApi)
const directions = vi.mocked(directionsApi)
const SEATING_ID = '00000000-0000-4000-8000-000000000001'

function sampleRoom(): Room {
  return {
    id: 'room-1',
    name: 'Room 101',
    building: { id: 'b1', name: 'Main Building', status: 'ACTIVE', hasElevator: false },
    floor: { id: 'f1', buildingId: 'b1', name: '1st Floor', status: 'ACTIVE', groundFloor: false, position: 0 },
    status: 'ACTIVE',
    version: 0,
    seatingArrangements: [{ id: SEATING_ID, name: 'Theater', maxCapacity: 40 }],
    equipmentTypeIds: [],
    notBarrierFree: false,
    barrierFreeReachable: false,
  }
}

function renderComponent(url = '/rooms/room-1') {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/rooms/:roomId" element={<RoomDetailPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  vi.resetAllMocks()
  mode.adminMode = false
  mode.permissions = ['READ', 'RESERVE', 'OWN_ACTIVE_DEVICE_CONTROL']
  reservations.getAvailableEquipment.mockResolvedValue([])
  favoriteRooms.listFavoriteRooms.mockResolvedValue([])
  reservations.listRoomReservations.mockResolvedValue([])
  reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: false, opensAt: null, detail: null })
  equipmentTypes.listEquipmentTypes.mockResolvedValue([])
  directions.getRoomDirections.mockResolvedValue({
    roomId: 'room-1', accessibleOnly: false, available: false, reason: 'NO_ENTRANCE', steps: [],
  })
  roomStatus.getRoomStatus.mockResolvedValue({
    roomId: 'room-1', status: 'AVAILABLE', devices: { lighting: false, ventilation: false, door: 'LOCKED' }, lastPresenceAt: null,
  })
})

describe('RoomDetailPage', () => {
  it('shows the directions from the entrance in the box at the top (feature 028)', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    directions.getRoomDirections.mockResolvedValue({
      roomId: 'room-1', accessibleOnly: false, available: true, distanceMeters: 14, walkingSeconds: 12,
      steps: [
        { type: 'WALK', floorName: 'EG', direction: 'STRAIGHT', meters: 14 },
        { type: 'ARRIVE', floorName: 'EG', roomName: 'Room 101', doorSide: 'LEFT' },
      ],
    })

    renderComponent()

    expect(await screen.findByRole('heading', { name: 'Wegbeschreibung' })).toBeInTheDocument()
    expect(await screen.findByText('Gehen Sie 14 m geradeaus.')).toBeInTheDocument()
    expect(screen.getByText('Der Raum Room 101 liegt links.')).toBeInTheDocument()
    expect(directions.getRoomDirections).toHaveBeenCalledWith('room-1', false)
    // building and floor share one line above the directions; the status is not shown here any more
    const box = screen.getByRole('region', { name: 'Lage und Weg' })
    expect(within(box).getByText('Main Building')).toBeInTheDocument()
    expect(within(box).getByText('1st Floor')).toBeInTheDocument()
    expect(within(box).queryByText('Status')).not.toBeInTheDocument()
    expect(within(box).getByRole('heading', { name: 'Wegbeschreibung' })).toBeInTheDocument()
  })

  it('shows the favorite star next to the room name and toggles it (feature 017)', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    favoriteRooms.listFavoriteRooms.mockResolvedValue([
      { roomId: 'room-1', roomName: 'Room 101', buildingName: 'Main Building', floorName: '1st Floor', available: true },
    ])
    favoriteRooms.unmarkFavoriteRoom.mockResolvedValue(undefined)
    const user = userEvent.setup()

    renderComponent()

    const star = await screen.findByRole('button', { name: 'Room 101: Favorit entfernen' })
    expect(star).toHaveAttribute('aria-pressed', 'true')
    await user.click(star)

    expect(favoriteRooms.unmarkFavoriteRoom).toHaveBeenCalledWith('room-1')
    expect(await screen.findByRole('button', { name: 'Room 101 als Favorit markieren' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('offers no favorite star for a deactivated room', async () => {
    rooms.getRoom.mockResolvedValue({ ...sampleRoom(), status: 'DEACTIVATED' })

    renderComponent()

    await screen.findByRole('heading', { name: 'Room 101' })
    expect(screen.queryByRole('button', { name: /favorit/i })).not.toBeInTheDocument()
  })

  it('offers booking, display and device control but no administration link in the user view', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    reservations.listRoomReservations.mockResolvedValue([{
      id: 'active-own', roomId: 'room-1', roomName: 'Room 101', startTime: '2026-10-01T10:00:00Z',
      endTime: '2026-10-01T11:00:00Z', status: 'ACTIVE', seatingArrangement: null, expectedAttendees: null,
      additionalEquipment: [], createdBy: null, reservedFor: null, createdAt: null, ownedByMe: true,
    }])

    renderComponent()

    await screen.findByText('Room 101')
    expect(screen.getByRole('link', { name: 'Raumanzeige' })).toBeInTheDocument()
    expect(await screen.findByRole('button', { name: 'Geräte steuern' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Raum bearbeiten' })).not.toBeInTheDocument()
  })

  it('hides device control when there is no owned active reservation', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    reservations.listRoomReservations.mockResolvedValue([{
      id: 'other-active', roomId: 'room-1', roomName: 'Room 101', startTime: '2026-10-01T10:00:00Z',
      endTime: '2026-10-01T11:00:00Z', status: 'ACTIVE', seatingArrangement: null, expectedAttendees: null,
      additionalEquipment: [], createdBy: null, reservedFor: null, createdAt: null, ownedByMe: false,
    }])
    renderComponent()
    await screen.findByText('Room 101')
    expect(screen.queryByRole('link', { name: 'Geräte steuern' })).not.toBeInTheDocument()
  })

  it('links the edit form under the administration address while administration mode is on', async () => {
    mode.adminMode = true
    mode.permissions = ['READ', 'RESERVE', 'OWN_ACTIVE_DEVICE_CONTROL', 'ROOM_MANAGE']
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    expect(await screen.findByRole('link', { name: 'Raum bearbeiten' })).toHaveAttribute(
      'href',
      '/admin/rooms/room-1/edit',
    )
  })

  it('does not offer booking or device control to a READ-only viewer', async () => {
    mode.permissions = ['READ']
    rooms.getRoom.mockResolvedValue(sampleRoom())
    renderComponent('/rooms/room-1?book=true')
    await screen.findByText('Room 101')
    expect(screen.queryByRole('button', { name: 'Raum buchen' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Geräte steuern' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Reservierung bestätigen' })).not.toBeInTheDocument()
  })


  it('renders room details and shows the booking form without a toggle', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    expect(await screen.findByText('Room 101')).toBeInTheDocument()
    expect(screen.getByText('Main Building')).toBeInTheDocument()
    expect(screen.getByText('1st Floor')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Raumanzeige' })).toHaveAttribute('href', '/rooms/room-1/display')
    expect(screen.getByLabelText(/beginn/i)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /raum buchen/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /buchungsformular schließen/i })).not.toBeInTheDocument()
  })

  it('orders the sections: mine, day occupancy, room overview (feature 020)', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    await screen.findByText('Room 101')
    const headings = screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)
    const order = ['Meine Buchungen', 'Belegungen des Tages', 'Raum auf einen Blick']
    expect(headings.filter((h) => order.includes(h ?? ''))).toEqual(order)
    expect(screen.getByRole('heading', { name: 'Raum buchen' })).toBeInTheDocument()
  })

  it('places "Raum auf einen Blick" last on the page, after administration sections', async () => {
    mode.adminMode = true
    mode.permissions = ['READ', 'RESERVE', 'OTHER_RESERVATION_MANAGE']
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    await screen.findByText('Room 101')
    const headings = screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent)
    expect(headings[headings.length - 1]).toBe('Raum auf einen Blick')
    expect(headings.indexOf('Check-in-Codes')).toBeLessThan(headings.indexOf('Raum auf einen Blick'))
  })

  it('loads the reservations once per load and shares them between the sections', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    await screen.findByText('Room 101')
    await screen.findByText('Sie haben in diesem Raum keine Buchungen.')
    expect(reservations.listRoomReservations).toHaveBeenCalledTimes(1)
  })

  it('shows equipment names and "keine Angabe" in the room overview', async () => {
    equipmentTypes.listEquipmentTypes.mockResolvedValue([{ id: 'e1', name: 'Beamer', status: 'ACTIVE' }])
    rooms.getRoom.mockResolvedValue({ ...sampleRoom(), equipmentTypeIds: ['e1'], seatingArrangements: [] })

    renderComponent()

    expect(await screen.findByText('Beamer')).toBeInTheDocument()
    expect(screen.getByText('Sitzordnungen').nextElementSibling).toHaveTextContent('keine Angabe')
  })

  it('shows "Weitere Reservierungen" only to users who manage other bookings', async () => {
    const other = {
      id: 'o1', roomId: 'room-1', roomName: 'Room 101', startTime: '2026-10-01T10:00:00Z', endTime: '2026-10-01T11:00:00Z',
      status: 'RESERVED' as const, seatingArrangement: null, expectedAttendees: null, additionalEquipment: [],
      createdBy: null, reservedFor: null, createdAt: null, ownedByMe: false,
    }
    reservations.listRoomReservations.mockResolvedValue([other])
    rooms.getRoom.mockResolvedValue(sampleRoom())
    const { unmount } = renderComponent()
    await screen.findByText('Room 101')
    expect(screen.queryByRole('heading', { name: 'Weitere Reservierungen' })).not.toBeInTheDocument()
    unmount()

    mode.permissions = ['READ', 'RESERVE', 'OTHER_RESERVATION_MANAGE']
    renderComponent()
    expect(await screen.findByRole('heading', { name: 'Weitere Reservierungen' })).toBeInTheDocument()
  })

  it('renders reservations list in room detail page', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    reservations.listRoomReservations.mockResolvedValue([
      {
        id: 'res-1',
        roomId: 'room-1',
        roomName: 'Room 101',
        startTime: '2026-10-01T10:00:00Z',
        endTime: '2026-10-01T11:00:00Z',
        status: 'RESERVED',
        seatingArrangement: { id: SEATING_ID, name: 'Theater', maxCapacity: 40 },
        expectedAttendees: 25,
        additionalEquipment: [],
        note: null,
        createdBy: 'Alice Bob',
        reservedFor: 'Alice Bob',
        createdAt: '2026-09-19T09:00:00Z',
        ownedByMe: true,
      },
    ])

    renderComponent()

    expect((await screen.findAllByText(/Alice Bob/)).length).toBeGreaterThanOrEqual(1)
    expect(screen.getByText('Reserviert')).toBeInTheDocument()
  })

  it('shows whether the room is barrier-free reachable', async () => {
    rooms.getRoom.mockResolvedValue({ ...sampleRoom(), barrierFreeReachable: true })

    renderComponent()

    expect(await screen.findByText('Barrierefrei erreichbar: Ja')).toBeInTheDocument()
  })

  it('shows "Nein" for a room that is not barrier-free reachable', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent()

    expect(await screen.findByText('Barrierefrei erreichbar: Nein')).toBeInTheDocument()
  })

  const start = new Date(2026, 9, 5, 11, 0)
  const end = new Date(2026, 9, 5, 12, 0)
  const prefillUrl = `/rooms/room-1?start=${encodeURIComponent(start.toISOString())}&end=${encodeURIComponent(end.toISOString())}`

  it('opens the booking form pre-filled when the URL carries a search window', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent(prefillUrl)

    expect(await screen.findByLabelText(/beginn/i)).toHaveValue('2026-10-05T11:00')
    expect(screen.getByLabelText(/^ende$/i)).toHaveValue('2026-10-05T12:00')
  })

  it.each([
    ['partial parameters', `/rooms/room-1?start=${encodeURIComponent(start.toISOString())}`],
    ['invalid dates', '/rooms/room-1?start=nope&end=also-nope'],
    ['an end before the start', `/rooms/room-1?start=${encodeURIComponent(end.toISOString())}&end=${encodeURIComponent(start.toISOString())}`],
  ])('shows an empty booking form for %s', async (_case, url) => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent(url)

    expect(await screen.findByLabelText(/beginn/i)).toHaveValue('')
  })

  it('never opens the booking form for a deactivated room', async () => {
    rooms.getRoom.mockResolvedValue({ ...sampleRoom(), status: 'DEACTIVATED' })

    renderComponent(prefillUrl)

    expect(await screen.findByText('Room 101')).toBeInTheDocument()
    expect(screen.queryByLabelText(/beginn/i)).not.toBeInTheDocument()
  })

  it('submits the pre-filled, possibly edited window', async () => {
    const user = userEvent.setup()
    rooms.getRoom.mockResolvedValue(sampleRoom())
    reservations.createReservation.mockResolvedValue({
      id: 'res-9',
      roomId: 'room-1',
      roomName: 'Room 101',
      startTime: start.toISOString(),
      endTime: end.toISOString(),
      status: 'RESERVED',
      seatingArrangement: { id: SEATING_ID, name: 'Theater', maxCapacity: 40 },
      expectedAttendees: 10,
      additionalEquipment: [],
      note: null,
      createdBy: 'Alice',
      reservedFor: 'Jane Doe',
      createdAt: start.toISOString(),
      ownedByMe: true,
    })

    renderComponent(prefillUrl)
    const endInput = await screen.findByLabelText(/^ende$/i)
    await user.clear(endInput)
    await user.type(endInput, '2026-10-05T12:30')
    await user.type(screen.getByLabelText(/teilnehmende/i), '10')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')
    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    expect(reservations.createReservation).toHaveBeenCalledWith(
      'room-1',
      expect.objectContaining({
        startTime: start.toISOString(),
        endTime: new Date(2026, 9, 5, 12, 30).toISOString(),
      }),
    )
  })

  describe('"Direkt einchecken?" after the booking (feature 029)', () => {
    const saved = {
      id: 'res-9', roomId: 'room-1', roomName: 'Room 101', startTime: start.toISOString(), endTime: end.toISOString(),
      status: 'RESERVED' as const, seatingArrangement: { id: SEATING_ID, name: 'Theater', maxCapacity: 40 },
      expectedAttendees: 10, additionalEquipment: [], note: null, createdBy: 'Alice', reservedFor: 'Jane Doe',
      createdAt: start.toISOString(), ownedByMe: true,
    }

    async function bookFrom(url: string) {
      const user = userEvent.setup()
      rooms.getRoom.mockResolvedValue(sampleRoom())
      reservations.createReservation.mockResolvedValue(saved)
      renderComponent(url)
      await user.type(await screen.findByLabelText(/teilnehmende/i), '10')
      await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))
      return user
    }

    it('asks right after the booking, moves the focus to the question and checks in on request', async () => {
      reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })
      reservations.activateReservation.mockResolvedValue({ ...saved, status: 'ACTIVE' })
      roomStatus.getRoomStatus.mockResolvedValue({
        roomId: 'room-1', status: 'OCCUPIED', lastPresenceAt: null,
        devices: { lighting: true, ventilation: true, door: 'UNLOCKED' },
      })

      const user = await bookFrom(prefillUrl)

      const heading = await screen.findByRole('heading', { name: 'Direkt einchecken?' })
      expect(heading).toHaveFocus()
      expect(reservations.getReservationCheckInState).toHaveBeenCalledWith('res-9')
      await user.click(screen.getByRole('button', { name: 'Jetzt einchecken' }))
      expect(reservations.activateReservation).toHaveBeenCalledWith('res-9', undefined)
      expect(await screen.findByText('Licht an')).toBeInTheDocument()
    })

    it.each(['qr', 'nfc'])('stores the %s method when the booking came from the check-in page', async (via) => {
      reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })
      reservations.activateReservation.mockResolvedValue({ ...saved, status: 'ACTIVE' })
      roomStatus.getRoomStatus.mockRejectedValue(new Error('offline'))

      const user = await bookFrom(`${prefillUrl}&via=${via}`)
      await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))

      expect(reservations.activateReservation).toHaveBeenCalledWith('res-9', via.toUpperCase())
    })

    it('ignores an unknown via value', async () => {
      reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })
      reservations.activateReservation.mockResolvedValue({ ...saved, status: 'ACTIVE' })
      roomStatus.getRoomStatus.mockRejectedValue(new Error('offline'))

      const user = await bookFrom(`${prefillUrl}&via=telepathy`)
      await user.click(await screen.findByRole('button', { name: 'Jetzt einchecken' }))

      expect(reservations.activateReservation).toHaveBeenCalledWith('res-9', undefined)
    })

    it('states from when check-in is possible instead of asking when the start is outside the window', async () => {
      reservations.getReservationCheckInState.mockResolvedValue({
        canCheckInNow: false, opensAt: '2026-10-05T08:50:00Z', detail: 'Der Check-in ist ab 10:50 Uhr möglich.',
      })

      await bookFrom(prefillUrl)

      expect(await screen.findByText(/Check-in ab \d\d:\d\d möglich/)).toBeInTheDocument()
      expect(screen.queryByRole('heading', { name: 'Direkt einchecken?' })).not.toBeInTheDocument()
    })

    it('"Später" removes the question', async () => {
      reservations.getReservationCheckInState.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })

      const user = await bookFrom(prefillUrl)
      await user.click(await screen.findByRole('button', { name: 'Später' }))

      expect(screen.queryByRole('heading', { name: 'Direkt einchecken?' })).not.toBeInTheDocument()
      expect(reservations.activateReservation).not.toHaveBeenCalled()
    })
  })

  it('opens an empty booking form for ?book=true', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent('/rooms/room-1?book=true')

    expect(await screen.findByLabelText(/beginn/i)).toHaveValue('')
    expect(screen.getByLabelText(/^ende$/i)).toHaveValue('')
  })

  it('opens the booking form pre-filled for ?book=true with a window', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())

    renderComponent(`${prefillUrl}&book=true`)

    expect(await screen.findByLabelText(/beginn/i)).toHaveValue('2026-10-05T11:00')
  })

  it('never opens the booking form via ?book=true for a deactivated room', async () => {
    rooms.getRoom.mockResolvedValue({ ...sampleRoom(), status: 'DEACTIVATED' })

    renderComponent('/rooms/room-1?book=true')

    expect(await screen.findByText('Room 101')).toBeInTheDocument()
    expect(screen.queryByLabelText(/beginn/i)).not.toBeInTheDocument()
  })

  it('offers printable check-in codes only in administration mode', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    const { unmount } = renderComponent()
    await screen.findByText('Room 101')
    expect(screen.queryByRole('heading', { name: 'Check-in-Codes' })).not.toBeInTheDocument()
    unmount()

    mode.adminMode = true
    const user = userEvent.setup()
    const print = vi.spyOn(window, 'print').mockImplementation(() => {})
    renderComponent()

    const section = await screen.findByRole('region', { name: 'Check-in-Codes' })
    expect(await within(section).findByRole('img', { name: 'QR-Code für den Check-in in Room 101' })).toBeInTheDocument()
    await user.click(within(section).getByRole('button', { name: 'Drucken' }))
    expect(print).toHaveBeenCalled()
  })

  it('offers the NFC link for writing onto a tag in administration mode', async () => {
    mode.adminMode = true
    rooms.getRoom.mockResolvedValue(sampleRoom())
    const user = userEvent.setup()
    // After setup(): user-event installs its own clipboard, which this replaces.
    const writeText = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true })
    renderComponent()

    const section = await screen.findByRole('region', { name: 'Check-in-Codes' })
    const nfcLink = `${window.location.origin}/rooms/room-1/check-in?method=nfc`
    expect(within(section).getByText(nfcLink)).toBeInTheDocument()
    await user.click(within(section).getByRole('button', { name: 'NFC-Link kopieren' }))
    expect(writeText).toHaveBeenCalledWith(nfcLink)
    expect(await within(section).findByText('Kopiert')).toBeInTheDocument()
  })

  it('shows the stored latest presence to administrators without a click', async () => {
    mode.adminMode = true
    rooms.getRoom.mockResolvedValue(sampleRoom())
    roomStatus.getRoomStatus.mockResolvedValue({
      roomId: 'room-1', status: 'OCCUPIED', devices: { lighting: true, ventilation: true, door: 'UNLOCKED' },
      lastPresenceAt: '2026-10-09T07:59:00Z',
    })
    renderComponent()

    const time = new Date('2026-10-09T07:59:00Z').toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
    expect(await screen.findByText(`Zuletzt Bewegung erkannt: ${time}`)).toBeInTheDocument()
    expect(roomStatus.getRoomStatus).toHaveBeenCalledWith('room-1')
  })

  it('does not load the room status for regular users', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    renderComponent()
    await screen.findByText('Room 101')
    expect(roomStatus.getRoomStatus).not.toHaveBeenCalled()
  })

  it('opens device control as a popup and closes it again', async () => {
    rooms.getRoom.mockResolvedValue(sampleRoom())
    reservations.listRoomReservations.mockResolvedValue([{
      id: 'b1', roomId: 'room-1', roomName: 'Room 101', startTime: '2026-10-01T10:00:00Z',
      endTime: '2026-10-01T11:00:00Z', status: 'ACTIVE', seatingArrangement: null, expectedAttendees: null,
      additionalEquipment: [], createdBy: null, reservedFor: null, createdAt: null, ownedByMe: true,
    }])
    roomDevices.getRoomDeviceControls.mockResolvedValue({
      roomId: 'room-1', reservationId: 'b1',
      devices: [{ kind: 'LIGHTING', enabled: true, state: true, updatedAt: '2026-10-10T08:00:00Z' }],
    })
    const user = userEvent.setup()
    renderComponent()

    await user.click(await screen.findByRole('button', { name: 'Geräte steuern' }))
    const dialog = screen.getByRole('dialog', { name: 'Gerätesteuerung – Room 101' })
    expect(await within(dialog).findByRole('heading', { name: 'Beleuchtung' })).toBeInTheDocument()
    expect(roomDevices.getRoomDeviceControls).toHaveBeenCalledWith('room-1')

    await user.click(within(dialog).getByRole('button', { name: 'Schließen' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Geräte steuern' }))
    expect(screen.getByRole('dialog')).toBeInTheDocument()
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })
})
