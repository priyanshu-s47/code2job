/* Small calculators. Everything happens in this browser. */
(() => {
    const {$, el, store, t} = C2J;
    const form = $("#calc");
    const answer = $("#answer");
    const number = name => Math.max(0, Number(form.elements[name].value) || 0);
    const rupees = value => "₹" + Math.round(value).toLocaleString("en-IN");
    const day = date => date.toLocaleDateString(document.documentElement.lang === "hi-Latn" ? "en-IN" : document.documentElement.lang, {weekday: "long", day: "numeric", month: "long", year: "numeric", timeZone: "UTC"});
    const local = () => { const now = new Date(); return new Date(now - now.getTimezoneOffset() * 60000).toISOString().slice(0, 10); };

    /** "1 years" is wrong in English and Spanish. The other languages use the same word for one and many. */
    const one = text => text.replace(/\b1 (year|month|day|año|día)s\b/g, "1 $1").replace(/\b1 meses\b/, "1 mes");
    const big = (value, text) => [el("p", {class: "calc-big"}, el("strong", {translate: "no"}, value), el("span", {}, text))];
    const rows = items => el("table", {class: "calc-rows"}, items.map(([name, value, strong]) => el("tr", {class: strong ? "sum" : ""}, el("th", {}, name), el("td", {translate: "no"}, value))));
    const note = text => el("p", {class: "help"}, text);

    /** Income tax for a salaried person in the new regime, April 2026 to March 2027. New rules: also change the table in content/calculators.json. */
    function incomeTax(salary) {
        const taxable = Math.max(0, salary - 75000);
        if (taxable <= 1200000) return 0;
        const slabs = [[400000, 0], [800000, .05], [1200000, .1], [1600000, .15], [2000000, .2], [2400000, .25], [Infinity, .3]];
        let tax = 0, from = 0;
        for (const [to, rate] of slabs) { tax += Math.max(0, Math.min(taxable, to) - from) * rate; from = to; }
        tax = Math.min(tax, taxable - 1200000); // just above the free limit you never pay more than you earned above it
        const surcharge = taxable > 20000000 ? .25 : taxable > 10000000 ? .15 : taxable > 5000000 ? .1 : 0;
        return tax * (1 + surcharge) * 1.04;
    }

    const calculators = {

        "in-hand-salary"() {
            const ctc = number("ctc"), bonus = Math.min(number("bonus"), ctc);
            const basic = ctc * number("basic") / 100 / 12;
            const pf = {limit: Math.min(basic * .12, 3000), full: basic * .12, none: 0}[form.pf.value];
            const gratuity = form.gratuity.value === "yes" ? basic * 15 / 26 : 0;
            const gross = Math.max(0, ctc - pf * 12 - gratuity);
            const tax = incomeTax(gross) / 12;
            const monthly = (gross - bonus) / 12;
            const hand = monthly - pf - number("pt") - tax;
            return [big(rupees(Math.max(0, hand)), "reaches your bank each month"),
                rows([["Yearly CTC", rupees(ctc)], ["Company's PF share, a year", "− " + rupees(pf * 12)], ["Gratuity, a year", "− " + rupees(gratuity)], ["Yearly bonus, paid separately", "− " + rupees(bonus)],
                    ["Monthly salary before deductions", rupees(monthly), true], ["Your PF", "− " + rupees(pf)], ["Professional tax", "− " + rupees(number("pt"))], ["Income tax (new regime)", "− " + rupees(tax)], ["In your hand", rupees(Math.max(0, hand)), true]]),
                note("A close estimate with the tax rules for April 2026 to March 2027. Insurance, ESI, food cards and loans are not included. Above ₹50 lakh the surcharge can differ a little. Ask HR for the salary breakup.")];
        },

        "cgpa-to-percentage"() {
            const rule = form.rule.value, cgpa = Math.min(10, number("cgpa"));
            const percent = rule === "minus" ? Math.max(0, (cgpa - .75) * 10) : cgpa * Number(rule);
            const other = form.percent.value && Math.min(100, number("percent"));
            const back = rule === "minus" ? other / 10 + .75 : other / Number(rule);
            const clean = value => String(Math.round(value * 100) / 100);
            return [big(clean(percent) + "%", "is your percentage"), other ? rows([[`${other}% is this CGPA`, clean(Math.min(10, back)), true]]) : "",
                note("Look at the back of your mark sheet or your university's website for the right rule. Use that one in forms.")];
        },

        "salary-hike"() {
            const old = number("old"), hike = form.hike.value === "" ? null : Number(form.hike.value);
            if (!old) return [note("Enter your present salary.")];
            const now = hike === null ? number("new") : old * (1 + hike / 100);
            const percent = Math.round((now - old) / old * 1000) / 10;
            return [hike === null ? big(percent + "%", percent < 0 ? "less than now" : "is your hike") : big(rupees(now), "is your new yearly salary"),
                rows([["Before, each month", rupees(old / 12)], ["After, each month", rupees(now / 12)], ["Difference each month", rupees((now - old) / 12), true]]),
                note("Before tax and PF. Use the in-hand calculator for both salaries to see what you really get.")];
        },

        "notice-period"() {
            if (!form.start.value) form.start.value = local();
            const last = new Date(form.start.value + "T00:00:00Z");
            const days = Math.max(1, number("days") - number("less"));
            last.setUTCDate(last.getUTCDate() + days - 1);
            return [big(day(last), "is your last working day"),
                note("The day you resign counts as day one. Some companies start to count on the next day, and then it is one day later. Ask HR to confirm the date in writing."),
                el("a", {class: "button", href: "/letters/resignation-letter"}, "Write my resignation")];
        },

        experience() {
            const today = local();
            const jobs = [...form.querySelectorAll(".job")].map(row => { const [from, to] = row.querySelectorAll("input"); return [from.value, to.value || today]; }).filter(([from, to]) => from && from <= to).sort();
            store.set("experience", [...form.querySelectorAll(".job")].map(row => [...row.querySelectorAll("input")].map(i => i.value)));
            if (!jobs.length) return [note("Enter the first day of a job. Leave the last day empty if you still work there.")];
            // Jobs at the same time count once.
            const spans = [];
            for (const [from, to] of jobs) { const last = spans.at(-1); if (last && from <= last[1]) { if (to > last[1]) last[1] = to; } else spans.push([from, to]); }
            let months = 0, days = 0;
            for (const [from, to] of spans) {
                const a = new Date(from + "T00:00:00Z"), b = new Date(to + "T00:00:00Z");
                b.setUTCDate(b.getUTCDate() + 1); // the last day is a working day too
                let m = (b.getUTCFullYear() - a.getUTCFullYear()) * 12 + b.getUTCMonth() - a.getUTCMonth();
                let d = b.getUTCDate() - a.getUTCDate();
                if (d < 0) { m--; d += new Date(Date.UTC(b.getUTCFullYear(), b.getUTCMonth(), 0)).getUTCDate(); }
                months += m; days += d;
            }
            months += Math.floor(days / 30); days %= 30;
            return [big(one(t(`${Math.floor(months / 12)} years ${months % 12} months`)), "of work experience"), rows([["As a number for forms", (Math.round(months / 12 * 10) / 10).toFixed(1), true]]),
                note("Months in which you had two jobs are counted once.")];
        },

        attendance() {
            const held = number("held"), went = Math.min(number("went"), held), need = Math.min(99, Math.max(1, number("need"))) / 100;
            if (!held) return [note("Enter how many classes were held.")];
            const now = went / held;
            const canMiss = Math.floor(went / need - held + 1e-9), mustAttend = Math.ceil((need * held - went) / (1 - need) - 1e-9);
            return [big((Math.round(now * 1000) / 10) + "%", "is your attendance now"),
                el("p", {class: "bubble mentor"}, now >= need - 1e-9
                    ? (canMiss > 0 ? `You can miss the next ${canMiss} classes and still be safe.` : "You are exactly on the line. Don't miss the next class.")
                    : `Attend the next ${mustAttend} classes without a break to reach your goal.`)];
        },

        percentage() {
            const total = number("total");
            if (!total) return [note("Enter the total marks.")];
            return [big(Math.round(number("got") / total * 10000) / 100 + "%", "is your percentage"),
                rows([60, 75, 90].map(goal => [`Marks for ${goal}%`, String(Math.ceil(total * goal / 100 - 1e-9))]))];
        },

        "sgpa-to-cgpa"() {
            const list = name => (form.elements[name].value.match(/\d+([.]\d+)?/g) || []).map(Number);
            const marks = list("sgpa"), credits = list("credits");
            if (!marks.length) return [note("Enter the SGPA of each semester, such as 7.8 8.1 8.4.")];
            if (credits.length && credits.length !== marks.length) return [note("Enter one credit number for each semester.")];
            const weight = i => credits.length ? credits[i] : 1;
            const all = marks.reduce((sum, _, i) => sum + weight(i), 0);
            if (!all) return [note("Enter one credit number for each semester.")];
            return [big(String(Math.round(marks.reduce((sum, mark, i) => sum + mark * weight(i), 0) / all * 100) / 100), "is your CGPA"),
                el("a", {class: "button quiet", href: "/calculators/cgpa-to-percentage"}, "CGPA to percentage")];
        },

        age() {
            if (!form.on.value) form.on.value = local();
            const born = form.born.value, on = form.on.value;
            if (!born || born > on) return [note("Enter your date of birth.")];
            const [y, m, d] = born.split("-").map(Number), [Y, M, D] = on.split("-").map(Number);
            let months = (Y - y) * 12 + M - m, days = D - d;
            // The days of the month before are borrowed, as on paper. Born on the 31st, a short month ends on its last day.
            if (days < 0) { months--; const length = new Date(Date.UTC(Y, M - 1, 0)).getUTCDate(); days = D + Math.max(0, length - d); }
            return [big(one(t(`${Math.floor(months / 12)} years ${months % 12} months ${days} days`)), "is your age on that day"),
                rows([["Days since your birth", Math.round((Date.parse(on) - Date.parse(born)) / 86400000).toLocaleString("en-IN")]])];
        },

        gratuity() {
            const each = number("last") * 15 / 26, years = Math.floor(number("years")) + (number("months") > 6 ? 1 : 0);
            return [big(rupees(each * years), "is your gratuity"),
                rows([["Years that count", String(years)], ["For each year", rupees(each)]]),
                number("years") < 5 && note("Before five years only fixed-term employees usually get gratuity. Ask HR which rule is yours.")];
        }
    };

    const name = form.dataset.calc;
    const draw = () => answer.replaceChildren(...calculators[name]().flat().filter(Boolean));

    if (name === "experience") {
        const add = (from = "", to = "") => {
            const id = "job" + form.querySelectorAll(".job").length;
            $("#jobs").append(el("div", {class: "job row"},
                el("div", {class: "field"}, el("label", {htmlFor: id + "a"}, "First day"), el("input", {id: id + "a", type: "date", value: from})),
                el("div", {class: "field"}, el("label", {htmlFor: id + "b"}, "Last day (empty if you still work there)"), el("input", {id: id + "b", type: "date", value: to}))));
        };
        (store.get("experience")?.length ? store.get("experience") : [["", ""]]).forEach(job => add(...job));
        $("#addJob").addEventListener("click", () => add());
    }
    // Two ways to use one calculator: what you typed last counts.
    form.addEventListener("input", event => {
        if (event.target.name === "new") form.hike.value = "";
        draw();
    });
    form.addEventListener("submit", event => event.preventDefault());
    draw();
})();
