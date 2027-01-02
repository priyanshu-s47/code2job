/* Runs code. JavaScript, Python and SQL stay in this browser. Other languages go to our server, which asks a free compiler. */
const C2JRun = (() => {

    const workers = {};
    const LIMIT = {javascript: 5000, python: 15000, sql: 5000};
    const MAX = 20000;

    function stop(language) {
        workers[language]?.worker.terminate();
        delete workers[language];
    }

    function inBrowser(language, file, code, input, onWait, watch) {
        return new Promise(resolve => {
            const old = workers[language];
            const current = workers[language] = old || {worker: new Worker(file), ready: language !== "python"};
            const decoder = new TextDecoder();
            let output = "", clock;
            const finish = result => {
                clearTimeout(clock);
                if (result.fresh || language === "javascript") stop(language);
                resolve({ok: result.ok, output: output.slice(0, MAX), error: result.error || "", tables: result.tables, steps: result.steps});
            };
            const start = () => clock = setTimeout(() => {
                stop(language);
                finish({ok: false, error: "Stopped, because it ran too long. Look for a loop that never ends."});
            }, LIMIT[language]);

            current.worker.onmessage = ({data}) => {
                if (data.ready) { current.ready = true; start(); }
                if (data.text) output += data.text;
                if (data.bytes) output += decoder.decode(data.bytes, {stream: true});
                if (output.length > MAX * 2) { stop(language); finish({ok: false, error: "Stopped, because it printed too much. Look for a loop that never ends."}); }
                if (data.done) finish(data);
            };
            current.worker.onerror = event => {
                event.preventDefault();
                finish({ok: false, fresh: true, error: event.message || "This could not be loaded. Check your internet and press Run again."});
            };
            if (current.ready) start();
            else onWait?.("Getting Python ready. This takes a moment the first time.");
            current.worker.postMessage({code, input, watch});
        });
    }

    /* The same program with the same input gives the same output. So nobody waits twice for it. */
    const seen = new Map();

    /** files maps a language to its worker file. Returns {ok, output, error, tables}. */
    async function run(language, code, input, files, onWait) {
        if (files[language]) return inBrowser(language, files[language], code, input, onWait);
        const key = JSON.stringify([language, code, input]);
        if (seen.has(key)) return seen.get(key);
        if (language === "go" || language === "rust") onWait?.("This language can take up to a minute on the free compiler.");
        else onWait?.("Sending it to the compiler. This takes a few seconds.");
        const result = await C2J.post("/api/run", {language, code, input});
        const answer = result.ask ? await askCompiler(result.ask, onWait) : result;
        seen.set(key, answer);
        return answer;
    }

    /** Runs Python and writes down every step: the line, the variables and what was printed so far. */
    const watch = (code, input, files, onWait) => inBrowser("python", files.python, code, input, onWait, true);

    /** Our server was over its limit, so this browser sends the program to the same free compiler itself. */
    async function askCompiler({url, body}, onWait) {
        const send = () => fetch(url, {method: "POST", headers: {"Content-Type": "application/json"}, body: JSON.stringify(body)}).catch(() => null);
        let reply = await send();
        // The free compiler takes only a few programs a minute from one person. Wait a little and ask again.
        for (const seconds of [8, 16, 30]) {
            if (reply?.ok || reply && reply.status < 429) break;
            onWait?.(`The free compiler is busy. We ask again in ${seconds} seconds.`);
            await new Promise(next => setTimeout(next, seconds * 1000));
            reply = await send();
        }
        if (!reply?.ok) {
            throw new Error("The free compiler is busy. Your code is safe here. Wait a minute and press Run again, or practise Python, JavaScript or SQL, which never wait.");
        }
        const data = await reply.json();
        const ok = data.status === "0" && !data.signal;
        const error = ((data.compiler_error || "") + (data.program_error || "")).trim();
        return {
            ok,
            output: (data.program_output || "").slice(0, MAX),
            error: error || (ok ? "" : "Your program was stopped. It ran too long or used too much memory. Look for a loop that never ends.")
        };
    }

    return {run, watch};
})();
