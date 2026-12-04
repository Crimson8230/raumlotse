import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import { ReservationForm } from './ReservationForm'
import { ApiError } from '../../API/client'
import * as reservationsApi from '../../API/reservations'
import type { Room } from '../../types/room'
import type { Reservation } from '../../types/reservation'

vi.mock('../../API/reservations')

let mockAuthState = {
  state: 'authenticated',
  user: { userId: 'user-1', displayName: 'Jane Doe' } as { userId: string; displayName: string } | null,
}

vi.mock('../../auth/useAuth', () => ({
  useAuth: () => mockAuthState,
}))

const reservations = vi.mocked(reservationsApi)
const SEAT_ONE_ID = '00000000-0000-4000-8000-000000000001'
const SEAT_TWO_ID = '00000000-0000-4000-8000-000000000002'
const EQUIPMENT_ONE_ID = '00000000-0000-4000-8000-000000000003'
const EQUIPMENT_TWO_ID = '00000000-0000-4000-8000-000000000004'

function sampleRoom(overrides: Partial<Room> = {}): Room {
  return {
    id: 'room-1',
    name: 'Room 101',
    building: { id: 'b1', name: 'Main Building', status: 'ACTIVE', hasElevator: false },
    floor: { id: 'f1', buildingId: 'b1', name: '1st Floor', status: 'ACTIVE', groundFloor: false, position: 0 },
    status: 'ACTIVE',
    version: 0,
    seatingArrangements: [
      { id: SEAT_ONE_ID, name: 'Theater', maxCapacity: 40 },
      { id: SEAT_TWO_ID, name: 'Classroom', maxCapacity: 20 },
    ],
    equipmentTypeIds: [],
    notBarrierFree: false,
    barrierFreeReachable: false,
    ...overrides,
  }
}

function sampleReservation(): Reservation {
  return {
    id: 'res-1',
    roomId: 'room-1',
    roomName: 'Room 101',
    startTime: '2026-10-01T10:00:00Z',
    endTime: '2026-10-01T11:30:00Z',
    status: 'RESERVED',
    seatingArrangement: { id: SEAT_ONE_ID, name: 'Theater', maxCapacity: 40 },
    expectedAttendees: 30,
    additionalEquipment: [],
    note: 'Department Sync',
    createdBy: 'Jane Doe',
    reservedFor: 'Jane Doe',
    eventTitle: 'Statistik I, Übung',
    createdAt: '2026-09-19T10:00:00Z',
    ownedByMe: true,
  }
}

beforeEach(() => {
  vi.resetAllMocks()
  reservations.getAvailableEquipment.mockResolvedValue([])
  mockAuthState = {
    state: 'authenticated',
    user: { userId: 'user-1', displayName: 'Jane Doe' },
  }
})

describe('ReservationForm', () => {
  it('pre-fills reservedFor input and shows the authenticated creator as read-only', async () => {
    mockAuthState = {
      state: 'authenticated',
      user: { userId: 'user-1', displayName: 'Max Mustermann' },
    }
    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
    const reservedForInput = screen.getByLabelText(/reserviert für|reserved for/i) as HTMLInputElement
    expect(reservedForInput).toBeInTheDocument()
    expect(reservedForInput.value).toBe('Max Mustermann')
    const bookedByInput = screen.getByLabelText(/gebucht von/i) as HTMLInputElement
    expect(bookedByInput).toHaveValue('Max Mustermann')
    expect(bookedByInput).toHaveAttribute('readonly')
  })

  it('allows overwriting reservedFor with custom text and submits it', async () => {
    const user = userEvent.setup()
    const onSaved = vi.fn()
    mockAuthState = {
      state: 'authenticated',
      user: { userId: 'user-1', displayName: 'Max Mustermann' },
    }
    reservations.createReservation.mockResolvedValue(sampleReservation())

    render(<ReservationForm room={sampleRoom()} onSaved={onSaved} />)

    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '30')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')

    const reservedForInput = screen.getByLabelText(/reserviert für|reserved for/i)
    await user.clear(reservedForInput)
    await user.type(reservedForInput, 'Projektgruppe Web')

    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    await waitFor(() => {
      expect(reservations.createReservation).toHaveBeenCalledWith('room-1', expect.objectContaining({
        seatingArrangementId: SEAT_ONE_ID,
        expectedAttendees: 30,
        reservedFor: 'Projektgruppe Web',
      }))
    })
  })

  it('validates that reservedFor is mandatory and non-blank', async () => {
    const user = userEvent.setup()
    mockAuthState = {
      state: 'authenticated',
      user: { userId: 'user-1', displayName: 'Max Mustermann' },
    }

    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)

    const reservedForInput = screen.getByLabelText(/reserviert für|reserved for/i)
    await user.clear(reservedForInput)

    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '30')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')

    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    expect(await screen.findByText(/reserviert für ist ein pflichtfeld|reserved for is required/i)).toBeInTheDocument()
    expect(reservations.createReservation).not.toHaveBeenCalled()
  })

  it('displays an authentication prompt when visitor is unauthenticated', async () => {
    mockAuthState = {
      state: 'anonymous',
      user: null,
    }

    render(
      <MemoryRouter>
        <ReservationForm room={sampleRoom()} onSaved={vi.fn()} />
      </MemoryRouter>,
    )

    expect(screen.getByText(/bitte melden sie sich an|anmelden to make a reservation/i)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /reservierung bestätigen/i })).not.toBeInTheDocument()
  })

  it('renders form inputs and auto-selects layout when room has only one arrangement', async () => {
    const singleLayoutRoom = sampleRoom({
      seatingArrangements: [{ id: SEAT_ONE_ID, name: 'Theater', maxCapacity: 40 }],
    })

    render(<ReservationForm room={singleLayoutRoom} onSaved={vi.fn()} />)

    expect(screen.getByLabelText(/beginn/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/^ende$/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/teilnehmende/i)).toBeInTheDocument()
    expect(screen.getByLabelText(/reserviert für|reserved for/i)).toBeInTheDocument()

    const select = screen.getByLabelText(/sitzordnung/i) as HTMLSelectElement
    expect(select.value).toBe(SEAT_ONE_ID)
  })

  it('validates attendee count against chosen seating arrangement capacity', async () => {
    const user = userEvent.setup()
    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)

    const attendeesInput = screen.getByLabelText(/teilnehmende/i)
    const select = screen.getByLabelText(/sitzordnung/i)

    await user.selectOptions(select, SEAT_TWO_ID) // maxCapacity: 20
    await user.type(attendeesInput, '25')

    const submitBtn = screen.getByRole('button', { name: /reservierung bestätigen/i })
    await user.click(submitBtn)

    expect(await screen.findByText(/überschreitet die kapazität der sitzordnung \(20\)/i)).toBeInTheDocument()
    expect(reservations.createReservation).not.toHaveBeenCalled()
  })

  it('submits valid reservation and triggers onSaved', async () => {
    const user = userEvent.setup()
    const onSaved = vi.fn()
    const res = sampleReservation()
    reservations.createReservation.mockResolvedValue(res)

    render(<ReservationForm room={sampleRoom()} onSaved={onSaved} />)

    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '30')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')
    const reservedForInput = screen.getByLabelText(/reserviert für|reserved for/i)
    await user.clear(reservedForInput)
    await user.type(reservedForInput, 'Jane Doe')
    await user.type(screen.getByLabelText(/notizen/i), 'Department Sync')

    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    await waitFor(() => {
      expect(reservations.createReservation).toHaveBeenCalledWith('room-1', expect.objectContaining({
        seatingArrangementId: SEAT_ONE_ID,
        expectedAttendees: 30,
        reservedFor: 'Jane Doe',
        note: 'Department Sync',
      }))
      expect(onSaved).toHaveBeenCalledWith(res)
    })
  })

  it('renders available equipment checkboxes and passes selected equipment on submit', async () => {
    const user = userEvent.setup()
    const onSaved = vi.fn()
    reservations.getAvailableEquipment.mockResolvedValue([
      { id: EQUIPMENT_ONE_ID, name: 'Microphone', status: 'ACTIVE' },
      { id: EQUIPMENT_TWO_ID, name: 'Projector', status: 'ACTIVE' },
    ])
    reservations.createReservation.mockResolvedValue(sampleReservation())

    render(<ReservationForm room={sampleRoom()} onSaved={onSaved} />)

    expect(await screen.findByLabelText('Microphone')).toBeInTheDocument()
    expect(screen.getByLabelText('Projector')).toBeInTheDocument()

    await user.click(screen.getByLabelText('Microphone'))

    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '30')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')

    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    await waitFor(() => {
      expect(reservations.createReservation).toHaveBeenCalledWith('room-1', expect.objectContaining({
        additionalEquipmentTypeIds: [EQUIPMENT_ONE_ID],
      }))
    })
  })

  it('displays empty notice when no additional equipment is available', async () => {
    reservations.getAvailableEquipment.mockResolvedValue([])

    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)

    expect(
      await screen.findByText(/die gesamte katalogausstattung ist in diesem raum bereits vorhanden/i),
    ).toBeInTheDocument()
  })

  it('displays conflict message and link to /rooms when booking conflicts with an existing reservation', async () => {
    const user = userEvent.setup()
    reservations.createReservation.mockRejectedValue(
      new ApiError(409, {
        status: 409,
        title: 'Conflict',
        detail: 'Scheduling conflict: The room is already reserved during this time.',
        code: 'ROOM_UNAVAILABLE',
      }),
    )

    render(
      <MemoryRouter>
        <ReservationForm room={sampleRoom()} onSaved={vi.fn()} />
      </MemoryRouter>,
    )

    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '30')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')

    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    const message = await screen.findByText(/scheduling conflict/i)
    expect(message.closest('.feedback-conflict')).not.toBeNull()
    // The conflict is also marked on the Beginn/Ende fields.
    expect(screen.getAllByText('Zeitraum nicht verfügbar')).toHaveLength(2)

    const link = screen.getByRole('link', { name: /andere räume suchen/i })
    expect(link).toBeInTheDocument()
    expect(link).toHaveAttribute('href', '/rooms')
  })

  it('pre-fills start and end from ISO props as local datetime values that stay editable', async () => {
    const user = userEvent.setup()
    const start = new Date(2026, 9, 5, 11, 0)
    const end = new Date(2026, 9, 5, 12, 30)

    render(
      <ReservationForm
        room={sampleRoom()}
        onSaved={vi.fn()}
        initialStartTime={start.toISOString()}
        initialEndTime={end.toISOString()}
      />,
    )

    const startInput = screen.getByLabelText(/beginn/i)
    expect(startInput).toHaveValue('2026-10-05T11:00')
    expect(screen.getByLabelText(/^ende$/i)).toHaveValue('2026-10-05T12:30')

    await user.clear(startInput)
    await user.type(startInput, '2026-10-05T11:15')
    expect(startInput).toHaveValue('2026-10-05T11:15')
  })

  it('leaves start and end empty without pre-fill props', () => {
    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)

    expect(screen.getByLabelText(/beginn/i)).toHaveValue('')
    expect(screen.getByLabelText(/^ende$/i)).toHaveValue('')
  })

  it('starts E-Mail-Benachrichtigung unchecked and submits its final visible value', async () => {
    const user = userEvent.setup()
    reservations.createReservation.mockResolvedValue(sampleReservation())
    const { unmount } = render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
    const checkbox = screen.getByRole('checkbox', { name: 'E-Mail-Benachrichtigung' })
    const submit = screen.getByRole('button', { name: /reservierung bestätigen/i })
    expect(checkbox).not.toBeChecked()
    expect(checkbox.compareDocumentPosition(submit) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()

    await user.click(checkbox)
    await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
    await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
    await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
    await user.type(screen.getByLabelText(/teilnehmende/i), '4')
    await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I, Übung')
    await user.click(submit)

    await waitFor(() => expect(reservations.createReservation).toHaveBeenCalledWith(
      'room-1', expect.objectContaining({ emailNotification: true }),
    ))

    unmount()
    render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
    expect(screen.getByRole('checkbox', { name: 'E-Mail-Benachrichtigung' })).not.toBeChecked()
  })
})

describe('ReservationForm fields and errors (feature 019)', () => {
  function renderForm() {
    return render(
      <MemoryRouter>
        <ReservationForm room={sampleRoom()} onSaved={vi.fn()} />
      </MemoryRouter>,
    )
  }

  it('marks required fields with the word "Pflichtfeld" and explains the marking once', () => {
    renderForm()
    expect(screen.getAllByText('Pflichtfeld').length).toBeGreaterThanOrEqual(4)
    expect(screen.getAllByText(/Pflichtfelder sind mit „Pflichtfeld“ gekennzeichnet/)).toHaveLength(1)
  })

  it('shows the submit as the only primary action', () => {
    renderForm()
    const primary = document.querySelectorAll('.btn-primary')
    expect(primary).toHaveLength(1)
    expect(primary[0]).toHaveTextContent('Reservierung bestätigen')
  })

  it('attaches a missing-time error to the start field with symbol and "Fehler:"', async () => {
    const user = userEvent.setup()
    renderForm()
    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    const start = screen.getByLabelText('Beginn')
    expect(start).toHaveAttribute('aria-invalid', 'true')
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Fehler:')
    expect(alert).toHaveTextContent('Beginn und Ende sind erforderlich.')
    expect(start.getAttribute('aria-describedby')).toContain(alert.id)
  })

  it('shows server field errors by their label and on the field, not by the technical name', async () => {
    const user = userEvent.setup()
    reservations.createReservation.mockRejectedValue(
      new ApiError(400, {
        title: 'Validation Failed',
        status: 400,
        detail: 'Ungültige Eingabe.',
        errors: [{ field: 'endTime', message: 'liegt außerhalb der Buchungszeiten' }],
      }),
    )
    renderForm()
    await user.type(screen.getByLabelText('Beginn'), '2026-10-01T10:00')
    await user.type(screen.getByLabelText('Ende'), '2026-10-01T11:00')
    await user.selectOptions(screen.getByLabelText('Sitzordnung'), SEAT_ONE_ID)
    await user.type(screen.getByLabelText('Teilnehmende'), '10')
    await user.type(screen.getByLabelText('Veranstaltung'), 'Statistik I, Übung')
    await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

    await waitFor(() => expect(screen.getByLabelText('Ende')).toHaveAttribute('aria-invalid', 'true'))
    expect(screen.queryByText(/endTime/)).not.toBeInTheDocument()
    expect(screen.getAllByText(/liegt außerhalb der Buchungszeiten/).length).toBeGreaterThanOrEqual(1)
  })

  describe('event title (feature 022)', () => {
    it('offers the field "Veranstaltung" with the public hint as its accessible description', () => {
      render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
      const field = screen.getByLabelText(/^veranstaltung/i)
      expect(field).toBeRequired()
      expect(field).toHaveAccessibleDescription(/öffentlich, keine Personennamen/)
      expect(screen.getByText('öffentlich, keine Personennamen')).toBeVisible()
    })

    it('refuses an empty title with a message at the field and saves nothing', async () => {
      const user = userEvent.setup()
      render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
      await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
      await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
      await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
      await user.type(screen.getByLabelText(/teilnehmende/i), '30')
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

      expect(await screen.findByText(/Veranstaltung ist ein Pflichtfeld/i)).toBeInTheDocument()
      expect(screen.getByLabelText(/^veranstaltung/i)).toBeInvalid()
      expect(reservations.createReservation).not.toHaveBeenCalled()
    })

    it('refuses a title of only spaces and one longer than 100 characters', async () => {
      const user = userEvent.setup()
      render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
      await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
      await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
      await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
      await user.type(screen.getByLabelText(/teilnehmende/i), '30')

      await user.type(screen.getByLabelText(/^veranstaltung/i), '   ')
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))
      expect(await screen.findByText(/Veranstaltung ist ein Pflichtfeld/i)).toBeInTheDocument()

      const field = screen.getByLabelText(/^veranstaltung/i)
      await user.clear(field)
      await user.type(field, 'a'.repeat(101))
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))
      expect(await screen.findByText(/höchstens 100 Zeichen/i)).toBeInTheDocument()
      expect(reservations.createReservation).not.toHaveBeenCalled()
    })

    it('shows a server error for the title on the title field', async () => {
      const user = userEvent.setup()
      reservations.createReservation.mockRejectedValue(
        new ApiError(400, {
          title: 'Validation Failed',
          status: 400,
          detail: 'Ungültige Eingabe.',
          errors: [{ field: 'eventTitle', message: 'darf keine Steuerzeichen oder Zeilenumbrüche enthalten' }],
        }),
      )
      render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
      await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
      await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
      await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
      await user.type(screen.getByLabelText(/teilnehmende/i), '30')
      await user.type(screen.getByLabelText(/^veranstaltung/i), 'Statistik I')
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

      await waitFor(() => expect(screen.getByLabelText(/^veranstaltung/i)).toHaveAttribute('aria-invalid', 'true'))
    })

    it('sends the trimmed title in the payload', async () => {
      const user = userEvent.setup()
      reservations.createReservation.mockResolvedValue(sampleReservation())
      render(<ReservationForm room={sampleRoom()} onSaved={vi.fn()} />)
      await user.type(screen.getByLabelText(/beginn/i), '2026-10-01T10:00')
      await user.type(screen.getByLabelText(/^ende$/i), '2026-10-01T11:30')
      await user.selectOptions(screen.getByLabelText(/sitzordnung/i), SEAT_ONE_ID)
      await user.type(screen.getByLabelText(/teilnehmende/i), '30')
      await user.type(screen.getByLabelText(/^veranstaltung/i), '  Statistik I, Übung  ')
      await user.click(screen.getByRole('button', { name: /reservierung bestätigen/i }))

      await waitFor(() => expect(reservations.createReservation).toHaveBeenCalled())
      expect(reservations.createReservation.mock.calls[0][1]).toMatchObject({ eventTitle: 'Statistik I, Übung' })
    })
  })
})
