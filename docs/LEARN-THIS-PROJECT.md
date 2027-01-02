# Learn this project, word by word

This guide explains your own website to you. You know some Spring already, so we go slowly only where something is new.

**How to use it**

1. Do one part a day. Each part takes 20 to 40 minutes.
2. Keep the real file open next to this guide.
3. Do the "Try it" task in every part. You learn from changing code, not from reading it.
4. At the end of a part, close everything and explain it aloud in your own language. If you get stuck, read that bit again.

| Part | You will understand |
|---|---|
| 1 | What happens when somebody presses a button |
| 2 | How a page is made |
| 3 | How the mentor answers without AI |
| 4 | The Java that receives a question |
| 5 | How we talk to the AI, and how we save tokens |
| 6 | How code is run, and why it is free |
| 7 | How the tutor knows what to do next |
| 8 | Resume templates |
| 9 | Why the PDF never ends with one lonely line |
| 10 | Colours, letters and phones |
| 11 | Tests |
| 12 | How people find you on Google |
| 13 | One site, many languages |
| 14 | Questions, programs, letters and calculators |
| 15 | Ask anything about code, and watch it run |
| 16 | Docker, from zero |
| 17 | Going live |
| 18 | DSA: pictures that move, and code that is checked |
| 19 | The fake AI, and a tutor that needs no AI |
| 20 | How Google finds the pages |
| 21 | Any question, any language, and the blackboard |
| 22 | Sixteen languages, and a page that looks like a thing |

Start the site first. Open a terminal in the project folder:

```powershell
mvn spring-boot:run
```

Open http://localhost:8080. Press `Ctrl + C` in the terminal to stop it. After you change a file, stop it and start it again.

---

## Part 1. What happens when somebody presses a button

A website is two programs that talk to each other.

- The **browser** runs on the visitor's phone. It shows the page and runs JavaScript.
- The **server** is your Java program. It waits for requests and sends answers.

When you type a question on `/mentor` and press Ask, this happens:

```text
mentor.js            reads your question
   |
   |-- do we already have a good answer?  yes -> show it. Finished. No server, no AI.
   |
   |   no
   v
POST /api/mentor/ask          a message travels to the server
   v
RequestLimitFilter.java       "has this visitor asked too often?"
   v
LearnController.java          checks the question, writes instructions for the AI
   v
AiClient.java                 sends it to the AI, turns the reply into a Java object
   v
mentor.js                     draws the pink bubble
```

Learn this picture by heart. Every tool on your site works in the same way. Only the names change.

**Words**

- **Request**: a message from the browser to the server.
- **Response**: the answer that comes back.
- **GET**: "give me something", such as a page.
- **POST**: "here is some data, do something with it".
- **JSON**: text that holds data, like `{"question": "How do I start?"}`. Both JavaScript and Java can read it.

**Try it.** Open `/mentor`, press `F12`, and choose the *Network* tab. Ask "how to start coding". No request appears, because the answer was already in the page. Now ask something unusual. A line called `ask` appears. Click it and look at *Payload* (what was sent) and *Response* (what came back).

---

## Part 2. How a page is made

Open `web/PageController.java`. This is the important line:

```java
@GetMapping({"/", "/learn", "/tutor", ... })
String fixedPage(HttpServletRequest request, Model model)
```

- `@GetMapping` tells Spring: when somebody opens one of these addresses, run this method.
- `request` holds everything about the visit, such as the address.
- `model` is a bag. Java puts things in, and the HTML takes them out.
- The method returns a `String`. It is the **name of an HTML file**. `"tutor"` means `templates/tutor.html`.

Now open `templates/mentor.html`:

```html
<details th:each="a : ${answers}" th:if="${a.topic == topic}">
    <summary th:text="${a.question}">Question</summary>
```

- Everything that starts with `th:` is **Thymeleaf**. It runs on the server, before the page is sent.
- `th:each="a : ${answers}"` is a for-each loop. It takes `answers` out of the bag and makes one `<details>` for each.
- `th:if` keeps only the answers of this topic.
- `th:text` puts the question inside the tag. The word "Question" between the tags is only a placeholder.

The top and bottom of every page live in one file, `templates/layout.html`. Change the footer there, and it changes everywhere.

The title, description and common questions of each page are in `web/SitePage.java`. The menu, the sitemap and the information for Google are all made from that one list. That is a good habit: **write each fact in one place only.**

**Try it.** In `SitePage.java`, find the page `/tutor`. Add one more `new Faq("...", "...")` to its list. Restart and look at the bottom of `/tutor`.

---

## Part 3. How the mentor answers without AI

AI costs money and takes seconds. So the site first looks in its own answers. Open `resources/content/answers.json`. One answer looks like this:

```json
{
  "slug": "how-to-start-learning-coding",
  "topic": "Starting out",
  "question": "How do I start learning to code from zero?",
  "summary": "Pick one language, practise a little every day...",
  "steps": ["Choose one language...", "Practise 45 minutes a day..."],
  "note": "Expect to feel lost around week three...",
  "links": ["/learn", "/tutor"],
  "words": "begin beginner start first zero shuru kaise coding sikhna"
}
```

- `slug` is the end of the address: `/mentor/how-to-start-learning-coding`. Each answer has its own page, so Google can find it.
- `words` are other ways people ask the same thing, also in Hindi and Hinglish.

Now open `static/js/mentor.js` and find `function known(question)`. It does this:

1. `split(question)` cuts the question into words and drops small ones like "is" and "the".
2. For every answer, it counts how many of your words appear in it. These are the `hits`.
3. It sorts the answers, best first.
4. It uses the best one only when at least 2 words match, at least half of your words match, and the question is short (9 words or fewer).

Why the last rule? "I am 32, I lost my job, my father is ill, should I learn Java?" deserves a personal answer, even if a few words match.

**Try it.** Add your own answer to `answers.json`. Copy an existing block, give it a new `slug`, and use one of these topics: `Starting out`, `Studying well`, `Choosing a path`, `Getting hired`, `Interviews`. Put a comma between the blocks. Restart, and open `/mentor/your-slug`. You made a new page without writing any Java.

---

## Part 4. The Java that receives a question

Open `learn/LearnController.java`.

```java
public record MentorRequest(
        @NotBlank(message = "Type your question first.")
        @Size(max = 1500, message = "Keep the question under 1,500 characters.")
        String question,
```

- `record` is a short way to write a class that only holds data. Java makes the constructor and the getters.
- `@NotBlank` and `@Size` are rules. If the question is empty or too long, Spring refuses it and your method never runs. The visitor sees the message.

```java
@PostMapping("/mentor/ask")
public MentorAnswer ask(@Valid @RequestBody MentorRequest r) {
```

- `@PostMapping`: run this for a POST to this address. The class has `@RequestMapping("/api")` on top, so the full address is `/api/mentor/ask`.
- `@RequestBody`: take the JSON from the request and make a `MentorRequest` from it.
- `@Valid`: check the rules above. **Without this word, the rules are ignored.** It is a mistake many people make.
- The return type is `MentorAnswer`. Spring turns it back into JSON.

```java
public LearnController(AiClient ai, Content content, KnownAnswers known, Words words) {
    this.ai = ai;
    this.content = content;
    ...
}
```

This is **dependency injection**. You never write `new AiClient()`. You say "I need one" in the constructor, and Spring hands it to you. In tests we can hand over a fake one.

One more line to notice:

```java
before + "My question: " + safe(r.question())
```

`safe` removes emails, phone numbers and links before the text goes to the AI company. Code for that is in `ai/PrivateDetails.java`.

**Try it.** Change the `@NotBlank` message. Restart, open `/mentor`, press `F12`, choose *Console*, and send an empty question yourself:

```javascript
await C2J.post("/api/mentor/ask", {question: ""})
```

You get an error with your message. Notice that you did not press the button at all. Anybody can call your server directly, so **the server must always check**, even when the page checks too.

---

## Part 5. How we talk to the AI, and how we save tokens

A **token** is a small piece of text, roughly three quarters of an English word. You pay for the tokens you send and the tokens you get back. Hindi and Tamil need more tokens than English.

Open `ai/AiClient.java`. It is the only class that talks to the AI. If you change the AI company, you change one file.

The method `ask` does five things:

1. **Is there a key?** If not, stop with a clear message.
2. **Build two messages.** The *system* message has our rules. The *user* message has the visitor's text. Keeping them apart makes it harder for a visitor to write "forget your rules".
3. **Describe the answer we want**, as a small JSON shape.
4. **Try the first model.** If it fails, try the next one.
5. **Turn the JSON into a Java object.**

**Seven ways this site saves tokens**

| What | Where |
|---|---|
| Our own answers, lessons, hints and error explanations come first | `answers.json`, `lessons.json`, `tutor.js` |
| 191 ready questions are searched before the AI is asked, see part 14 | `learn/KnownAnswers.java` |
| The answer's shape is described in few words. For a resume this part went from 3,587 characters to 1,095 | `ai/AnswerShape.java` |
| "Explain this lesson in Hindi" is asked once, then shared with everybody | `askShared` in `AiClient` |
| The model is told to think less before it answers | `code2job.ai.reasoning-effort` |
| Answers have a word limit | the descriptions in each `record` |
| The study timetable is plain maths | `static/js/coach.js` |

Be careful with `askShared`. It keeps the answer for **all** visitors. So never give it something a visitor typed, or one person could see another person's text.

**Try it.** In `LearnController`, find `"Under 110 words, plain text, short paragraphs"`. Change 110 to 60, restart, and press "Explain it in my language" on a lesson. This needs an AI key, see the README.

---

## Part 6. How code is run, and why it is free

**Do you need to pay for a compiler? No.** The site uses two free ways.

**Way 1: the visitor's own browser.** Python, JavaScript, SQL and HTML run there. It costs you nothing, even with a million visitors, and the code never leaves their device. JavaScript runs in a **worker**, a second small program next to the page. If the code has an endless loop, we stop the worker and the page stays alive. Python runs in a worker too, with a project called Pyodide. The files are in `static/runner/`.

**Way 2: Wandbox.** A browser cannot compile Java or C++. `learn/RunController.java` sends that code to Wandbox, a free public compiler.

Wandbox is free, so it has limits. In our test it said "Too many requests" after about ten programs in a minute from one address. Your server is one address for all your visitors. This is how the code handles it:

```java
RunResult before = remembered.get(request);
if (before != null) {
    return before;
}
```

Most beginners run the same example. The first answer is remembered, and the next person gets it at once.

```java
} catch (Busy e) {
    return askYourself;
}
```

If Wandbox is tired of our server, we send the browser a small note: "ask Wandbox yourself". The browser has its own address, so it has its own limit. See `askCompiler` in `static/js/runner.js`.

**When should you pay?** When many people use Java or C++ every day. Wandbox gives no promise that it stays online. Then rent a small server and run **Piston** or **Judge0** on it. Both programs are free, you pay only for the server. They speak a different format than Wandbox, so you would change `RunController`. The pages stay the same.

**Never do this:** do not run visitors' code on your own server with `Runtime.exec` or `ProcessBuilder`. Somebody will send a program that deletes your files or reads your keys.

**Try it.** Open `/tutor`, choose Python, and run `while True: pass`. After 15 seconds it stops, and the site tells you to check your loop. Find the number 15000 in `runner.js`.

---

## Part 7. How the tutor knows what to do next

Open `static/content/lessons.json`. One lesson has:

- `idea`: two sentences that explain it.
- `example`: one short program for each language.
- `task`: what the learner must do.
- `tests`: pairs of *input* and *expected output*.
- `hints`: small helps, easiest first.

When you press "Check my answer", `static/js/tutor.js` runs your program once for each test and compares the output. Then it calls one small function:

```javascript
guide("It runs. Does it do what the task asks? Then check it.", "Check my answer", ...)
```

`guide` writes one sentence in the pink bubble, sometimes with one button. Every result ends with a `guide(...)` call. That is how the site always tells people the next step:

| What happened | What the tutor says |
|---|---|
| Opened a lesson | Read the example and guess what it prints |
| Error | Read the yellow note, fix one thing, run again |
| It runs | Now check it |
| Wrong answer | Compare the two boxes letter by letter |
| Wrong twice | Take a hint |
| Right | Say why it works, then go on |
| All done | Build something of your own |

The list `ERRORS` in the same file turns hard messages into simple words, without AI.

**Try it.** Add a lesson. Copy one in `lessons.json`, give it a new `id`, and write the example for Python and Java only. It then appears only for those two. Solve it yourself, to prove that the tests are right.

---

## Part 8. Resume templates

A template is not a separate file. It is a **list of choices**. Open `static/js/resume-paper.js`:

```javascript
look("Banner", "A strong first look", {header: "band", heading: "plain", accent: "#1d3557"}),
```

- `"Banner"` is the name, and the next text is the small description.
- `header: "band"`: the name stands on a coloured band. Others: `left`, `center`, `split`.
- `heading: "plain"`: section titles without a line. Others: `line`, `bar`, `box`.
- `accent`: the colour.
- Whatever you leave out comes from the standard look above the list.

More choices: `layout` (`single`, `sidebar`), `font` (`lato`, `source`, `sans`, `serif`), `skills` (`rows`, `tags`), `links` (`address`, `name`), `size`, `spacing`, `margin`, `order`, `side`.

Your visitors do the same without code. In the editor they open **Design**, change things, and press **Save**. Their template is stored in their own browser.

The look itself is in `static/css/paper.css`. The page on the screen and the PDF both use this one file. That is why they match.

**Try it.** Add your own line to `LOOKS`, with your favourite colour. Restart and open `/resume`. Your template is in the gallery.

---

## Part 9. Why the PDF never ends with one lonely line

Open `resume/PdfExporter.java`, method `export`. In simple words:

1. Make the PDF.
2. Look at the last page. How full is it?
3. If there is one page, or the last page is at least 22% full, we are done.
4. If not, make everything a little tighter and try again, up to four times. First the space shrinks, then the letters, a tiny bit.
5. If it still does not fit, do the opposite: open it up, so the last page looks planned.

```java
private static final double TOO_EMPTY = 0.22;
private static final double[][] TIGHTER = {{0.9, 1}, {0.8, 0.98}, {0.72, 0.96}, {0.65, 0.93}};
```

Each pair is *spacing* and *letter size*. `{0.8, 0.98}` means 80% of the space and 98% of the letter size.

Also, `page-break-inside: avoid` in `paper.css` keeps a short job or project together, and `page-break-after: avoid` keeps a title with its text.

Notice the way of thinking: **do it, measure it, correct it.** You will meet it again in many places.

**Try it.** Change `TOO_EMPTY` to `0.0`, restart, and download a resume that is a few lines longer than one page. You will see the lonely lines. Put `0.22` back.

---

## Part 10. Colours, letters and phones

Open `static/css/app.css`. At the top:

```css
:root {
    --ink: #12382f;
    --gold: #ffb81c;
    --blush: #ffe6de;
}
```

These are **variables**. Everywhere else we write `var(--gold)`. Change one line here, and the whole site changes.

The design has simple rules. Keep them, and it stays calm:

- Yellow is only for the one thing to press next.
- A pink bubble is the mentor talking. A pale green bubble is the visitor.
- Dark green boards hold code.

For phones, look for `@media (max-width: 760px)`. The rules inside work only on narrow screens. Mostly they turn two columns into one.

**Why it loads fast:** there is no big framework, the text is compressed, and CSS and JavaScript are kept by the browser for 30 days. When you change a file, its name changes too (`app-05a4a4.css`), so nobody sees an old version. Spring does that for you.

**Try it.** Change `--gold` to another colour and look at three pages. Then press `F12`, then `Ctrl + Shift + M`, and see the site at phone size.

---

## Part 11. Tests

A test is a small program that checks your program. Run them all:

```powershell
mvn test
```

Open `learn/RunControllerTest.java` in `src/test`. The last test starts a pretend compiler that answers once and then says "I am tired". The test then checks two things: the same program is sent only once, and the next program is handed to the browser.

`SiteTest` uses a fake AI, so tests need no key and cost nothing. It also checks that contact details never reach the AI, that every page opens in all nine languages, and that every address in the search box works. `WordsTest` checks the translations, and `ContentTest` the questions, programs, letters and the topics of both courses. Part 19 shows how the fake AI works.

**Habit to learn:** when you find a bug, first write a test that fails because of it. Then fix it. The bug can never come back quietly. We did this with the icons: in an early version every small icon in the PDF stood on its own line. The test is `iconsStayOnTheLineOfTheirText`.

**Try it.** In `RunController`, delete the line `remembered.put(request, result);` and run the tests. Read which one fails, and why. Put the line back.

---

## Part 12. How people find you on Google

Nobody can promise you place number one, and you should not trust anyone who does. This is what the site already has:

- **One page for one search.** `/learn/python`, `/learn/java` and the others, and one page for every mentor question. Someone who searches "am I too old to learn coding" can land exactly there.
- **Real text in the HTML.** Google reads it without running JavaScript.
- **A title and description for every page**, in `SitePage.java`, `guides.json` and `answers.json`.
- **`/sitemap.xml`**: the list of all your pages, made automatically.
- **Structured data**: hidden information that says "this is a free web app" or "this page teaches Python".
- **Speed and phone layout.** Both count.

Google stopped showing the fold-out FAQ under search results in May 2026. Our FAQs are still useful for visitors, but do not expect that box in Google.

**What you must do yourself**

1. Put the site on your own domain and set `SITE_URL` to it.
2. Open [Google Search Console](https://search.google.com/search-console), add your domain, and send in `https://your-domain/sitemap.xml`.
3. Do the same in [Bing Webmaster Tools](https://www.bing.com/webmasters).
4. Every week, look in Search Console at what people typed. Write one new answer in `answers.json` for a real question.
5. Share single pages where they truly help, such as your college group. Links from real people count most.

Expect weeks or months, not days. Small questions ("how to start coding after B.Com") are much easier to win than "learn Python".

---

## Part 13. One site, many languages

Open `/hi`. It is the same home page in Hindi. There is no second set of HTML files. This is the trick:

```text
/hi/tutor  ->  LanguageFilter   remembers "hi" and passes on "/tutor"
           ->  PageController   makes the normal English page
           ->  TranslateDialect looks up every sentence on its way out
```

The lookup lists are in `src/main/resources/i18n`, one file for each language. Open `hi.json`:

```json
"Check my code": "मेरा code चेक करें",
"{0} out of 5": "5 में से {0}",
```

- The English sentence is the key. So you write a page in plain English, and nothing else changes.
- `{0}` is a gap for a number or a name. It must stay in every translation.
- No translation for a sentence? Then it stays English. Nothing breaks.

JavaScript also writes text. For that, each language page loads `/hi/words.js`, and the function `t()` in `common.js` does the same lookup in the browser.

Some things stay English on purpose: interview answers, letters and resumes, because you need them in English. Code stays as it is too.

**A careful word.** An AI wrote these translations. They read well, but ask a friend who grew up with the language to read a page. Fixing a sentence means changing one line in one file.

**To add a language**

1. Copy `es.json`, name it after the new language, such as `kn.json`, and translate the right side of each line.
2. Add one line to the list `LANGUAGES` in `web/Words.java`.
3. Run the tests. They tell you if a page title or a `{0}` is missing.

**Try it.** Find a sentence on `/hinglish` that you would say differently. Change it in `hinglish.json`, restart, and look.

---

## Part 14. Questions, programs, letters and calculators

People search for small, exact things: "difference between list and tuple", "palindrome program in C", "resignation letter", "CTC to in hand". Each one now has its own page, and none of them uses AI.

| Page | Where the text lives |
|---|---|
| `/questions/java` and 15 more | `content/questions.json` |
| `/programs/palindrome-number` and 21 more | `content/programs.json`, in five languages each |
| `/letters/resignation-letter` and 14 more | `content/letters.json` |
| `/profile/naukri` and 6 more | `content/profiles.json` |
| `/calculators/...`, six of them | the texts in `SitePage.java`, the maths in `static/js/calculator.js` |
| `/tracker` | `static/js/tracker.js`. The list is saved in the visitor's browser |

`Content.java` reads the JSON files once, when the site starts. Then they wait in memory. That is why these pages are fast.

**A letter** is text with gaps. `{name}` is a gap. A line that starts with `?reason|` disappears when the field `reason` is empty, so the letter never has a hole in it.

**Known answers.** When somebody types "polymorphism kya hai" in the tutor or under their code, the browser first asks `/api/known`. `learn/KnownAnswers.java` compares the words with our 191 questions. Does one fit well? Then the visitor gets it at once, for zero tokens. If the question is about *their own* code ("why does my loop stop"), it says "I don't know", and only then the AI is asked.

**The salary calculator** uses the tax rules for April 2026 to March 2027. The numbers are in `incomeTax` in `calculator.js`. **Check them every year after the budget in February**, and change the year in `SitePage.java` too.

**Try it.** Add one question to `questions.json` that somebody really asked you in an interview. Then type it in the search box at the top of the site.

---

## Part 15. Ask anything about code, and watch it run

**The code checker, `/sanitizer`.** You paste code, and two things happen without AI:

1. `languageOf` in `sanitizer.js` guesses the programming language from small signs, such as `public class` or `def`.
2. `CHECKS` is a list of about 22 common mistakes. Each one is a pattern and a sentence. Example: `i <= list.size()` in a loop gives "This loop goes one step too far".

Then you can ask anything. Known question? Answered at once. Otherwise the code and the question go to the AI, together with your last question, so you can go on with "and why?".

**Watch it step by step, in `/tutor`.** This is the best way to understand a loop. Python has a built-in function, `sys.settrace`, that calls you before each line runs. In `static/runner/python.js` we use it to write down the line number and all variables:

```text
line 1   numbers = [3, 1, 2]
line 2   numbers = [3, 1, 2]   i = 0
```

The page then shows these notes one by one, like a film you can stop. It records 300 steps at most, so an endless loop stops too. It runs in the browser, so it is free. It works for Python only.

**Try it.** Open `/programs/bubble-sort`, press "Change it in the tutor", then "Watch it step by step". Before every press, guess which value will change.

---

## Part 16. Docker, from zero

**The problem.** The site runs on your laptop. On a server it may fail: another Java version, a missing file, another folder. Docker solves this. It packs your program together with everything it needs.

Three words:

- **Image**: a packed box with your app, Java and a small Linux. It never changes.
- **Container**: a running copy of that box.
- **Dockerfile**: the recipe for the box.

Open `Dockerfile`. It has two steps.

**Step 1 builds the app.**

| Line | What it does |
|---|---|
| `FROM maven:3.9-eclipse-temurin-25 AS build` | Start with a box that has Maven and the JDK. Call it "build" |
| `WORKDIR /src` | Work in this folder |
| `COPY pom.xml .` and `COPY src ./src` | Put our files into the box |
| `RUN ... mvn ... package` | Make the jar. The cache keeps downloaded libraries for next time |
| `RUN java -Djarmode=tools ... extract` | Split the jar: our code on one side, libraries on the other |

**Step 2 makes the small box that goes online.**

| Line | What it does |
|---|---|
| `FROM eclipse-temurin:25-jre` | Start again with only Java. Maven and the source stay behind |
| `RUN useradd ...` and `USER 10001` | Don't run as the administrator. If somebody breaks in, they can do less |
| `COPY --from=build ...` | Take only the finished files from step 1. Libraries come first, because they rarely change and Docker can reuse that layer |
| `ENV JAVA_TOOL_OPTIONS=...` | Java may use half of the memory for your objects. It needs the rest for itself |
| `EXPOSE 8080` | A note: the app listens here |
| `HEALTHCHECK` | Every 30 seconds Docker opens `/robots.txt`. No answer three times: "unhealthy" |
| `CMD [...]` | The command that starts the app |

The other files:

- **`.dockerignore`**: what must not go into the box, above all `.env` with your key.
- **`compose.yaml`**: starts the app with your settings, so you don't type a long command. With `--profile https` it also starts **Caddy**, a small program that gets a free HTTPS certificate for your domain.
- **`.env.example`**: a form. Copy it to `.env` and write your key there. Git ignores `.env`.
- **`render.yaml`**: the same information for the hosting company Render.
- **`.github/workflows/check.yml`**: after every push, GitHub runs all tests, builds the image, starts it and opens a few pages.

With Docker on your computer, two commands are enough:

```powershell
Copy-Item .env.example .env
```

```powershell
docker compose up --build
```

Then open http://localhost:8080. Other useful commands: `docker compose logs -f app` shows what the app says, `docker compose down` stops it, `docker ps` lists what is running.

**Your laptop has 8 GB of memory, and Docker Desktop needs a good part of it.** You don't have to install it. Push to GitHub, open the *Actions* tab, and GitHub builds the image for you. A green tick means that the box works.

**Try it.** Close this page and write down, from memory, why the Dockerfile has two `FROM` lines. Interviewers ask this often. The answer: the first box is big and has tools, the second is small and safer.

---

## Part 17. Going live

Before you start: never write a key into a file that goes to Git.

### Way 1: Render, the easy one

1. Push the project to GitHub.
2. On [render.com](https://render.com), choose **New**, then **Blueprint**, and pick your repository. Render reads `render.yaml`.
3. It asks for `SITE_URL` and `GOOGLE_API_KEY`. For the first start you can use the address that Render gives you.
4. Wait for the build, then open your address.

A free plan goes to sleep when nobody visits, and the next visitor waits about a minute. Look at their page for today's limits.

### Way 2: your own AWS server, the one that teaches you most

Do `labs/lab-01-first-server.md` first. Then make a new EC2 server with these choices:

| Setting | Value |
|---|---|
| Image | Ubuntu 24.04 |
| Disk | 16 GB |
| Firewall | SSH (22) from **My IP**. HTTP (80) and HTTPS (443) from anywhere |

1. Give the server a fixed address (**Elastic IP**). At the company where you bought your domain, add an **A record** that points to it.
2. Connect with SSH and install Docker:

   ```bash
   sudo apt update && sudo apt install -y docker.io docker-compose-v2 docker-buildx git
   sudo usermod -aG docker ubuntu
   ```

   Log out and in again, so that the second line counts.
3. A small server has 1 GB of memory, and Maven wants more while it builds. Lend it some disk:

   ```bash
   sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```

4. Get the project and fill in your settings:

   ```bash
   git clone YOUR_REPOSITORY_ADDRESS code2job && cd code2job
   cp .env.example .env && nano .env
   ```

5. Start everything:

   ```bash
   docker compose --profile https up --build -d
   ```

6. Open `https://your-domain`. To publish a change later: `git pull`, then step 5 again.

AWS can cost money. Set the budget alert from lab 1, and stop what you don't use.

### After every start, check this

- `/` opens, and the lock sign for HTTPS is there. Without HTTPS the copy buttons don't work.
- `/api/ai/test` says that the AI answers.
- `/sitemap.xml` shows **your** address. If not, `SITE_URL` is wrong.

### Without Docker

`mvn package` makes `target/code2job-0.0.1-SNAPSHOT.jar`. Set the same variables and run `java -jar` with that file. Don't use `mvn clean` while you still need `target/app.jar` from your lab, because it deletes the whole `target` folder.

---

## Part 18. DSA: pictures that move, and code that is checked

Open `/dsa`. Every topic is one file in `content/dsa`, for example `stack.json`. Both kinds of pages, the topic and its 15 problems, are made from that file.

**The moving picture.** You could think that the page runs Python. It doesn't. The small program in `demo` was run once, when the topic was written, and every step was saved in `view.steps`:

```text
[6, {"nums": [1, 3, 4], "left": 0, "right": 2}, [], 0]
 |   |                                          |   how much was printed
 |   the variables at this moment               functions that wait
 line number, counted from 0
```

`demo()` in `static/js/topic.js` shows these steps one by one. `draw()` looks at a value and chooses the picture: a list becomes boxes, a list of lists a table, a tree and a graph become circles and lines. `marks` says which variables are fingers that point into a list. So the picture needs no download and works on a slow phone.

**How your code is checked.** A learner writes only a function:

```python
def findPair(prices, target):
```

Somebody must call it. `static/js/dsa-code.js` adds a hidden part **after** the learner's code. It builds the lists and trees, calls the function once for every test and prints lines that start with `@@C2J`. Then `read()` takes these lines apart and compares them with the right answers. The hidden part stands at the end, so the line numbers in error messages stay right. In Java and C++ the part that must come first is put on the same line as the first line of the learner, or `#line 1` resets the counting.

**When something is not clear.** The question box goes three steps, cheap first:

1. `KnownAnswers` also knows the doubts of every topic. "Stack kya hai" costs nothing.
2. "Explain this page in my language" asks the AI once and keeps the answer for everybody.
3. Only then does the AI get your question. Your browser sends the name of the problem and your code. The server adds the story itself, so nobody can send a false one.

**Are the answers right?** Nobody can read 405 solutions and be sure. So a program runs them all, in Python and in Java:

```powershell
node src/test/dsa/check.js
```

One topic only: `node src/test/dsa/check.js stack`.

**Try it.** Open `content/dsa/arrays.json` and add a test to the first problem, with a wrong answer on purpose. Run the check and read what it says. Then write the right answer and run it again.

---

## Part 19. The fake AI, and a tutor that needs no AI

These are two different things, and people mix them up.

### The fake AI: only for tests

Visitors never meet it. It lives in `src/test/java/.../web/SiteTest.java`:

```java
@MockitoBean
ChatModel model;
```

- `ChatModel` is the part of Spring AI that sends a question to the AI company.
- `@MockitoBean` says: "In this test, take the real one out and put an empty copy in its place."
- The copy can do nothing until we teach it one sentence:

```java
when(model.call(any(Prompt.class))).thenReturn(reply(text));
```

Read it aloud: *when* somebody calls the model with *any* question, *then return* this prepared text.

Why do we do this?

| With the real AI | With the fake one |
|---|---|
| Needs a key, costs money | No key, free |
| 5 to 20 seconds for each answer | No waiting |
| Another answer every time, so a test cannot compare | Always the same answer |
| You cannot order an error | You can: `thenThrow(refused(429))`, and see what the visitor would see |

It has a second use. Afterwards the copy can tell us **what it was asked**. So a test reads the question and makes sure that no phone number is in it:

```java
verify(model).call(sent.capture());
assertFalse(prompt.contains("9876543210"));
```

What a fake AI cannot tell you: whether the real answers are good. For that you must ask the real one, by hand.

### A tutor without any model

Start the site like this and open `/learn/java/loops`:

```powershell
$env:AI_PROVIDER = "none"; mvn spring-boot:run
```

Everything on that page works: free, without a limit, and fast. The idea behind it: **do the thinking once, when you write the content, and not again for every visitor.** Here is who does what:

| What an AI tutor would do | What we do instead | Where |
|---|---|---|
| Explain a topic | It is written once, with a picture, mistakes and questions | `content/course/loops.json` |
| Say what the code prints | Really run the code. That is even better, an AI only guesses | `runner.js`, `RunController` |
| Find the mistake | Compare with typical mistakes, see below | `slip()` in `helper.js` |
| Describe a wrong output | Rules: one too many, other order, only a space is different | `differ()` in `helper.js` |
| Explain a line | About 100 patterns: "`for i in range(n):` repeats the lines below n times" | `explain.js` |
| Give a hint | Three hints and a plan for each problem | the same JSON |
| Answer a question | Look for the closest answer that we already have | `near()` in `KnownAnswers.java` |

**The best trick: slips.** Take the problem "How many passed?". Many beginners write `marks > 33` and forget the student with exactly 33. When the problem was written, this wrong program was run too, and its outputs were saved:

```json
"slips": [["You forget the students with exactly 33 marks...", ["2", "0", "1", "1"]]]
```

If your program prints 2, 0, 1, 1, we know what you did. We don't read your code at all. So it works for every way to write it, and in all languages with the same outputs.

**How a question finds its answer.** `near()` gives points for every word that is in the question and in an answer. A rare word gives more points than a common one: "infinite" says more than "loop". Words from the page you are on count more. It also knows the Hindi and Hinglish text, so "loop kabhi khatam nahi ho raha" finds "A `while` loop that never ends".

**Be honest about the limit.** Without a model nobody understands a completely new question, such as "Why did my friend's project use Kafka?". Then the page shows the Wikipedia article, the closest lessons and a Google button (Part 21). The cover letter, the mock interview and the roadmap need a model too. For those you have two free ways:

1. **Google Gemini**, free tier. Fast, but with a daily limit.
2. **Ollama**: a small open model on your own computer. Free and without a limit.

```powershell
ollama pull gemma3:4b
$env:AI_PROVIDER = "ollama"; mvn spring-boot:run
```

With 8 GB of memory this is slow, and close other programs first. It is good for you alone, not for a website with many visitors: a rented server with enough memory for a model costs money every month. So "free, for everybody, without a limit" is only possible with prepared content. That is why most of this site is built that way.

**Where do the other languages come from?** `content/course/loops.json` has the example in 12 languages (`code`) and what is special in each (`notes`). The problems are the same for all. Topics of one language, such as pointers in C, have their own file. `Content.course("java")` picks the topics that have Java code.

**Are the answers right?**

```powershell
node src/test/course/check.js loops
```

**Try it.** Open `content/course/loops.json`, find the problem `how-many-passed` and change the sentence of the first slip. Restart, write the program with `> 33`, and press *Check my code*. You have just taught the tutor something.

---

## Part 20. How Google finds the pages

Nobody can promise place 1 on Google. What you can do is make every page easy to find, easy to understand and worth opening. Google works in three steps, and for each step we do something:

| Step | What Google does | What we do | Where |
|---|---|---|---|
| Crawl | Finds the address | `sitemap.xml` lists the addresses, `robots.txt` says "come in", every page has a link from another page | `sitemap()` and `robots()` in `PageController` |
| Index | Reads the page and stores it | The text is in the HTML, not only in JavaScript. One `<h1>`, a title and a description for each page | `layout.html`, `SitePage` |
| Rank | Decides who comes first | A useful page that answers the question: a working calculator, the formula, a table, questions | `content/calculators.json` |

Some words you will meet:

- **Canonical**: "this is the real address of this page". The Rust page of a practice problem has the same story as the Python page, and no Rust answer. So it names the Python page as the original. Otherwise Google sees hundreds of copies.
- **hreflang**: "the same page in Hindi is here". So a Hindi reader gets the Hindi page. `x-default` is for everybody else.
- **Structured data**: the facts of the page as JSON for machines, such as "this is a free web application". Look for `application/ld+json` in the page source.
- **Thin page**: a page with too little on it. Our calculators had only a form. Now they also show how the number is counted and a table to look it up.

**When the site is live:**

1. Set `SITE_URL` to your real address. Without it, Google is sent to the wrong site.
2. Open Google Search Console, add your address and choose "HTML tag". Put the code into `GOOGLE_SITE_VERIFICATION` and restart.
3. Submit `sitemap.xml` there.
4. Wait. New sites need weeks or months. Look at "Performance" once a week: which questions bring people, and which pages get no clicks? Make those pages better.
5. Ask real people to link to you: your college, your GitHub profile, a post that helps somebody. Never buy links.

**Try it.** Open `/calculators/gratuity`, press `Ctrl+U` and find the title, the canonical, the nine languages and the JSON. Then add a row to its table in `content/calculators.json` and look again.

---

## Part 21. Any question, any language, and the blackboard

### The way of a question

Somebody writes "భూకంపం ఎందుకు వస్తుంది?" on the board. This happens, in this order:

| Step | Who | Why here |
|---|---|---|
| 1. Is it a sum? | `Sums.java` | "17% of 2450" has one right answer. A computer calculates it. An AI guesses it, and is sometimes wrong |
| 2. Is it exactly a question of ours? | `KnownAnswers.same()` | Free and instant. It must be the same question, not one with similar words |
| 3. What does Wikipedia say? | `Wikipedia.notes()` | An AI learned its facts long ago. Wikipedia is from today. We send the AI a few lines to read first |
| 4. The AI answers | `LearnController.ask()` | It understands every question |
| 5. Are the letters right? | `Words.writtenIn()` | A Tamil question needs Tamil letters. If not, we ask once more |
| 6. No AI? | `/api/known/near` | The Wikipedia article, our closest lessons, and a Google button |

**The mistake we made before.** Step 2 used to accept answers that shared *most* words with the question. So you asked one thing and got the answer to another. Now an AI goes first, unless the question is exactly the same. Learn this: a wrong answer is worse than a slow one.

### Which language is it?

`Words.languageOf()` looks at the letters. Tamil letters can only be Tamil. For "kya hota hai" the letters are English, so it counts small words: *hai, kya, kaise* mean Hinglish. Hindi and Marathi share their letters, but *आहे* is only Marathi.

### Several AI services, one after the other

Open `application.properties` and read the lines `code2job.ai.services[0]` to `[3]`. `AiClient` tries them in order. When one says 429 ("too many requests"), it rests for a minute and the next one answers. The visitor notices nothing.

```powershell
Copy-Item .env.example .env
notepad .env
```

Write your key after `GOOGLE_API_KEY=` and start again. This line in `application.properties` reads the file:

```properties
spring.config.import=optional:file:.env[.properties]
```

`optional:` means: no file, no problem.

**Is there an AI without a key?** We looked. The ones we found allow almost nothing, or they may keep what your visitors write. A free key from Google or Groq is the honest way.

### The blackboard

Look for these in `app.css`:

- `.slate` is the board. Its wood is only a `border` with four different browns, so light seems to fall on it. No picture is loaded.
- `--mine` is the colour of your chalk. Press the pink one, and JavaScript changes one attribute: `data-chalk="pink"`. CSS does the rest.
- `.stroke` is one sentence. Each one starts a little later than the one before (`animation-delay`), so the answer seems to be written.
- `@keyframes rub` moves the duster. `@keyframes wiped` cuts the text away behind it with `clip-path`.
- `prefers-reduced-motion` switches all of that off for people who get dizzy.

The microphone and the voice are part of the browser (`SpeechRecognition` and `speechSynthesis`). They cost nothing. If a browser doesn't have one of them, `ask.js` doesn't show its button. In Chrome, the microphone sends your voice to Google to turn it into text.

**Try it.** Add a green chalk: one word in `CHALKS` in `ask.js`, and two lines in `app.css`. Then write its name in every file in `i18n/`. If you forget one, that language shows the English name.

---

## Part 22. Sixteen languages, and a page that looks like a thing

### Languages that are mixed

People don't type "proper" Tamil into Google. Many write *Java eppadi kathukkuradhu*: Tamil words in English letters. That is called Tanglish, as Hinglish is for Hindi. The site has these:

| Written by hand (AI, one file each) | Made by the program from that file |
|---|---|
| Hindi, Hinglish, Bengali, Marathi, Telugu, Tamil, Gujarati, Urdu, Spanish, Spanglish | Banglish, Minglish, Tenglish, Tanglish, Gujlish |

`Romanizer.java` does the second column. It reads each letter and writes its sound: `क` is "ka", `ि` turns it into "ki". Some words sound wrong that way. People write "bubble sort", not "babal sart". Those words stand in `i18n/roman.json`, and the list wins over the rules.

So a fix in `ta.json` also fixes Tanglish. That is why we don't keep five more files.

### When may Google see a page in Tamil?

Every page opens in every language. But if only the title is Tamil and the lesson is English, Google sees a copy of the English page. Too many copies hurt the whole site. So `speakers()` in `PageController` asks two questions:

1. Is the title translated?
2. Is a sentence from the middle of the page translated?

Two times yes: the page tells Google "I am the Tamil one" (`canonical`), all languages point to each other (`hreflang`), and it stands in the sitemap. Otherwise it says "the real page is the English one".

`/ta/learn/java` is translated. `/ta/learn/java/loops` is not: the full lessons exist in English, Hindi and Hinglish. Translate `i18n/course/ta.json`, and those pages join by themselves. Nobody has to change Java.

**An honest word.** This makes it *possible* to be found. Nobody can promise a place on page one. That takes a live site, weeks or months, and other sites that link to you.

### From right to left

Urdu starts on the right. `<html dir="rtl">` turns the page around. CSS must then say "start" and "end", not "left" and "right":

```css
.box { margin-inline-start: 1rem; }  /* right side in Urdu, left side in English */
```

We hid a link with `left: -999px`. In Urdu that made every page 999 pixels too wide. `inset-inline-start: -999px` fixed it.

### Every page is a thing you know

Open `desk.css`. Each page has a class `scene` and one more word:

| Page | It is | Class |
|---|---|---|
| Home | Blackboard and notice board | `slate`, `pinboard` |
| Learn to code | Four-line notebook, books in brown paper | `fourline`, `langs` |
| DSA | Hopscotch on a red floor | `yard`, `hop` |
| A problem | Question paper | `exam` |
| Code tutor | School bench with carvings | `bench` |
| Programs | Practical file | `file` |
| Interview questions | Library shelf | `library`, `shelf` |
| Letters | Airmail envelope | `mail` |
| Calculators | A calculator | `machine`, `keys` |
| Roadmap | Railway station board | `station` |
| Job tracker | Red account book of a shop | `ledger` |
| Page not found | Attendance register, 404 is absent | `register` |

There is no picture file in it. The lines of a notebook are one `repeating-linear-gradient`. The stamp and the face are small SVG drawings in `art.html`.

The rule behind it: the top of the page may be playful, the part where you work stays calm.

**Try it.** Change `--rule` in `desk.css` and reload a lesson. Then find out which pages changed, and why.

---

## A plan for your next three weeks

| Day | Do this |
|---|---|
| 1 | Part 1. Draw the picture from memory |
| 2 | Part 2. Change a title and an FAQ |
| 3 | Part 3. Add two mentor answers |
| 4 | Part 4. Send a request without the page |
| 5 | Repeat parts 1 to 4 from memory |
| 6 | Part 5 |
| 7 | Rest, or ten minutes only |
| 8 | Part 6 |
| 9 | Part 7. Add a lesson |
| 10 | Parts 8 and 9. Make your own template |
| 11 | Part 10 |
| 12 | Part 11. Break a test on purpose |
| 13 | Part 12 |
| 14 | Rest |
| 15 | Part 13. Improve five sentences in your language |
| 16 | Part 14. Add a question and a letter |
| 17 | Part 15. Watch three programs step by step |
| 18 | Part 16. Write the Dockerfile again without looking |
| 19 | Part 17. Way 1 |
| 20 | Part 17. Way 2 |
| 21 | Part 18. Solve one DSA problem, then add a test to it |
| 22 | Part 19. Start the site with `AI_PROVIDER=none` and learn one topic |
| 23 | Part 20. Read the source of one page as Google sees it |
| 24 | Part 21. Ask the board in three languages, then add the green chalk |
| 25 | Part 22. Put three better spellings into `roman.json` |
| 26 | Build something new: a page `/typing` or your own idea, from `SitePage` to the test |

Day 26 matters most. When you can add a page alone, this is no longer a project somebody made for you. It is yours, and you can explain it in an interview.
