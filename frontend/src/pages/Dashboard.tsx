import { ChevronLeft, ChevronRight, Plus } from 'lucide-react'
import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Empty, ErrorNote, Loading, PageHeader, Stat, StatusTag, useLoad } from '../components/ui'
import { api, type Dashboard } from '../lib/api'
import { fmtDate, inr, label } from '../lib/format'
import { useSession } from '../lib/session'

export function DashboardPage() {
  const { user } = useSession()
  const { data, error, loading, reload } = useLoad(() => api.get<Dashboard>('/dashboard'), [])
  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load the dashboard.'} onRetry={reload} />
  const fresh = data.totalTrips === 0 && data.totalEvents === 0

  return (
    <>
      <PageHeader title={`Namaste, ${user?.name.split(' ')[0]}`} subtitle="Your trips and events at a glance."
        actions={<>
          <Link to="/events" className="btn"><Plus size={16} /> Plan an event</Link>
          <Link to="/trips/new" className="btn btn-accent"><Plus size={16} /> Create trip</Link>
        </>} />

      {fresh ? (
        <Empty title="Plan your first trip or event"
          action={<><Link to="/trips/new" className="btn btn-accent">Create trip</Link><Link to="/templates" className="btn">Start from a template</Link></>}>
          Enter a destination, dates, group size and budget. You get an itinerary, a cost breakdown, a packing list and a WhatsApp invitation to review.
        </Empty>
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Stat label="Trips created" value={data.totalTrips} hint={`${data.totalEvents} event${data.totalEvents === 1 ? '' : 's'}`} />
            <Stat label="Upcoming trips" value={data.upcomingTrips} />
            <Stat label="Completed trips" value={data.completedTrips} />
            <Stat label="Participants planned" value={data.totalParticipants} />
            <Stat label="Planned budget" value={inr(data.totalPlannedBudget)} />
            <Stat label="Estimated cost" value={inr(data.totalEstimatedCost)} tone={data.totalPlannedBudget > 0 && data.totalEstimatedCost > data.totalPlannedBudget ? 'danger' : undefined} />
            <Stat label="Actual expenses" value={inr(data.totalActualExpenses)} />
            <Stat label="Average cost per participant" value={inr(data.averageCostPerParticipant)} />
          </div>

          <div className="grid gap-5 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
            <section className="card overflow-hidden">
              <div className="flex items-center justify-between border-b border-line p-4">
                <h2 className="text-xl">Recent trips</h2>
                <Link to="/trips" className="text-brand underline">All trips</Link>
              </div>
              {data.recentTrips.length === 0 ? <p className="p-4 text-muted">No trips yet.</p> : (
                <ul className="divide-y divide-line">
                  {data.recentTrips.map((t) => (
                    <li key={t.id}>
                      <Link to={`/trips/${t.id}`} className="flex flex-wrap items-center gap-x-4 gap-y-1 p-4 hover:bg-sunken">
                        <span className="min-w-0 flex-1">
                          <span className="block truncate font-semibold">{t.name}</span>
                          <span className="block text-sm text-muted">{t.startLocation} to {t.destination}, {fmtDate(t.departureDate)}, {t.participants} people</span>
                        </span>
                        <span className={`tabular-nums ${t.budget > 0 && t.plannedTotal > t.budget ? 'font-semibold text-danger' : ''}`}>{t.plannedTotal > 0 ? inr(t.plannedTotal) : 'Not costed'}</span>
                        <StatusTag value={t.status} />
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="card overflow-hidden">
              <div className="flex items-center justify-between border-b border-line p-4">
                <h2 className="text-xl">Upcoming events</h2>
                <Link to="/events" className="text-brand underline">All events</Link>
              </div>
              {data.upcomingEvents.length === 0 ? <p className="p-4 text-muted">No upcoming events.</p> : (
                <ul className="divide-y divide-line">
                  {data.upcomingEvents.map((e) => (
                    <li key={e.id}>
                      <Link to={`/events/${e.id}`} className="block p-4 hover:bg-sunken">
                        <span className="block font-semibold">{e.name}</span>
                        <span className="block text-sm text-muted">{fmtDate(e.eventDate)}{e.startTime ? `, ${e.startTime}` : ''}, {label(e.eventType)}, {e.attendees} attendees</span>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>

          <Calendar entries={data.calendar} />
        </div>
      )}
    </>
  )
}

const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

/** Month calendar showing which days have a trip (teal) or an event (marigold). */
function Calendar({ entries }: { entries: Dashboard['calendar'] }) {
  const [month, setMonth] = useState(() => { const n = new Date(); return new Date(n.getFullYear(), n.getMonth(), 1) })
  const today = iso(new Date())
  const cells = useMemo(() => {
    const first = new Date(month)
    const start = new Date(first)
    start.setDate(1 - ((first.getDay() + 6) % 7)) // weeks start on Monday
    return Array.from({ length: 42 }, (_, i) => { const d = new Date(start); d.setDate(start.getDate() + i); return d })
  }, [month])
  const shift = (n: number) => setMonth(new Date(month.getFullYear(), month.getMonth() + n, 1))

  return (
    <section className="card p-4">
      <div className="mb-3 flex items-center justify-between gap-2">
        <h2 className="text-xl">{month.toLocaleDateString('en-IN', { month: 'long', year: 'numeric' })}</h2>
        <div className="flex items-center gap-1">
          <span className="mr-3 hidden items-center gap-3 text-sm text-muted sm:flex">
            <span className="inline-flex items-center gap-1.5"><i className="h-2.5 w-2.5 rounded-full bg-[#1f7a8c]" /> Trip</span>
            <span className="inline-flex items-center gap-1.5"><i className="h-2.5 w-2.5 rounded-full bg-accent" /> Event</span>
          </span>
          <button className="btn btn-sm" onClick={() => shift(-1)} aria-label="Previous month"><ChevronLeft size={16} /></button>
          <button className="btn btn-sm" onClick={() => { const n = new Date(); setMonth(new Date(n.getFullYear(), n.getMonth(), 1)) }}>Today</button>
          <button className="btn btn-sm" onClick={() => shift(1)} aria-label="Next month"><ChevronRight size={16} /></button>
        </div>
      </div>
      <div className="grid grid-cols-7 gap-px overflow-hidden rounded-md border border-line bg-line text-sm">
        {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map((d) => <div key={d} className="bg-sunken px-2 py-1.5 text-center font-semibold text-muted">{d}</div>)}
        {cells.map((d) => {
          const key = iso(d)
          const items = entries.filter((e) => e.start <= key && key <= e.end)
          const inMonth = d.getMonth() === month.getMonth()
          return (
            <div key={key} className={`min-h-[64px] bg-surface p-1.5 md:min-h-[84px] ${inMonth ? '' : 'opacity-45'}`}>
              <span className={`inline-grid h-6 w-6 place-items-center rounded-full tabular-nums ${key === today ? 'bg-brand font-semibold text-brand-contrast' : ''}`}>{d.getDate()}</span>
              <div className="mt-0.5 space-y-0.5">
                {items.slice(0, 2).map((e) => (
                  <Link key={`${e.kind}${e.id}`} to={e.kind === 'TRIP' ? `/trips/${e.id}` : `/events/${e.id}`} title={e.name}
                    className={`block truncate rounded px-1 text-xs font-medium ${e.kind === 'TRIP' ? 'bg-[#1f7a8c] text-white' : 'bg-accent text-accent-ink'}`}>
                    {e.name}
                  </Link>
                ))}
                {items.length > 2 && <span className="block text-xs text-muted">+{items.length - 2} more</span>}
              </div>
            </div>
          )
        })}
      </div>
    </section>
  )
}
