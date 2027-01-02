// node src/test/course/check.js [topic ...]
// Runs the answer of every course problem in every language against its tests.
// C and C++ need gcc. Without it they are skipped, and the last line says so.
const fs = require("fs"), os = require("os"), path = require("path"), {spawnSync, spawn} = require("child_process");
const {Worker, isMainThread, parentPort, workerData} = require("worker_threads");
const root = path.join(__dirname, "../../..");

/* A worker runs one JavaScript program with the same file the site uses. */
if (!isMainThread) {
    globalThis.self = globalThis;
    globalThis.postMessage = message => parentPort.postMessage(message);
    (0, eval)(fs.readFileSync(path.join(root, "src/main/resources/static/runner/javascript.js"), "utf8") + ";globalThis.start = onmessage");
    globalThis.start({data: workerData});
} else main();

async function main() {
    const C2JCourse = require(path.join(root, "src/main/resources/static/js/course-code.js"));
    const content = path.join(root, "src/main/resources/content/course");
    const load = name => JSON.parse(fs.readFileSync(path.join(content, name + ".json"), "utf8"));
    const wanted = process.argv.slice(2), shops = load("shops");
    const jobs = {python: [], javascript: [], java: [], c: [], cpp: [], sql: []};
    for (const name of wanted.length ? wanted : load("order")) {
        const topic = load(name);
        for (const language of topic.langs) {
            if (language !== "sql") jobs[language].push({id: name + " example", code: topic.code[language], tests: [["", topic.prints]]});
            for (const p of topic.problems) {
                if (language !== "sql") jobs[language].push({id: `${name}/${p.slug}`, code: p.answer[language], tests: p.tests});
                else shops.setup.forEach((setup, i) => jobs.sql.push({id: `${name}/${p.slug} shop ${i + 1}`, setup, code: p.answer.sql, after: p.after, want: p.tests[i], ordered: p.ordered}));
            }
        }
    }

    const dir = fs.mkdtempSync(path.join(os.tmpdir(), "c2j-course-"));
    let wrong = 0;
    const say = (job, language, text) => { wrong++; console.log(`${job.id} ${language}: ${text}`); };
    const judge = (job, language, results) => job.tests.forEach(([, want], i) => {
        const [got, error] = results?.[i] || ["", "did not run"];
        if (error || C2JCourse.clean(got) !== C2JCourse.clean(want)) say(job, language, `test ${i + 1} expected ${JSON.stringify(want)}, got ${JSON.stringify(got)} ${error}`);
    });
    const start = (command, args, input = "") => new Promise(done => {
        const program = spawn(command, args, {cwd: dir}), out = [], err = [];
        program.stdout.on("data", d => out.push(d)); program.stderr.on("data", d => err.push(d));
        program.on("error", e => done({out: "", err: e.message, code: 1}));
        program.on("close", code => done({out: Buffer.concat(out).toString(), err: Buffer.concat(err).toString(), code}));
        program.stdin.on("error", () => { }); program.stdin.end(input);
    });
    const inParts = async (list, hands, each) => { let next = 0; await Promise.all(Array.from({length: hands}, async () => { while (next < list.length) await each(list[next++]); })); };

    async function pythonAndSql() {
        const r = await start(process.platform === "win32" ? "python" : "python3", ["-X", "utf8", path.join(__dirname, "check.py")], JSON.stringify(jobs));
        if (r.code) { wrong++; return console.log("python stopped: " + r.err); }
        const out = JSON.parse(r.out);
        jobs.python.forEach((job, i) => judge(job, "python", out.python[i]));
        const rows = (job, list) => JSON.stringify(job.ordered ? list : list.map(r => JSON.stringify(r)).sort());
        jobs.sql.forEach((job, i) => { if (rows(job, out.sql[i]) !== rows(job, job.want)) say(job, "sql", "the rows are different: " + JSON.stringify(out.sql[i])); });
    }

    const javascript = (code, input) => new Promise(done => {
        let got = "";
        const worker = new Worker(__filename, {workerData: {code, input}});
        const end = error => { clearTimeout(timer); worker.terminate(); done([got, error]); };
        const timer = setTimeout(() => end("too long"), 10000);
        worker.on("message", m => { got += m.text ?? ""; if (m.done) end(m.error || ""); });
        worker.on("error", e => end(String(e)));
    });

    async function java() {
        if (!jobs.java.length) return;
        jobs.java.forEach((job, i) => {
            fs.mkdirSync(path.join(dir, "java", String(i)), {recursive: true});
            fs.writeFileSync(path.join(dir, "java", String(i), "Main.java"), job.code);
            job.tests.forEach(([input], k) => fs.writeFileSync(path.join(dir, "java", String(i), k + ".in"), input + "\n"));
        });
        const r = await start("java", ["-Xmx400m", path.join(__dirname, "CheckJava.java"), "java"]);
        jobs.java.forEach((job, i) => {
            const at = name => path.join(dir, "java", String(i), name);
            if (fs.existsSync(at("error.txt"))) return say(job, "java", fs.readFileSync(at("error.txt"), "utf8"));
            judge(job, "java", job.tests.map((_, k) => fs.existsSync(at(k + ".out")) ? fs.readFileSync(at(k + ".out"), "utf8").split("\u0001") : ["", "did not run " + r.err]));
        });
    }

    /* The same wrapped program that the site sends to the free compiler. */
    const native = language => inParts(jobs[language].map((job, i) => ({job, i})), os.cpus().length, async ({job, i}) => {
        const file = `${language}${i}`;
        fs.writeFileSync(path.join(dir, `${file}.${language}`), C2JCourse.wrap(language, job.code, job.tests));
        const made = await start(language === "c" ? "gcc" : "g++", [language === "c" ? "-std=gnu17" : "-std=gnu++20", "-o", file, `${file}.${language}`, "-lm"]);
        if (made.code) return say(job, language, made.err);
        const r = await start(path.join(dir, file), []);
        C2JCourse.read(r.out, job.tests).forEach((t, k) => { if (!t.ok) say(job, language, `test ${k + 1} expected ${JSON.stringify(t.want)}, got ${JSON.stringify(t.got)} ${t.error || r.err}`); });
    });

    const gcc = process.platform !== "win32" && !spawnSync("g++", ["--version"]).error;
    try {
        await Promise.all([pythonAndSql(), java(), inParts(jobs.javascript, 2, async job => {
            const results = [];
            for (const [input] of job.tests) results.push(await javascript(job.code, input));
            judge(job, "javascript", results);
        })]);
        if (gcc) { await native("c"); await native("cpp"); }
    } finally {
        fs.rmSync(dir, {recursive: true, force: true});
    }
    const counts = Object.entries(jobs).filter(([l]) => gcc || l !== "c" && l !== "cpp").map(([l, list]) => `${l} ${list.length}`).join(", ");
    console.log(wrong ? `${wrong} wrong results` : `Every answer is right: ${counts}` + (gcc ? "" : ". C and C++ were skipped, there is no gcc here"));
    process.exit(wrong ? 1 : 0);
}
