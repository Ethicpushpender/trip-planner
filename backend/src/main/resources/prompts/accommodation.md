Suggest where the group below should stay.

Trip request:
{{context}}

If `accommodationType` is NONE or the trip has no nights, return an empty `options` list and explain in `notes`.

Otherwise return two or three `options`, with exactly one marked recommended. Describe the kind of property and the area rather than promising a specific booking: you may mention a well-known locality, but do not present a named hotel as available or quote its price.

For each option:
- stayType: BUDGET_HOTEL, STANDARD_HOTEL, PREMIUM_HOTEL, ASHRAM_DHARAMSHALA or RESORT.
- name: a short label such as "Standard hotel near the main temple area".
- locationHint: which part of the destination suits this group and why.
- roomsRequired and sharing: rooms needed for this group and the sharing pattern you assumed (for example "Twin sharing; families of four in one room"). Keep families together and give seniors ground-floor or lift-access rooms where relevant.
- approxRoomCostPerNight: a planning estimate per room per night in rupees at typical price levels for that stay type.
- nights: number of nights.
- accessibilityNote: lifts, ramps, western toilets, ground-floor rooms and similar points to ask the property about.
- distanceNote: approximate distance or travel time to the main attractions, labelled approximate.

Use `notes` for what the organizer should confirm before booking (check-in and check-out times, extra beds, meal plans, ID requirements, cancellation terms).
