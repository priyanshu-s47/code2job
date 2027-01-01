/* Real Python, compiled for the browser (Pyodide). It is downloaded once, from a public CDN. */
const HOME = "https://cdn.jsdelivr.net/pyodide/v314.0.8/full/";
importScripts(HOME + "pyodide.js");
const ready = loadPyodide({indexURL: HOME}).then(python => { postMessage({ready: true}); return python; },
    () => postMessage({done: true, ok: false, fresh: true, error: "Python could not be downloaded. Check your internet and press Run again."}));

onmessage = async ({data}) => {
    const python = await ready;
    if (!python) return;
    const write = {write: bytes => { postMessage({bytes: bytes.slice()}); return bytes.length; }};
    python.setStdout(write);
    python.setStderr(write);
    const names = python.toPy({typed: data.input});
    try {
        // input() reads from the Input box. Its question is not printed, so the output stays comparable.
        python.runPython(`
import builtins
_lines = iter(typed.split("\\n"))
def _input(question=""):
    try:
        return next(_lines)
    except StopIteration:
        raise EOFError("The program asked for more input than you gave") from None
builtins.input = _input
`, {globals: names});
        const fresh = python.toPy({__name__: "__main__"});
        await python.loadPackagesFromImports(data.code).catch(() => {});
        await python.runPythonAsync(data.code, {globals: fresh, filename: "your_code.py"});
        python.runPython("import sys; sys.stdout.flush()");
        postMessage({done: true, ok: true});
    } catch (error) {
        const text = String(error.message);
        const from = text.indexOf('  File "your_code.py"');
        postMessage({done: true, ok: false, error: (from < 0 ? text : text.slice(from)).trim()});
    }
};
