/** Display token status of a room (feature 026); `token` is present only in the response that created it. */
export interface DisplayTokenStatus {
  active: boolean
  createdAt?: string
  lastUsedAt?: string
  token?: string
}

export type DisplayDeviceState = 'UNPAIRED' | 'PAIRED' | 'NOT_AUTHORIZED'

export interface DisplayDevice {
  friendlyId: string
  deviceId: string
  state: DisplayDeviceState
  roomId?: string
  roomName?: string
  house?: string
  floor?: string
  lastSeenAt?: string
  batteryVoltage?: number
  rssi?: number
  firmwareVersion?: string
  createdAt: string
}
