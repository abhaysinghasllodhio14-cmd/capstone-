# HireReady — AI Interview Preparation Platform (Java / Spring Boot)

Java port of the original Python/FastAPI project. Same flow, same API, same frontend:

```
Resume (PDF/DOCX/TXT) → Parse → Chunk + Embed (RAG index)
        → AI analysis (skills, strengths, gaps)
        → AI-generated, resume-grounded interview questions
        → Per-answer scoring + feedback (RAG-retrieved context)
        → Final readiness score + summary report
```

## Tech stack

- **Backend:** Java 17+, Spring Boot 3.3, Maven
- **Resume parsing:** Apache PDFBox (PDF), Apache POI (DOCX)
- **AI:** OpenAI-compatible endpoints (OpenAI, Gemini compat layer, OpenRouter) or native Gemini — switch with `AI_PROVIDER`
- **RAG:** resume chunked + embedded once, top-k chunks retrieved by cosine similarity
- **Database:** SQL via Spring Data JPA / Hibernate — file-based H2 by default (zero setup), PostgreSQL or MySQL by setting `DB_URL`
- **Frontend:** the original vanilla HTML/CSS/JS, served by Spring Boot from `src/main/resources/static`

## Project structure

```
src/main/java/com/hireready/
├── HireReadyApplication.java
├── ai/        AiProvider, OpenAiProvider, GeminiProvider, AiProviderFactory, HttpJson
├── rag/       RagService            (chunking + cosine-similarity retrieval)
├── resume/    ResumeParser          (PDF / DOCX / TXT extraction)
├── service/   InterviewService      (all prompts + session flow)
├── web/       InterviewController, ApiException, GlobalExceptionHandler
├── db/        JPA entities, repositories, SessionStore (SQL persistence)
├── model/     request records + Session
└── config/    WebConfig (CORS)
src/main/resources/
├── application.properties
└── static/    index.html, style.css, app.js
```

## Run it

1. Install JDK 17+ and Maven.
2. Edit `env.env` and set your API key (`OPENAI_API_KEY`, or `GEMINI_API_KEY` with `AI_PROVIDER=gemini`).
3. Start:

```bash
mvn spring-boot:run
```

4. Open **http://localhost:8000** — backend and frontend are served together,
   so leave the "Backend URL" box in the sidebar empty.

Build a runnable jar instead:

```bash
mvn clean package
java -jar target/hireready-1.0.0.jar     # run from the folder containing env.env
```

## API (unchanged from the Python version)

| Method | Path | Purpose |
|---|---|---|
| GET  | `/api/health` | health check |
| POST | `/api/upload-resume` | multipart `file` → parse, chunk, embed, returns `session_id` |
| POST | `/api/analyze-resume` | `{session_id, target_role}` → skills / strengths / gaps |
| POST | `/api/generate-questions` | `{session_id, target_role, experience_level, num_questions, focus_areas}` |
| POST | `/api/evaluate-answer` | `{session_id, question_id, question, answer}` → score + feedback |
| POST | `/api/final-report` | `{session_id}` → readiness report |

Errors are returned as `{"detail": "..."}`, which is what the frontend reads.

## Notes

- Sessions are stored in SQL and survive restarts. Tables (auto-created by Hibernate):
  `interview_session`, `resume_chunk` (text + embedding), `interview_question`, `answer_evaluation`.
- Default DB is an H2 file at `./data/hireready`. To use PostgreSQL or MySQL, create an empty
  database and set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` in `env.env`, e.g.
  `DB_URL=jdbc:postgresql://localhost:5432/hireready`.
- Regenerating questions for a session clears that session's previous answers.
- CORS is wide open for local dev; tighten it in `WebConfig` before deploying.
- Scanned/image-only PDFs have no text layer and can't be parsed — use a text-based export.
- `env.env` is git-ignored so your key doesn't get committed.
