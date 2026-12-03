import { describe, expect, it, vi } from 'vitest'
import { apiRequest } from './client'
import { activateReservation, getReservationCheckInState } from './reservations'

vi.mock('./client', () => ({ apiRequest: vi.fn() }))
const request = vi.mocked(apiRequest)

describe('reservation check-in API (feature 029)', () => {
  it('activates without a body when no method is given (in-app check-in)', async () => {
    request.mockResolvedValue({})
    await activateReservation('res-1')
    expect(request).toHaveBeenCalledWith('/api/reservations/res-1/activate', { method: 'POST' })
  })

  it.each(['QR', 'NFC'] as const)('sends %s as the check-in method', async (method) => {
    request.mockResolvedValue({})
    await activateReservation('res-1', method)
    expect(request).toHaveBeenCalledWith('/api/reservations/res-1/activate',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ method }) }))
  })

  it('loads whether a booking can be checked in now', async () => {
    request.mockResolvedValue({ canCheckInNow: true, opensAt: null, detail: null })
    await expect(getReservationCheckInState('res-1')).resolves.toEqual({ canCheckInNow: true, opensAt: null, detail: null })
    expect(request).toHaveBeenCalledWith('/api/reservations/res-1/check-in-state')
  })
})
