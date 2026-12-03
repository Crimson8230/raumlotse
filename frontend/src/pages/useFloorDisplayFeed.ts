import { useEffect, useState } from 'react'
import { ApiError } from '../API/client'
import type { FloorDisplayFeed } from '../types/floorDisplay'

export type FloorDisplayFeedState =
  | { status: 'loading' }
  | { status: 'ready'; feed: FloorDisplayFeed; offline: boolean }
  | { status: 'unauthorized' }
  | { status: 'error' }

export const FLOOR_REFRESH_MS = 60_000

/**
 * Loads the floor feed and refreshes it every minute (feature 027). A failed refresh keeps the last data on screen
 * and sets `offline`; a 401 (token revoked) discards the data at once but keeps polling, so a renewed token works
 * after a reload only, while a temporary error recovers on its own.
 */
export function useFloorDisplayFeed(load: (() => Promise<FloorDisplayFeed>) | null, key: string): FloorDisplayFeedState {
  const [state, setState] = useState<{ key: string; value: FloorDisplayFeedState }>({ key: '', value: { status: 'loading' } })

  useEffect(() => {
    if (!load) return
    let ignore = false
    const run = () => {
      load().then(
        (feed) => { if (!ignore) setState({ key, value: { status: 'ready', feed, offline: false } }) },
        (error: unknown) => {
          if (ignore) return
          if (error instanceof ApiError && error.status === 401) {
            setState({ key, value: { status: 'unauthorized' } })
            return
          }
          setState((old) => {
            if (old.key === key && old.value.status === 'ready') return { key, value: { ...old.value, offline: true } }
            return { key, value: { status: 'error' } }
          })
        },
      )
    }
    run()
    const timer = window.setInterval(run, FLOOR_REFRESH_MS)
    return () => { ignore = true; window.clearInterval(timer) }
    // The loader is derived from the key (the token), so it only needs to be read again when the key changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key])

  return state.key === key ? state.value : { status: 'loading' }
}
