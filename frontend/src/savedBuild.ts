import type { BuildIds } from './build'
import type { Part, PartType } from './parts'

/** A build with whole parts in it, as the API returns saved and shared ones. */
export interface BuildParts {
  name: string
  cpu: Part | null
  gpu: Part | null
  motherboard: Part | null
  ramSticks: Part[]
  storageDevices: Part[]
  psu: Part | null
  pcCase: Part | null
  coolers: Part[]
  totalPowerConsumption: number
}

export const partRows = (b: BuildParts): [PartType, Part[]][] => [
  ['CPU', b.cpu], ['GPU', b.gpu], ['MOTHERBOARD', b.motherboard], ['RAM', b.ramSticks],
  ['STORAGE', b.storageDevices], ['PSU', b.psu], ['CASE', b.pcCase], ['COOLER', b.coolers],
].map(([type, parts]) => [type as PartType, ([] as (Part | null)[]).concat(parts as Part).filter(p => p !== null)])

export const idsOf = (b: BuildParts): BuildIds => ({
  cpuId: b.cpu?.id ?? null, gpuId: b.gpu?.id ?? null, motherboardId: b.motherboard?.id ?? null,
  psuId: b.psu?.id ?? null, caseId: b.pcCase?.id ?? null, ramIds: b.ramSticks.map(p => p.id),
  storageIds: b.storageDevices.map(p => p.id), coolerIds: b.coolers.map(p => p.id),
})
