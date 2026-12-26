import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { ApiError, type Message } from '../api'
import bg from './bg.json'
import en from './en.json'

const texts = { bg, en }
export type Lang = keyof typeof texts
export type Key = keyof typeof bg
type Values = Record<string, unknown>

const STORAGE = 'riglab.lang'

function useLanguage() {
  const [lang, setLang] = useState<Lang>(() => (localStorage.getItem(STORAGE) === 'en' ? 'en' : 'bg'))

  useEffect(() => {
    localStorage.setItem(STORAGE, lang)
    document.documentElement.lang = lang
  }, [lang])

  /** A text by key, with {name} replaced by the values. Numbers stay on one line with their units. */
  const t = useCallback((key: Key, values: Values = {}) =>
    texts[lang][key].replace(/\{(\w+)}/g, (_, name) => String(values[name] ?? ''))
      .replace(/(\d) (?=(GB|TB|W|mm|FPS)(?![\wа-я]))/g, '$1\u00a0'), [lang])

  return useMemo(() => {
    const has = (key: string): key is Key => key in texts[lang]
    const money = (amount: number | null) => amount == null ? t('common.noPrice')
      : new Intl.NumberFormat(lang, {
          style: 'currency', currency: 'EUR', minimumFractionDigits: Number.isInteger(amount) ? 0 : 2,
        }).format(amount)
    const message = (m: Message) => {
      const key = `msg.${m.code}`
      // An amount of money needs the format of the chosen language
      const saved = m.params?.saved
      return t(has(key) ? key : 'msg.SERVER_ERROR', typeof saved === 'number' ? { ...m.params, saved: money(saved) } : m.params)
    }
    /** What to show for a failed request: the problem, or each compatibility problem on its own. */
    const problems = (error: unknown): string[] => {
      if (!(error instanceof ApiError)) return [t('msg.SERVER_ERROR')]
      return error.errors.length ? error.errors.map(message) : [message(error)]
    }
    /** "A, B and C" */
    const list = (items: string[]) => new Intl.ListFormat(lang).format(items)
    return { lang, setLang, t, has, money, list, message, problems }
  }, [lang, t])
}

const Context = createContext<ReturnType<typeof useLanguage> | null>(null)

export function LanguageProvider({ children }: { children: ReactNode }) {
  return <Context.Provider value={useLanguage()}>{children}</Context.Provider>
}

export const useI18n = () => useContext(Context)!
