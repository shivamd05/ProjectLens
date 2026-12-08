# ProjectLens Spring Boot API

This directory contains the Java 21 / Spring Boot backend. Run commands from this directory so the local `.env`, legacy JSON path, and upload paths resolve as configured.

## Setup

1. Create a MySQL database named `projectlens` (the `.env.example` connection URL points to this database).
2. Copy `.env.example` to `.env` and configure `DATABASE_USERNAME`, `DATABASE_PASSWORD`, and a long private `PROJECTLENSE_ADMIN_TOKEN`. Add `OPENAI_API_KEY` for similarity checks. Students register at `/api/auth/register`; the configured admin token is used for admin sign-in and faculty provisioning.
3. Start the API:

```bash
mvn spring-boot:run
```

Flyway applies migrations from `src/main/resources/db/migration/`; Hibernate validates the schema. Run tests with `mvn test`.

See the repository root README for frontend setup, API routes, and the full-stack run instructions.

## Rubric and final evaluation workflow

Flyway V4 adds the rubric, progress-review, submission, and AI-evaluation tables without changing the existing project or authentication tables. It seeds active PDF and ZIP version 1 rubrics (each totaling 100). Flyway V8 preserves the earlier per-student sheet schema for migration compatibility. Flyway V9 changes the active workflow to three group evaluations: Review I and II are 15 marks each, and combined Review III & IV is 20 marks.

Configure at least one provider key in `.env`; the application tries Gemini first and then OpenAI when both are configured:

```dotenv
GEMINI_API_KEY=your-gemini-api-key
GEMINI_MODEL=gemini-3.8-flash
OPENAI_API_KEY=your-openai-api-key
OPENAI_MODEL=gpt-6-luna
```

For local final rubric evaluation with Ollama, start the Ollama server, pull a model, and set these values in `.env`:

```dotenv
LLM_PROVIDER=ollama
OLLAMA_BASE_URL=http://127.0.0.1:11434
OLLAMA_MODEL=llama3.2
```

On Windows, run `./start-ollama-gpu.ps1` from this directory to start Ollama with integrated GPU support at the `OLLAMA_BASE_URL` in `.env`. Use an available local port if `11434` is occupied. Start Ollama again after reboot, then start or restart Spring Boot. The final rubric evaluation uses Ollama's `/api/generate` JSON mode when `LLM_PROVIDER=ollama`. For local models, the backend sends an excerpt from the beginning and end of long evidence to fit an 8192-token context. Faculty must review the resulting recommendation before approval. Semantic similarity still requires `OPENAI_API_KEY` because its embeddings use the OpenAI API.

Before students submit, an administrator must provision faculty accounts. Students then select a guide from `GET /api/faculty-guides`, create the project with `POST /api/projects`, and upload a `.pdf` or `.zip` file to `POST /api/projects/{projectId}/submissions` using the multipart field `file`. The upload limit is 100 MB.

Faculty enter one set of criterion marks per project group through `GET /api/projects/{projectId}/reviews` and `POST /api/projects/{projectId}/reviews`. Draft reviews remain private to faculty and administrators. The backend calculates each review total and stores changes in `project_review_marks_history`. Only after all three group evaluations and a final submission exist can the assigned guide call `POST /api/projects/{projectId}/evaluate`. The AI rubric mark remains separate. Following the selected normalization rule, the group final mark is `(AI marks + group review marks) / (AI rubric maximum + 50) * 100`, rounded to two decimals. Every group member receives the same completed review and final marks. Faculty approval is required before students can see the AI result. Older individual review records remain stored but must be re-entered as group reviews.

Flyway V10 preserves the generated AI and normalized scores separately from faculty adjustments. Before approval, the assigned faculty guide can use `PUT /api/evaluations/{evaluationId}/scores` with `aiScore`, `finalScore`, and `reason` to revise either score (each within its maximum, at most two decimal places). Score changes are audited in `ai_evaluation_score_edits` and can be read with `GET /api/evaluations/{evaluationId}/score-history`. Criterion-level AI marks stay unchanged. Approved or rejected scores cannot be edited.

Admins manage AI rubric versions at `/api/rubrics`. The three official review limits are fixed by the criterion records. A rubric version already used by an evaluation cannot have its criteria changed; create the next version instead.

Run `mvn test` for the H2-backed integration suite. It exercises PDF and ZIP uploads, review gating, ZIP/PDF rubric selection, invalid marks, malformed LLM output, access checks, faculty approval, and rubric version immutability. Use a real configured provider key to run an end-to-end AI evaluation against a sample submission.
