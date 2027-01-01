# Code2Job

Free help for anyone who wants to learn coding and find a job. Ask in your own language, practise real code, and make a resume that looks right.

New here? [docs/LEARN-THIS-PROJECT.md](docs/LEARN-THIS-PROJECT.md) explains the whole project step by step, in simple English.

Built with Java 25, Spring Boot 4, Spring AI, open models from Hugging Face (or Google Gemini) and Thymeleaf. No database, no accounts.

## Tools

| Page | What it does |
|---|---|
| `/learn`, `/learn/python` and others | Finds a starting point with three questions. One guide for each language: Python, Java, JavaScript, C, C++, SQL |
| `/tutor` | Lessons with an editor. Runs the code, checks it, explains errors and always says what to do next. 14 languages |
| `/mentor`, `/mentor/<question>` | Questions about learning and careers. Known questions are answered at once, the rest by the AI, in the visitor's language |
| `/resume` | Turns notes in any language into an English resume. 12 templates, editing on the page, own templates, own sections, PDF and Word |
| `/sanitizer` | Code checker. Shows what is inside the code, which exceptions it throws, handles or misses, and what to fix. Asks the learner to write the fix, gives hints and checks it. Explains in 17 languages, easy or deep |
| `/ats` | Compares a resume with a job description: match score, missing keywords, basic checks |
| `/cover-letter` | Cover letter, recruiter email, LinkedIn note, referral request, follow-up |
| `/interview` | Eight questions for a role, with feedback on each answer |
| `/profile` | LinkedIn headlines, About section and "Tell me about yourself" |
| `/roadmap` | Skill gaps, a week-by-week plan, and "How should I study this?": a timetable with a calendar file |

The rule behind all of them: AI should improve how you present your experience, not invent it.

## Run it

You need JDK 25 or newer.

1. Choose an AI service and get a key:

   | | Hugging Face (default) | Google Gemini |
   |---|---|---|
   | Cost | Pay as you go. A free account must buy credits first | Has a free tier, no card needed |
   | Key | https://huggingface.co/settings/tokens, fine-grained, "Make calls to Inference Providers" | https://aistudio.google.com/apikey |
   | Set | `HF_TOKEN` | `GOOGLE_API_KEY` and `AI_PROVIDER=gemini` |

2. Set the key as an environment variable. Never put it in a file that goes to Git.

   ```powershell
   $env:HF_TOKEN = "your token"
   ```

   or, for Gemini:

   ```powershell
   $env:AI_PROVIDER = "gemini"
   $env:GOOGLE_API_KEY = "your key"
   ```

3. Start the app and open http://localhost:8080

   ```powershell
   mvn spring-boot:run
   ```

   No Maven? Use `.\mvnw.cmd spring-boot:run`, which downloads it the first time.

4. Check the key at http://localhost:8080/api/ai/test

Without a key the site still starts. You can fill in a resume by hand and download it; the AI buttons say what is missing.

## Settings

| Environment variable | Default | Meaning |
|---|---|---|
| `AI_PROVIDER` | `huggingface` | `huggingface` or `gemini` |
| `HF_TOKEN` / `GOOGLE_API_KEY` | none | Key for the service you chose |
| `AI_MODELS` | see `application-<provider>.properties` | Models to try, in order. The next one is used when one fails |
| `SITE_URL` | `https://code2job.com` | Public address, used in canonical links, the sitemap and `llms.txt`. Set this before you go live |
| `AI_EFFORT` | `low` | How long the first model may think. Less is faster and cheaper. Empty turns it off |
| `RUNNER_URL` | `https://wandbox.org/api` | The compiler for languages a browser cannot run. Another address must speak the Wandbox format |
| `PORT` | `8080` | Port |

`code2job.requests-per-minute` in `application.properties` limits each visitor, because everyone shares one AI limit. Running code and downloading a resume use no AI, so they have their own limit, four times as high.

## Privacy

- Visitors' texts are not stored on the server. Drafts, progress and templates live in the visitor's browser. The server keeps the last 300 program results and the lesson explanations in memory until it restarts.
- Python, JavaScript, SQL and HTML run in the browser and are not sent anywhere. Code in other languages goes to Wandbox, a free public compiler.
- Hugging Face says it does not store requests, but the company running the model has its own rules. On the Gemini free tier, Google may use the text to improve its products. Emails, phone numbers and links are taken out of resumes and notes before they are sent, and values that look like passwords or keys are hidden in code. Names and other text are sent.

## How it is organised

```text
src/main/java/com/code2job/code2job
  ai/         AiClient (the only class that calls the AI) and PrivateDetails (masking)
  learn/      lessons and answers (Content), tutor and mentor (LearnController), compilers (RunController)
  resume/     draft, improve, read uploads, designs, PDF and Word export
  sanitizer/  code checker: review, check an attempt, answer a question
  ats/        keyword match. The AI lists keywords, plain Java does the scoring
  career/     letters, interview, LinkedIn, roadmap
  web/        pages, SEO files, error messages, request limit
src/main/resources
  templates/  one file per page, shared parts in layout.html, export/ is the PDF
  content/    guides.json (language pages) and answers.json (mentor)
  static/     app.css, common.js and one script per page
    content/  lessons.json
    css/paper.css   the resume, used by the preview and the PDF
    runner/   runs visitors' code inside the browser, under its own security rules
```

To add or change a page's title, description or FAQ, edit `web/SitePage.java`. The menu, structured data, `sitemap.xml` and `llms.txt` follow from it.

To add a mentor answer, a lesson or a resume template, you need no Java: edit `answers.json`, `lessons.json` or the list `LOOKS` in `static/js/resume-paper.js`.

The AWS practice app in `com/example` is not part of this site. `pom.xml` leaves it out of the build, because it needs a database library that this project does not have.

## API

| Method and path | Purpose |
|---|---|
| `POST /api/resume/draft` | Notes to resume |
| `POST /api/resume/improve` | Three rewrites of one text |
| `POST /api/resume/read-file` | Text from PDF, DOCX or TXT |
| `POST /api/resume/pdf`, `/docx` | Download |
| `POST /api/tutor/explain`, `/help` | Lesson explained in a language, help with an error, a hint or a question |
| `POST /api/mentor/ask` | Mentor |
| `POST /api/run` | Runs code that a browser cannot run |
| `POST /api/sanitizer/analyze`, `/check`, `/ask` | Code checker |
| `POST /api/ats/analyze` | Keyword match |
| `POST /api/letter`, `/api/profile`, `/api/roadmap` | Career writing |
| `POST /api/interview/questions`, `/feedback` | Interview practice |
| `GET /api/ai/test` | Checks the AI connection |

Errors always look like `{"message": "..."}`, written for the visitor.

## Tests

```powershell
mvn test
```

They use a fake AI, so they need no key and no quota.

## Before going live

- Set `SITE_URL` and the AI key on the server, and use HTTPS.
- Add the site to Google Search Console and Bing Webmaster Tools and submit `/sitemap.xml`.

## Known limits

- Resumes and PDFs are in English only. The Word file can hold any script.
- Java, C, C++ and the other compiled languages depend on a free service without any guarantee. In our test it accepted about ten programs a minute from one address.
- The ATS score is an estimate from keywords. Real systems differ from company to company.

## License

MIT
