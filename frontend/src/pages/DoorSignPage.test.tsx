import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as doorSignApi from '../API/doorSign'
import { ApiError } from '../API/client'
import type { DoorSignData } from '../types/doorSign'
import DoorSignPage from './DoorSignPage'

vi.mock('../API/doorSign')
const api = vi.mocked(doorSignApi)

const sign: DoorSignData = {
  house: 'Haus A', floor: '2. OG', room: { id: 'r1', name: 'Raum 2.14' },
  current: { title: 'Statistik I', start: '2026-12-03T08:30:00Z', end: '2026-12-03T10:30:00Z' },
  next: null, day: [], neighbors: null, checkInUrl: 'https://d111111abcdef8.cloudfront.net/api/c/AbCdEf',
}

function renderAt(url: string) {
  return render(<MemoryRouter initialEntries={[url]}><DoorSignPage /></MemoryRouter>)
}

beforeEach(() => vi.resetAllMocks())
afterEach(() => vi.useRealTimers())

describe('DoorSignPage', () => {
  it('reads the token from the URL fragment and shows the sign of its room', async () => {
    api.getDoorSignByToken.mockResolvedValue(sign)
    renderAt('/display/sign#token=geheim')
    expect(await screen.findByRole('heading', { level: 1, name: 'Raum 2.14' })).toBeInTheDocument()
    expect(api.getDoorSignByToken).toHaveBeenCalledWith('geheim')
    expect(screen.getByText('Statistik I')).toBeInTheDocument()
  })

  it('never takes the token from the query string', async () => {
    renderAt('/display/sign?token=geheim')
    expect(await screen.findByRole('alert')).toHaveTextContent(/Kein Zugangstoken/)
    expect(api.getDoorSignByToken).not.toHaveBeenCalled()
  })

  it('says "nicht autorisiert" for a refused token and shows no room data', async () => {
    api.getDoorSignByToken.mockRejectedValue(new ApiError(401))
    renderAt('/display/sign#token=widerrufen')
    expect(await screen.findByRole('alert')).toHaveTextContent(/nicht autorisiert/i)
    expect(screen.queryByRole('heading', { level: 1, name: 'Raum 2.14' })).not.toBeInTheDocument()
  })

  it('keeps the last sign when a refresh fails and refreshes every minute', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    api.getDoorSignByToken.mockResolvedValueOnce(sign).mockRejectedValue(new Error('offline'))
    renderAt('/display/sign#token=t')
    expect(await screen.findByRole('heading', { level: 1, name: 'Raum 2.14' })).toBeInTheDocument()
    await vi.advanceTimersByTimeAsync(61_000)
    await waitFor(() => expect(api.getDoorSignByToken).toHaveBeenCalledTimes(2))
    expect(screen.getByRole('heading', { level: 1, name: 'Raum 2.14' })).toBeInTheDocument()
  })
})
