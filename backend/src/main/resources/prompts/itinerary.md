Create a day-by-day itinerary for the group trip below.

Trip request:
{{context}}

Produce exactly one entry in `days` for each day of the trip (the `days` field of the request), numbered from 1. Day 1 starts with departure from the starting location and the last day ends with the return there.

For each day give:
- title and location (the main place the group is in that day).
- activities in chronological order. For each activity:
  - timeOfDay: MORNING, AFTERNOON or EVENING.
  - startTime: a suggested 24-hour time such as "06:30". These are suggestions for the organizer, not fixed timings.
  - durationMinutes: a realistic duration for a group of this size, including queueing and regrouping.
  - title and description: name the place or activity and say what the group does there.
  - type: TRAVEL, VISIT, MEAL, REST, CHECK_IN, CHECK_OUT, ACTIVITY or OTHER.
  - travelTimeFromPrevious: approximate transfer time from the previous stop, or an empty string.
  - needsConfirmation and confirmationNote: set needsConfirmation to true for anything that depends on opening days, darshan or aarti timings, tickets, permits, seasonal access or availability, and say in the note exactly what to check. Most visits to attractions and temples need this, since you cannot verify their current timings.
- mealSuggestions: where in the day breakfast, lunch and dinner fit and what kind of food suits the stated food preference. Do not name a restaurant as if a booking exists.
- accommodationSuggestion: the kind of stay and area that suits that night, or an empty string on the final day and on day trips.
- travelNotes: practical notes for the day (footwear, dress code, walking distance, crowd patterns, what to carry).

Suggest real, well-known attractions at the destination where you know them. Group nearby places on the same day, and include rest periods; a group with seniors or children needs more of them and fewer stops per day. Match the number of stops to the requested pace. Use `generalNotes` for advice that applies to the whole trip.
