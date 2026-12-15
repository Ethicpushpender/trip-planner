# Smart Group Trip & Event Planner

A web app for group organizers. Enter a destination, dates, group size and budget, and get a day-by-day itinerary, a cost breakdown, transport and stay options, a packing checklist and a WhatsApp invitation. It also plans events (schedule, budget, checklist, invitations), tracks participants and payments, and exports PDFs. It ships with an AnandUtsav business profile that you can change.

- `backend/` Java, Spring Boot 3.4, Spring Security (JWT), Spring Data JPA, Maven
- `frontend/` React 18, TypeScript, Vite, Tailwind CSS 4

## Run it

You need a JDK (17 or newer) and Node.js 20 or newer. Nothing else: the backend uses an embedded H2 database file by default and the Maven wrapper downloads Maven.

Backend, on http://localhost:8080:

```powershell
cd backend; .\mvnw.cmd spring-boot:run
```

Frontend, on http://localhost:5173 (it proxies `/api` to the backend):

```powershell
cd frontend; npm install; npm run dev
```

On macOS or Linux use `./mvnw spring-boot:run`.

Open http://localhost:5173, create an account, then use **Create Trip** or **Templates**.

With no AI key the app runs in **mock development mode**. A banner says so on every screen and every generated plan is labelled. Mock plans come from rules (group size, days, pace, budget tier, distance you entered). They contain no knowledge of any destination and name no attractions.

### Tests and production build

```powershell
cd backend; .\mvnw.cmd test
```

```powershell
cd frontend; npm test; npm run build
```

`npm run build` writes static files to `frontend/dist`. Serve them from any web server that forwards `/api` to the backend.

## Configuration

All settings are environment variables read by the backend. Set them in the shell that starts the backend. The frontend has no secrets and no configuration.

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | Backend port |
| `DB_URL` | `jdbc:h2:file:./data/planner;MODE=MySQL;AUTO_SERVER=TRUE` | JDBC URL. For MySQL: `jdbc:mysql://localhost:3306/trip_planner` |
| `DB_USERNAME`, `DB_PASSWORD` | `sa`, empty | Database login |
| `DB_DDL_AUTO` | `update` | Hibernate schema mode. Use `validate` once you manage the schema yourself |
| `JWT_SECRET` | random at each start | Signing key, at least 32 characters. If unset, everyone is signed out when the backend restarts |
| `JWT_EXPIRY_HOURS` | `24` | Session length |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated origins allowed to call the API |
| `LLM_PROVIDER` | `mock` | `mock` or `anthropic` |
| `LLM_API_KEY` | empty | API key for the provider. Without it the app stays in mock mode |
| `LLM_MODEL` | `claude-opus-5-5` | Model id |
| `LLM_BASE_URL` | empty | Optional alternative API endpoint |
| `LLM_TIMEOUT_SECONDS` | `120` | Per-request timeout |
| `LLM_MAX_TOKENS` | `16000` | Output limit per request |
| `TRAVEL_PROVIDER` | `none` | `osrm` looks up road distance through the public Nominatim and OSRM servers |
| `PDF_FONT_PATH` | empty | Path to a Unicode `.ttf` (for example Noto Sans Devanagari) so PDFs can print Hindi |

To use a real model:

```powershell
$env:LLM_PROVIDER="anthropic"; $env:LLM_API_KEY="<your key>"; cd backend; .\mvnw.cmd spring-boot:run
```

To use MySQL, create an empty database and a user, then set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The MySQL driver is already included and Hibernate creates the tables on first start.

## Architecture

```
React (Vite)  --/api, Bearer JWT-->  Spring Boot REST  -->  JPA  -->  H2 or MySQL
                                        |-- AiGateway --> LlmPlannerAi --> Anthropic API
                                        |             \-> MockPlannerAi (no key)
                                        |-- TravelDataProvider (none | OSRM)
                                        \-- PdfService (OpenPDF)
```

Backend packages under `com.anandutsav.planner`:

| Package | Contents |
|---|---|
| `web` | REST controllers, request and response records, error handler |
| `service` | `TripService`, `EventService`, `ParticipantService`, `PlanningService` (runs the AI operations and saves results), `BudgetCalculator`, `AccountService`, `DashboardService` |
| `ai` | `PlannerAi` interface, `AiGateway`, `AiOutputValidator`, `llm/` (Anthropic client, prompt loader), `mock/` (rule-based generator) |
| `domain`, `repo` | JPA entities and repositories |
| `export` | PDF generation |
| `travel` | Optional distance lookup |
| `config` | Security, JWT filter, CORS |

Frontend: `src/pages` holds one file per screen, `src/components` holds shared pieces (budget panel, invitation panel, itinerary, transport and stay, packing, people), `src/lib` holds the API client, session and formatting helpers.

### AI layer

`PlannerAi` defines eight separate operations: trip analysis, itinerary, budget estimate, transport suggestions, accommodation suggestions, packing checklist, invitation, and event plan.

- Prompts live in `backend/src/main/resources/prompts/*.md`, apart from the Java code. `system.md` carries the rules shared by all operations: do not assume a place is open, do not invent opening hours or availability, mark anything uncertain as needing confirmation, and allow for seniors and children.
- The model must reply as structured JSON matching a Java record. `AiOutputValidator` then checks the result before anything is saved. In live mode a failed check is retried once, then reported to the user as an error.
- Requests have a timeout. Failures and refusals return HTTP 502 with a readable message.
- The API key is read only by the backend. The browser never receives it. `GET /api/ai/status` reports only the mode, provider and model name.
- Every AI-written cost is stored as `ESTIMATE` with source `AI`. It becomes `QUOTED` or `CONFIRMED` only when a person enters a vendor quotation. Activities carry a `needsConfirmation` flag and note.
- Distance comes only from what the organizer typed or from the travel provider, and the source is stored with it. Without a distance the app says travel time cannot be estimated.

### Budget rules

Each cost line has a basis: fixed, per person, per day, or per person per day. The planned amount is the quoted amount when one exists, otherwise unit amount times the basis. Totals, per-person and per-day cost, category shares, contingency, advance, remaining amount and budget use are computed on every read, so changing an amount, the group size or the dates recalculates everything. Example: 25 people at ₹2,500 gives a ₹62,500 budget.

## Database schema

Hibernate creates these tables. Every row belongs to one user through `owner_id` or its parent.

| Table | Holds | Parent |
|---|---|---|
| `users` | Name, unique email, BCrypt password hash | |
| `business_profiles` | Branding, contact, terms, default percentages | `users` (one each) |
| `trips` | Trip inputs, budget settings, status, saved analysis | `users` |
| `trip_days` | One row per itinerary day | `trips` |
| `itinerary_activities` | Timed activities with confirmation flag | `trip_days` |
| `expenses` | Cost lines for a trip or an event, with basis, status and optional vendor | `trips` or `events` |
| `transportation` | Transport options and quotations | `trips` |
| `accommodation` | Stay options and quotations | `trips` |
| `packing_items` | Checklist items with packed flag | `trips` |
| `participants` | People, contacts, amount due, payment status | `trips` |
| `payments` | Payments and refunds | `participants` |
| `events` | Event inputs and budget settings | `users` |
| `event_schedule` | Programme items | `events` |
| `event_tasks` | Checklist tasks | `events` |
| `generated_invitations` | Saved invitation messages | `trips` or `events` |
| `vendors` | Vendor directory | `users` |

The trip budget is stored as fields on `trips` and the lines in `expenses`; expense categories are an enum; the packing checklist is the set of `packing_items` for a trip. They are not separate tables.

## API

All routes are under `/api` and need `Authorization: Bearer <token>` except register, login and health. Errors return `{ "error", "message", "fields" }`. A record owned by another user returns 404.

| Area | Routes |
|---|---|
| Account | `POST /auth/register`, `POST /auth/login`, `GET /auth/me` |
| Meta | `GET /health`, `GET /ai/status`, `GET /templates`, `GET /dashboard` |
| Profile | `GET /profile`, `PUT /profile`, `POST /profile/reset` |
| Trips | `GET /trips`, `POST /trips`, `GET /trips/{id}`, `PUT /trips/{id}`, `DELETE /trips/{id}`, `POST /trips/{id}/duplicate` |
| Generation | `POST /trips/{id}/generate` with optional `{"sections": ["ANALYSIS","ITINERARY","BUDGET","TRANSPORT","STAY","PACKING"]}` |
| Itinerary | `PUT /trips/{id}/itinerary` |
| Budget | `GET /trips/{id}/budget`, `POST /trips/{id}/expenses`, `PUT` and `DELETE /trips/{id}/expenses/{expenseId}` |
| Transport, stay, packing | `POST /trips/{id}/transport`, `/stays`, `/packing`; `PUT` and `DELETE` on `/{itemId}` |
| Participants | `GET` and `POST /trips/{id}/participants`, `PUT` and `DELETE /trips/{id}/participants/{pid}`, `POST /trips/{id}/participants/{pid}/payments`, `DELETE .../payments/{paymentId}`, `GET /participants` |
| Invitations | `POST /trips/{id}/invitations`, `PUT` and `DELETE /trips/{id}/invitations/{iid}` (same under `/events/{id}`) |
| Events | `GET /events`, `POST /events`, `GET`, `PUT`, `DELETE /events/{id}`, `POST /events/{id}/generate`, `GET /events/{id}/budget`, `PUT /events/{id}/schedule`, `/events/{id}/expenses`, `/events/{id}/tasks` |
| Vendors | `GET /vendors`, `POST /vendors`, `PUT` and `DELETE /vendors/{id}` |
| Exports | `GET /trips/{id}/export/{itinerary\|budget\|quotation\|participants\|packing}.pdf`, `GET /events/{id}/export/{schedule\|budget}.pdf`, `GET /trips/{id}/participants.csv`, `GET /participants.csv` |

Request bodies are the records in `backend/src/main/java/com/anandutsav/planner/web/Dtos.java`.

## Test results

Run on 15 December 2026 on Windows 11 with JDK 20 and Node 22.

| Suite | Result |
|---|---|
| Backend `BudgetCalculatorTest` | 6 of 6 pass |
| Backend `AiLayerTest` (mock generator, validator, gateway retry and fallback) | 15 of 15 pass |
| Backend `ApiIntegrationTest` (full HTTP flow on in-memory H2) | 9 of 9 pass |
| Frontend `format.test.ts` | 8 of 8 pass |
| Frontend `tsc --noEmit` and `vite build` | Clean |

Checked by hand in a browser against the running backend, in mock mode: register, create a trip from a template through the wizard, generate the plan, edit a cost line and see totals recalculate, transport and stay options, packing checklist, add a participant and record a payment, generate a Hindi invitation and its WhatsApp link, create and generate an event, all seven PDFs and the CSV, dashboard, phone width and dark mode. A second account received 404 for the first account's trip. Data survived a backend restart.

## Known limitations

- **Live AI mode has not been run.** No API key was available, so the Anthropic client compiles and is unit-tested through a fake, but no real request has been made. Expect to adjust prompts after a first live run.
- **MySQL has not been run.** It was not installed on the build machine. The app was tested on H2 in MySQL compatibility mode only.
- **The OSRM distance lookup has not been run.** It also depends on public demo servers that are rate-limited and not meant for production.
- Built and tested on JDK 20, compiled to Java 17 bytecode. JDK 17 and 21 were not available to test on.
- Mock mode gives structure, not content. It never names attractions, so its itinerary stops are placeholders to replace.
- Selecting a transport or stay option does not update the budget. Enter the agreed amount on the matching budget line.
- PDFs use Helvetica unless `PDF_FONT_PATH` is set. Without it, Devanagari text prints as `?` and ₹ prints as `Rs.`.
- Invitations are never sent by the app. **Share on WhatsApp** opens WhatsApp with the message filled in and you choose the chat and press send.
- The advance percentage defaults to 0 and the profile has no contact details or terms until you enter them. The AnandUtsav preset contains only the name, tagline, services, website and Instagram handle.
- The sign-in token is kept in the browser's local storage. There is no password reset, email verification or multi-user team access; each account sees only its own data.
- The schema is managed by Hibernate `ddl-auto=update`. Add a migration tool before running this in production.
- The frontend ships as one JavaScript bundle of about 760 KB (213 KB gzipped).
