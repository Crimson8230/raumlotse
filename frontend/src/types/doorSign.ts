/** Door-sign data of one room (feature 026): titles only, no person data, no clock. */
export type NeighborStatus = 'AVAILABLE' | 'RESERVED' | 'OCCUPIED'

export interface DoorSignNeighbor {
  name: string
  status: NeighborStatus
  eventTitle?: string | null
}

export interface DoorSignData {
  house: string
  floor: string
  room: { id: string; name: string }
  current?: { title?: string | null; start: string; end: string } | null
  next?: { title?: string | null; start: string } | null
  /** Busy periods of the day strip (08:00 to 20:00), already clipped to the visible hours. */
  day: { start: string; end: string }[]
  neighbors?: { left?: DoorSignNeighbor | null; right?: DoorSignNeighbor | null } | null
  checkInUrl: string
  nextChangeAt?: string | null
}
