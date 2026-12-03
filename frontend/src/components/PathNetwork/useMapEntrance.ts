import { useCallback, useEffect, useState } from 'react'
import { formatApiError } from '../../API/client'
import { getEntrance } from '../../API/entrance'
import type { Entrance } from '../../types/directions'

/** The entrance on one map (null: none there); `reload` fetches it again. Only while `enabled`. */
export function useMapEntrance(mapId: string | undefined, enabled: boolean) {
  const [loaded, setLoaded] = useState<{ mapId: string; entrance: Entrance | null }>()
  const [error, setError] = useState<string>()
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    if (!enabled || !mapId) return
    let active = true
    getEntrance(mapId)
      .then((entrance) => {
        if (!active) return
        setError(undefined)
        setLoaded({ mapId, entrance })
      })
      .catch((err: unknown) => active && setError(formatApiError(err)))
    return () => { active = false }
  }, [mapId, enabled, reloadKey])

  const reload = useCallback(() => setReloadKey((key) => key + 1), [])
  return { entrance: enabled && loaded && loaded.mapId === mapId ? loaded.entrance : undefined, error, reload }
}
