(() => {
    const {$, $$, el, link, store} = C2J;

    /* ---------- "Tell us in your own words" ---------- */

    // Plain word lists, so the first answer is instant and costs nothing. Whatever we don't understand goes to the mentor.
    const WAYS = [
        {words: /resign|istifa|इस्तीफ|त्यागपत्र|renuncia/i, say: "Here is a ready resignation letter. Fill in the blanks and copy it.", links: [["/letters/resignation-letter", "Write my resignation"], ["/calculators/notice-period", "Find my last working day"]]},
        {words: /\bleave\b|chutti|छुट्टी|sick|application for/i, say: "These letters are nearly finished. Fill in your dates and copy.", links: [["/letters/sick-leave-application", "Sick leave"], ["/letters/leave-application", "Other leave"]]},
        {words: /salary|ctc|in.?hand|take.?home|\bhike|वेतन|सैलरी|tankha|sueldo/i, say: "Enter the yearly amount and see what reaches your bank each month.", links: [["/calculators/in-hand-salary", "My in-hand salary"], ["/calculators/salary-hike", "Salary hike"]]},
        {words: /cgpa|percentage|प्रतिशत/i, say: "Choose the rule of your board and get your percentage.", links: [["/calculators/cgpa-to-percentage", "CGPA to percentage"]]},
        {words: /attendance|हाज़िरी|हाजिरी/i, say: "See how many classes you can still miss, or must attend.", links: [["/calculators/attendance", "Check my attendance"]]},
        {words: /palindrome|prime number|fibonacci|factorial|armstrong|pattern|program for|program of/i, say: "That one is ready in five languages, with an explanation and a Run button.", links: [["/programs", "See all programs"]]},
        {words: /naukri|नौकरी डॉट|indeed|internshala|upwork|fiverr|git ?hub/i, say: "Write about yourself once, and get the right text for each site.", links: [["/profile", "Write my profile"]]},
        {words: /(interview|java|python|sql|react|hr).*(question|sawal|सवाल)|(question|sawal|सवाल).*(interview|java|python|sql|react|hr)/i, say: "Short answers you can say in your own words. Practise them one by one.", links: [["/questions", "Interview questions"], ["/interview", "Practise an interview"]]},
        {words: /resume|résumé|\bcv\b|bio-?data|curr[ií]culum|रिज़?्?यू?मे|रेज़?्यूमे|बायोडाटा|সিভি|রেজ্?যুমে|ரெஸ்யூ|రెజ్యూ|ರೆಸ್ಯೂ|റെസ്യൂ|રેઝ્યુ|سي.?في/i,
            say: "Let's make your resume. Write about yourself in any language, we write it in English.", links: [["/resume", "Make my resume"], ["/ats", "Check it against a job"]]},
        {words: /interview|entrevista|इंटरव्यू|साक्षात्कार|நேர்காணல்|ఇంటర్వ్యూ|ইন্টারভিউ|introduce|introduction/i,
            say: "You can practise right now. Answer a few real questions and see what to improve.", links: [["/interview", "Practise questions"], ["/mentor/nervous-in-interviews", "I get nervous"]]},
        {words: /error|exception|bug|crash|not working|doesn.?t work|debug|fix my|kaam nahi|एरर|गलती|பிழை|ఎర్రర్/i,
            say: "Show us the code. You'll see what goes wrong, on which line, and how to fix it.", links: [["/sanitizer", "Check my code"], ["/tutor", "Practise in the tutor"]]},
        {words: /roadmap|plan\b|schedule|time ?table|syllabus|रोडमैप|टाइम ?टेबल/i,
            say: "Tell us what you know and how many hours you have. You get a weekly plan and a timetable.", links: [["/roadmap", "Make my plan"]]},
        {words: /linked ?in|headline/i, say: "We'll write your headline, About section and introduction from your real background.", links: [["/profile", "Write my profile"]]},
        {words: /cover letter|recruiter|referral|email|e-mail|message to|follow.?up/i, say: "Tell us who you're writing to. You get a short message that sounds like you.", links: [["/cover-letter", "Write my message"]]},
        {words: /no reply|not getting|reject|ats\b|apply everywhere|reply nahi|call nahi/i, say: "Often the resume doesn't show the words the job asks for. Compare the two and see what's missing.", links: [["/ats", "Compare with a job"], ["/mentor/no-reply-to-job-applications", "Why nobody replies"]]},
        {words: /python|पाइथन|பைதான்|పైథాన్/i, say: "Python is a friendly first language. Lesson 1 takes about five minutes.", links: [["/learn/python", "Start Python"], ["/tutor#python", "Open the tutor"]]},
        {words: /java ?script|\bjs\b|react|website banan|frontend|front-end/i, say: "JavaScript makes web pages come alive. Start with the basics here.", links: [["/learn/javascript", "Start JavaScript"]]},
        {words: /\bjava\b|spring/i, say: "Java takes some patience at first, and we go step by step.", links: [["/learn/java", "Start Java"], ["/tutor#java", "Open the tutor"]]},
        {words: /\bsql\b|database/i, say: "SQL is small and useful in nearly every tech job. Practise on a real table.", links: [["/learn/sql", "Start SQL"]]},
        {words: /c\+\+|\bcpp\b|\bdsa\b/i, say: "C++ is a common choice for coding rounds. Here are the basics.", links: [["/learn/cpp", "Start C++"], ["/mentor/do-i-need-dsa", "Do I need DSA?"]]},
        {words: /learn|start|begin|never written|coding|code|program|seekh|sikh|shuru|aprender|सीख|शुरू|कोडिंग|கற்க|நிரல்|నేర్చు|শিখ|শুরু|શીખ|ಕಲಿ|പഠി|سیکھ|تعلم|belajar|apprendre/i,
            say: "Good, everyone starts here. Answer three short questions and get your first step.", links: [["/learn", "Find my starting point"], ["/tutor", "Write my first program"]]}
    ];

    const need = $("#need");
    const reply = $("#reply");

    function answer() {
        const text = need.value.trim();
        if (!text) { need.focus(); return; }
        const way = WAYS.find(w => w.words.test(text));
        const ask = el("button", {class: way ? "link" : "button", type: "button", onclick: () => {
            // Handed over inside this browser tab, not in the address, because people write personal things.
            try { sessionStorage.setItem("c2j-question", text); } catch { /* the mentor page just opens empty */ }
            location.href = link("/mentor");
        }}, way ? "Ask the mentor instead" : "Ask the mentor");
        reply.replaceChildren(el("div", {class: "bubble mentor"},
            el("p", {}, way ? way.say : "That's a question for the mentor. You get an answer in the language you wrote in."),
            el("div", {class: "actions"}, way?.links.map(([href, label], i) => el("a", {class: i ? "button quiet" : "button", href}, label)), ask)));
        reply.hidden = false;
    }

    $("#askForm").addEventListener("submit", event => { event.preventDefault(); answer(); });
    need.addEventListener("keydown", event => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) { event.preventDefault(); answer(); }
    });
    $$(".say button").forEach(button => button.addEventListener("click", () => { need.value = button.textContent; answer(); }));

    $$("[data-say]").forEach(button => button.addEventListener("click", () => {
        $$("[data-say]").forEach(other => other.setAttribute("aria-pressed", other === button));
        $$("[data-text]").forEach(text => text.hidden = text.dataset.text !== button.dataset.say);
    }));

    /* ---------- pick up where you stopped ---------- */

    const names = {python: "Python", javascript: "JavaScript", java: "Java", c: "C", cpp: "C++", sql: "SQL"};
    const lessons = store.get("tutor");
    const plan = store.get("plan");
    const resume = store.get("resume")?.resume;
    const done = lessons?.done?.[lessons.lang]?.length || 0;
    const next = done && names[lessons.lang] ? [`Welcome back. Lessons you finished in ${names[lessons.lang]}: ${done}.`, "/tutor", "Next lesson"]
        : plan?.reply?.plan?.length ? [`Welcome back. Your plan has ${plan.reply.plan.length} weeks, and ${Object.values(plan.done || {}).filter(Boolean).length} are done.`, "/roadmap", "Open my plan"]
        : resume?.fullName ? ["Welcome back. Your resume is still here.", "/resume", "Continue my resume"] : null;
    if (next) {
        const box = $("#continue");
        box.append(el("div", {class: "bubble mentor"}, el("p", {}, next[0]), el("a", {class: "button", href: next[1]}, next[2])));
        box.hidden = false;
    }

    /* ---------- first program ---------- */

    const form = $("#tryForm");
    const out = $("#tryOut");
    form.addEventListener("submit", async event => {
        event.preventDefault();
        out.textContent = "Running";
        const result = await C2JRun.run("javascript", $("#tryCode").value, "", {javascript: form.dataset.js});
        out.textContent = result.output + result.error || "It ran, but printed nothing. Add a console.log line.";
    });
})();
