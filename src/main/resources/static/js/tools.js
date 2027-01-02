/* ATS check, letters, interview, LinkedIn and roadmap: a form, one request, one result. */
(() => {
    const {$, $$, el, list, post, postOnce, busy, copyButton, remember, store} = C2J;

    const form = $("[data-tool]");
    const result = $("#result");

    /** An editable text with a copy button, because people should adjust what the AI wrote. */
    function editable(title, text, rows = 12) {
        const id = "e" + Math.random().toString(36).slice(2);
        const area = el("textarea", {id, rows, value: text || ""});
        const count = el("span", {class: "help"});
        const measure = () => count.textContent = `${area.value.length} characters`;
        area.addEventListener("input", measure);
        measure();
        return el("div", {class: "copyable"}, el("h3", {}, el("label", {htmlFor: id}, title)), area, el("div", {class: "actions"}, copyButton(() => area.value), count));
    }

    const tools = {

        ats: {
            busy: "Comparing",
            send: f => postOnce("/api/ats/analyze", {resume: f.background.value, jobDescription: f.jobDescription.value}),
            show: r => {
                const words = (items, className) => el("ul", {class: `words ${className}`}, items.map(k => el("li", {}, k.term + (k.required ? "" : " (bonus)"))));
                const bar = el("i");
                bar.style.width = r.score + "%";
                return [
                    el("div", {class: "panel"},
                        el("div", {class: "score"}, el("strong", {}, String(r.score)), el("span", {}, "out of 100 for keyword match" + (r.jobTitle ? `, ${r.jobTitle}` : ""))),
                        el("div", {class: "meter", role: "img", "aria-label": `${r.score} out of 100`}, bar),
                        el("p", {class: "help"}, "An estimate. Each company sets up its own system, and people read your resume too."),
                        el("div", {class: "columns"},
                            el("div", {class: "stack"}, el("h3", {}, "Missing from your resume"),
                                r.missing.length ? [words(r.missing, "missing"), el("p", {class: "help"}, "Add one only if it's true for you.")] : el("p", {}, "Nothing. Every keyword is there.")),
                            el("div", {class: "stack"}, el("h3", {}, "Already there"),
                                r.matched.length ? words(r.matched, "") : el("p", {}, "No keywords matched yet.")))),
                    el("div", {class: "columns"},
                        el("div", {class: "stack"}, el("h2", {}, "What to change"), list(r.suggestions)),
                        el("div", {class: "stack"}, el("h2", {}, "Basics"),
                            el("ul", {class: "ticks"}, r.checks.map(c => el("li", {class: c.ok ? "" : "no"}, c.label, c.ok ? null : el("p", {class: "help"}, c.tip))))))
                ];
            }
        },

        letter: {
            busy: "Writing",
            send: f => post("/api/letter", {type: f.type.value, background: f.background.value, job: f.job.value, tone: f.tone.value}),
            show: r => [el("div", {class: "panel"},
                r.subject ? editable("Subject", r.subject, 1) : null,
                editable("Message", r.body, 14),
                r.beforeSending?.length ? el("div", {class: "asks"}, el("h3", {}, "Before you send it"), list(r.beforeSending)) : null)]
        },

        profile: {
            busy: "Writing",
            send: f => postOnce("/api/profile", {background: f.background.value, role: f.role.value, site: f.site.value}),
            show: r => [
                el("h2", {}, form.querySelector("[name=site]:checked + span").textContent),
                el("div", {class: "panel"}, (r.parts || []).map(part => editable(part.name, part.text, Math.min(12, Math.max(2, Math.ceil(part.text.length / 75)))))),
                r.tips?.length ? el("div", {class: "stack"}, el("h2", {}, "Improve your profile"), list(r.tips)) : null]
        },

        roadmap: {
            busy: "Planning",
            send: f => postOnce("/api/roadmap", {current: f.background.value, role: f.role.value, weeks: Number(f.weeks.value),
                hoursPerWeek: Number(f.hoursPerWeek.value), explainIn: f.explainIn.value}),
            show: r => [el("h2", {}, "Your plan"), el("div", {class: "panel"},
                el("p", {class: "text"}, r.summary),
                el("div", {class: "columns"},
                    el("div", {class: "stack"}, el("h3", {}, "Learn these"), el("ul", {class: "words missing"}, (r.gaps || []).map(g => el("li", {}, g)))),
                    el("div", {class: "stack"}, el("h3", {}, "You already have"), el("ul", {class: "words"}, (r.alreadyHave || []).map(g => el("li", {}, g))))),
                el("ol", {class: "weeks"}, (r.plan || []).map(w => el("li", {class: `week ${isDone(w.week) ? "done" : ""}`},
                    el("div", {class: "when"}, `Week ${w.week}`, doneBox(w.week)),
                    el("div", {class: "stack"}, el("h3", {}, w.focus), list(w.learn), el("p", {}, el("strong", {}, "Build: "), w.build))))),
                el("div", {}, copyButton(() => (r.plan || []).map(w => `Week ${w.week}: ${w.focus}\n${(w.learn || []).map(x => "- " + x).join("\n")}\nBuild: ${w.build}`).join("\n\n"), "Copy the plan")))]
        },

        interview: {
            busy: "Preparing questions",
            send: f => post("/api/interview/questions", {role: f.role.value, level: f.level.value, background: f.background.value}),
            show: r => {
                const role = form.role.value;
                return [el("ol", {class: "panel questions"}, (r.questions || []).map((q, i) => question(q, i, role)))];
            }
        }
    };

    function question(q, i, role) {
        const answer = el("textarea", {id: `answer-${i}`, rows: 5, maxLength: 6000});
        const error = el("p", {class: "error", role: "alert"});
        const feedback = el("div", {"aria-live": "polite"});
        const button = el("button", {class: "button", type: "button"}, "Check my answer");
        button.addEventListener("click", () => busy(button, "Listening", error, async () => {
            const r = await post("/api/interview/feedback", {role, question: q.question, answer: answer.value, explainIn: form.explainIn.value});
            feedback.replaceChildren(el("div", {class: `verdict stack ${r.rating >= 4 ? "good" : ""}`},
                el("h3", {}, `${r.rating} out of 5`),
                r.worked?.length ? list(r.worked, "ticks") : null,
                r.improve?.length ? [el("strong", {}, "Make it better"), list(r.improve)] : null,
                r.strongerAnswer ? el("details", {}, el("summary", {}, "See a stronger version of your answer"), el("p", {class: "text"}, r.strongerAnswer)) : null));
        }));
        return el("li", {class: "question stack"},
            el("h3", {}, `${i + 1}. ${q.question}`),
            el("details", {}, el("summary", {}, "Need help with this one?"),
                el("p", {}, el("strong", {}, "Why they ask: "), q.whyTheyAsk), el("p", {}, el("strong", {}, "How to answer: "), q.hint)),
            el("div", {class: "field"}, el("label", {htmlFor: `answer-${i}`}, "Your answer"), answer),
            el("div", {}, button), error, feedback);
    }

    /* Which weeks of the plan are finished. Kept with the plan in this browser. */
    const isDone = week => Boolean(store.get("plan")?.done?.[week]);
    function doneBox(week) {
        const box = el("input", {type: "checkbox", checked: isDone(week)});
        box.addEventListener("change", () => {
            const plan = store.get("plan");
            store.set("plan", {...plan, done: {...plan.done, [week]: box.checked}});
            box.closest(".week").classList.toggle("done", box.checked);
        });
        return el("label", {}, box, "Done");
    }

    const tool = tools[form.dataset.tool];
    remember(form, form.dataset.tool);

    form.addEventListener("submit", event => {
        event.preventDefault();
        busy($("[type=submit]", form), tool.busy, $(".error", form), async () => {
            const reply = await tool.send(form.elements);
            if (form.dataset.tool === "roadmap") store.set("plan", {reply, done: {}});
            result.replaceChildren(...tool.show(reply).filter(Boolean));
            result.scrollIntoView({block: "start"});
        });
    });

    /* Profile checklists: they follow the chosen site and remember the ticks. */
    const lists = $$("[data-site]");
    if (lists.length) {
        const ticks = store.get("profile-ticks") || {};
        lists.forEach(box => $$("input", box).forEach((tick, i) => {
            const key = box.dataset.site + i;
            tick.checked = Boolean(ticks[key]);
            tick.addEventListener("change", () => { ticks[key] = tick.checked; store.set("profile-ticks", ticks); });
        }));
        const follow = () => lists.forEach(box => box.hidden = box.dataset.site !== form.site.value);
        // On a page such as /profile/naukri the page decides, not the last visit.
        const page = /\/profile\/([\w-]+)$/.exec(location.pathname)?.[1];
        if (page) form.site.value = page;
        form.addEventListener("change", follow);
        follow();
    }

    // The last plan is still here on the next visit.
    const saved = form.dataset.tool === "roadmap" && store.get("plan")?.reply;
    if (saved) result.replaceChildren(...tool.show(saved).filter(Boolean));
})();
