import { useEffect, useState } from 'react'
import type { DoorSignData } from '../types/doorSign'

export type DoorSignFeedState =
  | { status: 'loading' }
  | { status: 'ready'; sign: DoorSignData }
  | { status: 'error'; error: unknown }

const REFRESH_MS = 60_000

/** Loads the door sign and refreshes it every minute; a failed refresh keeps the last sign on screen. */
export function useDoorSignFeed(load: (() => Promise<DoorSignData>) | null, key: string): DoorSignFeedState {
  const [state, setState] = useState<{ key: string; value: DoorSignFeedState }>({ key: '', value: { status: 'loading' } })

  useEffect(() => {
    if (!load) return
    let ignore = false
    const run = () => {
      load().then(
        (sign) => { if (!ignore) setState({ key, value: { status: 'ready', sign } }) },
        (error) => {
          if (ignore) return
          setState((old) => (old.key === key && old.value.status === 'ready' ? old : { key, value: { status: 'error', error } }))
        },
      )
    }
    run()
    const timer = window.setInterval(run, REFRESH_MS)
    return () => { ignore = true; window.clearInterval(timer) }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key])

  return state.key === key ? state.value : { status: 'loading' }
}
