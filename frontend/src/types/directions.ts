import { z } from 'zod'

/** Feature 028: directions from the building entrance to a room and the entrance marker (contracts/directions-api.yaml). */
export const directionsReasonSchema = z.enum([
  'NO_ENTRANCE',
  'ENTRANCE_NOT_ATTACHED',
  'ROOM_NOT_ATTACHED',
  'SCALE_MISSING',
  'NOT_CONNECTED',
  'NO_ACCESSIBLE_ROUTE',
])
export type DirectionsReason = z.infer<typeof directionsReasonSchema>

export const directionStepSchema = z.object({
  type: z.enum(['WALK', 'FLOOR_CHANGE', 'ARRIVE']),
  floorName: z.string(),
  direction: z.enum(['STRAIGHT', 'LEFT', 'RIGHT']).nullish(),
  meters: z.number().nullish(),
  connectionType: z.enum(['STAIRS', 'ELEVATOR']).nullish(),
  connectionName: z.string().nullish(),
  targetFloorName: z.string().nullish(),
  roomName: z.string().nullish(),
  doorSide: z.enum(['LEFT', 'RIGHT']).nullish(),
})
export type DirectionStep = z.infer<typeof directionStepSchema>

export const directionsSchema = z.object({
  roomId: z.string(),
  accessibleOnly: z.boolean(),
  available: z.boolean(),
  reason: directionsReasonSchema.nullish(),
  distanceMeters: z.number().nullish(),
  walkingSeconds: z.number().nullish(),
  steps: z.array(directionStepSchema),
})
export type Directions = z.infer<typeof directionsSchema>

export const entranceSchema = z.object({
  id: z.string(),
  buildingId: z.string(),
  mapId: z.string(),
  x: z.number(),
  y: z.number(),
  waypointId: z.string().nullish(),
  attached: z.boolean(),
})
export type Entrance = z.infer<typeof entranceSchema>
