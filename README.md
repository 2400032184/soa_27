# ResolveNow — Service Desk Frontend

React 19 + Vite frontend for **PS027: Enterprise Issue Escalation & Service Desk Management System**.

It talks to the Spring Cloud microservices stack (**Auth, Complaint, Assignment, Notification** services behind an **API Gateway** with **Eureka** discovery) through a single `/api` ingress, using **JWT** authentication and role-based access for three roles:

```
USER ──▶ raises complaint ──▶ ADMIN assigns department + staff ──▶ STAFF resolves ──▶ USER notified
```

---

## Quick start

```bash
npm install
npm run dev        # http://localhost:5173
```

The dev server proxies every `/api/**` request to the API Gateway at `http://localhost:8080`
(see `vite.config.js`) — no CORS setup needed on the backend during development.
To point at a different gateway, set `VITE_API_URL` in a `.env` file:

```
VITE_API_URL=http://localhost:9000
```

### Demo mode (backend optional)

If the API Gateway is not reachable, the app automatically switches to **DEMO MODE** — a
localStorage-backed mock of all endpoints — so the entire UI can be demonstrated end-to-end
without running the Java services. A yellow `DEMO MODE` pill appears in the navbar while active.
Use **Reset demo data** on the login screen to restore the seed data.

## Demo accounts

| Role  | Email                   | Password   |
| ----- | ----------------------- | ---------- |
| USER  | user@resolvenow.com     | user123    |
| ADMIN | admin@resolvenow.com    | admin123   |
| STAFF | ravi@resolvenow.com     | staff123   |
| STAFF | meena@resolvenow.com    | staff123   |
| STAFF | arjun@resolvenow.com    | staff123   |

New customers can self-register (`/register`). Admins create additional STAFF accounts from
**Staff & Users → Add Staff Member**.

## Screens by role

| Role  | Pages                                                                                          |
| ----- | ---------------------------------------------------------------------------------------------- |
| USER  | Dashboard (stats + recent tickets + alerts), New Complaint, My Complaints (+ filters), Ticket detail with lifecycle timeline |
| ADMIN | Dashboard (KPIs + department workload bars), All Complaints (filter/search), Ticket detail with **Assign / Reassign / Update status**, Staff & Users management |
| STAFF | Dashboard (work queue KPIs), My Assignments (+ status filter), Ticket detail with status update & resolution note |
| All   | Landing page, Login, Register, Notifications feed with unread badge in navbar                    |

## Backend API contract

All requests go through the gateway with header `Authorization: Bearer <jwt>`.

### Auth Service — `/api/auth`

| Method | Path       | Body                              | Response                     |
| ------ | ---------- | --------------------------------- | ---------------------------- |
| POST   | `/login`   | `{ email, username, password }` (the entered identifier is sent as both `email` and `username`) | `{ token, user:{id,name,email,role} }` |
| POST   | `/register`| `{ name, email, password, role }` | `{ token, user }`            |

The demo API accepts either email or the registered full name at login. For
username login against the live backend, the Auth Service must also accept the
`username` field and match it to the registered name. Registration requires at
least 8 characters, including an uppercase letter, lowercase letter, number,
and special character.

### Complaint Service — `/api/complaints`

| Method | Path      | Body / Notes                                                        |
| ------ | --------- | ------------------------------------------------------------------- |
| POST   | `/`       | `{ title, description, category, priority }` → complaint            |
| GET    | `/my`     | complaints of the JWT user                                          |
| GET    | `/`       | all complaints (ADMIN/STAFF)                                        |
| GET    | `/{id}`   | one complaint                                                       |

Complaint: `{ id, title, description, category, priority, status, createdBy:{id,name,email}, createdAt, updatedAt }`
Statuses: `OPEN → ASSIGNED → IN_PROGRESS → RESOLVED → CLOSED`; priorities `LOW/MEDIUM/HIGH/CRITICAL`.

### Assignment Service — `/api/assignments`

| Method | Path                      | Body / Notes                                                          |
| ------ | ------------------------- | --------------------------------------------------------------------- |
| POST   | `/`                       | `{ complaintId, department, staffId, note }` → assignment (notifies customer + staff) |
| GET    | `/complaint/{complaintId}`| latest assignment for a complaint                                     |
| GET    | `/staff/{staffId}`        | assignments for a staff member (embed or join complaint)              |
| PUT    | `/{assignmentId}/status`  | `{ status, resolutionNote }` (note required when RESOLVED/CLOSED; notifies customer) |

Assignment: `{ id, complaintId, department, staffId, staffName, note, assignedBy, assignedAt, status, resolutionNote, updatedAt }`.

### Notification Service — `/api/notifications`

| Method | Path              | Response                                  |
| ------ | ----------------- | ----------------------------------------- |
| GET    | `/my`             | `[ { id, message, type, read, complaintId, createdAt } ]` |
| GET    | `/unread-count`   | number or `{ count }`                     |
| PUT    | `/{id}/read`      | mark one read                             |
| PUT    | `/read-all`       | mark all read                             |

### Users (Admin) — `/api/users`

| Method | Path          | Body / Notes                                    |
| ------ | ------------- | ----------------------------------------------- |
| GET    | `/?role=STAFF`| list users (optionally filtered by role)        |
| POST   | `/staff`      | `{ name, email, password, department }`         |

> The service layer (`src/services/*`) normalizes common response variants
> (`content[]`, `data[]`, embedded objects), so minor backend shape differences are tolerated.

## Project structure

```
src/
├── api/
│   ├── client.js          # axios instance + JWT interceptor + error helpers
│   ├── demoMode.js        # global demo-mode flag (backend-down fallback)
│   ├── fallback.js        # withFallback(realCall, mockCall)
│   └── mockApi.js         # localStorage mock of every endpoint (seed data)
├── assets/                # Images used by the landing and access pages
├── components/            # Shared layout, widgets, complaint views, and UI
├── context/               # AuthContext (JWT session), ToastContext
├── hooks/                 # Shared React hooks
├── pages/
│   ├── LandingPage, AccessPages, Notifications
│   ├── user/              # User dashboard, complaints, and complaint details
│   ├── admin/             # Admin dashboard, complaints, and staff management
│   └── staff/             # Staff dashboard, assignments, and complaint details
├── services/              # API clients grouped by backend domain
├── utils/                 # Formatting, events, navigation, and timeline helpers
├── App.jsx                # Routes and role-protected page groups
├── constants.js           # Shared statuses, categories, and departments
├── main.jsx               # React entry point and application providers
└── index.css              # Shared design system and application styles
```

Styles are intentionally centralized in `index.css` so shared page and component
styles stay consistent; individual JSX files do not need duplicate CSS files.
The `assets/` directory contains images referenced by the application, while
`public/` contains the favicon served by Vite.

## Scripts

```bash
npm run dev      # Vite dev server (proxies /api → :8080)
npm run build    # production build to dist/
npm run preview  # preview the production build
npm run lint     # ESLint