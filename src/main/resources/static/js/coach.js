/* "How should I study this?": a timetable and study habits. All of it is worked out here, without AI. */
(() => {
    const {$, $$, el, store} = C2J;
    const DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
    const FULL = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"];
    const button = $("#openCoach");
    const coach = $("#coach");
    const form = $("[data-tool=roadmap]");

    const TIPS = [
        ["Remember before you read", "Start by writing down what you know from last time. Five minutes of this beats twenty minutes of reading again."],
        ["Type, don't watch", "For every minute of video, spend two minutes writing code. Watching feels like learning. Typing is learning."],
        ["Get stuck the right way", "Try for 20 minutes. Then write down what you tried and ask for a hint, not the answer."],
        ["Come back to old things", "Look at a topic again after a day, a week and a month. Each time takes less, and it stays longer."],
        ["Keep the phone away", "Another room is best. 25 minutes with full attention, then a 5-minute break."],
        ["Miss a day, not two", "On a bad day do ten minutes. That keeps the habit alive."]
    ];

    const settings = {days: [0, 1, 3, 5], time: "19:00", ...store.get("study")};

    function minutesPerDay() {
        const hours = Number(form.hoursPerWeek.value) || 6;
        return Math.max(20, Math.round(hours * 60 / Math.max(settings.days.length, 1) / 5) * 5);
    }

    const clock = (time, add) => {
        const [h, m] = time.split(":").map(Number);
        const total = (h * 60 + m + add) % 1440;
        return `${String(Math.floor(total / 60)).padStart(2, "0")}:${String(total % 60).padStart(2, "0")}`;
    };

    /** The last study day is for building and reviewing, one day in three for practice, the others for new topics. */
    function dayPlan(index, count, minutes) {
        const recall = Math.min(10, Math.round(minutes * 0.15 / 5) * 5 || 5);
        const main = minutes - recall;
        const part = share => Math.round(main * share / 5) * 5;
        if (index === count - 1) return [[recall, "Write down what you learned this week"], [part(0.75), "Build this week's small project"], [main - part(0.75), "Review an older topic"]];
        if (index % 3 === 2) return [[recall, "Recall the last two sessions"], [main, "Practise only: solve tasks without looking"]];
        return [[recall, "Recall the last session from memory"], [part(0.4), "Learn one new topic"], [main - part(0.4), "Use it in code right away"]];
    }

    function timetable() {
        const minutes = minutesPerDay();
        const days = [...settings.days].sort((a, b) => a - b);
        if (!days.length) return el("p", {}, "Choose at least one day.");
        const long = minutes > 180 ? el("p", {class: "help"}, "More than three hours in one day is hard to keep up. Add another day if you can.") : null;
        return el("div", {class: "stack"}, el("table", {class: "timetable"}, el("tbody", {}, days.map((day, i) => {
            let passed = 0;
            return el("tr", {}, el("th", {scope: "row"}, FULL[day]), el("td", {}, el("ul", {}, dayPlan(i, days.length, minutes).filter(([m]) => m > 0).map(([m, what]) => {
                const row = el("li", {}, el("span", {}, clock(settings.time, passed)), `${what} (${m} min)`);
                passed += m;
                return row;
            }))));
        }))), long);
    }

    /** A calendar file that phones and Google Calendar can open. */
    function calendar() {
        const plan = store.get("plan")?.reply?.plan || [];
        const weeks = plan.length || Number(form.weeks.value) || 8;
        const minutes = minutesPerDay();
        const clean = text => text.replace(/[\\;,]/g, "\\$&").replace(/\n/g, "\\n");
        const stamp = date => `${date.getFullYear()}${String(date.getMonth() + 1).padStart(2, "0")}${String(date.getDate()).padStart(2, "0")}T${String(date.getHours()).padStart(2, "0")}${String(date.getMinutes()).padStart(2, "0")}00`;
        const monday = new Date();
        monday.setDate(monday.getDate() + (8 - (monday.getDay() || 7)));
        const [h, m] = settings.time.split(":").map(Number);
        const days = [...settings.days].sort((a, b) => a - b);
        const events = [];
        for (let week = 0; week < weeks; week++) days.forEach((day, i) => {
            const start = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + week * 7 + day, h, m);
            const focus = plan[week]?.focus || "Learn to code";
            events.push("BEGIN:VEVENT", `UID:c2j-${stamp(start)}@code2job`, `DTSTAMP:${stamp(new Date())}`, `DTSTART:${stamp(start)}`, `DTEND:${stamp(new Date(start.getTime() + minutes * 60000))}`,
                `SUMMARY:${clean(`Week ${week + 1}: ${focus}`)}`, `DESCRIPTION:${clean(dayPlan(i, days.length, minutes).map(([n, what]) => `${n} min: ${what}`).join("\n"))}`, "END:VEVENT");
        });
        const fold = line => line.replace(/.{70}(?=.)/gu, "$&\r\n ");
        const file = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Code2Job//Study plan//EN", ...events, "END:VCALENDAR"].map(fold).join("\r\n") + "\r\n";
        const url = URL.createObjectURL(new Blob([file], {type: "text/calendar"}));
        el("a", {href: url, download: "study-plan.ics"}).click();
        setTimeout(() => URL.revokeObjectURL(url), 10000);
    }

    function draw() {
        const table = el("div", {"aria-live": "polite"}, timetable());
        const update = () => { store.set("study", settings); table.replaceChildren(timetable()); };
        const time = el("input", {type: "time", id: "studyTime", value: settings.time});
        time.addEventListener("input", () => { if (time.value) { settings.time = time.value; update(); } });
        form.hoursPerWeek.addEventListener("input", update);
        coach.replaceChildren(
            el("h2", {}, "Your week"),
            el("div", {class: "panel"},
                el("div", {class: "row"},
                    el("fieldset", {}, el("legend", {}, "Which days are free?"), el("div", {class: "choices"}, DAYS.map((name, i) => {
                        const toggle = el("button", {type: "button", "aria-pressed": String(settings.days.includes(i)), "aria-label": FULL[i]}, name);
                        toggle.addEventListener("click", () => {
                            settings.days = settings.days.includes(i) ? settings.days.filter(d => d !== i) : [...settings.days, i];
                            toggle.setAttribute("aria-pressed", settings.days.includes(i));
                            update();
                        });
                        return toggle;
                    }))),
                    el("div", {class: "field"}, el("label", {htmlFor: "studyTime"}, "Start at"), time)),
                table,
                el("div", {class: "actions"}, el("button", {class: "button", type: "button", onclick: calendar}, "Add to my calendar"),
                    el("span", {class: "help"}, "Downloads a file. Open it on your phone or import it into Google Calendar. It starts next Monday."))),
            el("h2", {}, "How to make it stick"),
            el("div", {class: "tips"}, TIPS.map(([title, text]) => el("div", {}, el("h3", {}, title), el("p", {}, text)))));
    }

    button.addEventListener("click", () => {
        if (!coach.children.length) draw();
        button.setAttribute("aria-expanded", "true");
        coach.scrollIntoView({block: "start"});
    });
})();
