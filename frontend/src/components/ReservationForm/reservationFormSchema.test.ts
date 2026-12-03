import { describe, expect, it } from 'vitest'
import { reservationFormSchema } from './reservationFormSchema'

const validPayload = {
  startTime: '2026-10-05T10:00:00.000Z',
  endTime: '2026-10-05T11:00:00.000Z',
  seatingArrangementId: '00000000-0000-4000-8000-000000000001',
  expectedAttendees: 4,
  reservedFor: 'Projektgruppe Web',
  eventTitle: 'Statistik I, Übung',
  additionalEquipmentTypeIds: ['00000000-0000-4000-8000-000000000002'],
  emailNotification: false,
}

describe('reservationFormSchema', () => {
  it('accepts the complete contract payload', () => {
    expect(reservationFormSchema.safeParse(validPayload).success).toBe(true)
  })

  it.each([
    { seatingArrangementId: 'seat-1' },
    { additionalEquipmentTypeIds: ['eq-1'] },
    { emailNotification: 'true' },
    { emailNotification: undefined },
    { expectedAttendees: 1.5 },
    { expectedAttendees: 0 },
    { reservedFor: '' },
    { eventTitle: '' },
    { eventTitle: '   ' },
    { eventTitle: undefined },
    { eventTitle: 'a'.repeat(101) },
    { eventTitle: 'Zeile 1\nZeile 2' },
    { eventTitle: 'Tab\there' },
    { note: 'x'.repeat(2001) },
  ])('rejects manipulated payload %o', (override) => {
    expect(reservationFormSchema.safeParse({ ...validPayload, ...override }).success).toBe(false)
  })

  it('trims the event title and accepts exactly 100 characters', () => {
    const trimmed = reservationFormSchema.safeParse({ ...validPayload, eventTitle: '  Statistik I  ' })
    expect(trimmed.success && trimmed.data.eventTitle).toBe('Statistik I')
    expect(reservationFormSchema.safeParse({ ...validPayload, eventTitle: 'a'.repeat(100) }).success).toBe(true)
  })

  it('requires end to be strictly after start', () => {
    expect(reservationFormSchema.safeParse({ ...validPayload, endTime: validPayload.startTime }).success).toBe(false)
  })
})
