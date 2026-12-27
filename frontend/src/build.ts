import { useEffect, useMemo, useState } from 'react'
import type { Part, PartType } from './parts'

export const SLOTS = [
  'cpu', 'motherboard', 'gpu', 'ram-0', 'ram-1', 'ram-2', 'ram-3', 'storage-0', 'storage-1', 'psu', 'case', 'cooler',
] as const
export type Slot = (typeof SLOTS)[number]
export type Chosen = Partial<Record<Slot, Part>>

export const typeOf = (slot: Slot) => slot.split('-')[0].toUpperCase() as PartType
/** Without these a build cannot be saved. The server also asks for a GPU if the CPU has no graphics. */
export const REQUIRED: Slot[] = ['cpu', 'motherboard', 'ram-0', 'psu', 'case']

const STORAGE = 'riglab.build'
interface Stored { ids: Partial<Record<Slot, number>>; name?: string }

function readStored(): Stored {
  try {
    const stored = JSON.parse(localStorage.getItem(STORAGE) ?? '')
    return stored && typeof stored.ids === 'object' ? stored : { ids: {} }
  } catch {
    return { ids: {} }
  }
}

/** Part ids the way the API takes and returns them. */
export interface BuildIds {
  cpuId: number | null; gpuId: number | null; motherboardId: number | null; psuId: number | null; caseId: number | null
  ramIds: number[] | null; storageIds: number[] | null; coolerIds: number[] | null
}

/** The same ids by place in the configurator. */
export function slotsOf(ids: BuildIds): Stored['ids'] {
  const all: Partial<Record<Slot, number | null | undefined>> = {
    cpu: ids.cpuId, motherboard: ids.motherboardId, gpu: ids.gpuId, psu: ids.psuId, case: ids.caseId, cooler: ids.coolerIds?.[0],
  }
  ids.ramIds?.forEach((id, i) => { all[`ram-${i}` as Slot] = id })
  ids.storageIds?.forEach((id, i) => { all[`storage-${i}` as Slot] = id })
  return Object.fromEntries(Object.entries(all).filter(([, id]) => id != null)) as Stored['ids']
}

/** Puts a ready build into the configurator. */
export const storeBuild = (ids: BuildIds, name: string) =>
  localStorage.setItem(STORAGE, JSON.stringify({ ids: slotsOf(ids), name }))

/** Whether the configurator holds parts, other than exactly one of the given builds. */
export function hasStoredBuild(except: BuildIds[]) {
  const key = (ids: Stored['ids']) => SLOTS.map(slot => ids[slot] ?? '').join()
  const current = key(readStored().ids)
  return current !== key({}) && !except.some(ids => key(slotsOf(ids)) === current)
}

/** The build being put together. It survives a reload, a login and a language change. */
export function useBuild(parts: Part[]) {
  const [stored, setStored] = useState(readStored)
  useEffect(() => { localStorage.setItem(STORAGE, JSON.stringify(stored)) }, [stored])

  const chosen = useMemo(() => {
    const result: Chosen = {}
    for (const slot of SLOTS) {
      const part = parts.find(p => p.id === stored.ids[slot] && p.type === typeOf(slot))
      if (part) result[slot] = part
    }
    return result
  }, [parts, stored.ids])

  function choose(slot: Slot, part: Part | undefined) {
    setStored(old => {
      const ids = { ...old.ids, [slot]: part?.id }
      // Memory depends on the motherboard, and the first stick opens the other slots
      if (!part && (slot === 'motherboard' || slot === 'ram-0')) {
        for (const s of SLOTS) if (typeOf(s) === 'RAM') delete ids[s]
      }
      return { ...old, ids }
    })
  }

  return {
    chosen, choose, name: stored.name,
    setName: (name: string) => setStored(old => ({ ...old, name })),
    replace: (ids: BuildIds) => setStored(old => ({ ...old, ids: slotsOf(ids) })),
    clear: () => setStored({ ids: {} }),
  }
}

/** The build as the API expects it. */
export function buildRequest(chosen: Chosen, name: string) {
  const ids = (type: PartType) => {
    const found = SLOTS.filter(s => typeOf(s) === type).flatMap(s => chosen[s]?.id ?? [])
    return found.length ? found : null
  }
  return {
    name,
    cpuId: chosen.cpu?.id ?? null,
    gpuId: chosen.gpu?.id ?? null,
    motherboardId: chosen.motherboard?.id ?? null,
    psuId: chosen.psu?.id ?? null,
    caseId: chosen.case?.id ?? null,
    ramIds: ids('RAM'),
    storageIds: ids('STORAGE'),
    coolerIds: ids('COOLER'),
  }
}

/** The power supply is left out: its number is what it can give, not what it uses. */
export const powerDraw = (chosen: Chosen) =>
  Object.values(chosen).reduce((sum, p) => sum + (p.type === 'PSU' ? 0 : p.powerConsumption ?? 0), 0)

export const totalPrice = (chosen: Chosen) =>
  Math.round(Object.values(chosen).reduce((sum, p) => sum + (p.price ?? 0), 0) * 100) / 100

/** Everything except one slot, and the server's name for the next free place of that kind. */
export function requestAround(chosen: Chosen, slot: Slot) {
  const others = { ...chosen }
  delete others[slot]
  const sameKind = SLOTS.filter(s => others[s] && typeOf(s) === typeOf(slot)).length
  return {
    current: buildRequest(others, ''),
    slot: slot.includes('-') ? `${slot.split('-')[0]}-${sameKind}` : slot,
  }
}
