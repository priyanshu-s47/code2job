/* Interview questions: read them, or be asked one by one. What you know is remembered in this browser. */
(() => {
    const {$, $$, el, store} = C2J;
    const topic = $("#quiz").dataset.topic;
    const all = $$("#all details");
    const card = $("#card");
    const progress = store.get("questions") || {};
    const known = new Set(progress[topic] || []);
    let queue = [];

    const title = item => $("summary", item).textContent;
    function save() {
        progress[topic] = [...known];
        store.set("questions", progress);
        draw();
    }
    function draw() {
        $("#known").textContent = known.size ? `You know ${known.size} of ${all.length}` : `${all.length} questions`;
        all.forEach(item => { item.classList.toggle("known", known.has(item.id)); $("input", item).checked = known.has(item.id); });
    }

    all.forEach(item => {
        const tick = el("input", {type: "checkbox"});
        tick.addEventListener("change", () => { tick.checked ? known.add(item.id) : known.delete(item.id); save(); });
        item.append(el("div", {class: "after"}, el("label", {}, tick, " ", el("span", {}, "I know this")), listen(() => $(".text", item).textContent)));
    });

    /** The browser reads the answer aloud. Useful when you practise speaking English. */
    function listen(text) {
        if (!("speechSynthesis" in window)) return "";
        return el("button", {class: "link", type: "button", onclick: () => {
            const going = speechSynthesis.speaking;
            speechSynthesis.cancel();
            if (going) return;
            const speech = new SpeechSynthesisUtterance(text());
            speech.lang = "en-IN";
            speech.rate = 0.95;
            speechSynthesis.speak(speech);
        }}, "Read it aloud");
    }

    function next() {
        window.speechSynthesis?.cancel();
        const item = queue.shift();
        if (!item) {
            const left = all.length - known.size;
            card.replaceChildren(el("h2", {}, left ? "That was the round" : "You know them all"),
                el("p", {}, left ? "Practise the ones you didn't know again tomorrow. That is when they stay." : "Try another subject, or practise a full interview."),
                el("div", {class: "actions"}, left ? el("button", {class: "button", type: "button", onclick: start}, "Ask me the ones I missed") : el("a", {class: "button", href: "/interview"}, "Practise an interview"),
                    el("button", {class: "button quiet", type: "button", onclick: stop}, "Show the list")));
            return;
        }
        const answer = el("div", {class: "stack", hidden: true, lang: "en"}, [...item.children].filter(n => n.matches(".text, pre")).map(n => n.cloneNode(true)),
            el("div", {class: "actions"},
                el("button", {class: "button", type: "button", onclick: () => { known.add(item.id); save(); next(); }}, "I knew it"),
                el("button", {class: "button quiet", type: "button", onclick: () => { known.delete(item.id); save(); next(); }}, "Not yet")));
        const show = el("button", {class: "button", type: "button", onclick: () => { show.hidden = true; answer.hidden = false; }}, "Show the answer");
        card.replaceChildren(el("p", {class: "help"}, queue.length ? `${queue.length} more after this` : "The last one"),
            el("h2", {lang: "en"}, title(item)), el("p", {class: "help"}, "Say your answer aloud first."), el("div", {}, show), answer,
            el("div", {}, el("button", {class: "link", type: "button", onclick: stop}, "Show the list")));
    }

    function start() {
        queue = all.filter(item => !known.has(item.id));
        if (!queue.length) queue = [...all];
        for (let i = queue.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [queue[i], queue[j]] = [queue[j], queue[i]]; }
        card.hidden = false;
        $("#all").hidden = $(".quiz-bar").hidden = true;
        next();
        card.scrollIntoView({block: "center"});
    }
    function stop() {
        window.speechSynthesis?.cancel();
        card.hidden = true;
        $("#all").hidden = $(".quiz-bar").hidden = false;
    }

    $("#oneByOne").addEventListener("click", start);
    const wanted = document.getElementById(location.hash.slice(1));
    if (wanted?.matches("details")) { all.forEach(item => item.open = item === wanted); wanted.scrollIntoView(); }
    draw();
})();
