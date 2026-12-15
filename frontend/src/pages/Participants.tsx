import { Download } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { BusyButton, Empty, ErrorNote, Loading, PageHeader, Select, Stat, StatusTag, useLoad, useToast } from '../components/ui'
import { api, type Participant, type ParticipantStats } from '../lib/api'
import { inr, label } from '../lib/format'
import { PAYMENT_STATUSES } from '../lib/options'

export function ParticipantsPage() {
  const toast = useToast()
  const { data, error, loading, reload } = useLoad(() => api.get<{ participants: Participant[]; stats: ParticipantStats }>('/participants'), [])
  const [status, setStatus] = useState('ALL')
  const [tripId, setTripId] = useState('ALL')
  const [query, setQuery] = useState('')
  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load participants.'} onRetry={reload} />
  const { participants, stats } = data
  const trips = [...new Map(participants.map((p) => [p.tripId, p.tripName])).entries()]
  const q = query.trim().toLowerCase()
  const shown = participants.filter((p) => (status === 'ALL' || p.paymentStatus === status) && (tripId === 'ALL' || String(p.tripId) === tripId)
    && (!q || `${p.name} ${p.mobile ?? ''} ${p.email ?? ''}`.toLowerCase().includes(q)))

  return (
    <>
      <PageHeader title="Participants" subtitle="Everyone registered across your trips. Add or edit people from a trip's People tab."
        actions={<BusyButton className="btn" disabled={participants.length === 0} onClick={() => api.download('/participants.csv').catch((e) => toast.error(e))}><Download size={16} /> Export CSV</BusyButton>} />
      {participants.length === 0 ? (
        <Empty title="No participants yet" action={<Link to="/trips" className="btn btn-primary">Go to My Trips</Link>}>Open a trip and add people under its People tab.</Empty>
      ) : (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Stat label="Total participants" value={stats.total} />
            <Stat label="Confirmed" value={stats.confirmed} />
            <Stat label="Payment pending" value={stats.pending} tone={stats.pending > 0 ? 'danger' : undefined} />
            <Stat label="Amount collected" value={inr(stats.collected)} hint={`${inr(stats.outstanding)} outstanding`} />
          </div>
          <div className="flex flex-wrap gap-2">
            <input className="input max-w-xs" placeholder="Search name, mobile or email" aria-label="Search participants" value={query} onChange={(e) => setQuery(e.target.value)} />
            <Select className="input w-auto" aria-label="Trip" value={tripId} onChange={setTripId} options={[{ value: 'ALL', label: 'All trips' }, ...trips.map(([id, name]) => ({ value: String(id), label: name }))]} />
            <Select className="input w-auto" aria-label="Payment status" value={status} onChange={setStatus} options={[{ value: 'ALL', label: 'All payment statuses' }, ...PAYMENT_STATUSES.map((s) => ({ value: s, label: label(s) }))]} />
          </div>
          {shown.length === 0 ? <p className="text-muted">No participants match.</p> : (
            <div className="card overflow-x-auto">
              <table className="table min-w-[680px]">
                <thead><tr><th>Name</th><th>Trip</th><th>Contact</th><th>Status</th><th className="num">Due</th><th className="num">Paid</th></tr></thead>
                <tbody>
                  {shown.map((p) => (
                    <tr key={p.id}>
                      <td><span className="font-semibold">{p.name}</span><span className="block text-sm text-muted">{label(p.ageGroup)}{p.confirmed ? ', confirmed' : ''}</span></td>
                      <td><Link className="text-brand underline" to={`/trips/${p.tripId}?tab=people`}>{p.tripName}</Link></td>
                      <td className="text-[15px]">{p.mobile || '—'}{p.email && <span className="block text-sm text-muted">{p.email}</span>}</td>
                      <td><StatusTag value={p.paymentStatus} /></td>
                      <td className="num">{p.amountDue != null ? inr(p.amountDue) : '—'}</td>
                      <td className="num">{inr(p.amountPaid)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </>
  )
}
