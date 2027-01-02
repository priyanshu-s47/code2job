/* Language course: turns a whole program into one that is run once for every test.
   Java, C and C++ do it in one go, because the free compiler allows only a few programs a minute. */
const C2JCourse = (() => {

    const MARK = "@@C2J";
    const text = s => JSON.stringify(s).replace(/\u2028|\u2029/g, " ");
    const cText = s => '"' + [...new TextEncoder().encode(s)].map(b => b === 34 || b === 92 ? "\\" + String.fromCharCode(b) : b > 31 && b < 127 ? String.fromCharCode(b) : "\\" + b.toString(8).padStart(3, "0")).join("").replaceAll("?", "\\?") + '"';

    /* Runs before main. For every test a copy of the program is started, which then runs the learner's own main.
       A crash or a changed global never reaches the next test. */
    const forks = tests => `
#include <stdio.h>
#include <string.h>
#include <unistd.h>
#include <signal.h>
#include <sys/wait.h>
__attribute__((constructor)) static void c2j_tests(void) {
    const char* in_[] = {${tests.map(([input]) => cText(input + "\n")).join(", ")}};
    char say_[80];
    for (int i_ = 0; i_ < ${tests.length}; i_++) {
        int p_[2], s_ = 0;
        if (write(1, say_, sprintf(say_, "\\n${MARK} %d start\\n", i_)) < 0 || pipe(p_)) _exit(1);
        pid_t child_ = fork();
        if (!child_) { dup2(p_[0], 0); close(p_[0]); close(p_[1]); alarm(3); return; }
        close(p_[0]); if (write(p_[1], in_[i_], strlen(in_[i_])) < 0) {} close(p_[1]);
        waitpid(child_, &s_, 0);
        if (write(1, say_, sprintf(say_, "\\n${MARK} %d %s\\n", i_, !WIFSIGNALED(s_) ? "end" : WTERMSIG(s_) == SIGALRM ? "slow" : WTERMSIG(s_) == SIGFPE ? "zero" : "crash")) < 0) {}
    }
    _exit(0);
}
`;

    const WRAP = {
        c: (code, tests) => `#line 1 "your_code.c"\n${code}\n#line 1 "tests"\n${forks(tests)}`,
        cpp: (code, tests) => `#define _GLIBCXX_ASSERTIONS 1\n#line 1 "your_code"\n${code}\n#line 1 "tests"\n${forks(tests)}`,

        // Java starts the first class of the file. Imports must come before it, so they move to the first line.
        java: (code, tests) => {
            const imports = [];
            const rest = code.replace(/^[ \t]*import\s+[\w.*\s]+;/gm, line => { imports.push(line.trim()); return ""; })
                .replace(/^(\s*)public\s+((?:final\s+|abstract\s+|sealed\s+)*(?:class|interface|enum|record)\s)/gm, "$1$2");
            return `${imports.join(" ")} class C2JTests { public static void main(String[] none) throws Exception { String[] in = {${tests.map(([input]) => text(input + "\n")).join(", ")}}; java.io.PrintStream out = System.out; java.io.InputStream old = System.in; `
                + `for (int i = 0; i < in.length; i++) { out.println("\\n${MARK} " + i + " start"); System.setIn(new java.io.ByteArrayInputStream(in[i].getBytes("UTF-8"))); final int n = i; String[] end = {"slow"}; `
                + `Thread t = new Thread(null, () -> { try { Class<?> c = new Fresh().loadClass("Main"); java.lang.reflect.Method m = c.getDeclaredMethod("main", String[].class); m.setAccessible(true); m.invoke(null, (Object) new String[0]); end[0] = "end"; } `
                + `catch (java.lang.reflect.InvocationTargetException e) { end[0] = "bad " + about(e.getCause()); } catch (ClassNotFoundException e) { end[0] = "bad Keep the class name Main, because Java starts there."; } catch (Throwable e) { end[0] = "bad " + e; } }, "test", 1 << 24); `
                + `t.setDaemon(true); t.start(); t.join(3000); out.println("\\n${MARK} " + i + " " + end[0]); } System.exit(0); } `
                + `static String about(Throwable t) { String at = ""; for (StackTraceElement e : t.getStackTrace()) if ("prog.java".equals(e.getFileName()) || "Main.java".equals(e.getFileName())) { at = " (line " + e.getLineNumber() + ")"; break; } return (t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage())).replace("\\n", " ") + at; } `
                + `static class Fresh extends ClassLoader { Fresh() { super(C2JTests.class.getClassLoader()); } protected Class<?> loadClass(String name, boolean r) throws ClassNotFoundException { Class<?> c = findLoadedClass(name); if (c != null) return c; `
                + `if (!name.matches("java.*|jdk.*|sun.*|C2JTests.*")) try (java.io.InputStream s = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) { if (s != null) { byte[] b = s.readAllBytes(); return defineClass(name, b, 0, b.length); } } catch (java.io.IOException e) { } return super.loadClass(name, r); } } } `
                + rest;
        }
    };

    const clean = s => s.replace(/\r/g, "").split("\n").map(l => l.trimEnd()).join("\n").replace(/^\n+|\s+$/g, "");

    /** One result for each test, out of the output of a wrapped program. */
    function read(output, tests) {
        const results = tests.map(([input, want]) => ({input, want: clean(want), got: "", error: "", ran: false, ok: false}));
        let at = null;
        for (const line of output.replace(/\r/g, "").split("\n")) {
            const m = /^@@C2J (\d+) (\w+) ?(.*)$/.exec(line);
            if (!m) { if (at) at.got += line + "\n"; continue; }
            const r = results[m[1]];
            if (!r) continue;
            if (m[2] === "start") { at = r; continue; }
            at = null;
            r.ran = true;
            r.error = {end: "", bad: m[3], slow: "Stopped, because it ran too long. Look for a loop that never ends.",
                zero: "The program stopped: it divided by zero.", crash: "The program crashed. It used memory that is not its own, for example a place outside an array."}[m[2]] ?? "";
        }
        return judge(results);
    }

    function judge(results) {
        for (const r of results) {
            r.got = clean(r.got);
            r.ok = r.ran && !r.error && r.got === r.want;
        }
        return results;
    }

    return {wrapped: language => Boolean(WRAP[language]), wrap: (language, code, tests) => WRAP[language](code.trimEnd(), tests), read, judge, clean};
})();
if (typeof module !== "undefined") module.exports = C2JCourse;
