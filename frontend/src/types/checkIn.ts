import type { RoomDeviceKind } from './roomDevice'

export type CheckInMethod = 'QR' | 'NFC'
/** Method stored with a check-in: the on-site ones plus `MANUAL` for the in-app check-in (feature 029). */
export type ActivationMethod = CheckInMethod | 'MANUAL'
export type CheckInOutcome = 'READY' | 'ALREADY_ACTIVE' | 'TOO_EARLY' | 'EXPIRED' | 'NO_MATCH'

export interface CheckInBooking {
  id: string
  startTime: string
  endTime: string
  reservedFor: string
}

/** Whether the room can be booked spontaneously now (feature 029); carries no data of other people's bookings. */
export interface SpontaneousBooking {
  free: boolean
  /** End of the ongoing booking when the room is not free. */
  busyUntil: string | null
  /** Free and at least one minute remains before the next booking. */
  bookable: boolean
  suggestedStart: string | null
  suggestedEnd: string | null
}

/** Whether a booking can be checked in right now, or from when (feature 029). */
export interface ReservationCheckInState {
  canCheckInNow: boolean
  opensAt: string | null
  detail: string | null
}

export interface CheckInPreview {
  roomId: string
  roomName: string
  outcome: CheckInOutcome
  reservation: CheckInBooking | null
  checkInOpensAt: string | null
  /** Why check-in is not possible now, e.g. "Der Raum ist noch belegt …"; null when it is. */
  detail?: string | null
  spontaneous?: SpontaneousBooking
}

export interface DeviceStates {
  lighting: boolean
  ventilation: boolean
  door: 'LOCKED' | 'UNLOCKED'
}

export interface CheckInResult {
  reservationId: string
  status: 'ACTIVE'
  alreadyActive: boolean
  checkInMethod: CheckInMethod | 'MANUAL'
  checkedInAt: string
  devices: DeviceStates | null
  failedDevices: Exclude<RoomDeviceKind, 'PROJECTOR'>[]
}
