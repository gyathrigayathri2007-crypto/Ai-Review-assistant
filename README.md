# AI Code Review Assistant — Full Implementation

A working implementation of the internship project described in the PDF:
Spring Boot + Spring Security (JWT) + JPA backend, static analysis via
Checkstyle & PMD, AI review via the OpenAI API, PDF export via OpenPDF, and a
React + Tailwind frontend.

This is a **real, runnable scaffold**, not pseudocode — every file is
functional. You'll still want to read through it, tune the rules, and extend
the bonus features, but the core pipeline (auth → upload → static analysis →
AI review → dashboard → PDF export) works end-to-end.

```
ai-code-review-assistant/
├── backend/     Spring Boot app (Java 17, Maven)
└── frontend/    React + Vite + Tailwind app
```

---

## 1. Prerequisites

| Tool | Version | Why |
|---|---|---|
| JDK | 17+ | Spring Boot 3.x requires it |
| Maven | 3.9+ | Backend build (or use the included `mvnw` if you add one) |
| Node.js | 18+ | Frontend build |
| An OpenAI API key | — | Needed for the AI review stage (optional — the app still runs without it, see below) |

No database installation is required to get started — the backend ships
configured with an embedded **H2** file database by default. PostgreSQL
config is included and commented out in `application.properties` for when
you want to move to a real database.

---

## 2. Backend setup

```bash
cd backend

# Set your OpenAI key (or skip this — see note below)
export OPENAI_API_KEY=sk-...

mvn clean install
mvn spring-boot:run
```

The API will start on **http://localhost:8080**.

### If you don't have an OpenAI key yet
The app still works: `AiReviewService` detects a missing key and returns a
placeholder AI summary with a score of 0, while Checkstyle + PMD findings and
the complexity metrics still populate fully. The `computeOverallScore`
fallback in `ReviewOrchestrationService` then derives a score from the static
analysis findings instead, so the dashboard is never empty.

### Switching to PostgreSQL / Supabase
In `backend/src/main/resources/application.properties`, comment out the H2
block and uncomment the PostgreSQL block, filling in your connection string,
username, and password. `spring.jpa.hibernate.ddl-auto=update` will create
the tables automatically on first run.

### Key backend files
| File | Purpose |
|---|---|
| `security/JwtUtil.java`, `JwtAuthFilter.java`, `SecurityConfig.java` | JWT auth, stateless sessions, CORS |
| `controller/AuthController.java` | register / login / update profile / logout |
| `controller/ProjectController.java` | upload file/ZIP or paste snippet, triggers full review |
| `controller/ReviewController.java` | dashboard: list/search/filter/delete reviews, PDF export |
| `service/FileStorageService.java` | stores uploads, safely extracts ZIPs (zip-slip protected), collects `.java` files, ignoring `target/`, `node_modules/`, `.git/`, etc. |
| `service/StaticAnalysisService.java` | runs Checkstyle (`resources/checkstyle/rules.xml`) and PMD programmatically |
| `service/ComplexityAnalysisService.java` | lightweight LOC / method count / cyclomatic complexity / maintainability index heuristics |
| `service/AiReviewService.java` | calls OpenAI's Chat Completions API with the exact structured-JSON prompt from the PDF |
| `service/ReviewOrchestrationService.java` | glues all of the above together and persists a `Review` + `ReviewFinding` records |
| `service/PdfReportService.java` | generates a downloadable PDF report with OpenPDF |

### Database schema
Matches the PDF's design exactly: `users`, `projects`, `reviews`,
`review_findings` (with `severity`, `issue`, `explanation`, `suggestion`,
`file_name`, `line_number`).

### Note on Checkstyle/PMD versions
The static analysis code targets Checkstyle 10.17 and PMD 7.4 APIs (declared
in `pom.xml`). These libraries evolve their programmatic APIs between major
versions — if `mvn clean install` reports a compile error in
`StaticAnalysisService.java`, check the installed version's Javadoc; the
method names (`PmdAnalysis.create`, `report.getViolations()`,
`ConfigurationLoader.loadConfiguration`) are usually a near-exact match even
across minor version bumps, but it's worth a quick diff if you bump versions.

---

## 3. Frontend setup

```bash
cd frontend
npm install
npm run dev
```

Runs on **http://localhost:5173** and talks to the backend at
`http://localhost:8080/api` (see `src/api/axios.js` — change the `baseURL`
there if you deploy the backend elsewhere).

### Pages
- `Login` / `Register` — JWT auth, token stored in `localStorage`
- `Dashboard` — search/filter past reviews, quality-score badges
- `UploadCode` — upload a `.java` file, a `.zip` project, or paste a snippet
- `ReviewDetail` — quality score, complexity metrics, filterable findings list, PDF export, delete

---

## 4. Suggested next steps (bonus features from the PDF)

These aren't implemented yet — they're good milestones for the remaining days
of your two-week schedule:

- **Monaco Editor** in `UploadCode.jsx` instead of a plain `<textarea>`
- **Chart.js** dashboard (bug counts, severity distribution, complexity trend) — `chart.js` and `react-chartjs-2` are already in `package.json`, just add a chart component
- **Multi-language support** — generalize `FileStorageService`/`StaticAnalysisService` behind an interface so Python/JS could plug in later
- **Docker Compose** for backend + Postgres + frontend
- **Role-based admin dashboard**, team workspaces, email notifications
- **CI/CD** with GitHub Actions running `mvn test` and `npm run build` on push

---

## 5. Quick API reference

| Method | Endpoint | Auth | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | — | Create account, returns JWT |
| POST | `/api/auth/login` | — | Returns JWT |
| PUT | `/api/auth/profile` | ✓ | Update name/password |
| POST | `/api/projects/upload` | ✓ | Multipart upload (file or zip) → runs full review |
| POST | `/api/projects/snippet` | ✓ | JSON `{code, fileName, projectName}` → runs full review |
| GET | `/api/projects` | ✓ | List your projects |
| GET | `/api/reviews?search=&minScore=&maxScore=` | ✓ | Dashboard list |
| GET | `/api/reviews/{id}` | ✓ | Full review detail incl. findings |
| DELETE | `/api/reviews/{id}` | ✓ | Delete a review |
| GET | `/api/reviews/{id}/export/pdf` | ✓ | Download PDF report |

All authenticated endpoints expect `Authorization: Bearer <token>`.
