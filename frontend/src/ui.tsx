import { X } from 'lucide-react'
import { createContext, useCallback, useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { useData } from './data'
import { useI18n } from './i18n'
import { specLabel, valuesOf, type Part, type Spec } from './parts'

/** The indigo band at the top of every page. Also sets the browser tab's title. */
export function PageHead({ title, lead, children }: { title: string; lead?: string; children?: ReactNode }) {
  useEffect(() => { document.title = `${title} | RigLab` }, [title])
  return (
    <div className="head">
      <div className="wrap">
        <div>
          <h1>{title}</h1>
          {lead && <p>{lead}</p>}
        </div>
        {children}
      </div>
    </div>
  )
}

export function Loading() {
  const { t } = useI18n()
  return <p className="loading" role="status"><i className="spinner" />{t('common.loading')}</p>
}

export function Problem({ error, retry }: { error: unknown; retry?: () => void }) {
  const { t, problems } = useI18n()
  return (
    <div className="notice bad" role="alert">
      {problems(error).map(text => <p key={text}>{text}</p>)}
      {retry && <button className="btn small ghost" onClick={retry}>{t('common.retry')}</button>}
    </div>
  )
}

/** Shows its content once the catalog is loaded. */
export function WithParts({ children }: { children: (parts: Part[]) => ReactNode }) {
  const { parts, partsError, loadParts } = useData()
  if (partsError) return <Problem error={partsError} retry={loadParts} />
  return parts ? children(parts) : <Loading />
}

export function Dialog({ title, onClose, children, wide }: {
  title: string; onClose(): void; children: ReactNode; wide?: boolean
}) {
  const { t } = useI18n()
  const ref = useRef<HTMLDialogElement>(null)
  const id = useId()
  useEffect(() => {
    const dialog = ref.current!
    if (!dialog.open) dialog.showModal()
  }, [])
  return (
    <dialog ref={ref} className={wide ? 'wide' : ''} aria-labelledby={id} onClose={onClose}
      onMouseDown={e => { if (e.target === ref.current) ref.current.close() }}>
      <div className="dialog">
        <div className="dialog-head">
          <h2 id={id}>{title}</h2>
          <button className="icon" aria-label={t('common.close')} onClick={() => ref.current!.close()}><X /></button>
        </div>
        {children}
      </div>
    </dialog>
  )
}

export function Confirm({ text, yes, onYes, onClose }: {
  text: string; yes: string; onYes(): void; onClose(): void
}) {
  const { t } = useI18n()
  return (
    <Dialog title={text} onClose={onClose}>
      <div className="row end">
        <button className="btn ghost" onClick={onClose}>{t('common.cancel')}</button>
        <button className="btn danger" onClick={onYes}>{yes}</button>
      </div>
    </Dialog>
  )
}

const ToastContext = createContext<(text: string, bad?: boolean) => void>(() => {})
export const useToast = () => useContext(ToastContext)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ text: string; bad: boolean }>()
  const show = useCallback((text: string, bad = false) => setToast({ text, bad }), [])
  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(undefined), 5000)
    return () => clearTimeout(timer)
  }, [toast])
  return (
    <ToastContext.Provider value={show}>
      {children}
      <div className="toasts" role="status">
        {toast && <p className={toast.bad ? 'bad' : ''}>{toast.text}</p>}
      </div>
    </ToastContext.Provider>
  )
}

export function PartImage({ part }: { part: Part }) {
  const drawing = `/images/categories/${part.type.toLowerCase()}.svg`
  return (
    <img src={part.imageUrl} alt="" loading="lazy" className={part.imageUrl === drawing ? 'drawing' : ''}
      onError={e => {
        if (!e.currentTarget.src.endsWith(drawing)) e.currentTarget.src = drawing
      }} />
  )
}

/** Turns one spec into text: "105 W", "Да", "ATX, Micro-ATX". */
export function useSpecText() {
  const { t, has, lang } = useI18n()
  return useCallback((part: Part, spec: Spec): string | null => {
    const value = part.details?.[spec.key]
    if (value === undefined) return null
    if (typeof value === 'boolean') return t(value ? 'common.yes' : 'common.no')
    if (typeof value === 'number') return value.toLocaleString(lang) + (spec.unit ? '\u00a0' + spec.unit : '')
    return valuesOf(value).map(v => has(`value.${v}`) ? t(`value.${v}` as never) : v).join(', ')
  }, [t, has, lang])
}

/** The two or three facts that tell similar parts apart, for lists. */
const MAIN: Record<Part['type'], string[]> = {
  CPU: ['socket', 'cores', 'boostClock'], GPU: ['vram', 'lengthMm'],
  MOTHERBOARD: ['socket', 'formFactor', 'supportedRamType'], RAM: ['type', 'capacityGb', 'speedMhz'],
  STORAGE: ['storageType', 'capacityGb', 'interfaceType'], PSU: ['wattage', 'efficiencyRating'],
  CASE: ['supportedFormFactor'], COOLER: ['coolerType', 'maxTdp'],
}

export function PartFacts({ part, specs }: { part: Part; specs: Spec[] }) {
  const { t } = useI18n()
  const text = useSpecText()
  const facts = MAIN[part.type].flatMap(key => {
    if (key === 'cores' && part.details?.cores) return t('meta.cores', { count: part.details.cores })
    const spec = specs.find(s => s.key === key)!
    const value = text(part, spec)
    if (value === null) return []
    return key === 'lengthMm' || key === 'maxTdp' ? `${t(specLabel(key)).toLowerCase()} ${value}` : value
  })
  return <span className="facts">{[part.brand, ...facts].join(', ')}</span>
}
