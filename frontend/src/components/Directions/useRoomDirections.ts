import { useEffect, useState } from 'react'
import { formatApiError } from '../../API/client'
import { getRoomDirections } from '../../API/directions'
import type { Directions } from '../../types/directions'

/** Loads the directions of a room again whenever the room or the accessible-only option changes. */
export function useRoomDirections(roomId: string, accessibleOnly: boolean) {
  const [loaded, setLoaded] = useState<{ key: string; directions: Directions }>()
  const [failed, setFailed] = useState<{ key: string; message: string }>()
  const key = `${roomId}|${accessibleOnly}`

  useEffect(() => {
    let active = true
    getRoomDirections(roomId, accessibleOnly)
      .then((directions) => active && setLoaded({ key, directions }))
      .catch((err: unknown) => active && setFailed({ key, message: formatApiError(err) }))
    return () => { active = false }
  }, [roomId, accessibleOnly, key])

  return {
    directions: loaded?.key === key ? loaded.directions : undefined,
    error: failed?.key === key ? failed.message : undefined,
  }
}
