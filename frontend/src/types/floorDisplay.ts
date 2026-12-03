import { z } from 'zod'

/** Feature 027: the floor display feed (contracts/floor-display-api.yaml). Only titles, times, status and directions. */
export const directionSchema = z.enum([
  'STRAIGHT', 'FRONT_RIGHT', 'RIGHT', 'BACK_RIGHT', 'BEHIND', 'BACK_LEFT', 'LEFT', 'FRONT_LEFT',
])
export type Direction = z.infer<typeof directionSchema>

export const pathStatusSchema = z.enum(['OK', 'NOT_PLACED', 'NOT_ATTACHED', 'NO_ORIENTATION', 'SCALE_MISSING'])
export type PathStatus = z.infer<typeof pathStatusSchema>

const eventSlotSchema = z.object({ title: z.string().nullish(), start: z.string(), end: z.string() })

export const floorRoomSchema = z.object({
  roomId: z.string(),
  name: z.string(),
  status: z.enum(['AVAILABLE', 'RESERVED', 'OCCUPIED']),
  current: eventSlotSchema.nullish(),
  next: eventSlotSchema.nullish(),
  route: z.object({ direction: directionSchema, meters: z.number(), seconds: z.number() }).nullish(),
  routeReason: z.string().nullish(),
})

export const floorDisplayFeedSchema = z.object({
  buildingName: z.string(),
  floorName: z.string(),
  generatedAt: z.string(),
  display: z.object({ name: z.string(), pathStatus: pathStatusSchema }),
  rooms: z.array(floorRoomSchema),
})

export type FloorDisplayFeed = z.infer<typeof floorDisplayFeedSchema>
export type FloorRoom = z.infer<typeof floorRoomSchema>
export type EventSlot = z.infer<typeof eventSlotSchema>

/** Administration: a display with its token and path status. */
export interface FloorDisplayToken {
  active: boolean
  createdAt?: string
  lastUsedAt?: string
  /** Only in the response that created the token. */
  secret?: string
}

export interface FloorDisplay {
  id: string
  floorId: string
  buildingName: string
  floorName: string
  name: string
  mapId?: string
  pathStatus: PathStatus
  token: FloorDisplayToken
}

export interface MapFloorDisplays {
  placed: { id: string; name: string; x: number; y: number; waypointId?: string; pathStatus: PathStatus }[]
  unplaced: { id: string; name: string }[]
}
