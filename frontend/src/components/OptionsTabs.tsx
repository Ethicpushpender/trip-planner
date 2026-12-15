import { Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { api, type Stay, type Transport, type Trip } from '../lib/api'
import { inr, label, numOrNull } from '../lib/format'
import { COST_STATUSES } from '../lib/options'
import { BusyButton, Empty, EstimateTag, Field, Modal, Select, StatusTag, useToast } from './ui'

interface TabProps { trip: Trip; onChanged: () => Promise<void>; onRegenerate: () => void; busy: boolean }

const s = (v: unknown) => (v == null ? '' : String(v))

function Fact({ k, children }: { k: string; children: ReactNode }) {
  return <div><dt className="text-sm text-muted">{k}</dt><dd>{children}</dd></div>
}

function CostTag({ status, source }: { status: string; source: string }) {
  if (status === 'ESTIMATE') return <EstimateTag text={source === 'AI' ? 'AI estimate, not a quotation' : 'Estimate'} />
  return <StatusTag value={status} />
}

// ---------------- transport ----------------

type TDraft = { id?: number; vehicleType: string; vehiclesRequired: string; seatsPerVehicle: string; distanceKm: string; estimatedDuration: string; estimatedCost: string
  costBasis: string; luggageNote: string; convenienceNote: string; selected: boolean; status: string; vendorName: string; vendorContact: string; quotedCost: string }

const tDraft = (t?: Transport, trip?: Trip): TDraft => ({
  id: t?.id, vehicleType: t?.vehicleType ?? '', vehiclesRequired: s(t?.vehiclesRequired ?? 1), seatsPerVehicle: s(t?.seatsPerVehicle ?? ''), distanceKm: s(t?.distanceKm ?? trip?.distanceKm),
  estimatedDuration: t?.estimatedDuration ?? '', estimatedCost: s(t?.estimatedCost), costBasis: t?.costBasis ?? '', luggageNote: t?.luggageNote ?? '', convenienceNote: t?.convenienceNote ?? '',
  selected: t?.selected ?? false, status: t?.status ?? 'ESTIMATE', vendorName: t?.vendorName ?? '', vendorContact: t?.vendorContact ?? '', quotedCost: s(t?.quotedCost),
})
const tBody = (d: TDraft) => ({
  ...d, vehiclesRequired: Number(d.vehiclesRequired) || 1, seatsPerVehicle: Number(d.seatsPerVehicle) || 0, distanceKm: numOrNull(d.distanceKm),
  estimatedCost: numOrNull(d.estimatedCost), quotedCost: numOrNull(d.quotedCost),
})

export function TransportTab({ trip, onChanged, onRegenerate, busy }: TabProps) {
  const toast = useToast()
  const [draft, setDraft] = useState<TDraft | null>(null)
  const base = `/trips/${trip.id}/transport`
  const run = async (fn: () => Promise<unknown>, done: string) => { try { await fn(); await onChanged(); toast.ok(done) } catch (e) { toast.error(e) } }
  const save = () => run(async () => {
    if (!draft!.vehicleType.trim()) throw new Error('Enter the vehicle type.')
    await (draft!.id ? api.put(`${base}/${draft!.id}`, tBody(draft!)) : api.post(base, tBody(draft!)))
    setDraft(null)
  }, 'Transport option saved')
  const select = (t: Transport) => run(() => api.put(`${base}/${t.id}`, tBody({ ...tDraft(t), selected: !t.selected })), t.selected ? 'Selection removed' : 'Option selected')
  const set = (p: Partial<TDraft>) => setDraft((d) => ({ ...d!, ...p }))

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2">
        <button className="btn btn-primary" onClick={() => setDraft(tDraft(undefined, trip))}><Plus size={16} /> Add transport option</button>
        <button className="btn ml-auto" disabled={busy} onClick={onRegenerate}><RefreshCw size={16} /> {trip.transports.length ? 'Regenerate suggestions' : 'Suggest options'}</button>
      </div>
      <p className="max-w-prose text-[15px] text-muted">These are options to compare for {trip.participants} people. Availability and fares are not checked. Get a quotation from the operator and record it here.</p>
      {!trip.distanceKm && <p className="rounded-md bg-warn-soft px-3 py-2 text-warn-ink">No distance is entered for this trip, so travel time and distance-based costs cannot be estimated. Add the one-way distance under Edit details.</p>}
      {trip.transports.length === 0 ? <Empty title="No transport options yet">Ask for suggestions or add the option you already have in mind.</Empty> : (
        <div className="grid gap-3 lg:grid-cols-2">
          {trip.transports.map((t) => (
            <article key={t.id} className={`card p-4 ${t.selected ? 'border-2 border-brand' : ''}`}>
              <div className="flex flex-wrap items-start justify-between gap-2">
                <h3 className="font-sans text-xl font-semibold">{t.vehicleType}</h3>
                <span className="flex flex-wrap gap-1.5">
                  {t.selected && <span className="tag tag-brand">Selected</span>}
                  {t.recommended && <span className="tag tag-ok">Suggested fit</span>}
                  <CostTag status={t.status} source={t.source} />
                </span>
              </div>
              <dl className="mt-3 grid grid-cols-2 gap-x-4 gap-y-2 text-[15px] sm:grid-cols-3">
                <Fact k="Vehicles required">{t.vehiclesRequired}{t.seatsPerVehicle > 0 ? ` × ${t.seatsPerVehicle} seats` : ''}</Fact>
                <Fact k="Distance">{t.distanceKm ? `${t.distanceKm} km one way` : 'Not known'}</Fact>
                <Fact k="Travel duration">{t.estimatedDuration || 'Not known'}</Fact>
                <Fact k={t.quotedCost != null ? 'Quoted cost' : 'Estimated cost'}><strong>{t.effectiveCost != null ? inr(t.effectiveCost) : 'Not estimated'}</strong></Fact>
                <Fact k="Per person">{t.effectiveCost != null ? inr(t.effectiveCost / trip.participants) : '—'}</Fact>
                {t.vendorName && <Fact k="Vendor">{t.vendorName}{t.vendorContact ? `, ${t.vendorContact}` : ''}</Fact>}
              </dl>
              {t.costBasis && <p className="mt-2 text-sm text-muted">How this was costed: {t.costBasis}</p>}
              {t.luggageNote && <p className="mt-2 text-[15px]"><span className="text-muted">Luggage: </span>{t.luggageNote}</p>}
              {t.convenienceNote && <p className="text-[15px]"><span className="text-muted">Convenience: </span>{t.convenienceNote}</p>}
              <div className="mt-3 flex flex-wrap gap-1.5 border-t border-line pt-3">
                <BusyButton className={`btn btn-sm ${t.selected ? '' : 'btn-primary'}`} onClick={() => select(t)}>{t.selected ? 'Unselect' : 'Select this option'}</BusyButton>
                <button className="btn btn-sm" onClick={() => setDraft(tDraft(t))}><Pencil size={14} /> Edit or add quotation</button>
                <BusyButton className="btn btn-danger btn-sm ml-auto" aria-label={`Delete ${t.vehicleType}`} onClick={async () => { if (confirm(`Delete "${t.vehicleType}"?`)) await run(() => api.del(`${base}/${t.id}`), 'Option deleted') }}><Trash2 size={14} /></BusyButton>
              </div>
            </article>
          ))}
        </div>
      )}
      <p className="text-sm text-muted">Selecting an option does not change the budget. Update the Transportation line in the Budget tab with the agreed amount.</p>

      {draft && (
        <Modal title={draft.id ? 'Edit transport option' : 'Add transport option'} onClose={() => setDraft(null)} wide>
          <div className="grid gap-3 sm:grid-cols-3">
            <Field label="Vehicle type" className="sm:col-span-3"><input className="input" value={draft.vehicleType} onChange={(e) => set({ vehicleType: e.target.value })} placeholder="Tempo Traveller (17 seater)" /></Field>
            <Field label="Vehicles required"><input className="input" type="number" min={1} value={draft.vehiclesRequired} onChange={(e) => set({ vehiclesRequired: e.target.value })} /></Field>
            <Field label="Seats per vehicle"><input className="input" type="number" min={0} value={draft.seatsPerVehicle} onChange={(e) => set({ seatsPerVehicle: e.target.value })} /></Field>
            <Field label="Distance (km, one way)"><input className="input" type="number" min={0} value={draft.distanceKm} onChange={(e) => set({ distanceKm: e.target.value })} /></Field>
            <Field label="Travel duration"><input className="input" value={draft.estimatedDuration} onChange={(e) => set({ estimatedDuration: e.target.value })} placeholder="About 4 hours" /></Field>
            <Field label="Estimated cost (₹)"><input className="input" type="number" min={0} value={draft.estimatedCost} onChange={(e) => set({ estimatedCost: e.target.value })} /></Field>
            <Field label="Cost status"><Select value={draft.status} onChange={(v) => set({ status: v })} options={COST_STATUSES} /></Field>
            <Field label="Vendor name"><input className="input" value={draft.vendorName} onChange={(e) => set({ vendorName: e.target.value })} /></Field>
            <Field label="Vendor contact"><input className="input" value={draft.vendorContact} onChange={(e) => set({ vendorContact: e.target.value })} /></Field>
            <Field label="Quoted cost (₹)" hint="Overrides the estimate."><input className="input" type="number" min={0} value={draft.quotedCost} onChange={(e) => set({ quotedCost: e.target.value, status: e.target.value && draft.status === 'ESTIMATE' ? 'QUOTED' : draft.status })} /></Field>
            <Field label="Luggage" className="sm:col-span-3"><input className="input" value={draft.luggageNote} onChange={(e) => set({ luggageNote: e.target.value })} /></Field>
            <Field label="Convenience notes" className="sm:col-span-3"><input className="input" value={draft.convenienceNote} onChange={(e) => set({ convenienceNote: e.target.value })} /></Field>
          </div>
          <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={() => setDraft(null)}>Cancel</button><BusyButton className="btn btn-primary" onClick={save}>Save option</BusyButton></div>
        </Modal>
      )}
    </div>
  )
}

// ---------------- accommodation ----------------

type SDraft = { id?: number; name: string; stayType: string; locationHint: string; roomsRequired: string; sharing: string; roomCostPerNight: string; nights: string
  accessibilityNote: string; distanceNote: string; selected: boolean; status: string; vendorName: string; vendorContact: string; quotedCost: string }

const sDraft = (a: Stay | undefined, trip: Trip): SDraft => ({
  id: a?.id, name: a?.name ?? '', stayType: a?.stayType ?? '', locationHint: a?.locationHint ?? '', roomsRequired: s(a?.roomsRequired ?? Math.ceil(trip.participants / 3)), sharing: a?.sharing ?? '',
  roomCostPerNight: s(a?.roomCostPerNight), nights: s(a?.nights ?? trip.nights), accessibilityNote: a?.accessibilityNote ?? '', distanceNote: a?.distanceNote ?? '',
  selected: a?.selected ?? false, status: a?.status ?? 'ESTIMATE', vendorName: a?.vendorName ?? '', vendorContact: a?.vendorContact ?? '', quotedCost: s(a?.quotedCost),
})
const sBody = (d: SDraft) => ({ ...d, roomsRequired: Number(d.roomsRequired) || 0, nights: Number(d.nights) || 0, roomCostPerNight: numOrNull(d.roomCostPerNight), quotedCost: numOrNull(d.quotedCost) })

export function StayTab({ trip, onChanged, onRegenerate, busy }: TabProps) {
  const toast = useToast()
  const [draft, setDraft] = useState<SDraft | null>(null)
  const base = `/trips/${trip.id}/stays`
  const run = async (fn: () => Promise<unknown>, done: string) => { try { await fn(); await onChanged(); toast.ok(done) } catch (e) { toast.error(e) } }
  const save = () => run(async () => {
    if (!draft!.name.trim()) throw new Error('Enter a name for this stay option.')
    await (draft!.id ? api.put(`${base}/${draft!.id}`, sBody(draft!)) : api.post(base, sBody(draft!)))
    setDraft(null)
  }, 'Stay option saved')
  const select = (a: Stay) => run(() => api.put(`${base}/${a.id}`, sBody({ ...sDraft(a, trip), selected: !a.selected })), a.selected ? 'Selection removed' : 'Option selected')
  const set = (p: Partial<SDraft>) => setDraft((d) => ({ ...d!, ...p }))
  const draftTotal = draft ? (Number(draft.roomsRequired) || 0) * (Number(draft.nights) || 0) * (Number(draft.roomCostPerNight) || 0) : 0

  if (trip.nights === 0 && trip.accommodations.length === 0) {
    return <Empty title="Same-day trip" action={<button className="btn" onClick={() => setDraft(sDraft(undefined, trip))}>Add a stay anyway</button>}>
      This trip has no overnight stay, so no accommodation is planned.
      {draft && <StayModal draft={draft} set={set} total={draftTotal} people={trip.participants} onClose={() => setDraft(null)} onSave={save} />}
    </Empty>
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2">
        <button className="btn btn-primary" onClick={() => setDraft(sDraft(undefined, trip))}><Plus size={16} /> Add stay option</button>
        <button className="btn ml-auto" disabled={busy} onClick={onRegenerate}><RefreshCw size={16} /> {trip.accommodations.length ? 'Regenerate suggestions' : 'Suggest options'}</button>
      </div>
      <p className="max-w-prose text-[15px] text-muted">Suggestions describe a type of stay for {trip.participants} people over {trip.nights} night{trip.nights === 1 ? '' : 's'}, not a specific property. Room rates are estimates until you record a quotation.</p>
      {trip.accommodations.length === 0 ? <Empty title="No stay options yet">Ask for suggestions or add the property you are considering.</Empty> : (
        <div className="grid gap-3 lg:grid-cols-2">
          {trip.accommodations.map((a) => (
            <article key={a.id} className={`card p-4 ${a.selected ? 'border-2 border-brand' : ''}`}>
              <div className="flex flex-wrap items-start justify-between gap-2">
                <h3 className="font-sans text-xl font-semibold">{a.name}</h3>
                <span className="flex flex-wrap gap-1.5">
                  {a.selected && <span className="tag tag-brand">Selected</span>}
                  {a.recommended && <span className="tag tag-ok">Suggested fit</span>}
                  <CostTag status={a.status} source={a.source} />
                </span>
              </div>
              {(a.stayType || a.locationHint) && <p className="text-muted">{[label(a.stayType), a.locationHint].filter(Boolean).join(', ')}</p>}
              <dl className="mt-3 grid grid-cols-2 gap-x-4 gap-y-2 text-[15px] sm:grid-cols-3">
                <Fact k="Rooms required">{a.roomsRequired}{a.sharing ? ` (${a.sharing})` : ''}</Fact>
                <Fact k="Room cost per night">{a.roomCostPerNight != null ? inr(a.roomCostPerNight) : 'Not estimated'}</Fact>
                <Fact k="Nights">{a.nights}</Fact>
                <Fact k={a.quotedCost != null ? 'Quoted total' : 'Estimated total'}><strong>{a.effectiveCost != null ? inr(a.effectiveCost) : 'Not estimated'}</strong></Fact>
                <Fact k="Per person">{a.effectiveCost != null ? inr(a.effectiveCost / trip.participants) : '—'}</Fact>
                {a.vendorName && <Fact k="Vendor">{a.vendorName}{a.vendorContact ? `, ${a.vendorContact}` : ''}</Fact>}
              </dl>
              {a.accessibilityNote && <p className="mt-2 text-[15px]"><span className="text-muted">Accessibility: </span>{a.accessibilityNote}</p>}
              {a.distanceNote && <p className="text-[15px]"><span className="text-muted">Distance from attractions: </span>{a.distanceNote}</p>}
              <div className="mt-3 flex flex-wrap gap-1.5 border-t border-line pt-3">
                <BusyButton className={`btn btn-sm ${a.selected ? '' : 'btn-primary'}`} onClick={() => select(a)}>{a.selected ? 'Unselect' : 'Select this option'}</BusyButton>
                <button className="btn btn-sm" onClick={() => setDraft(sDraft(a, trip))}><Pencil size={14} /> Edit or add quotation</button>
                <BusyButton className="btn btn-danger btn-sm ml-auto" aria-label={`Delete ${a.name}`} onClick={async () => { if (confirm(`Delete "${a.name}"?`)) await run(() => api.del(`${base}/${a.id}`), 'Option deleted') }}><Trash2 size={14} /></BusyButton>
              </div>
            </article>
          ))}
        </div>
      )}
      <p className="text-sm text-muted">Selecting an option does not change the budget. Update the Accommodation line in the Budget tab with the agreed amount.</p>
      {draft && <StayModal draft={draft} set={set} total={draftTotal} people={trip.participants} onClose={() => setDraft(null)} onSave={save} />}
    </div>
  )
}

function StayModal({ draft, set, total, people, onClose, onSave }: { draft: SDraft; set: (p: Partial<SDraft>) => void; total: number; people: number; onClose: () => void; onSave: () => Promise<void> }) {
  return (
    <Modal title={draft.id ? 'Edit stay option' : 'Add stay option'} onClose={onClose} wide>
      <div className="grid gap-3 text-left sm:grid-cols-3">
        <Field label="Name" className="sm:col-span-2"><input className="input" value={draft.name} onChange={(e) => set({ name: e.target.value })} placeholder="Dharamshala near the temple" /></Field>
        <Field label="Type"><input className="input" value={draft.stayType} onChange={(e) => set({ stayType: e.target.value })} placeholder="Dharamshala" /></Field>
        <Field label="Area or address" className="sm:col-span-3"><input className="input" value={draft.locationHint} onChange={(e) => set({ locationHint: e.target.value })} /></Field>
        <Field label="Rooms required"><input className="input" type="number" min={0} value={draft.roomsRequired} onChange={(e) => set({ roomsRequired: e.target.value })} /></Field>
        <Field label="Sharing"><input className="input" value={draft.sharing} onChange={(e) => set({ sharing: e.target.value })} placeholder="Triple sharing" /></Field>
        <Field label="Nights"><input className="input" type="number" min={0} value={draft.nights} onChange={(e) => set({ nights: e.target.value })} /></Field>
        <Field label="Room cost per night (₹)" hint={total > 0 ? `${inr(total)} total, ${inr(total / people)} per person` : undefined}><input className="input" type="number" min={0} value={draft.roomCostPerNight} onChange={(e) => set({ roomCostPerNight: e.target.value })} /></Field>
        <Field label="Quoted total (₹)" hint="Overrides the calculation."><input className="input" type="number" min={0} value={draft.quotedCost} onChange={(e) => set({ quotedCost: e.target.value, status: e.target.value && draft.status === 'ESTIMATE' ? 'QUOTED' : draft.status })} /></Field>
        <Field label="Cost status"><Select value={draft.status} onChange={(v) => set({ status: v })} options={COST_STATUSES} /></Field>
        <Field label="Vendor name"><input className="input" value={draft.vendorName} onChange={(e) => set({ vendorName: e.target.value })} /></Field>
        <Field label="Vendor contact" className="sm:col-span-2"><input className="input" value={draft.vendorContact} onChange={(e) => set({ vendorContact: e.target.value })} /></Field>
        <Field label="Accessibility" className="sm:col-span-3"><input className="input" value={draft.accessibilityNote} onChange={(e) => set({ accessibilityNote: e.target.value })} placeholder="Lift, ground-floor rooms, ramps" /></Field>
        <Field label="Distance from attractions" className="sm:col-span-3"><input className="input" value={draft.distanceNote} onChange={(e) => set({ distanceNote: e.target.value })} /></Field>
      </div>
      <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={onClose}>Cancel</button><BusyButton className="btn btn-primary" onClick={onSave}>Save option</BusyButton></div>
    </Modal>
  )
}
