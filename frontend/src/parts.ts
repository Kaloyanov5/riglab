import type { Key } from './i18n'

export const TYPES = ['CPU', 'GPU', 'MOTHERBOARD', 'RAM', 'STORAGE', 'PSU', 'CASE', 'COOLER'] as const
export type PartType = (typeof TYPES)[number]
export type SpecValue = string | number | boolean

export interface Part {
  id: number
  name: string
  brand: string
  type: PartType
  price: number | null
  powerConsumption: number | null
  imageUrl: string
  details: Record<string, SpecValue> | null
}

export interface Spec {
  key: string
  kind: 'text' | 'number' | 'yesno'
  unit?: string
  step?: number
  /** Which value wins in a comparison. Not set where neither is better, such as length. */
  better?: 'high' | 'low'
  /** How the catalog filters by it: one exact value, or at least this much. */
  filter?: 'is' | 'min'
  /** The server stores the details of this kind of part only if this one is filled in. */
  required?: boolean
}

const text = (key: string, more: Partial<Spec> = {}): Spec => ({ key, kind: 'text', ...more })
const number = (key: string, unit = '', more: Partial<Spec> = {}): Spec => ({ key, kind: 'number', unit, ...more })

export const SPECS: Record<PartType, Spec[]> = {
  CPU: [
    text('socket', { filter: 'is', required: true }),
    number('cores', '', { better: 'high', filter: 'min' }),
    number('threads', '', { better: 'high' }),
    number('baseClock', 'GHz', { better: 'high', step: 0.01 }),
    number('boostClock', 'GHz', { better: 'high', step: 0.01 }),
    number('gamingScore', '', { better: 'high' }),
    number('multiCoreScore', '', { better: 'high' }),
    { key: 'integratedGraphics', kind: 'yesno', filter: 'is' },
  ],
  GPU: [
    number('vram', 'GB', { better: 'high', filter: 'min' }),
    number('performanceScore', '', { better: 'high' }),
    number('lengthMm', 'mm', { required: true }),
    number('recommendedPsu', 'W', { better: 'low' }),
  ],
  MOTHERBOARD: [
    text('socket', { filter: 'is', required: true }),
    text('chipset', { filter: 'is' }),
    text('formFactor', { filter: 'is' }),
    text('supportedRamType', { filter: 'is' }),
    number('ramSlots', '', { better: 'high' }),
    number('m2Slots', '', { better: 'high' }),
    number('sataConnectors', '', { better: 'high' }),
  ],
  RAM: [
    text('type', { filter: 'is', required: true }),
    number('capacityGb', 'GB', { better: 'high', filter: 'is' }),
    number('speedMhz', 'MHz', { better: 'high', filter: 'min' }),
  ],
  STORAGE: [
    text('storageType', { filter: 'is', required: true }),
    text('interfaceType', { filter: 'is' }),
    number('capacityGb', 'GB', { better: 'high', filter: 'min' }),
    number('readSpeedMbps', 'MB/s', { better: 'high' }),
    number('writeSpeedMbps', 'MB/s', { better: 'high' }),
  ],
  PSU: [
    number('wattage', 'W', { better: 'high', filter: 'min', required: true }),
    text('efficiencyRating', { filter: 'is' }),
  ],
  CASE: [
    text('supportedFormFactor', { filter: 'is', required: true }),
    number('maxGpuLengthMm', 'mm', { better: 'high', filter: 'min' }),
    number('maxCoolerHeightMm', 'mm', { better: 'high' }),
  ],
  COOLER: [
    text('coolerType', { filter: 'is', required: true }),
    text('supportedSockets', { filter: 'is' }),
    number('maxTdp', 'W', { better: 'high', filter: 'min' }),
    number('fanSizeMm', 'mm'),
    number('heightMm', 'mm'),
    number('noiseLevel', 'dB', { better: 'low' }),
  ],
}

export const specLabel = (key: string) => `spec.${key}` as Key

/** Specs that hold a list, such as "AM4, AM5", match and are listed one value at a time. */
export const valuesOf = (value: SpecValue | undefined): string[] =>
  value === undefined ? [] : typeof value === 'string' ? value.split(',').map(s => s.trim()) : [String(value)]

const PREFIX: Record<PartType, string> = {
  CPU: 'cpu', GPU: 'gpu', MOTHERBOARD: 'mb', RAM: 'ram', STORAGE: 'storage', PSU: 'psu', CASE: 'case', COOLER: 'cooler',
}

/** The admin API names fields by kind of part: "socket" of a CPU is "cpuSocket". */
export function requestField(type: PartType, key: string) {
  const prefix = PREFIX[type]
  return key.startsWith(prefix) ? key : prefix + key[0].toUpperCase() + key.slice(1)
}
