import { AlertTriangle, Download, Pencil, RefreshCw, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { BudgetPanel } from '../components/BudgetPanel'
import { InvitationPanel } from '../components/InvitationPanel'
import { ItineraryTab } from '../components/ItineraryTab'
import { StayTab, TransportTab } from '../components/OptionsTabs'
import { PackingTab } from '../components/PackingTab'
import { PeopleTab } from '../components/PeopleTab'
import { BusyButton, Empty, ErrorNote, Loading, PageHeader, Select, StatusTag, Tabs, Toggle, useLoad, useToast } from '../components/ui'
import { api, tripRequest, type Trip } from '../lib/api'
import { fmtDate, inr, itineraryText, label, minutes, packedPercent } from '../lib/format'
import { SPIRITUAL_TYPES, STATUSES, TRIP_EXPENSE_CATEGORIES } from '../lib/options'

export function TripDetailPage() {
  const { id } = useParams()
  const toast = useToast()
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') ?? 'overview'
  const { data: trip, error, loading, reload, set } = useLoad(() => api.get<Trip>(`/trips/${id}`), [id])
  const [version, setVersion] = useState(0)
  const [generating, setGenerating] = useState(false)

  if (loading && !trip) return <Loading />
  if (error || !trip) return <ErrorNote message={error ?? 'Could not load this trip.'} onRetry={reload} />

  const base = `/trips/${trip.id}`
  const update = (t: Trip) => { set(t); setVersion((v) => v + 1) }
  const refresh = async () => { await reload(); setVersion((v) => v + 1) }

  async function generate(sections?: string[]) {
    if (trip!.generatedAt && !sections && !confirm('Regenerate the whole plan? Items you added yourself, quotations and packed items are kept. AI-written itinerary and estimates are replaced.')) return
    setGenerating(true)
    try {
      update(await api.post<Trip>(`${base}/generate`, sections ? { sections } : undefined))
      toast.ok('Plan generated')
    } catch (e) { toast.error(e) } finally { setGenerating(false) }
  }
  async function patch(overrides: Record<string, unknown>, done: string) {
    try { update(await api.put<Trip>(base, tripRequest(trip!, overrides))); toast.ok(done) } catch (e) { toast.error(e) }
  }

  const spiritual = SPIRITUAL_TYPES.includes(trip.tripType) || trip.specialRequirements.includes('SPIRITUAL_ACTIVITIES')
  const price = trip.perPersonBudget ?? (trip.totalBudget ? Math.round(trip.totalBudget / trip.participants) : null)

  return (
    <>
      <PageHeader title={trip.name}
        subtitle={<>{trip.startLocation} to {trip.destination}, {fmtDate(trip.departureDate)} to {fmtDate(trip.returnDate)}, {trip.participants} people <StatusTag value={trip.status} /></>}
        actions={<>
          <Link to={`${base}/edit`} className="btn"><Pencil size={16} /> Edit details</Link>
          <button className="btn btn-accent" disabled={generating} onClick={() => generate()}>
            {generating ? <RefreshCw size={16} className="animate-spin" /> : <Sparkles size={16} />} {trip.generatedAt ? 'Regenerate plan' : 'Generate plan'}
          </button>
        </>} />

      {trip.aiMode === 'MOCK' && (
        <p className="mb-4 flex items-start gap-2 rounded-md bg-warn-soft px-3 py-2 text-warn-ink">
          <AlertTriangle size={18} className="mt-0.5 shrink-0" />
          <span>This plan was produced in mock development mode. It uses generic rules and knows nothing about {trip.destination}. Treat every activity and amount as a placeholder.</span>
        </p>
      )}

      <Tabs value={tab} onChange={(t) => setParams({ tab: t }, { replace: true })} tabs={[
        { id: 'overview', label: 'Overview' }, { id: 'itinerary', label: 'Itinerary', count: trip.days.length || undefined },
        { id: 'budget', label: 'Budget' }, { id: 'transport', label: 'Transport', count: trip.transports.length || undefined },
        { id: 'stay', label: 'Stay', count: trip.accommodations.length || undefined },
        { id: 'packing', label: 'Packing', count: trip.packingItems.length || undefined },
        { id: 'people', label: 'People', count: trip.participantList.length || undefined },
        { id: 'invitations', label: 'Invitations' }, { id: 'export', label: 'Export' },
      ]} />

      {generating && <Loading text="Building the plan. This can take up to a minute." />}

      {tab === 'overview' && (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
          <section className="space-y-4">
            {!trip.generatedAt ? (
              <Empty title="No plan yet" action={<button className="btn btn-accent" disabled={generating} onClick={() => generate()}><Sparkles size={16} /> Generate plan</button>}>
                Generate the itinerary, budget, transport and stay options and the packing list from the trip details.
              </Empty>
            ) : trip.analysis ? (
              <div className="card space-y-4 p-5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h2 className="text-2xl">Plan review</h2>
                  <StatusTag value={trip.analysis.feasibility} />
                </div>
                <p className="max-w-prose">{trip.analysis.summary}</p>
                <NoteList title="Check before you confirm" items={trip.analysis.needsConfirmation} tone="warn" />
                <NoteList title="Warnings" items={trip.analysis.warnings} tone="danger" />
                <NoteList title="Assumptions made" items={trip.analysis.assumptions} />
                <p className="text-sm text-muted">Generated {new Date(trip.generatedAt).toLocaleString('en-IN')} ({trip.aiMode === 'MOCK' ? 'mock development mode' : 'AI'}). Suggestions are not verified facts.</p>
              </div>
            ) : null}
          </section>

          <aside className="space-y-4">
            <div className="card p-5">
              <h2 className="mb-3 text-xl">Trip details</h2>
              <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-[15px]">
                {([
                  ['Type', label(trip.tripType)], ['Duration', `${trip.durationDays} day${trip.durationDays > 1 ? 's' : ''}, ${trip.nights} night${trip.nights === 1 ? '' : 's'}`],
                  ['Group', `${trip.participants} people (${trip.children} children, ${trip.seniors} seniors)`],
                  ['Budget', trip.effectiveBudget > 0 ? `${inr(trip.effectiveBudget)} (${inr(trip.effectiveBudget / trip.participants)} per person)` : 'Not set'],
                  ['Transport', trip.transportModes.map(label).join(', ') || 'No preference'], ['Accommodation', label(trip.accommodationType)],
                  ['Food', label(trip.foodPreference)], ['Pace', label(trip.pace)],
                  ['Distance', trip.distanceKm ? `${trip.distanceKm} km one way${trip.driveMinutes ? `, about ${minutes(trip.driveMinutes)} by road` : ''}${trip.distanceSource ? ` (${trip.distanceSource.toLowerCase()})` : ''}` : 'Not entered'],
                  ['Meeting point', trip.meetingPoint || 'Not set'],
                ] as const).map(([k, v]) => <div key={k}><dt className="text-sm text-muted">{k}</dt><dd>{v}</dd></div>)}
              </dl>
              {trip.specialRequirements.length > 0 && <p className="mt-3 flex flex-wrap gap-1.5">{trip.specialRequirements.map((s) => <span key={s} className="tag tag-brand">{label(s)}</span>)}</p>}
              {trip.additionalInstructions && <p className="mt-3 border-t border-line pt-3 text-[15px]"><span className="text-muted">Instructions: </span>{trip.additionalInstructions}</p>}
            </div>
            <div className="card space-y-4 p-5">
              <label className="block"><span className="label">Status</span>
                <Select value={trip.status} onChange={(v) => patch({ status: v }, 'Status updated')} options={STATUSES} />
              </label>
              <Toggle checked={trip.branded} onChange={(v) => patch({ branded: v }, v ? 'Branding on' : 'Branding off')}>Business branding on documents and invitations</Toggle>
              {trip.packingItems.length > 0 && <p className="text-[15px] text-muted">Packing {packedPercent(trip.packingItems)}% done, {trip.participantList.length} of {trip.participants} people registered.</p>}
            </div>
          </aside>
        </div>
      )}

      {tab === 'itinerary' && <ItineraryTab trip={trip} onSaved={update} onRegenerate={() => generate(['ITINERARY'])} busy={generating} />}
      {tab === 'budget' && (
        <BudgetPanel base={base} categories={TRIP_EXPENSE_CATEGORIES} version={version}
          peopleLabel={`${trip.participants} people, ${trip.durationDays} day${trip.durationDays > 1 ? 's' : ''}`}
          onSettings={async (contingencyPercent, advancePercent) => { set(await api.put<Trip>(base, tripRequest(trip, { contingencyPercent, advancePercent }))) }}
          exportPath={`${base}/export/budget.pdf`} />
      )}
      {tab === 'transport' && <TransportTab trip={trip} onChanged={refresh} onRegenerate={() => generate(['TRANSPORT'])} busy={generating} />}
      {tab === 'stay' && <StayTab trip={trip} onChanged={refresh} onRegenerate={() => generate(['STAY'])} busy={generating} />}
      {tab === 'packing' && <PackingTab trip={trip} onChange={set} onRegenerate={() => generate(['PACKING'])} busy={generating} />}
      {tab === 'people' && <PeopleTab trip={trip} onChanged={refresh} />}
      {tab === 'invitations' && (
        <InvitationPanel base={base} kind="trip" spiritual={spiritual} branded={trip.branded}
          defaults={{ pricePerPerson: price, meetingPoint: trip.meetingPoint }} invitations={trip.invitations} onChanged={refresh} />
      )}
      {tab === 'export' && <ExportTab trip={trip} />}
    </>
  )
}

function NoteList({ title, items, tone }: { title: string; items: string[]; tone?: 'warn' | 'danger' }) {
  if (!items || items.length === 0) return null
  return (
    <div className={tone === 'warn' ? 'rounded-md bg-warn-soft p-3 text-warn-ink' : tone === 'danger' ? 'rounded-md bg-danger-soft p-3' : ''}>
      <h3 className="font-sans text-base font-semibold">{title}</h3>
      <ul className="mt-1 list-disc space-y-0.5 pl-5 text-[15px]">{items.map((i, n) => <li key={n}>{i}</li>)}</ul>
    </div>
  )
}

function ExportTab({ trip }: { trip: Trip }) {
  const toast = useToast()
  const base = `/trips/${trip.id}`
  const dl = (path: string) => async () => { try { await api.download(path) } catch (e) { toast.error(e) } }
  const docs = [
    { type: 'itinerary', title: 'Trip Itinerary', text: 'Day-by-day plan with timings marked as indicative.', ready: trip.days.length > 0 },
    { type: 'budget', title: 'Cost Breakdown', text: 'Every cost line by category, with estimates and quotations marked.', ready: trip.expenses.length > 0 },
    { type: 'quotation', title: 'Customer Quotation', text: 'Per person price summary to send to a customer. Uses your terms from the business profile.', ready: trip.expenses.length > 0 },
    { type: 'participants', title: 'Participant List', text: 'Names, contacts and payment status. Contains personal data, share with care.', ready: trip.participantList.length > 0 },
    { type: 'packing', title: 'Packing Checklist', text: 'Checklist grouped by category, ready to print.', ready: trip.packingItems.length > 0 },
  ]
  return (
    <div className="space-y-4">
      <div className="grid gap-3 md:grid-cols-2">
        {docs.map((d) => (
          <div key={d.type} className="card flex items-center gap-4 p-4">
            <div className="min-w-0 flex-1">
              <h3 className="font-sans text-lg font-semibold">{d.title}</h3>
              <p className="text-[15px] text-muted">{d.ready ? d.text : 'Nothing to export yet.'}</p>
            </div>
            <BusyButton className="btn btn-primary" disabled={!d.ready} onClick={dl(`${base}/export/${d.type}.pdf`)}><Download size={16} /> PDF</BusyButton>
          </div>
        ))}
        <div className="card flex items-center gap-4 p-4">
          <div className="min-w-0 flex-1">
            <h3 className="font-sans text-lg font-semibold">Participants spreadsheet</h3>
            <p className="text-[15px] text-muted">CSV file for Excel or Google Sheets.</p>
          </div>
          <BusyButton className="btn" disabled={trip.participantList.length === 0} onClick={dl(`${base}/participants.csv`)}><Download size={16} /> CSV</BusyButton>
        </div>
        <div className="card flex items-center gap-4 p-4">
          <div className="min-w-0 flex-1">
            <h3 className="font-sans text-lg font-semibold">Itinerary as text</h3>
            <p className="text-[15px] text-muted">Copy the itinerary to paste into any chat.</p>
          </div>
          <button className="btn" disabled={trip.days.length === 0}
            onClick={() => navigator.clipboard.writeText(itineraryText(trip)).then(() => toast.ok('Itinerary copied'), () => toast.error('Copying is blocked by the browser.'))}>Copy</button>
        </div>
      </div>
      <p className="max-w-prose text-[15px] text-muted">PDFs use a Latin font unless the server is given a Unicode font, so Hindi text in names or notes may not print. Your administrator can set this up with the PDF_FONT_PATH setting.</p>
    </div>
  )
}
