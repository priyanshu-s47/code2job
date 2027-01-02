/* The code editor and plain words for common errors. Used by the tutor and by DSA practice. */
const C2JCoder = (() => {

    /* Most visitors never need the AI for these. */
    const ERRORS = [
        [/NameError: name '(\w+)'/, m => `Python doesn't know the name ${m[1]}. Check the spelling, or give it a value before you use it.`],
        [/IndentationError|TabError/, () => "The spaces at the start of a line are off. Lines that belong together need the same number of spaces."],
        [/EOFError|NoSuchElementException/, () => "The program asked for input, but there was none left. Open \"Input for the program\" and add one value per line."],
        [/invalid literal for int\(\)|NumberFormatException|InputMismatchException/, () => "The program tried to turn text into a number, but the text is not a whole number."],
        [/TypeError: can only concatenate str|unsupported operand type/, () => "You mixed text and a number. Turn one of them into the other type first, for example with int() or str()."],
        [/IndexError|ArrayIndexOutOfBounds|IndexOutOfBounds|out_of_range/, () => "You asked for a position that doesn't exist. Counting starts at 0, so the last position is the length minus 1."],
        [/KeyError/, () => "That key is not in the dictionary. Check it first, or use .get(key, 0)."],
        [/ZeroDivisionError|\/ by zero/, () => "Something was divided by zero. Check the number before you divide."],
        [/'NoneType'|of (null|undefined)|std::bad_alloc|Segmentation fault/, () => "You used something that is empty (None or null). Before you use it, check that it is there, for example with if."],
        [/not subscriptable|not iterable/, () => "You used a single value as if it were a list. Check what the variable really holds: print it."],
        [/singular iterator|out-of-bounds index|attempt to subscript/, () => "You asked for a position that doesn't exist. Counting starts at 0, so the last position is the length minus 1."],
        [/NullPointerException/, () => "A variable holds nothing (null), and you tried to use it. The message names which one."],
        [/StackOverflowError|RecursionError|Maximum call stack/, () => "A function keeps calling itself and never stops. It needs a case where it just returns."],
        [/ReferenceError: (\S+) is not defined/, m => `JavaScript doesn't know ${m[1]}. Check the spelling, or create it with let or const first.`],
        [/Assignment to constant/, () => "You tried to change a const. Use let for values that change."],
        [/is not a function/, () => "You used ( ) on something that is not a function. Check the name before the brackets."],
        [/cannot find symbol|was not declared in this scope|undeclared/, () => "The compiler doesn't know one of the names. Check the spelling and capital letters, and declare it before you use it."],
        [/';' expected|expected ';'/, () => "A semicolon is missing. It is usually at the end of the line in the message, or the line above it."],
        [/incompatible types|cannot convert/, () => "The value doesn't match the type of the variable, such as text in an int."],
        [/reached end of file while parsing|expected '\}'|expected declaration or statement at end|Unexpected end of input|was never closed/, () => "A bracket was opened and never closed. Count the { } and ( ) pairs."],
        [/no such column: (\S+)/, m => `There is no column called ${m[1]}. Text values need single quotes, like 'Pune'.`],
        [/no such table: (\S+)/, m => `There is no table called ${m[1]}. Here you have students and payments.`],
        [/SyntaxError|syntax error|error: expected/i, () => "Something is written in a way the language can't read. Look at the line in the message and the one above it: a missing bracket, quote or colon is the usual reason."],
        [/too long|never ends|Stopped/, () => "Check your loop. Does the value in its condition change each time, so that it can end?"]
    ];
    const explain = text => { for (const [pattern, say] of ERRORS) { const m = pattern.exec(text); if (m) return say(m); } return ""; };

    /** Line numbers, Tab indents, Enter keeps the indent, Ctrl+Enter runs. Escape then Tab leaves the editor. */
    function editor(code, gutter, onChange, onRun) {
        const draw = () => {
            gutter.textContent = Array.from({length: code.value.split("\n").length}, (_, i) => i + 1).join("\n");
            gutter.scrollTop = code.scrollTop;
        };
        const changed = () => { draw(); onChange(); };
        code.addEventListener("input", changed);
        code.addEventListener("scroll", () => gutter.scrollTop = code.scrollTop);

        let leaving = false;
        code.addEventListener("keydown", event => {
            if (event.key === "Enter" && (event.ctrlKey || event.metaKey)) { event.preventDefault(); onRun(); return; }
            if (event.key === "Tab" && !event.shiftKey && !leaving) {
                event.preventDefault();
                code.setRangeText("    ", code.selectionStart, code.selectionEnd, "end");
                changed();
            } else if (event.key === "Enter" && !event.isComposing) {
                event.preventDefault();
                const line = code.value.slice(0, code.selectionStart).split("\n").pop();
                code.setRangeText("\n" + /^\s*/.exec(line)[0] + (/[{:(\[]\s*$/.test(line) ? "    " : ""), code.selectionStart, code.selectionEnd, "end");
                changed();
            }
            leaving = event.key === "Escape";
        });
        return {draw, changed};
    }

    return {explain, editor};
})();
