// node src/test/dsa/check.js [topic ...]
// Runs the Python and Java answer of every DSA problem against its tests, with the same hidden code the site uses.
const fs = require("fs"), os = require("os"), path = require("path"), {spawnSync} = require("child_process");
const root = path.join(__dirname, "../../..");
const C2JCode = require(path.join(root, "src/main/resources/static/js/dsa-code.js"));
const content = path.join(root, "src/main/resources/content/dsa");

const wanted = process.argv.slice(2);
const topics = wanted.length ? wanted : JSON.parse(fs.readFileSync(path.join(content, "order.json"), "utf8"));
const problems = topics.flatMap(topic => JSON.parse(fs.readFileSync(path.join(content, topic + ".json"), "utf8")).problems.map(p => ({...p, id: `${topic}/${p.slug}`})));
const dir = fs.mkdtempSync(path.join(os.tmpdir(), "c2j-dsa-"));
let wrong = 0;

function judge(language, problem, output, trouble) {
    C2JCode.read(output || "", problem.tests).results.forEach((result, i) => {
        if (result.ok) return;
        wrong++;
        console.log(`${problem.id} ${language} test ${i + 1}: expected ${result.want}, got ${result.error || result.got || trouble || "nothing"}`);
    });
}
const run = (command, args) => spawnSync(command, args, {cwd: dir, encoding: "utf8", maxBuffer: 1e8, timeout: 120000});

try {
    // Each program gets its own names, but they share one process, because starting Python 405 times is slow.
    problems.forEach((p, i) => fs.writeFileSync(path.join(dir, `p${i}.py`), C2JCode.program("python", p, p.python)));
    fs.writeFileSync(path.join(dir, "all.py"), `import traceback
for i in range(${problems.length}):
    print("\\x01")
    try:
        exec(compile(open(f"p{i}.py", encoding="utf-8").read(), f"p{i}.py", "exec"), {"__name__": "__main__"})
    except Exception:
        print(traceback.format_exc())
`);
    const python = run(process.platform === "win32" ? "python" : "python3", ["-X", "utf8", "all.py"]);
    const printed = (python.stdout || "").split("\u0001").slice(1);
    problems.forEach((p, i) => judge("python", p, printed[i], python.error?.message || python.stderr));

    const files = problems.map((p, i) => {
        fs.writeFileSync(path.join(dir, `P${i}.java`), C2JCode.program("java", p, p.java).replace("class Main {", `class P${i} {`));
        return `P${i}.java`;
    });
    fs.writeFileSync(path.join(dir, "All.java"), `public class All { public static void main(String[] a) throws Exception {
        for (int i = 0; i < ${problems.length}; i++) { System.out.println("\\u0001"); var m = Class.forName("P" + i).getDeclaredMethod("main", String[].class); m.setAccessible(true); m.invoke(null, (Object) a); } } }`);
    fs.writeFileSync(path.join(dir, "files.txt"), ["All.java", ...files].join("\n"));
    const compiled = run("javac", ["-J-Xmx700m", "-nowarn", "-encoding", "UTF-8", "-d", "out", "@files.txt"]);
    if (compiled.status) console.log(compiled.stderr.replace(/P(\d+)\.java/g, (_, i) => problems[i].id));
    const java = run("java", ["-Xmx300m", "-Dstdout.encoding=UTF-8", "-cp", "out", "All"]);
    const shown = (java.stdout || "").split("\u0001").slice(1);
    problems.forEach((p, i) => judge("java", p, shown[i], java.error?.message || java.stderr));
} finally {
    fs.rmSync(dir, {recursive: true, force: true});
}
console.log(wrong ? `${wrong} wrong results` : `${problems.length} problems: every Python and Java answer is right (${problems.reduce((n, p) => n + p.tests.length, 0)} tests each)`);
process.exit(wrong ? 1 : 0);
