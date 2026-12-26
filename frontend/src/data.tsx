import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api } from './api'
import type { Part } from './parts'

export interface User { id: number; username: string; role: 'USER' | 'ADMIN' }

/** The signed-in user and the catalog, loaded once and shared by all pages. */
function useAppData() {
  const [user, setUser] = useState<User | null | undefined>(undefined)
  const [parts, setParts] = useState<Part[]>()
  const [partsError, setPartsError] = useState<unknown>()

  const loadParts = useCallback(async () => {
    setPartsError(undefined)
    try {
      setParts(await api<Part[]>('GET', '/components'))
    } catch (error) {
      setPartsError(error)
    }
  }, [])

  useEffect(() => {
    api<User>('GET', '/auth/me').then(setUser, () => setUser(null))
    void loadParts()
  }, [loadParts])

  return useMemo(() => ({ user, setUser, parts, partsError, loadParts }), [user, parts, partsError, loadParts])
}

const Context = createContext<ReturnType<typeof useAppData> | null>(null)

export function DataProvider({ children }: { children: ReactNode }) {
  return <Context.Provider value={useAppData()}>{children}</Context.Provider>
}

export const useData = () => useContext(Context)!
