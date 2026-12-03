import { useEffect, useState } from 'react'
import { ApiError } from '../API/client'
import { MAX_RETRY_AFTER_SECONDS } from '../components/FloorDisplay/floorDisplayLogic'
import type { FloorDisplayFeed } from '../types/floorDisplay'

export type FloorDisplayFeedState =
  | { status: 'loading' }
  | { status: 'ready'; feed: FloorDisplayFeed; offline: boolean }
  | { status: 'unauthorized' }
  | { status: 'error' }

export const FLOOR_REFRESH_MS = 60_000

/** Seconds to wait before the next load: the configured interval, or after a 429 at least the server's Retry-After (capped). */
function nextDelaySeconds(error: unknown, refreshSeconds: number): number {
  if (error instanceof ApiError && error.status === 429 && error.retryAfterSeconds) {
    return Math.min(MAX_RETRY_AFTER_SECONDS, Math.max(refreshSeconds, error.retryAfterSeconds))
  }
  return refreshSeconds
}

/**
 * Loads the floor feed and refreshes it every `refreshSeconds` (default one minute; features 027 and 030). A failed refresh keeps the last data on screen
 * and sets `offline`; a 401 (token revoked) discards the data at once but keeps polling, so a renewed token works
 * after a reload only, while a temporary error recovers on its own. The next load is scheduled when the previous one has
 * finished, so errors never shorten the interval; an HTTP 429 waits at least as long as the server's Retry-After.
 */
export function useFloorDisplayFeed(
  load: (() => Promise<FloorDisplayFeed>) | null,
  key: string,
  refreshSeconds: number = FLOOR_REFRESH_MS / 1000,
): FloorDisplayFeedState {
  const [state, setState] = useState<{ key: string; value: FloorDisplayFeedState }>({ key: '', value: { status: 'loading' } })

  useEffect(() => {
    if (!load) return
    let ignore = false
    let timer: number | undefined
    const schedule = (error?: unknown) => {
      if (!ignore) timer = window.setTimeout(run, nextDelaySeconds(error, refreshSeconds) * 1000)
    }
    const run = () => {
      load().then(
        (feed) => {
          if (ignore) return
          setState({ key, value: { status: 'ready', feed, offline: false } })
          schedule()
        },
        (error: unknown) => {
          if (ignore) return
          if (error instanceof ApiError && error.status === 401) {
            setState({ key, value: { status: 'unauthorized' } })
          } else {
            setState((old) => {
              if (old.key === key && old.value.status === 'ready') return { key, value: { ...old.value, offline: true } }
              return { key, value: { status: 'error' } }
            })
          }
          schedule(error)
        },
      )
    }
    run()
    return () => { ignore = true; window.clearTimeout(timer) }
    // The loader is derived from the key (the token), so it only needs to be read again when the key changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, refreshSeconds])

  return state.key === key ? state.value : { status: 'loading' }
}
