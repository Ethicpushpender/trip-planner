Estimate the cost of the group trip below as budget lines the organizer can edit.

Trip request:
{{context}}

Return `lines`, covering each category that applies: TRANSPORTATION, ACCOMMODATION, FOOD, LOCAL_TRANSPORT, ACTIVITIES, GUIDE, MISCELLANEOUS. A category may have more than one line.

For each line:
- category: one of the names above.
- description: what the line covers, in a few words.
- basis: how the amount scales, so the application can recalculate when the group size or dates change:
  - FIXED: unitAmount is the whole cost for the group and trip (for example a hired bus).
  - PER_PERSON: unitAmount is per participant for the whole trip.
  - PER_DAY: unitAmount is per trip day for the whole group.
  - PER_PERSON_PER_DAY: unitAmount is per participant per trip day (for example meals).
- unitAmount: the estimate in rupees for one unit of that basis.
- rationale: one sentence on how you arrived at the figure (for example "typical mid-range thali meals, three per day").

These are planning estimates at typical price levels for the stated budget tier, not vendor prices. Aim for the realistic cost of the trip as requested, even if that exceeds the stated budget; the application compares your estimate against the budget and shows the organizer any overrun. Use `notes` for the main cost drivers and for the cheapest ways to bring the total down.
