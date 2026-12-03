import { useCallback, useEffect, useState } from 'react'
import { formatApiError } from '../../API/client'
import { listMapFloorDisplays } from '../../API/floorDisplay'
import type { MapFloorDisplays } from '../../types/floorDisplay'

/** Floor displays of one map (placed and not yet placed); `reload` fetches them again. Only while `enabled`. */
export function useMapFloorDisplays(mapId: string | undefined, enabled: boolean) {
  const [loaded, setLoaded] = useState<{ mapId: string; data: MapFloorDisplays }>()
  const [error, setError] = useState<string>()
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    if (!enabled || !mapId) return
    let active = true
    listMapFloorDisplays(mapId)
      .then((data) => {
        if (!active) return
        setError(undefined)
        setLoaded({ mapId, data })
      })
      .catch((err: unknown) => active && setError(formatApiError(err)))
    return () => { active = false }
  }, [mapId, enabled, reloadKey])

  const reload = useCallback(() => setReloadKey((key) => key + 1), [])
  return { displays: enabled && loaded && loaded.mapId === mapId ? loaded.data : undefined, error, reload }
}
