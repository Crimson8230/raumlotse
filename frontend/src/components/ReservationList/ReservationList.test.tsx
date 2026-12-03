import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ReservationList } from './ReservationList'
import { formatDateTime, formatDateTimeRange } from '../../utils/date'
import * as reservationsApi from '../../API/reservations'
import type { Room } from '../../types/room'
import type { Reservation } from '../../types/reservation'

const mode = vi.hoisted(() => ({ adminMode: false, permissions: ['READ', 'OWN_RESERVATION_MANAGE'] as string[] }))
vi.mock('../../auth/useAdminMode', () => ({
  useAdminMode: () => ({ loading: false, failed: false, admin: mode.adminMode, adminMode: mode.adminMode,
    permissions: mode.permissions,
    setMode: vi.fn() }),
}))
vi.mock('../../API/reservations')

const reservations = vi.mocked(reservationsApi)

function sampleRoom(): Room {
  return {
    id: 'room-1',
    name: 'Room 101',
    building: { id: 'b1', name: 'Main', status: 'ACTIVE', hasElevator: false },
    floor: { id: 'f1', buildingId: 'b1', name: '1', status: 'ACTIVE', groundFloor: false, position: 0 },
    status: 'ACTIVE',
    version: 0,
    seatingArrangements: [{ id: 'sa-1', name: 'Theater', maxCapacity: 40 }],
    equipmentTypeIds: [],
    notBarrierFree: false,
    barrierFreeReachable: false,
  }
}

function sampleReservation(overrides: Partial<Reservation> = {}): Reservation {
  return {
    id: 'res-1',
    roomId: 'room-1',
    roomName: 'Room 101',
    startTime: '2026-10-01T09:00:00Z',
    endTime: '2026-10-01T11:00:00Z',
    status: 'RESERVED',
    seatingArrangement: { id: 'sa-1', name: 'Theater', maxCapacity: 40 },
    expectedAttendees: 20,
    additionalEquipment: [{ id: 'eq-1', name: 'Projector', status: 'ACTIVE' }],
    note: 'Initial note',
    createdBy: 'Prof. Smith',
    reservedFor: 'Team Alpha',
    eventTitle: 'Statistik I, Übung',
    createdAt: '2026-09-19T10:00:00Z',
    ownedByMe: true,
    ...overrides,
  }
}

beforeEach(() => {
  vi.resetAllMocks()
  mode.adminMode = false
  mode.permissions = ['READ', 'OWN_RESERVATION_MANAGE']
})

describe('ReservationList', () => {
  it('renders reservation schedule, status badge, audit info and equipment', async () => {
    const res = sampleReservation()
    reservations.listRoomReservations.mockResolvedValue([res])

    render(<ReservationList room={sampleRoom()} />)

    expect(await screen.findByText(/Prof\. Smith/)).toBeInTheDocument()
    expect(screen.getByText(/Team Alpha/)).toBeInTheDocument()
    expect(screen.getByText('Reserviert')).toBeInTheDocument()
    expect(screen.getByText(/Theater/)).toBeInTheDocument()
    expect(screen.getByText(/Projector/)).toBeInTheDocument()
    expect(screen.getByText(/Initial note/)).toBeInTheDocument()
    expect(
      screen.getByText(formatDateTimeRange(res.startTime, res.endTime)),
    ).toBeInTheDocument()
    expect(
      screen.getByText(new RegExp(`Erstellt:\\s+${formatDateTime(res.createdAt ?? '')}`)),
    ).toBeInTheDocument()
  })

  it('renders empty message when no reservations exist', async () => {
    reservations.listRoomReservations.mockResolvedValue([])

    render(<ReservationList room={sampleRoom()} />)

    expect(await screen.findByText(/keine reservierungen/i)).toBeInTheDocument()
  })

  it('allows activating a RESERVED booking', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'RESERVED' })
    reservations.listRoomReservations.mockResolvedValue([res])
    reservations.activateReservation.mockResolvedValue({ ...res, status: 'ACTIVE' })

    render(<ReservationList room={sampleRoom()} />)

    const activateBtn = await screen.findByRole('button', { name: /einchecken/i })
    await user.click(activateBtn)

    await waitFor(() => {
      expect(reservations.activateReservation).toHaveBeenCalledWith('res-1')
    })
  })

  it('shows an ACTIVE booking as in use', async () => {
    reservations.listRoomReservations.mockResolvedValue([sampleReservation({ status: 'ACTIVE' })])

    render(<ReservationList room={sampleRoom()} />)

    expect(await screen.findByText('In Nutzung')).toHaveClass('status-badge')
  })

  it('allows completing an ACTIVE booking', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'ACTIVE' })
    reservations.listRoomReservations.mockResolvedValue([res])
    reservations.completeReservation.mockResolvedValue({ ...res, status: 'COMPLETED' })

    render(<ReservationList room={sampleRoom()} />)

    const completeBtn = await screen.findByRole('button', { name: /abschließen/i })
    await user.click(completeBtn)

    await waitFor(() => {
      expect(reservations.completeReservation).toHaveBeenCalledWith('res-1')
    })
  })

  it('allows expiring a RESERVED booking', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'RESERVED' })
    reservations.listRoomReservations.mockResolvedValue([res])
    reservations.expireReservation.mockResolvedValue({ ...res, status: 'EXPIRED' })

    render(<ReservationList room={sampleRoom()} />)

    const expireBtn = await screen.findByRole('button', { name: /verfallen lassen/i })
    await user.click(expireBtn)

    await waitFor(() => {
      expect(reservations.expireReservation).toHaveBeenCalledWith('res-1')
    })
  })

  it('allows cancelling a RESERVED or ACTIVE booking', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'RESERVED' })
    reservations.listRoomReservations.mockResolvedValue([res])
    reservations.cancelReservation.mockResolvedValue({ ...res, status: 'CANCELLED' })

    render(<ReservationList room={sampleRoom()} />)

    const cancelBtn = await screen.findByRole('button', { name: /stornieren/i })
    await user.click(cancelBtn)

    await waitFor(() => {
      expect(reservations.cancelReservation).toHaveBeenCalledWith('res-1')
    })
  })

  it('hides operational buttons for terminal states (COMPLETED, EXPIRED, CANCELLED)', async () => {
    reservations.listRoomReservations.mockResolvedValue([
      sampleReservation({ id: 'res-c', status: 'COMPLETED' }),
      sampleReservation({ id: 'res-e', status: 'EXPIRED' }),
      sampleReservation({ id: 'res-x', status: 'CANCELLED' }),
    ])

    render(<ReservationList room={sampleRoom()} />)

    await screen.findByText('Abgeschlossen')
    expect(screen.getByText('Abgelaufen')).toBeInTheDocument()
    expect(screen.getByText('Storniert')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /einchecken/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /abschließen/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /verfallen lassen/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /bearbeiten/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /stornieren/i })).not.toBeInTheDocument()
  })

  it('allows editing metadata on a RESERVED booking', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'RESERVED', expectedAttendees: 20, note: 'Initial note' })
    reservations.listRoomReservations.mockResolvedValue([res])
    reservations.updateReservationMetadata.mockResolvedValue({
      ...res,
      expectedAttendees: 30,
      note: 'Updated note',
    })

    render(<ReservationList room={sampleRoom()} />)

    const editBtn = await screen.findByRole('button', { name: /bearbeiten/i })
    await user.click(editBtn)

    const attendeesInput = screen.getByLabelText(/teilnehmende bearbeiten/i)
    const noteInput = screen.getByLabelText(/notizen bearbeiten/i)
    const reservedForInput = screen.getByLabelText(/reserviert für|edit reserved for/i)

    await user.clear(attendeesInput)
    await user.type(attendeesInput, '30')
    await user.clear(noteInput)
    await user.type(noteInput, 'Updated note')
    await user.clear(reservedForInput)
    await user.type(reservedForInput, 'Neues Team')

    await user.click(screen.getByRole('button', { name: /speichern/i }))

    await waitFor(() => {
      expect(reservations.updateReservationMetadata).toHaveBeenCalledWith('res-1', {
        expectedAttendees: 30,
        note: 'Updated note',
        reservedFor: 'Neues Team',
        eventTitle: 'Statistik I, Übung',
      })
    })
  })

  it('validates that reservedFor is mandatory and non-blank when editing', async () => {
    const user = userEvent.setup()
    const res = sampleReservation({ status: 'RESERVED', reservedFor: 'Original Team' })
    reservations.listRoomReservations.mockResolvedValue([res])

    render(<ReservationList room={sampleRoom()} />)

    const editBtn = await screen.findByRole('button', { name: /bearbeiten/i })
    await user.click(editBtn)

    const reservedForInput = screen.getByLabelText(/reserviert für|edit reserved for/i)
    await user.clear(reservedForInput)

    await user.click(screen.getByRole('button', { name: /speichern/i }))

    expect(await screen.findByText(/reserviert für ist ein pflichtfeld|reserved for is required/i)).toBeInTheDocument()
    expect(reservations.updateReservationMetadata).not.toHaveBeenCalled()
  })

  it('rejects fractional attendee counts in the edit form', async () => {
    const user = userEvent.setup()
    reservations.listRoomReservations.mockResolvedValue([sampleReservation()])
    render(<ReservationList room={sampleRoom()} />)

    await user.click(await screen.findByRole('button', { name: /bearbeiten/i }))
    const attendeesInput = screen.getByLabelText(/teilnehmende bearbeiten/i)
    await user.clear(attendeesInput)
    await user.type(attendeesInput, '1.5')
    await user.click(screen.getByRole('button', { name: /speichern/i }))

    expect(await screen.findByText(/ganze zahl/i)).toBeInTheDocument()
    expect(reservations.updateReservationMetadata).not.toHaveBeenCalled()
  })

  describe('event title (feature 022)', () => {
    it('shows the event title of a booking', async () => {
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ eventTitle: 'Statistik I, Übung' })])
      render(<ReservationList room={sampleRoom()} />)
      expect(await screen.findByText('Statistik I, Übung')).toBeInTheDocument()
    })

    it('shows the title of somebody else\'s occupancy entry next to "Belegt" and no label without a title', async () => {
      const foreign = sampleReservation({
        id: 'res-foreign', ownedByMe: false, seatingArrangement: null, expectedAttendees: null, additionalEquipment: [],
        note: null, createdBy: null, reservedFor: null, createdAt: null, eventTitle: 'Gastvortrag Nachhaltigkeit',
      })
      const old = { ...foreign, id: 'res-old', eventTitle: null }
      reservations.listRoomReservations.mockResolvedValue([foreign, old])
      render(<ReservationList room={sampleRoom()} />)
      expect(await screen.findByText('Gastvortrag Nachhaltigkeit')).toBeInTheDocument()
      expect(screen.getAllByText('Belegt')).toHaveLength(2)
      expect(screen.queryByText(/Veranstaltung:/)).not.toBeInTheDocument()
    })

    it('renders markup in a title as plain text', async () => {
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ eventTitle: '<b>fett</b>' })])
      render(<ReservationList room={sampleRoom()} />)
      expect(await screen.findByText('<b>fett</b>')).toBeInTheDocument()
    })

    it('edits the title with the public hint and sends it', async () => {
      const user = userEvent.setup()
      const res = sampleReservation()
      reservations.listRoomReservations.mockResolvedValue([res])
      reservations.updateReservationMetadata.mockResolvedValue(res)
      render(<ReservationList room={sampleRoom()} />)

      await user.click(await screen.findByRole('button', { name: /bearbeiten/i }))
      const field = screen.getByLabelText(/^veranstaltung$/i)
      expect(field).toHaveValue('Statistik I, Übung')
      expect(field).toHaveAccessibleDescription(/öffentlich, keine Personennamen/)
      await user.clear(field)
      await user.type(field, '  Statistik II  ')
      await user.click(screen.getByRole('button', { name: /speichern/i }))

      await waitFor(() => expect(reservations.updateReservationMetadata).toHaveBeenCalled())
      expect(reservations.updateReservationMetadata.mock.calls[0][1]).toMatchObject({ eventTitle: 'Statistik II' })
    })

    it('refuses to clear the title when editing', async () => {
      const user = userEvent.setup()
      reservations.listRoomReservations.mockResolvedValue([sampleReservation()])
      render(<ReservationList room={sampleRoom()} />)

      await user.click(await screen.findByRole('button', { name: /bearbeiten/i }))
      await user.clear(screen.getByLabelText(/^veranstaltung$/i))
      await user.click(screen.getByRole('button', { name: /speichern/i }))

      expect(await screen.findByText(/Veranstaltung ist ein Pflichtfeld/i)).toBeInTheDocument()
      expect(reservations.updateReservationMetadata).not.toHaveBeenCalled()
    })

    it('opens an old booking without title with an empty field and blocks saving until one is entered', async () => {
      const user = userEvent.setup()
      const old = sampleReservation({ eventTitle: null })
      reservations.listRoomReservations.mockResolvedValue([old])
      reservations.updateReservationMetadata.mockResolvedValue(old)
      render(<ReservationList room={sampleRoom()} />)

      await user.click(await screen.findByRole('button', { name: /bearbeiten/i }))
      const field = screen.getByLabelText(/^veranstaltung$/i)
      expect(field).toHaveValue('')
      await user.click(screen.getByRole('button', { name: /speichern/i }))
      expect(await screen.findByText(/Veranstaltung ist ein Pflichtfeld/i)).toBeInTheDocument()
      expect(reservations.updateReservationMetadata).not.toHaveBeenCalled()

      await user.type(field, 'Nachgetragen')
      await user.click(screen.getByRole('button', { name: /speichern/i }))
      await waitFor(() => expect(reservations.updateReservationMetadata).toHaveBeenCalled())
    })
  })

  describe('ownership (feature 013)', () => {
    function redacted(): Reservation {
      return sampleReservation({
        id: 'res-other',
        seatingArrangement: null,
        expectedAttendees: null,
        additionalEquipment: [],
        note: null,
        createdBy: null,
        reservedFor: null,
        createdAt: null,
        ownedByMe: false,
      })
    }

    it('shows other users\' bookings as occupied without personal details or actions', async () => {
      reservations.listRoomReservations.mockResolvedValue([redacted()])

      render(<ReservationList room={sampleRoom()} />)

      expect(await screen.findByText('Belegt')).toBeInTheDocument()
      expect(screen.queryByText(/Booked by/)).not.toBeInTheDocument()
      expect(screen.queryByText(/Reserviert für/)).not.toBeInTheDocument()
      expect(screen.queryByRole('button')).not.toBeInTheDocument()
    })

    it('offers no actions for a visible booking owned by somebody else outside administration mode', async () => {
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ ownedByMe: false })])

      render(<ReservationList room={sampleRoom()} />)

      await screen.findByText(/Prof\. Smith/)
      expect(screen.queryByRole('button', { name: 'Stornieren' })).not.toBeInTheDocument()
    })

    it('offers the owner the actions in the user view', async () => {
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ ownedByMe: true })])

      render(<ReservationList room={sampleRoom()} />)

      expect(await screen.findByRole('button', { name: 'Stornieren' })).toBeInTheDocument()
    })

    it('lets administrators in administration mode manage other users\' bookings', async () => {
      mode.adminMode = true
      mode.permissions = ['READ', 'OWN_RESERVATION_MANAGE', 'OTHER_RESERVATION_MANAGE']
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ ownedByMe: false })])

      render(<ReservationList room={sampleRoom()} />)

      expect(await screen.findByRole('button', { name: 'Stornieren' })).toBeInTheDocument()
    })

    it('shows an earlier own booking to a READ-only viewer without management actions', async () => {
      mode.permissions = ['READ']
      reservations.listRoomReservations.mockResolvedValue([sampleReservation({ ownedByMe: true })])
      render(<ReservationList room={sampleRoom()} />)
      expect(await screen.findByText(/Team Alpha/)).toBeVisible()
      expect(screen.queryByRole('button', { name: 'Bearbeiten' })).not.toBeInTheDocument()
      expect(screen.queryByRole('button', { name: 'Stornieren' })).not.toBeInTheDocument()
    })

    it('fetches foreign details only when OTHER_RESERVATION_MANAGE is granted', async () => {
      mode.permissions = ['READ', 'OTHER_RESERVATION_MANAGE']
      reservations.listRoomReservations.mockResolvedValue([redacted()])
      reservations.getReservation.mockResolvedValue(sampleReservation({ id: 'res-other', ownedByMe: false }))
      render(<ReservationList room={sampleRoom()} />)
      await userEvent.click(await screen.findByRole('button', { name: 'Details anzeigen' }))
      expect(await screen.findByText(/Team Alpha/)).toBeVisible()
      expect(screen.getByRole('button', { name: 'Stornieren' })).toBeVisible()
      expect(reservations.getReservation).toHaveBeenCalledWith('res-other')
    })
  })
})

describe('ReservationList scope (feature 020)', () => {
  const own = () => sampleReservation({ id: 'own', ownedByMe: true, reservedFor: 'Eigene Gruppe' })
  const foreign = () => sampleReservation({ id: 'other', ownedByMe: false, reservedFor: 'Fremde Gruppe', createdBy: 'Dr. Fremd' })

  it('lists only own bookings for scope "mine", from the given reservations without fetching', () => {
    render(<ReservationList room={sampleRoom()} scope="mine" reservations={[own(), foreign()]} />)

    expect(screen.getByText(/Eigene Gruppe/)).toBeInTheDocument()
    expect(screen.queryByText(/Fremde Gruppe/)).not.toBeInTheDocument()
    expect(reservations.listRoomReservations).not.toHaveBeenCalled()
  })

  it('lists only foreign bookings for scope "managed"', () => {
    mode.permissions = ['READ', 'OWN_RESERVATION_MANAGE', 'OTHER_RESERVATION_MANAGE']

    render(<ReservationList room={sampleRoom()} scope="managed" reservations={[own(), foreign()]} />)

    expect(screen.getByText(/Fremde Gruppe/)).toBeInTheDocument()
    expect(screen.queryByText(/Eigene Gruppe/)).not.toBeInTheDocument()
  })

  it('shows its own empty text for scope "mine"', () => {
    render(<ReservationList room={sampleRoom()} scope="mine" reservations={[foreign()]} />)

    expect(screen.getByText('Sie haben in diesem Raum keine Buchungen.')).toBeInTheDocument()
  })

  it('asks the page to refresh after an action when reservations are given', async () => {
    const user = userEvent.setup()
    const onReservationChanged = vi.fn()
    reservations.cancelReservation.mockResolvedValue(own())

    render(<ReservationList room={sampleRoom()} scope="mine" reservations={[own()]} onReservationChanged={onReservationChanged} />)
    await user.click(screen.getByRole('button', { name: 'Stornieren' }))

    await waitFor(() => expect(onReservationChanged).toHaveBeenCalled())
    expect(reservations.listRoomReservations).not.toHaveBeenCalled()
  })
})

describe('ReservationList typography (feature 020)', () => {
  it('sets the time range of a booking in mono', async () => {
    reservations.listRoomReservations.mockResolvedValue([sampleReservation()])

    const { container } = render(<ReservationList room={sampleRoom()} />)

    await screen.findByText(/Prof\. Smith/)
    expect(container.querySelector('.reservation-time')).toHaveClass('mono')
  })
})
