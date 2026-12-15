import { AlertTriangle, Loader2, X } from 'lucide-react'
import { createContext, useCallback, useContext, useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { ApiError } from '../lib/api'
import { label } from '../lib/format'

// ---------- toasts ----------

type Toast = { id: number; kind: 'ok' | 'error'; text: string }
const ToastContext = createContext<(kind: Toast['kind'], text: string) => void>(() => {})

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const push = useCallback((kind: Toast['kind'], text: string) => {
    const id = Date.now() + Math.random()
    setToasts((t) => [...t, { id, kind, text }])
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), kind === 'error' ? 7000 : 3500)
  }, [])
  return (
    <ToastContext.Provider value={push}>
      {children}
      <div className="no-print fixed bottom-20 left-1/2 z-50 flex w-[min(92vw,420px)] -translate-x-1/2 flex-col gap-2 md:bottom-6" aria-live="polite">
        {toasts.map((t) => (
          <div key={t.id} role={t.kind === 'error' ? 'alert' : 'status'}
            className={`rounded-md px-4 py-3 text-[15px] shadow-lg ${t.kind === 'error' ? 'bg-danger text-white dark:text-black' : 'bg-brand text-brand-contrast'}`}>
            {t.text}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

/** toast.ok("Saved") / toast.error(err) — errors accept anything thrown. */
export function useToast() {
  const push = useContext(ToastContext)
  return {
    ok: (text: string) => push('ok', text),
    error: (e: unknown) => push('error', e instanceof ApiError || e instanceof Error ? e.message : String(e)),
  }
}

// ---------- data loading ----------

/** Loads data on mount and whenever deps change; reload() refetches, set() patches locally. */
export function useLoad<T>(loader: () => Promise<T>, deps: unknown[]) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const run = useRef(0)
  const reload = useCallback(async () => {
    const mine = ++run.current
    setLoading(true)
    try {
      const d = await loader()
      if (mine === run.current) { setData(d); setError(null) }
    } catch (e) {
      if (mine === run.current) setError(e instanceof Error ? e.message : 'Could not load.')
    } finally {
      if (mine === run.current) setLoading(false)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)
  useEffect(() => { void reload() }, [reload])
  return { data, error, loading, reload, set: setData }
}

export function Loading({ text = 'Loading…' }: { text?: string }) {
  return <div className="flex items-center gap-2 p-6 text-muted"><Loader2 className="animate-spin" size={18} /> {text}</div>
}

export function ErrorNote({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="card flex flex-wrap items-center gap-3 border-danger p-4 text-danger" role="alert">
      <AlertTriangle size={18} /> <span className="flex-1">{message}</span>
      {onRetry && <button className="btn btn-sm" onClick={onRetry}>Try again</button>}
    </div>
  )
}

export function Empty({ title, children, action }: { title: string; children?: ReactNode; action?: ReactNode }) {
  return (
    <div className="card border-dashed p-8 text-center">
      <p className="text-lg font-semibold">{title}</p>
      {children && <p className="mx-auto mt-1 max-w-prose text-muted">{children}</p>}
      {action && <div className="mt-4 flex justify-center gap-2">{action}</div>}
    </div>
  )
}

// ---------- layout bits ----------

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <header className="mb-5 flex flex-wrap items-end justify-between gap-3">
      <div className="min-w-0">
        <h1 className="text-[28px] leading-tight md:text-[34px]">{title}</h1>
        {subtitle && <p className="mt-1 text-muted">{subtitle}</p>}
      </div>
      {actions && <div className="no-print flex flex-wrap gap-2">{actions}</div>}
    </header>
  )
}

export function Stat({ label: text, value, hint, tone }: { label: string; value: ReactNode; hint?: ReactNode; tone?: 'danger' | 'ok' }) {
  return (
    <div className="card p-4">
      <p className="text-sm text-muted">{text}</p>
      <p className={`mt-0.5 text-2xl font-semibold tabular-nums ${tone === 'danger' ? 'text-danger' : tone === 'ok' ? 'text-ok' : ''}`}>{value}</p>
      {hint && <p className="mt-0.5 text-sm text-muted">{hint}</p>}
    </div>
  )
}

const STATUS_TONE: Record<string, string> = {
  DRAFT: 'tag-neutral', PLANNED: 'tag-warn', CONFIRMED: 'tag-ok', COMPLETED: 'tag-brand', CANCELLED: 'tag-danger',
  ESTIMATE: 'tag-warn', QUOTED: 'tag-ok', PENDING: 'tag-warn', ADVANCE_PAID: 'tag-neutral', PARTIALLY_PAID: 'tag-neutral',
  FULLY_PAID: 'tag-ok', REFUNDED: 'tag-danger', FEASIBLE: 'tag-ok', TIGHT: 'tag-warn', NEEDS_REVIEW: 'tag-danger',
}
export function StatusTag({ value }: { value: string }) {
  return <span className={`tag ${STATUS_TONE[value] ?? 'tag-neutral'}`}>{label(value)}</span>
}

/** Marks AI or heuristic output that nobody has verified yet. */
export function EstimateTag({ text = 'Estimate, not verified' }: { text?: string }) {
  return <span className="tag tag-warn"><AlertTriangle size={12} /> {text}</span>
}

// ---------- form bits ----------

export function Field({ label: text, hint, error, children, className = '' }: { label: string; hint?: string; error?: string; children: ReactNode; className?: string }) {
  return (
    <label className={`block ${className}`}>
      <span className="label">{text}</span>
      {children}
      {error ? <span className="mt-1 block text-sm text-danger">{error}</span> : hint ? <span className="mt-1 block text-sm text-muted">{hint}</span> : null}
    </label>
  )
}

export function Select({ value, onChange, options, className = 'input', ...rest }: {
  value: string; onChange: (v: string) => void; options: (string | { value: string; label: string })[]; className?: string
} & Omit<React.SelectHTMLAttributes<HTMLSelectElement>, 'onChange' | 'value'>) {
  return (
    <select className={className} value={value} onChange={(e) => onChange(e.target.value)} {...rest}>
      {options.map((o) => typeof o === 'string'
        ? <option key={o} value={o}>{label(o)}</option>
        : <option key={o.value} value={o.value}>{o.label}</option>)}
    </select>
  )
}

/** Multi- or single-select chips, used for transport modes, special requirements, pace and similar. */
export function Chips({ options, value, onChange, multi = true, legend }: {
  options: string[]; value: string[]; onChange: (v: string[]) => void; multi?: boolean; legend: string
}) {
  return (
    <fieldset>
      <legend className="label">{legend}</legend>
      <div className="flex flex-wrap gap-2">
        {options.map((o) => {
          const on = value.includes(o)
          return (
            <button key={o} type="button" aria-pressed={on}
              onClick={() => onChange(multi ? (on ? value.filter((v) => v !== o) : [...value, o]) : [o])}
              className={`rounded-full border px-3.5 py-1.5 text-[15px] transition-colors ${on ? 'border-brand bg-brand text-brand-contrast' : 'border-line bg-surface hover:bg-sunken'}`}>
              {label(o)}
            </button>
          )
        })}
      </div>
    </fieldset>
  )
}

export function Toggle({ checked, onChange, children }: { checked: boolean; onChange: (v: boolean) => void; children: ReactNode }) {
  return (
    <label className="inline-flex cursor-pointer items-center gap-2.5">
      <input type="checkbox" className="peer sr-only" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      <span className="relative h-6 w-10 rounded-full bg-line transition-colors peer-checked:bg-brand peer-focus-visible:outline peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-accent after:absolute after:left-0.5 after:top-0.5 after:h-5 after:w-5 after:rounded-full after:bg-surface after:transition-transform peer-checked:after:translate-x-4" />
      <span>{children}</span>
    </label>
  )
}

export function Modal({ title, onClose, children, wide }: { title: string; onClose: () => void; children: ReactNode; wide?: boolean }) {
  const titleId = useId()
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [onClose])
  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center bg-black/50 p-0 sm:items-center sm:p-4" onMouseDown={(e) => { if (e.target === e.currentTarget) onClose() }}>
      <div role="dialog" aria-modal="true" aria-labelledby={titleId}
        className={`card max-h-[92vh] w-full overflow-y-auto rounded-b-none p-5 sm:rounded-b-lg ${wide ? 'sm:max-w-3xl' : 'sm:max-w-lg'}`}>
        <div className="mb-4 flex items-start justify-between gap-3">
          <h2 id={titleId} className="text-2xl">{title}</h2>
          <button className="btn btn-quiet btn-sm" onClick={onClose} aria-label="Close"><X size={18} /></button>
        </div>
        {children}
      </div>
    </div>
  )
}

export function Tabs({ tabs, value, onChange }: { tabs: { id: string; label: string; count?: number }[]; value: string; onChange: (id: string) => void }) {
  return (
    <div className="no-print -mx-4 mb-5 overflow-x-auto overflow-y-hidden border-b [scrollbar-width:none] border-line px-4 md:mx-0 md:px-0" role="tablist">
      <div className="flex gap-1">
        {tabs.map((t) => (
          <button key={t.id} role="tab" aria-selected={value === t.id} onClick={() => onChange(t.id)}
            className={`whitespace-nowrap border-b-[3px] px-3 py-2.5 text-[15px] font-medium ${value === t.id ? 'border-accent text-text' : 'border-transparent text-muted hover:text-text'}`}>
            {t.label}{t.count != null && <span className="ml-1.5 text-sm text-muted">{t.count}</span>}
          </button>
        ))}
      </div>
    </div>
  )
}

/** A button that shows a spinner and disables itself while its async action runs. */
export function BusyButton({ onClick, children, className = 'btn', busyText, ...rest }: {
  onClick: () => Promise<unknown> | void; children: ReactNode; className?: string; busyText?: string
} & Omit<React.ButtonHTMLAttributes<HTMLButtonElement>, 'onClick'>) {
  const [busy, setBusy] = useState(false)
  return (
    <button {...rest} className={className} disabled={busy || rest.disabled}
      onClick={async () => { setBusy(true); try { await onClick() } finally { setBusy(false) } }}>
      {busy && <Loader2 className="animate-spin" size={16} />}{busy && busyText ? busyText : children}
    </button>
  )
}

export function ProgressBar({ percent, tone = 'brand' }: { percent: number; tone?: 'brand' | 'danger' | 'ok' }) {
  const p = Math.max(0, Math.min(100, percent))
  const color = tone === 'danger' ? 'bg-danger' : tone === 'ok' ? 'bg-ok' : 'bg-brand'
  return (
    <div className="h-2.5 w-full overflow-hidden rounded-full bg-sunken" role="progressbar" aria-valuenow={Math.round(percent)} aria-valuemin={0} aria-valuemax={100}>
      <div className={`h-full rounded-full ${color}`} style={{ width: `${p}%` }} />
    </div>
  )
}
