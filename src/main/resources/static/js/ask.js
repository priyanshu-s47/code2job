/* The blackboard: a question in chalk, the answer below it. On the home page, on the mentor page, and in the window that opens on every other page. */
const C2JAsk = (() => {
    const {$, $$, el, post, known: written, busy, store, copyButton} = C2J;

    const TOOLS = {resume: ["/resume", "Make my resume"], ats: ["/ats", "Compare my resume with a job"], letters: ["/cover-letter", "Write a message"],
        interview: ["/interview", "Practise an interview"], linkedin: ["/profile", "Write my profile"], roadmap: ["/roadmap", "Make a weekly plan"],
        learn: ["/learn", "Find my starting point"], tutor: ["/tutor", "Practise coding"], checker: ["/sanitizer", "Check my code"]};
    const CHALKS = {white: "White chalk", yellow: "Yellow chalk", pink: "Pink chalk", blue: "Blue chalk"};
    const still = matchMedia("(prefers-reduced-motion: reduce)");

    /* ---------- the answer is written sentence by sentence ---------- */

    function chalk(text, className = "text") {
        const parts = String(text).match(/[^.!?।？！。\n]+[.!?।？！。]*\s*|\s+|[.!?।？！。]+\s*/g) || [text];
        return el("p", {class: className, translate: "no"}, parts.map((part, i) => el("span", {class: "stroke", style: `--n:${Math.min(i, 12)}`}, part)));
    }

    /* ---------- reading aloud ---------- */

    const SCRIPTS = [[/[\u0B80-\u0BFF]/, "ta"], [/[\u0C00-\u0C7F]/, "te"], [/[\u0980-\u09FF]/, "bn"], [/[\u0A80-\u0AFF]/, "gu"], [/[\u0A00-\u0A7F]/, "pa"], [/[\u0C80-\u0CFF]/, "kn"],
        [/[\u0D00-\u0D7F]/, "ml"], [/[\u0900-\u097F]/, "hi"], [/[\u0600-\u06FF]/, "ur"], [/[\u3040-\u30FF]/, "ja"], [/[\uAC00-\uD7AF]/, "ko"], [/[\u4E00-\u9FFF]/, "zh"], [/[\u0400-\u04FF]/, "ru"]];
    const HINGLISH = /\b(hai|hain|kya|nahi|aur|mein|ke|ka|ki|ko|karo|hota)\b/gi;

    function readButton(text) {
        if (!("speechSynthesis" in window)) return null;
        const button = el("button", {class: "link", type: "button"}, "Read aloud");
        button.addEventListener("click", () => {
            const talking = speechSynthesis.speaking;
            speechSynthesis.cancel();
            if (talking && button.dataset.on) return;
            const lang = SCRIPTS.find(([letters]) => letters.test(text))?.[1] || (text.match(HINGLISH)?.length > 2 ? "en-IN" : /[¿¡ñ]/.test(text) ? "es" : document.documentElement.lang.slice(0, 2) === "es" ? "es" : "en");
            const voices = speechSynthesis.getVoices();
            const voice = voices.find(v => v.lang.replace("_", "-").startsWith(lang)) || (lang === "en-IN" && voices.find(v => v.lang.startsWith("en")));
            if (voices.length && !voice) { button.replaceWith(el("span", {class: "help"}, "This device has no voice for this language.")); return; }
            const speech = new SpeechSynthesisUtterance(text);
            speech.lang = voice?.lang || lang;
            if (voice) speech.voice = voice;
            speech.onend = speech.onerror = () => { delete button.dataset.on; button.textContent = "Read aloud"; };
            button.dataset.on = "1";
            button.textContent = "Stop reading";
            speechSynthesis.speak(speech);
        });
        return button;
    }

    /* ---------- asking with the voice ---------- */

    function micButton(box, error) {
        const Ear = window.SpeechRecognition || window.webkitSpeechRecognition;
        if (!Ear) return null;
        const button = el("button", {class: "mic", type: "button", title: "Speak your question", "aria-label": "Speak your question"});
        let ear = null;
        button.addEventListener("click", () => {
            if (ear) { ear.stop(); return; }
            const page = document.documentElement.lang, before = box.value.trim();
            ear = new Ear();
            ear.lang = page === "hi-Latn" ? "en-IN" : page === "en" ? navigator.language || "en-IN" : page === "es" ? "es-ES" : page + "-IN";
            ear.interimResults = true;
            ear.onresult = event => { box.value = (before + " " + [...event.results].map(r => r[0].transcript).join("")).trim(); };
            ear.onerror = event => { if (event.error === "not-allowed") error.textContent = "The microphone is blocked. Allow it next to the address of this page."; };
            ear.onend = () => { ear = null; button.classList.remove("on"); box.focus(); };
            error.textContent = "";
            button.classList.add("on");
            ear.start();
        });
        return button;
    }

    /* ---------- the board ---------- */

    /** page tells the AI where the question was asked. first(text, say) may answer before us and returns true if it did. Returns ask(text). */
    return function start({board, page = "", first = () => false}) {
        const form = $("form", board), talk = $(".talk", board), error = $(".error", board);
        const box = $("textarea", form), button = $("button[type=submit]", form);
        let last = null;

        function say(who, ...content) {
            const bubble = el("div", {class: `bubble ${who}`}, content);
            talk.append(bubble);
            return bubble;
        }

        const extras = text => el("div", {class: "actions small-actions"}, readButton(text), copyButton(() => text));

        async function askAi(question) {
            const reply = await post("/api/mentor/ask", {question, page, previousQuestion: last?.question, previousAnswer: last?.answer});
            last = {question: question.slice(0, 1500), answer: [reply.answer, ...(reply.steps || [])].join(" ").slice(0, 1200)};
            const tool = TOOLS[reply.tool];
            say("mentor",
                chalk(reply.answer),
                reply.example ? el("pre", {class: "code-block", tabIndex: 0}, reply.example) : null,
                reply.steps?.length ? el("ol", {translate: "no"}, reply.steps.map(step => el("li", {}, step))) : null,
                reply.today ? el("p", {}, el("strong", {}, "Today: "), el("span", {translate: "no"}, reply.today)) : null,
                tool ? el("div", {}, el("a", {class: "button", href: tool[0]}, tool[1])) : null,
                extras([reply.answer, ...(reply.steps || [])].join("\n")));
        }

        /** What we have written ourselves, when it fits exactly. It is instant and uses no AI. */
        function sayOwn(question, ready) {
            if (ready.path === "/calculators") { say("mentor", chalk(ready.answer, "sum"), extras(ready.answer)); return; }
            const near = problem => C2JHelper.near(question, "", found => say("mentor", found), problem, ready.question);
            const more = el("button", {class: "link", type: "button"}, C2J.ai ? "That's not it, ask the AI mentor" : "That's not it, show me others");
            const problem = el("p", {class: "error", role: "alert"});
            more.addEventListener("click", () => busy(more, "Thinking", problem, async () => { await (C2J.ai ? askAi(question).catch(near) : near(null)); more.remove(); }));
            say("mentor", chalk(ready.answer), ready.code ? el("pre", {class: "code-block", tabIndex: 0}, ready.code) : null,
                el("div", {class: "actions"}, el("a", {class: "button", href: ready.path}, "More about this"), more), problem);
        }

        function ask(question) {
            if (!question) { box.focus(); return; }
            busy(button, "Thinking", error, async () => {
                board.classList.add("talking");
                const mine = say("me", question);
                box.value = "";
                if (first(question, say)) { mine.scrollIntoView({block: "start"}); return; }
                const wait = say("wait", el("i"), el("i"), el("i"), el("span", {class: "sr"}, "Thinking"));
                mine.scrollIntoView({block: "start"});
                try {
                    const ready = last ? null : await written(question);
                    if (ready) { sayOwn(question, ready); return; }
                    // No AI, or it is tired today: something to read is better than an error.
                    const near = problem => C2JHelper.near(question, "", found => say("mentor", found), problem);
                    await (C2J.ai ? askAi(question).catch(near) : near(null));
                } finally { wait.remove(); }
                box.placeholder = "Ask more about this, or something new";
            });
        }

        /** The duster goes over the board, the chalk leaves a little dust, and a new conversation begins. */
        function wipe() {
            window.speechSynthesis?.cancel();
            const clean = () => {
                last = null;
                talk.replaceChildren();
                error.textContent = "";
                board.classList.remove("talking", "wiping");
                board.classList.add("dusty");
                box.focus({preventScroll: true});
            };
            if (still.matches || !talk.children.length) { clean(); return; }
            board.scrollIntoView({block: "start"});
            board.classList.remove("dusty");
            board.classList.add("wiping");
            setTimeout(clean, 1150);
        }

        function takeChalk(name) {
            board.dataset.chalk = name;
            $$(".tray [data-chalk]", board).forEach(stick => stick.setAttribute("aria-pressed", stick.dataset.chalk === name));
        }

        const sticks = el("div", {class: "sticks", role: "group", "aria-label": "Write with"}, Object.entries(CHALKS).map(([name, label]) => {
            const stick = el("button", {class: "stick", type: "button", title: label, "aria-label": label});
            stick.dataset.chalk = name;
            stick.addEventListener("click", () => { takeChalk(name); store.set("chalk", name); box.focus({preventScroll: true}); });
            return stick;
        }));
        $(".tray", board).append(sticks, el("button", {class: "wipe", type: "button", onclick: wipe}, el("span", {class: "duster", "aria-hidden": "true"}), "Wipe the board"));
        board.append(el("span", {class: "duster flying", "aria-hidden": "true"}));
        takeChalk(CHALKS[store.get("chalk")] ? store.get("chalk") : "yellow");
        const mic = micButton(box, error);
        if (mic) button.before(mic);
        $$("[data-date]", board).forEach(place => { place.textContent = new Date().toLocaleDateString(document.documentElement.lang === "hi-Latn" ? "en-IN" : document.documentElement.lang === "en" ? undefined : document.documentElement.lang, {day: "numeric", month: matchMedia("(max-width: 600px)").matches ? "short" : "long", year: "numeric"}); });

        form.addEventListener("submit", event => { event.preventDefault(); ask(box.value.trim()); });
        box.addEventListener("keydown", event => {
            if (event.key === "Enter" && !event.shiftKey && !event.isComposing) { event.preventDefault(); form.requestSubmit(); }
        });
        return ask;
    };
})();
