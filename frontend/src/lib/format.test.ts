import { describe, expect, it } from 'vitest'
import type { Trip } from './api'
import { addDays, daysBetween, inr, itineraryText, label, minutes, numOrNull, packedPercent, whatsappUrl } from './format'

describe('format helpers', () => {
  it('formats rupees with Indian digit grouping', () => {
    expect(inr(62500)).toBe('₹62,500')
    expect(inr(1250000)).toBe('₹12,50,000')
    expect(inr(2499.6)).toBe('₹2,500')
    expect(inr(undefined)).toBe('—')
  })

  it('turns enum names into labels', () => {
    expect(label('SPIRITUAL_TOUR')).toBe('Spiritual tour')
    expect(label('ASHRAM_DHARAMSHALA')).toBe('Ashram / Dharamshala')
    expect(label('TEMPO_TRAVELLER')).toBe('Tempo Traveller')
    expect(label(undefined)).toBe('')
  })

  it('counts trip days inclusively', () => {
    expect(daysBetween('2027-01-16', '2027-01-17')).toBe(2)
    expect(daysBetween('2027-01-16', '2027-01-16')).toBe(1)
    expect(daysBetween('2027-01-16', '2027-01-10')).toBe(0)
    expect(daysBetween('', '2027-01-10')).toBe(0)
    expect(addDays('2027-01-31', 1)).toBe('2027-02-01')
    expect(addDays('2028-02-28', 1)).toBe('2028-02-29')
  })

  it('formats durations', () => {
    expect(minutes(45)).toBe('45 min')
    expect(minutes(120)).toBe('2 h')
    expect(minutes(135)).toBe('2 h 15 min')
    expect(minutes(0)).toBe('')
  })

  it('builds a URL-encoded WhatsApp click-to-chat link', () => {
    const message = 'Hare Krishna 🙏\n*Vrindavan Yatra* & more\n₹2,500 per person\nगंतव्य: वृंदावन'
    const url = whatsappUrl(message)
    expect(url.startsWith('https://wa.me/?text=')).toBe(true)
    // "*" is a legal unreserved URL character and is left as is; WhatsApp reads it as bold.
    expect(url.split('text=')[1]).not.toMatch(/[\n &?#=]|₹/)
    expect(decodeURIComponent(url.split('text=')[1])).toBe(message)
    expect(whatsappUrl('Hi', '+91 98123-45678')).toBe('https://wa.me/919812345678?text=Hi')
  })

  it('computes packing completion', () => {
    expect(packedPercent([])).toBe(0)
    expect(packedPercent([{ packed: true }, { packed: false }, { packed: true }])).toBe(67)
    expect(packedPercent([{ packed: true }])).toBe(100)
  })

  it('parses optional numbers', () => {
    expect(numOrNull('')).toBeNull()
    expect(numOrNull('12.5')).toBe(12.5)
    expect(numOrNull('abc')).toBeNull()
    expect(numOrNull(0)).toBe(0)
  })

  it('writes a shareable plain-text itinerary', () => {
    const trip = {
      name: 'Vrindavan Yatra', startLocation: 'Delhi', destination: 'Vrindavan', departureDate: '2027-01-16', returnDate: '2027-01-17', durationDays: 2,
      days: [{ dayNumber: 1, date: '2027-01-16', title: 'Arrival', activities: [{ startTime: '06:00', title: 'Depart from Delhi', needsConfirmation: true }] }],
    } as unknown as Trip
    const text = itineraryText(trip)
    expect(text).toContain('*Vrindavan Yatra*')
    expect(text).toContain('06:00 Depart from Delhi (to be confirmed)')
    expect(text).toContain('*Day 1')
  })
})
