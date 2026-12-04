import { describe, expect, it } from 'vitest'
import type { DirectionStep } from '../../types/directions'
import { formatMinutes, reasonText, stepKeyword, stepSentence } from './directionText'

const walk = (direction: 'STRAIGHT' | 'LEFT' | 'RIGHT', meters: number): DirectionStep => ({
  type: 'WALK', floorName: 'EG', direction, meters,
})
const stairs: DirectionStep = { type: 'FLOOR_CHANGE', floorName: 'EG', connectionType: 'STAIRS', connectionName: 'Treppe A', targetFloorName: '2. OG' }
const lift: DirectionStep = { type: 'FLOOR_CHANGE', floorName: 'EG', connectionType: 'ELEVATOR', connectionName: 'Aufzug 1', targetFloorName: '2. OG' }

describe('stepSentence', () => {
  it('rounds meters to whole numbers, never showing 0 m for a real distance', () => {
    expect(stepSentence(walk('STRAIGHT', 12.4))).toBe('Gehen Sie 12 m geradeaus.')
    expect(stepSentence(walk('STRAIGHT', 0.3))).toBe('Gehen Sie 1 m geradeaus.')
  })

  it('describes walking straight, left and right', () => {
    expect(stepSentence(walk('STRAIGHT', 25))).toBe('Gehen Sie 25 m geradeaus.')
    expect(stepSentence(walk('LEFT', 12))).toBe('Biegen Sie links ab und gehen Sie 12 m.')
    expect(stepSentence(walk('RIGHT', 7.5))).toBe('Biegen Sie rechts ab und gehen Sie 8 m.')
  })

  it('uses the same sentence for a straight walk on another floor', () => {
    expect(stepSentence(walk('STRAIGHT', 6))).toBe('Gehen Sie 6 m geradeaus.')
  })

  it('names stairs and elevator with the target floor', () => {
    expect(stepSentence(stairs)).toBe('Nehmen Sie die Treppe „Treppe A“ in die Etage „2. OG“.')
    expect(stepSentence(lift)).toBe('Nehmen Sie den Aufzug „Aufzug 1“ in die Etage „2. OG“.')
  })

  it('names the room and the door side when known', () => {
    expect(stepSentence({ type: 'ARRIVE', floorName: 'EG', roomName: 'A.101', doorSide: 'RIGHT' })).toBe(
      'Der Raum A.101 liegt rechts.',
    )
    expect(stepSentence({ type: 'ARRIVE', floorName: 'EG', roomName: 'A.101', doorSide: 'LEFT' })).toBe(
      'Der Raum A.101 liegt links.',
    )
    expect(stepSentence({ type: 'ARRIVE', floorName: 'EG', roomName: 'A.101' })).toBe('Sie haben A.101 erreicht.')
  })
})

describe('stepKeyword', () => {
  it('gives the short form', () => {
    expect(stepKeyword(walk('STRAIGHT', 25))).toBe('25 m geradeaus')
    expect(stepKeyword(walk('LEFT', 12))).toBe('links, 12 m')
    expect(stepKeyword(walk('RIGHT', 3))).toBe('rechts, 3 m')
    expect(stepKeyword(stairs)).toBe('Treppe → 2. OG')
    expect(stepKeyword(lift)).toBe('Aufzug → 2. OG')
    expect(stepKeyword({ type: 'ARRIVE', floorName: 'EG', roomName: 'A.101', doorSide: 'RIGHT' })).toBe('A.101 rechts')
    expect(stepKeyword({ type: 'ARRIVE', floorName: 'EG', roomName: 'A.101' })).toBe('A.101')
  })
})

describe('formatMinutes', () => {
  it('rounds up to whole minutes and never shows zero', () => {
    expect(formatMinutes(0)).toBe('unter 1 Minute')
    expect(formatMinutes(30)).toBe('unter 1 Minute')
    expect(formatMinutes(60)).toBe('1 Minute')
    expect(formatMinutes(61)).toBe('2 Minuten')
    expect(formatMinutes(305)).toBe('6 Minuten')
  })
})

describe('reasonText', () => {
  it('has a concrete sentence for every reason', () => {
    expect(reasonText('NO_ENTRANCE')).toBe('Kein Eingang festgelegt.')
    expect(reasonText('ENTRANCE_NOT_ATTACHED')).toBe('Der Eingang ist nicht an das Wegenetz angebunden.')
    expect(reasonText('ROOM_NOT_ATTACHED')).toBe('Der Raum ist nicht an das Wegenetz angebunden.')
    expect(reasonText('SCALE_MISSING')).toBe('Für die Karte fehlt der Maßstab.')
    expect(reasonText('NOT_CONNECTED')).toBe('Kein Weg gefunden: Eingang und Raum sind nicht verbunden.')
    expect(reasonText('NO_ACCESSIBLE_ROUTE')).toBe('Kein barrierefreier Weg gefunden.')
  })
})
