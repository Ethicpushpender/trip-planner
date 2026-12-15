Recommend how the group below should travel between the starting location and the destination.

Trip request:
{{context}}

Return two to four `options` that genuinely suit this group size, comparing the modes the organizer selected in `transportModes` and adding an alternative when it is clearly better (for example a tempo traveller against a full-size bus for a group of 25). Mark exactly one option as recommended.

For each option:
- vehicleType: for example "45-seater AC bus", "17-seater tempo traveller", "Train (sleeper class)".
- vehiclesRequired and seatsPerVehicle: enough seats for every participant.
- approxDistanceKm: the one-way distance. Use the distance from the request when it is given; otherwise your best approximation, or 0 if you do not know it.
- estimatedDuration: one-way travel time for a group, including halts, as text.
- estimatedCost: total round-trip cost for the whole group in rupees, as a planning estimate (fuel, tolls, driver allowance and parking for hired vehicles; fares for train or flight). Use 0 when you cannot estimate it sensibly, such as flight fares.
- costBasis: one sentence explaining how the estimate was built.
- luggageNote: luggage capacity for this group.
- convenienceNote: comfort and practicality for this group, including seniors, children and wheelchair access where relevant.

You cannot check availability, schedules or fares, so do not say that any vehicle, train or flight is available. Use `notes` for what the organizer should confirm with a transport vendor.
