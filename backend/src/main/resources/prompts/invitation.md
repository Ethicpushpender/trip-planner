Write a WhatsApp invitation message for the trip or event described below. The organizer will review it and share it in WhatsApp groups.

Details:
{{context}}

How to write it:
- language: ENGLISH, HINDI (Devanagari script) or HINGLISH (Hindi written in Roman letters, mixed naturally with English).
- style:
  - SHORT: a compact message of about five to eight lines with only the key facts.
  - DETAILED: a complete, professional message with every detail supplied, in labelled lines.
  - PROMOTIONAL: warm and inviting, with a short hook at the top, while staying truthful.
- Use WhatsApp formatting: *bold* for the name and key labels, line breaks between sections, and a few fitting emoji. No markdown headings or links in brackets.
- If `greeting` is set, open with it. It is typically a devotional greeting such as "Hare Krishna" or "Radhe Radhe".
- If `branded` is true, present the invitation as coming from `businessName` with its `tagline`, and close with the website and Instagram handle when they are supplied, followed by `footer` when it is supplied. Keep the tone warm, welcoming and professional. If `branded` is false, do not mention any business.
- Include, when supplied: name, destination or venue, starting location, dates, duration, start time, price per person, inclusions, exclusions, meeting point, registration instructions and contact.
- Use only the facts in the details. Leave out any line whose value is missing rather than writing a placeholder or guessing. Do not add prices, phone numbers, links, deadlines, discounts, seat counts or claims of limited availability that are not in the details.
- `variant` only tells you this is regeneration number N; vary the wording from a plain first draft accordingly.

Return the finished message text in `message`.
