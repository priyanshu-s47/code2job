/* The list of job applications. It lives in this browser only. */
(() => {
    const {$, el, t, store, copyButton} = C2J;
    const form = $("#tracker");
    const box = $("#jobs");
    const STATES = ["Applied", "Interview", "Offer", "No", "I stopped"];
    let jobs = store.get("jobs") || [];

    const today = () => { const now = new Date(); return new Date(now - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10); };
    const daysSince = date => Math.round((Date.parse(today()) - Date.parse(date)) / 86400000);
    const due = job => job.state === "Applied" && !job.reminded && daysSince(job.date) >= 7;
    const save = () => { store.set("jobs", jobs); draw(); };

    form.date.value = today();
    form.addEventListener("submit", event => {
        event.preventDefault();
        const job = Object.fromEntries([...new FormData(form)].map(([key, value]) => [key, value.trim()]));
        const error = $(".error", form);
        error.textContent = !job.company || !job.role ? "Write the company and the job." : !job.date ? "Choose the day you applied." : job.link && !/^https?:\/\//i.test(job.link) ? "The link should start with https://" : "";
        if (error.textContent) return;
        jobs.unshift({...job, id: Date.now(), state: "Applied"});
        form.reset();
        form.date.value = today();
        save();
        form.company.focus();
    });

    const message = job => `Hi,\n\nI applied for the ${job.role} role at ${job.company} on ${job.date} and I am still very interested. Is there any news, or anything you need from me?\n\nThank you`;

    function row(job) {
        const state = el("select", {"aria-label": "What happened"}, STATES.map(name => el("option", {value: name, selected: name === job.state}, name)));
        state.addEventListener("change", () => { job.state = state.value; save(); });
        return el("li", {class: due(job) ? "due" : ""},
            el("div", {translate: "no"}, el("h3", {}, job.link ? el("a", {href: job.link, target: "_blank", rel: "noopener noreferrer"}, job.company) : job.company), el("p", {}, job.role), job.note ? el("p", {class: "help"}, job.note) : null),
            el("p", {}, daysSince(job.date) < 1 ? "Applied today" : `Applied ${daysSince(job.date)} days ago`),
            state,
            el("button", {class: "link", type: "button", onclick: () => { if (confirm(t("Remove this job from your list?"))) { jobs = jobs.filter(j => j !== job); save(); } }}, "Remove"),
            due(job) ? el("div", {class: "bubble mentor actions"}, el("span", {}, "A week has passed. Send a short reminder."), copyButton(() => message(job), "Copy a message"),
                el("button", {class: "link", type: "button", onclick: () => { job.reminded = true; save(); }}, "Done, I wrote to them")) : null);
    }

    function download() {
        // A cell that starts with = + - or @ would run as a formula in Excel, so it gets a quote in front.
        const cell = value => `"${String(value || "").replace(/^([=+\-@\t])/, "'$1").replaceAll('"', '""')}"`;
        const lines = [["Company", "Job", "Applied on", "Status", "Link", "Note"], ...jobs.map(j => [j.company, j.role, j.date, j.state, j.link, j.note])];
        const file = new Blob(["\ufeff" + lines.map(line => line.map(cell).join(",")).join("\r\n")], {type: "text/csv;charset=utf-8"});
        const save = el("a", {href: URL.createObjectURL(file), download: "my-applications.csv"});
        save.click();
        setTimeout(() => URL.revokeObjectURL(save.href), 1000);
    }

    function draw() {
        if (!jobs.length) {
            box.replaceChildren(el("p", {class: "bubble mentor"}, "Your list is empty. Add the last job you applied to, even if it was weeks ago."));
            return;
        }
        const count = name => jobs.filter(j => j.state === name).length;
        const waiting = jobs.filter(due).length;
        box.replaceChildren(
            el("div", {class: "jobs-head"}, el("h2", {}, `${jobs.length} applications`),
                el("p", {}, `${count("Interview")} interviews, ${count("Offer")} offers`, waiting ? el("strong", {}, ` Write to ${waiting} today.`) : ""),
                el("button", {class: "button quiet small", type: "button", onclick: download}, "Download as Excel file")),
            el("ul", {class: "jobs-list"}, [...jobs].sort((a, b) => due(b) - due(a) || b.date.localeCompare(a.date)).map(row)));
    }
    draw();
})();
