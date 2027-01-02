/* Real Python, compiled for the browser (Pyodide). It is downloaded once, from a public CDN. */
const HOME = "https://cdn.jsdelivr.net/pyodide/v314.0.8/full/";
importScripts(HOME + "pyodide.js");
const ready = loadPyodide({indexURL: HOME}).then(python => { postMessage({ready: true}); return python; },
    () => postMessage({done: true, ok: false, fresh: true, error: "Python could not be downloaded. Check your internet and press Run again."}));

/* Python tells us before each line. We keep the first 300 steps, so a loop that never ends stops here too. */
const WATCH = `
import sys, io, json, types

class _Enough(BaseException):
    pass

_steps, _out = [], io.StringIO()

def _short(value):
    try:
        text = repr(value)
    except Exception:
        text = "?"
    return text if len(text) < 90 else text[:87] + "..."

def _trace(frame, event, arg):
    if frame.f_code.co_filename != "your_code.py":
        return None
    if event in ("line", "return"):
        if len(_steps) >= 300:
            raise _Enough()
        names = {k: _short(v) for k, v in frame.f_locals.items()
                 if not k.startswith("__") and not isinstance(v, (types.ModuleType, types.FunctionType, type))}
        _steps.append([frame.f_lineno, event, "" if frame.f_code.co_name == "<module>" else frame.f_code.co_name, names, len(_out.getvalue())])
    return _trace

_error, _real = "", sys.stdout
sys.stdout = _out
try:
    _code = compile(code, "your_code.py", "exec")
    sys.settrace(_trace)
    exec(_code, {"__name__": "__main__"})
except _Enough:
    _error = "Showing the first 300 steps."
except BaseException as problem:
    sys.settrace(None)
    _error = type(problem).__name__ + ": " + str(problem)
finally:
    sys.settrace(None)
    sys.stdout = _real
result = json.dumps({"steps": _steps, "error": _error, "printed": _out.getvalue()})
`;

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
        if (data.watch) {
            const seen = python.toPy({code: data.code});
            python.runPython(WATCH, {globals: seen});
            const {steps, error, printed} = JSON.parse(seen.get("result"));
            postMessage({text: printed});
            postMessage({done: true, ok: !error, error, steps});
            return;
        }
        await python.runPythonAsync(data.code, {globals: fresh, filename: "your_code.py"});
        python.runPython("import sys; sys.stdout.flush()");
        postMessage({done: true, ok: true});
    } catch (error) {
        const text = String(error.message);
        const from = text.indexOf('  File "your_code.py"');
        postMessage({done: true, ok: false, error: (from < 0 ? text : text.slice(from)).trim()});
    }
};
