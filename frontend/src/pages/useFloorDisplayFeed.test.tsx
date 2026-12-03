import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../API/client'
import type { FloorDisplayFeed } from '../types/floorDisplay'
import { FLOOR_REFRESH_MS, useFloorDisplayFeed } from './useFloorDisplayFeed'

const feed = (name: string): FloorDisplayFeed => ({
  buildingName: 'Haus A', floorName: 'EG', generatedAt: '2026-10-06T10:00:00Z',
  display: { name, pathStatus: 'OK' }, rooms: [],
})

describe('useFloorDisplayFeed', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => vi.useRealTimers())

  it('loads, refreshes every minute and keeps the last data when a refresh fails', async () => {
    const load = vi.fn()
      .mockResolvedValueOnce(feed('eins'))
      .mockRejectedValueOnce(new Error('netz'))
      .mockResolvedValueOnce(feed('drei'))
    const { result } = renderHook(() => useFloorDisplayFeed(load, 'k'))
    expect(result.current.status).toBe('loading')
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    expect(result.current).toMatchObject({ status: 'ready', offline: false })

    await act(async () => { await vi.advanceTimersByTimeAsync(FLOOR_REFRESH_MS) })
    expect(result.current).toMatchObject({ status: 'ready', offline: true })
    if (result.current.status === 'ready') expect(result.current.feed.display.name).toBe('eins')

    await act(async () => { await vi.advanceTimersByTimeAsync(FLOOR_REFRESH_MS) })
    expect(result.current).toMatchObject({ status: 'ready', offline: false })
    if (result.current.status === 'ready') expect(result.current.feed.display.name).toBe('drei')
  })

  it('discards the data on 401 and shows an error when nothing was ever loaded', async () => {
    const load = vi.fn().mockResolvedValueOnce(feed('eins')).mockRejectedValueOnce(new ApiError(401))
    const { result } = renderHook(() => useFloorDisplayFeed(load, 'k'))
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    await act(async () => { await vi.advanceTimersByTimeAsync(FLOOR_REFRESH_MS) })
    expect(result.current.status).toBe('unauthorized')

    const failing = vi.fn().mockRejectedValue(new Error('x'))
    const second = renderHook(() => useFloorDisplayFeed(failing, 'k2'))
    await act(async () => { await vi.advanceTimersByTimeAsync(0) })
    expect(second.result.current.status).toBe('error')
  })
})
