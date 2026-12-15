import { Copy, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { BusyButton, Empty, ErrorNote, Loading, PageHeader, StatusTag, useLoad, useToast } from '../components/ui'
import { api, type Trip, type TripSummary } from '../lib/api'
import { fmtDate, inr, label } from '../lib/format'

export function TripsPage() {
  const toast = useToast()
  const navigate = useNavigate()
  const { data, error, loading, reload } = useLoad(() => api.get<TripSummary[]>('/trips'), [])
  const [filter, setFilter] = useState<'ALL' | 'UPCOMING' | 'PAST'>('ALL')
  const [query, setQuery] = useState('')
  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load trips.'} onRetry={reload} />

  const today = new Date().toISOString().slice(0, 10)
  const shown = data.filter((t) => {
    const past = t.returnDate < today || t.status === 'COMPLETED'
    if (filter === 'UPCOMING' && past) return false
    if (filter === 'PAST' && !past) return false
    const q = query.trim().toLowerCase()
    return !q || `${t.name} ${t.destination} ${t.startLocation}`.toLowerCase().includes(q)
  })

  async function duplicate(t: TripSummary) {
    try { const copy = await api.post<Trip>(`/trips/${t.id}/duplicate`); toast.ok('Trip duplicated'); navigate(`/trips/${copy.id}`) } catch (e) { toast.error(e) }
  }
  async function remove(t: TripSummary) {
    if (!confirm(`Delete "${t.name}"? Its itinerary, budget, participants and payments are deleted too. This cannot be undone.`)) return
    try { await api.del(`/trips/${t.id}`); toast.ok('Trip deleted'); await reload() } catch (e) { toast.error(e) }
  }

  return (
    <>
      <PageHeader title="My Trips" subtitle={`${data.length} trip${data.length === 1 ? '' : 's'}`}
        actions={<Link to="/trips/new" className="btn btn-accent"><Plus size={16} /> Create trip</Link>} />
      {data.length === 0 ? (
        <Empty title="No trips yet" action={<Link to="/trips/new" className="btn btn-accent">Create trip</Link>}>Create a trip to generate its itinerary and budget.</Empty>
      ) : (
        <>
          <div className="mb-4 flex flex-wrap gap-2">
            <input className="input max-w-xs" placeholder="Search by name or place" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Search trips" />
            <div className="flex rounded-md border border-line bg-surface p-0.5">
              {(['ALL', 'UPCOMING', 'PAST'] as const).map((f) => (
                <button key={f} onClick={() => setFilter(f)} aria-pressed={filter === f}
                  className={`rounded px-3 py-1.5 text-[15px] font-medium ${filter === f ? 'bg-brand text-brand-contrast' : 'text-muted'}`}>{label(f)}</button>
              ))}
            </div>
          </div>
          {shown.length === 0 ? <p className="text-muted">No trips match.</p> : (
            <div className="grid gap-3 md:grid-cols-2">
              {shown.map((t) => {
                const over = t.budget > 0 && t.plannedTotal > t.budget
                return (
                  <article key={t.id} className="card flex flex-col p-4">
                    <div className="flex items-start justify-between gap-3">
                      <Link to={`/trips/${t.id}`} className="min-w-0 hover:underline">
                        <h2 className="truncate font-sans text-xl font-semibold">{t.name}</h2>
                      </Link>
                      <StatusTag value={t.status} />
                    </div>
                    <p className="text-muted">{t.startLocation} to {t.destination}</p>
                    <p className="mt-2">{fmtDate(t.departureDate)} to {fmtDate(t.returnDate)} ({t.durationDays} day{t.durationDays > 1 ? 's' : ''})</p>
                    <p className="text-muted">{label(t.tripType)}, {t.participants} people{t.registered > 0 ? `, ${t.registered} registered` : ''}</p>
                    <p className="mt-2">
                      {t.generated ? <>Estimated <strong className={over ? 'text-danger' : ''}>{inr(t.plannedTotal)}</strong></> : <span className="text-muted">Plan not generated yet</span>}
                      {t.budget > 0 && <span className="text-muted"> of {inr(t.budget)} budget{over ? ' (over)' : ''}</span>}
                    </p>
                    <div className="mt-3 flex flex-wrap gap-1.5 border-t border-line pt-3">
                      <Link to={`/trips/${t.id}`} className="btn btn-primary btn-sm">Open</Link>
                      <Link to={`/trips/${t.id}/edit`} className="btn btn-sm"><Pencil size={14} /> Edit</Link>
                      <BusyButton className="btn btn-sm" onClick={() => duplicate(t)}><Copy size={14} /> Duplicate</BusyButton>
                      <BusyButton className="btn btn-danger btn-sm ml-auto" onClick={() => remove(t)}><Trash2 size={14} /> Delete</BusyButton>
                    </div>
                  </article>
                )
              })}
            </div>
          )}
        </>
      )}
    </>
  )
}
