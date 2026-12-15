import { Link } from 'react-router-dom'
import { ErrorNote, Loading, PageHeader, useLoad } from '../components/ui'
import { api, type Templates } from '../lib/api'
import { label } from '../lib/format'

export function TemplatesPage() {
  const { data, error, loading, reload } = useLoad(() => api.get<Templates>('/templates'), [])
  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load templates.'} onRetry={reload} />
  return (
    <>
      <PageHeader title="Templates" subtitle="Start with the usual settings filled in. You choose dates, budget and everything else before anything is generated." />
      <h2 className="mb-3 text-2xl">Trips</h2>
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
        {data.trips.map((t) => (
          <article key={t.id} className="card flex flex-col p-4">
            <h3 className="font-sans text-lg font-semibold">{t.name}</h3>
            <p className="text-muted">{t.description}</p>
            <p className="mt-2 text-[15px]">{t.values.startLocation} to {t.values.destination}, {t.values.days} day{t.values.days > 1 ? 's' : ''}, {t.values.participants} people</p>
            <p className="mt-2 flex flex-wrap gap-1.5">
              <span className="tag tag-brand">{label(t.values.tripType)}</span>
              <span className="tag tag-neutral">{label(t.values.budgetTier)}</span>
              <span className="tag tag-neutral">{label(t.values.accommodationType)}</span>
            </p>
            <Link to={`/trips/new?template=${t.id}`} className="btn btn-primary mt-4 self-start">Use this template</Link>
          </article>
        ))}
      </div>
      <h2 className="mb-3 mt-8 text-2xl">Events</h2>
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
        {data.events.map((t) => (
          <article key={t.id} className="card flex flex-col p-4">
            <h3 className="font-sans text-lg font-semibold">{t.name}</h3>
            <p className="text-muted">{t.description}</p>
            <p className="mt-2 text-[15px]">{t.values.attendees} attendees, {t.values.durationHours} hours from {t.values.startTime}</p>
            <p className="mt-2"><span className="tag tag-brand">{label(t.values.eventType)}</span></p>
            <Link to={`/events?template=${t.id}`} className="btn btn-primary mt-4 self-start">Use this template</Link>
          </article>
        ))}
      </div>
    </>
  )
}
