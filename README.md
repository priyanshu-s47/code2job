# Code2Job

Free help for anyone who wants to learn coding and find a job. Ask in your own language, practise real code, and make a resume that looks right.

The site speaks sixteen languages: English, Hindi, Bengali, Marathi, Telugu, Tamil, Gujarati, Urdu and Spanish, and the way people really type them: Hinglish, Banglish, Minglish, Tenglish, Tanglish, Gujlish and Spanglish. Each has its own pages for Google, as far as they are translated.

Every page looks like a thing from an Indian school or street: a blackboard, a four-line notebook, hopscotch, a question paper, a railway station board. All of it is CSS and small SVG drawings.

New here? [docs/LEARN-THIS-PROJECT.md](docs/LEARN-THIS-PROJECT.md) explains the whole project step by step, in simple English.

Built with Java 25, Spring Boot 4, Spring AI, Thymeleaf, and an AI model if you want one: Hugging Face, Google Gemini or Ollama on your own computer. No database, no accounts.

## Tools

| Page | What it does |
|---|---|
| `/learn`, `/learn/<language>` | Finds a starting point with three questions. One course for each of 13 languages: Python, Java, JavaScript, C, C++, SQL, TypeScript, C#, Go, Rust, PHP, Ruby, Swift |
| `/learn/<language>/<topic>`, `/learn/<language>/<topic>/<problem>` | 34 topics in very simple words, each with a program that moves step by step and 15 problems (5 easy, 5 medium, 5 hard). The page runs the code, says which typical mistake was made, explains every line and gives hints. All of it works without an AI |
| `/tutor` | Lessons with an editor. Runs the code, checks it, explains errors and always says what to do next. 14 languages |
| `/dsa`, `/dsa/<topic>`, `/dsa/<topic>/<problem>` | 27 topics of data structures and algorithms in very simple words. Each one has a moving picture, 15 problems (5 easy, 5 medium, 5 hard) with hints and answers, and a box for questions. Practise in Python, Java, C++ or JavaScript |
| `/programs`, `/programs/<name>` | 22 programs that exams and interviews ask for, each in Python, Java, JavaScript, C and C++, with output and a Run button |
| `/questions`, `/questions/<subject>` | 191 interview questions with short answers in 16 subjects, and a one-by-one practice mode |
| `/`, `/mentor`, `/mentor/<question>` | A blackboard for any question, in any language. Sums are calculated, the rest is answered by the AI in the language of the question, with Wikipedia as its source for facts. Microphone, reading aloud, four chalks and a duster |
| `/resume` | Turns notes in any language into an English resume. 12 templates, editing on the page, own templates, own sections, PDF and Word |
| `/sanitizer` | Ask anything about your code. Common mistakes appear at once, without AI. The full check shows what is inside the code, which exceptions it throws, handles or misses, and what to fix. Asks the learner to write the fix, gives hints and checks it. Explains in 23 languages, easy or deep |
| `/ats` | Compares a resume with a job description: match score, missing keywords, basic checks |
| `/cover-letter` | Cover letter, recruiter email, LinkedIn note, referral request, follow-up |
| `/interview` | Eight questions for a role, with feedback on each answer |
| `/profile`, `/profile/<site>` | Texts and a checklist for LinkedIn, Naukri, Indeed, Internshala, GitHub, Upwork and Fiverr, and a portfolio |
| `/letters`, `/letters/<name>` | 15 letters and emails to fill in: resignation, leave, experience letter, internship and more |
| `/calculators/<name>` | In-hand salary, CGPA to percentage, salary hike, last working day, experience, 75% attendance, marks percentage, SGPA to CGPA, age on a date, gratuity. Each shows its formula and a table |
| `/tracker` | A list of job applications that says who to write to today |
| `/roadmap` | Skill gaps, a week-by-week plan, and "How should I study this?": a timetable with a calendar file |

The rule behind all of them: AI should improve how you present your experience, not invent it.

## Run it

You need JDK 25 or newer.

1. Get one free key. Two are better: when the free limit of one is used up, the next one answers.

   | | Google Gemini | Groq | Hugging Face |
   |---|---|---|---|
   | Cost | Free tier, no card needed | Free plan, very fast | Pay as you go, needs credits |
   | Key | https://aistudio.google.com/apikey | https://console.groq.com/keys | https://huggingface.co/settings/tokens |
   | Line in `.env` | `GOOGLE_API_KEY=` | `GROQ_API_KEY=` | `HF_TOKEN=` |

2. Copy the example file and write the key into the copy. Git ignores `.env`, so your key stays with you.

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

3. Start the app and open http://localhost:8080

   ```powershell
   mvn spring-boot:run
   ```

   No Maven? Use `.\mvnw.cmd spring-boot:run`, which downloads it the first time.

4. Check the key at http://localhost:8080/api/ai/test

### Without an AI, or with one on your own computer

| | No AI | Ollama |
|---|---|---|
| Set | `AI_PROVIDER=none`, or simply no key | `AI_PROVIDER=ollama` |
| Cost and limits | Free, no limit | Free, no limit, no text leaves the computer |
| Needs | Nothing | [Ollama](https://ollama.com), a model such as `ollama pull gemma3:4b`, and about 4 GB of free memory |
| What you get | Sums, Wikipedia in the language of the question, all courses, DSA, practice, code checks, line by line explanations, prepared answers, letters, calculators, resume by hand | The same, and the AI answers open questions too. Without a graphics card an answer can take a minute |

Without an AI the pages don't offer what they can't do. The cover letter, the mock interview and the roadmap say so and point to the ready-made pages.

## Run it with Docker

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Write your AI key into `.env` first (Git ignores that file), then open http://localhost:8080.

On a server with a domain, set `DOMAIN` and `SITE_URL` in `.env`, open ports 80 and 443, and run:

```bash
docker compose --profile https up --build -d
```

Caddy then gets a free HTTPS certificate and renews it. For [Render](https://render.com), choose New > Blueprint and this repository; it reads `render.yaml`. The app itself needs about 300 MB of memory. Every step is explained in parts 16 and 17 of [the guide](docs/LEARN-THIS-PROJECT.md).

## Settings

| Environment variable | Default | Meaning |
|---|---|---|
| `AI_PROVIDER` | empty | The service to ask first: `gemini`, `groq`, `huggingface` or `ollama`. `none` switches the AI off |
| `OLLAMA_URL` | `http://localhost:11434/v1` | Where Ollama listens |
| `GOOGLE_API_KEY` / `GROQ_API_KEY` / `HF_TOKEN` | none | Keys. Every service with a key is used |
| `WIKIPEDIA_CONTACT` | `SITE_URL` | Tells Wikipedia who asks. It then allows 200 requests a minute and not only 10 |
| `AI_MODELS` | see `application.properties` | Models of the first service, in order. The next one is used when one fails |
| `GOOGLE_SITE_VERIFICATION` | empty | The code of the "HTML tag" from Google Search Console. Puts the tag on every page |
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
  content/    guides, mentor answers, interview questions, programs, letters, calculator tables, profile sites
    course/   one file per language topic, with the example in every language. shops.json has the tables for SQL
    dsa/      one file per DSA topic, order.json is the order on the page
  i18n/       one file per language: English sentence and its translation. dsa/ and course/ hold the long course texts
  static/     app.css, common.js and one script per page
    content/  lessons.json
    css/paper.css   the resume, used by the preview and the PDF
    runner/   runs visitors' code inside the browser, under its own security rules
```

To add or change a page's title, description or FAQ, edit `web/SitePage.java`. The menu, structured data, `sitemap.xml` and `llms.txt` follow from it.

To add a mentor answer, an interview question, a program, a letter, a lesson or a resume template, you need no Java: edit the JSON file in `content/`, `lessons.json` or the list `LOOKS` in `static/js/resume-paper.js`.

Pages are written in English only. `web/TranslateDialect.java` replaces each sentence that stands in `i18n/<language>.json`. Text without a translation stays English.

The AWS practice app in `com/example` is not part of this site. `pom.xml` leaves it out of the build, because it needs a database library that this project does not have.

## API

| Method and path | Purpose |
|---|---|
| `POST /api/resume/draft` | Notes to resume |
| `POST /api/resume/improve` | Three rewrites of one text |
| `POST /api/resume/read-file` | Text from PDF, DOCX or TXT |
| `POST /api/resume/pdf`, `/docx` | Download |
| `POST /api/tutor/explain`, `/help` | Lesson explained in a language, help with an error, a hint or a question |
| `POST /api/topic/explain`, `/help` | Course or DSA topic or problem explained in a language, help with an error, a hint or a question |
| `POST /api/mentor/ask` | Mentor |
| `GET /api/known?q=` | A ready answer without AI, or 204 |
| `GET /api/known/near?q=` | Up to three ready answers that come close, without AI |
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

They use a fake AI, so they need no key and no quota. A second check runs the Python and Java answer of all 405 DSA problems. It needs Node, Python and a JDK:

```powershell
node src/test/dsa/check.js
```

A third one runs the answers of all 510 course problems in Python, JavaScript, Java and SQL, and in C and C++ where `gcc` is installed (not on Windows):

```powershell
node src/test/course/check.js
```

GitHub runs all three after every push and also builds and starts the Docker image, see `.github/workflows/check.yml`.

## Before going live

- Set `SITE_URL` and the AI key on the server, and use HTTPS.
- Add the site to Google Search Console (set `GOOGLE_SITE_VERIFICATION`) and Bing Webmaster Tools and submit `/sitemap.xml`.
- Each April, check the tax and PF rules in `static/js/calculator.js` and the table in `content/calculators.json`.

## Known limits

- The translations were written by an AI and need a look from native speakers. Interview answers and the letters themselves are in English only. Banglish, Minglish, Tenglish, Tanglish and Gujlish are made by `web/Romanizer.java` from the Indian letters; spellings it gets wrong belong in `i18n/roman.json`.
- The DSA course is complete in English, Hindi and Hinglish. In the other languages the topic list and the buttons are translated, and the lessons stay in English with a button that explains them in any language. Answers are shown in Python and Java. Very advanced topics, such as segment trees, are not included.
- The in-hand salary is an estimate with the Indian new tax regime for April 2026 to March 2027. Update `incomeTax` in `static/js/calculator.js` every year.
- Resumes and PDFs are in English only. The Word file can hold any script.
- Java, C, C++ and the other compiled languages depend on a free service without any guarantee. In our test it accepted about ten programs a minute from one address.
- The ATS score is an estimate from keywords. Real systems differ from company to company.

## License

MIT
