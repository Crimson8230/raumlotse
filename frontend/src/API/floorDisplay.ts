import { ApiError, apiRequest } from './client'
import { floorDisplayFeedSchema, type FloorDisplayFeed, type MapFloorDisplays } from '../types/floorDisplay'
import type { Position } from '../types/map'

/** Floor display feed by display token for kiosk browsers: no session, the token travels in a header, never in the URL. */
export async function getFloorDisplayByToken(token: string): Promise<FloorDisplayFeed> {
  const response = await fetch('/api/floor-display', {
    headers: { Authorization: `Bearer ${token}` },
    credentials: 'omit',
    cache: 'no-store',
  })
  if (!response.ok) throw new ApiError(response.status)
  return floorDisplayFeedSchema.parse(await response.json())
}

// Map layer (feature 027): placement and attachment of floor displays; reading needs READ, writing MAP_MANAGE.

export function listMapFloorDisplays(mapId: string): Promise<MapFloorDisplays> {
  return apiRequest<MapFloorDisplays>(`/api/maps/${encodeURIComponent(mapId)}/floor-displays`)
}

function base(mapId: string, displayId: string): string {
  return `/api/maps/${encodeURIComponent(mapId)}/floor-displays/${encodeURIComponent(displayId)}`
}

export function placeFloorDisplay(mapId: string, displayId: string, position: Position): Promise<void> {
  return apiRequest<void>(`${base(mapId, displayId)}/placement`, { method: 'PUT', body: JSON.stringify(position) })
}

export function removeFloorDisplayPlacement(mapId: string, displayId: string): Promise<void> {
  return apiRequest<void>(`${base(mapId, displayId)}/placement`, { method: 'DELETE' })
}

export function attachFloorDisplay(mapId: string, displayId: string, waypointId: string): Promise<void> {
  return apiRequest<void>(`${base(mapId, displayId)}/path-attachment`, {
    method: 'PUT',
    body: JSON.stringify({ waypointId }),
  })
}

export function detachFloorDisplay(mapId: string, displayId: string): Promise<void> {
  return apiRequest<void>(`${base(mapId, displayId)}/path-attachment`, { method: 'DELETE' })
}
