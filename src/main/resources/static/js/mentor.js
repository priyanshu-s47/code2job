(() => {
    const {$, $$, el, post, known: written, busy} = C2J;
    const form = $("#mentorForm");
    const box = $("#question");
    const talk = $("#talk");
    const error = $(".chat > .error");
    const library = $$(".topic details");

    const TOOLS = {resume: ["/resume", "Make my resume"], ats: ["/ats", "Compare my resume with a job"], letters: ["/cover-letter", "Write a message"],
        interview: ["/interview", "Practise an interview"], linkedin: ["/profile", "Write my profile"], roadmap: ["/roadmap", "Make a weekly plan"],
        learn: ["/learn", "Find my starting point"], tutor: ["/tutor", "Practise coding"], checker: ["/sanitizer", "Check my code"]};
    const COMMON = new Set("i a an the to is am are my me in on of for and or do does how what can should it not with at be have has get that this you if from so but want need about will when ka ke ki ko hai hain main mein me kya kaise se aur nahi mujhe karna chahiye ho raha rahi".split(" "));
    const split = text => text.toLowerCase().split(/[^\p{L}\p{M}\p{N}+#]+/u).filter(w => w.length > 1 && !COMMON.has(w));

    let last = null;

    /** Looks in our own answers first. They are instant and use no AI. */
    function known(question) {
        const words = new Set(split(question));
        const found = library.map(item => {
            const have = new Set(split(item.dataset.words));
            const hits = [...words].filter(w => have.has(w)).length;
            return {item, hits, score: hits / Math.max(words.size, 1)};
        }).sort((a, b) => b.hits - a.hits || b.score - a.score)[0];
        // A long personal story deserves its own answer, even when a few words match.
        return found && found.hits >= 2 && found.score >= 0.5 && words.size <= 9 ? found.item : null;
    }

    const say = (who, ...content) => {
        const bubble = el("div", {class: `bubble ${who}`}, content);
        talk.append(bubble);
        bubble.scrollIntoView({block: "nearest"});
        return bubble;
    };

    async function askAi(question) {
        const reply = await post("/api/mentor/ask", {question, previousQuestion: last?.question, previousAnswer: last?.answer});
        last = {question: question.slice(0, 1500), answer: [reply.answer, ...(reply.steps || [])].join(" ").slice(0, 1200)};
        const tool = TOOLS[reply.tool];
        say("mentor",
            el("p", {class: "text"}, reply.answer),
            reply.steps?.length ? el("ol", {}, reply.steps.map(step => el("li", {}, step))) : null,
            reply.today ? el("p", {}, el("strong", {}, "Today: "), reply.today) : null,
            tool ? el("div", {}, el("a", {class: "button", href: tool[0]}, tool[1])) : null);
    }

    form.addEventListener("submit", event => {
        event.preventDefault();
        const question = box.value.trim();
        const button = $("button", form);
        if (!question) { box.focus(); return; }
        const match = last ? null : known(question);
        let ready = null;
        busy(button, "Thinking", error, async () => {
            const mine = say("me", question);
            box.value = "";
            if (!match && !last) ready = await written(question);
            if (!match && !ready) {
                try {
                    await askAi(question);
                    box.placeholder = "Ask more about this, or something new";
                } catch (problem) {
                    // Give the question back, so nobody has to type it twice.
                    mine.remove();
                    box.value = question;
                    throw problem;
                }
                return;
            }
            const more = el("button", {class: "link", type: "button"}, "That's not it, ask the AI mentor");
            const problem = el("p", {class: "error", role: "alert"});
            more.addEventListener("click", () => busy(more, "Thinking", problem, async () => { await askAi(question); more.remove(); }));
            if (match) say("mentor", el("p", {}, el("strong", {}, $("summary", match).textContent)), el("p", {}, $("p", match).textContent),
                el("div", {class: "actions"}, el("a", {class: "button", href: $("a", match).getAttribute("href")}, "See the steps"), more), problem);
            else say("mentor", el("p", {}, el("strong", {}, ready.question)), el("p", {class: "text"}, ready.answer), ready.code ? el("pre", {class: "code-block", tabIndex: 0}, ready.code) : null,
                el("div", {class: "actions"}, el("a", {class: "button", href: ready.path}, "More questions like this"), more), problem);
        });
    });
    box.addEventListener("keydown", event => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) { event.preventDefault(); form.requestSubmit(); }
    });

    // A question typed on the home page.
    try {
        const waiting = sessionStorage.getItem("c2j-question");
        if (waiting) {
            sessionStorage.removeItem("c2j-question");
            box.value = waiting;
            form.requestSubmit();
        }
    } catch { /* storage is blocked, start empty */ }
})();
