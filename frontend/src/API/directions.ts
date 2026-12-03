import { apiRequest } from './client'
import { directionsSchema, type Directions } from '../types/directions'

/** Walking directions from the entrance of the room's building to the room (read-only, needs READ). */
export async function getRoomDirections(roomId: string, accessibleOnly = false): Promise<Directions> {
  const body = await apiRequest<unknown>(
    `/api/rooms/${encodeURIComponent(roomId)}/directions?accessibleOnly=${accessibleOnly}`,
  )
  return directionsSchema.parse(body)
}
