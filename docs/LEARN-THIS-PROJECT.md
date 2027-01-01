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
| 13 | Going live |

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
public LearnController(AiClient ai, Content content) {
    this.ai = ai;
    this.content = content;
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

**Six ways this site saves tokens**

| What | Where |
|---|---|
| Our own answers, lessons, hints and error explanations come first | `answers.json`, `lessons.json`, `tutor.js` |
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

`SiteTest` uses a fake AI, so tests need no key and cost nothing. It also checks that contact details never reach the AI.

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

## Part 13. Going live

1. Get a domain and a server or hosting that runs Java. Your AWS labs are good practice for this.
2. Build one file:

   ```powershell
   mvn clean package
   ```

3. On the server, set the environment variables: `SITE_URL`, `AI_PROVIDER`, and `HF_TOKEN` or `GOOGLE_API_KEY`. Never write a key into a file that goes to Git.
4. Start it: `java -jar code2job-0.0.1-SNAPSHOT.jar`. The file is in the `target` folder.
5. Use HTTPS. Without it, browsers show a warning, and copying to the clipboard does not work.
6. Open `/api/ai/test` to see if the AI answers.

`mvn clean` deletes the `target` folder. If you still need `target/app.jar` from your lab, copy it somewhere else first.

---

## A plan for your next two weeks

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
| 14 | Build something new: a page `/typing` or your own idea, from `SitePage` to the test |

Day 14 matters most. When you can add a page alone, this is no longer a project somebody made for you. It is yours, and you can explain it in an interview.
