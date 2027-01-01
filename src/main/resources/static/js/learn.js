(() => {
    const {$, el} = C2J;
    const form = $("#finder");
    const NAMES = {python: "Python", javascript: "JavaScript", java: "Java", c: "C", sql: "SQL"};

    function choose(why, what) {
        if (why === "work") return ["python", "It is the quickest way to automate boring work with files and sheets.", "SQL, if your company keeps its data in a database", "a script that saves you an hour a week"];
        if (what === "web") return ["javascript", "Every website uses it, and you see your result on the screen.", "HTML and CSS next to it, then React", "a one-page site for someone you know"];
        if (what === "data") return ["python", "Almost all data and AI work is done in it.", "SQL, then pandas and charts", "a small report about data you care about"];
        if (what === "low") return ["c", "It works close to the machine, so you learn what really happens inside.", "pointers, then a small board such as Arduino", "a program that controls a light"];
        if (what === "backend") return ["java", "Many companies run their systems on it and keep hiring for it.", "SQL, Git, then Spring Boot", "an API that stores and returns real data"];
        if (why === "college") return ["c", "Many first-year courses begin with it. If yours uses Java or Python, follow your course.", "arrays, functions and pointers", "a student record program"];
        return ["python", "It reads almost like English, so you can think about the problem and not the symbols.", "a second look at what you enjoyed: web, data or backend", "a small tool you would use yourself"];
    }

    function draw() {
        const {why, what, time} = Object.fromEntries(new FormData(form));
        const [lang, because, then, build] = choose(why, what);
        const weeks = {3: 12, 6: 7, 15: 4}[time];
        $("#start").replaceChildren(
            el("h2", {}, `Start with ${NAMES[lang]}`),
            el("p", {}, because),
            el("ol", {},
                el("li", {}, `The basics here: about ${weeks} weeks with your time.`),
                el("li", {}, `Build ${build}.`),
                el("li", {}, `After that: ${then}.`)),
            why === "job" ? el("p", {}, "For a first tech job, plan for 6 to 12 months in total, with two real projects. Anyone who promises it in 30 days is selling something.") : "",
            el("div", {class: "actions"}, el("a", {class: "button", href: `/tutor#${lang}`}, "Start lesson 1"), el("a", {href: `/learn/${lang}`}, `About ${NAMES[lang]}`)));
    }

    form.addEventListener("change", draw);
    draw();
})();
