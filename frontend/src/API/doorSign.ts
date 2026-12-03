import { z } from 'zod'
import { ApiError, apiRequest } from './client'
import type { DoorSignData } from '../types/doorSign'

const neighbor = z.object({
  name: z.string(),
  status: z.enum(['AVAILABLE', 'RESERVED', 'OCCUPIED']),
  eventTitle: z.string().nullish(),
})

export const doorSignSchema = z.object({
  house: z.string(),
  floor: z.string(),
  room: z.object({ id: z.string(), name: z.string() }),
  current: z.object({ title: z.string().nullish(), start: z.string(), end: z.string() }).nullish(),
  next: z.object({ title: z.string().nullish(), start: z.string() }).nullish(),
  day: z.array(z.object({ start: z.string(), end: z.string() })),
  neighbors: z.object({ left: neighbor.nullish(), right: neighbor.nullish() }).nullish(),
  checkInUrl: z.string(),
  nextChangeAt: z.string().nullish(),
})

/** Door sign of a room for signed-in users (route /rooms/:roomId/display). */
export async function getRoomDoorSign(roomId: string): Promise<DoorSignData> {
  return doorSignSchema.parse(await apiRequest<unknown>(`/api/rooms/${encodeURIComponent(roomId)}/door-sign`))
}

/** Door sign by display token for kiosk browsers: no session, the token travels in a header, never in the URL. */
export async function getDoorSignByToken(token: string): Promise<DoorSignData> {
  const response = await fetch('/api/door-sign', {
    headers: { Authorization: `Bearer ${token}` },
    credentials: 'omit',
    cache: 'no-store',
  })
  if (!response.ok) throw new ApiError(response.status)
  return doorSignSchema.parse(await response.json())
}
