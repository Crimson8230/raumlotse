import { apiRequest } from './client'
import { entranceSchema, type Entrance } from '../types/directions'
import type { Position } from '../types/map'

function base(mapId: string): string {
  return `/api/maps/${encodeURIComponent(mapId)}/entrance`
}

/** The building's entrance if it lies on this map, otherwise null (reading needs READ). */
export async function getEntrance(mapId: string): Promise<Entrance | null> {
  const body = await apiRequest<unknown>(base(mapId))
  return body === undefined ? null : entranceSchema.parse(body)
}

/** Sets or moves the entrance; an existing attachment stays (writing needs MAP_MANAGE). */
export async function putEntrance(mapId: string, position: Position): Promise<Entrance> {
  return entranceSchema.parse(await apiRequest<unknown>(base(mapId), { method: 'PUT', body: JSON.stringify(position) }))
}

export function deleteEntrance(mapId: string): Promise<void> {
  return apiRequest<void>(base(mapId), { method: 'DELETE' })
}

export async function putEntranceAttachment(mapId: string, waypointId: string): Promise<Entrance> {
  return entranceSchema.parse(
    await apiRequest<unknown>(`${base(mapId)}/path-attachment`, { method: 'PUT', body: JSON.stringify({ waypointId }) }),
  )
}

export function deleteEntranceAttachment(mapId: string): Promise<void> {
  return apiRequest<void>(`${base(mapId)}/path-attachment`, { method: 'DELETE' })
}
