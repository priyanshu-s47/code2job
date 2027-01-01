/* Runs a visitor's JavaScript in a worker: no page, no cookies, no saved drafts, no network.
   RequestLimitFilter sends this file with its own strict rules. */
const AsyncFunction = (async () => {}).constructor;
const say = text => postMessage({text: text + "\n"});
const show = value => {
    if (typeof value === "string") return value;
    if (value instanceof Error) return String(value);
    if (value instanceof Map) return `Map(${value.size}) ` + show(Object.fromEntries(value));
    if (value instanceof Set) return `Set(${value.size}) ` + show([...value]);
    if (typeof value === "object" && value) { try { return JSON.stringify(value); } catch { return String(value); } }
    return String(value);
};

onmessage = async ({data}) => {
    const lines = data.input.split("\n");
    for (const name of ["log", "info", "warn", "error", "debug"]) console[name] = (...values) => say(values.map(show).join(" "));
    console.table = value => say(show(value));
    self.prompt = () => lines.length ? lines.shift() : null;
    self.alert = value => say(show(value));

    // Wait for timers the program started, then report that it has finished.
    let waiting = 1;
    const finish = () => { if (--waiting === 0) postMessage({done: true, ok: true}); };
    const later = self.setTimeout.bind(self);
    self.setTimeout = (task, ms, ...rest) => { waiting++; return later(() => { try { task(...rest); } catch (e) { fail(e); } finish(); }, ms); };
    const fail = error => postMessage({done: true, ok: false, error: `${error?.name || "Error"}: ${error?.message || error}` + lineOf(error)});
    const lineOf = error => {
        const at = /your-code\.js:(\d+)/.exec(error?.stack || "");
        return at && at[1] > 2 ? ` (line ${at[1] - 2})` : "";
    };
    try {
        await new AsyncFunction(data.code + "\n//# sourceURL=your-code.js")();
        finish();
    } catch (error) {
        fail(error);
    }
};
