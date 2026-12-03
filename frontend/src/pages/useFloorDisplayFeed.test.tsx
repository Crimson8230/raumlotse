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

  describe('refresh interval', () => {
    const start = async (load: () => Promise<FloorDisplayFeed>, seconds?: number) => {
      const hook = renderHook(() => useFloorDisplayFeed(load, 'k', seconds))
      await act(async () => { await vi.advanceTimersByTimeAsync(0) })
      return hook
    }
    const wait = (ms: number) => act(async () => { await vi.advanceTimersByTimeAsync(ms) })

    it('reloads after the configured interval and keeps the data', async () => {
      const load = vi.fn().mockResolvedValue(feed('eins'))
      const { result } = await start(load, 15)
      await wait(14_999)
      expect(load).toHaveBeenCalledTimes(1)
      await wait(1)
      expect(load).toHaveBeenCalledTimes(2)
      expect(result.current).toMatchObject({ status: 'ready', offline: false })
    })

    it('reloads every 60 seconds without a setting', async () => {
      const load = vi.fn().mockResolvedValue(feed('eins'))
      await start(load)
      await wait(59_999)
      expect(load).toHaveBeenCalledTimes(1)
      await wait(1)
      expect(load).toHaveBeenCalledTimes(2)
    })

    it('keeps the last data after a network error and tries again only at the regular interval', async () => {
      const load = vi.fn().mockResolvedValueOnce(feed('eins')).mockRejectedValueOnce(new Error('netz')).mockResolvedValue(feed('drei'))
      const { result } = await start(load, 15)
      await wait(15_000)
      expect(result.current).toMatchObject({ status: 'ready', offline: true })
      await wait(14_999)
      expect(load).toHaveBeenCalledTimes(2)
      await wait(1)
      expect(load).toHaveBeenCalledTimes(3)
      expect(result.current).toMatchObject({ status: 'ready', offline: false })
    })

    it.each([
      ['waits for Retry-After on 429', 90, 90_000],
      ['never waits less than the interval', 5, 15_000],
      ['uses the interval without Retry-After', undefined, 15_000],
      ['limits Retry-After to 300 seconds', 1000, 300_000],
    ])('%s', async (_name, retryAfter, expectedMs) => {
      const load = vi.fn().mockResolvedValueOnce(feed('eins'))
        .mockRejectedValueOnce(new ApiError(429, undefined, retryAfter))
        .mockResolvedValue(feed('drei'))
      const { result } = await start(load, 15)
      await wait(15_000)
      expect(load).toHaveBeenCalledTimes(2)
      expect(result.current).toMatchObject({ status: 'ready', offline: true })
      await wait(expectedMs - 1)
      expect(load).toHaveBeenCalledTimes(2)
      await wait(1)
      expect(load).toHaveBeenCalledTimes(3)
      await wait(15_000)
      expect(load).toHaveBeenCalledTimes(4)
    })

    it('keeps polling at the interval after a 401', async () => {
      const load = vi.fn().mockResolvedValueOnce(feed('eins')).mockRejectedValueOnce(new ApiError(401)).mockResolvedValue(feed('drei'))
      const { result } = await start(load, 15)
      await wait(15_000)
      expect(result.current.status).toBe('unauthorized')
      await wait(15_000)
      expect(load).toHaveBeenCalledTimes(3)
    })
  })
})
