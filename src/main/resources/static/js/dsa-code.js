/* DSA practice: the empty function a learner starts with, and a hidden part that calls it once for every test.
   The hidden part comes after the learner's code, so line numbers in error messages stay right. */
const C2JCode = (() => {

    const MARK = "@@C2J";
    const LIST = /^(list|tree)$/;

    const TYPES = {
        java: {"int": "int", "bool": "boolean", "str": "String", "int[]": "int[]", "str[]": "String[]", "bool[]": "boolean[]", "int[][]": "int[][]", list: "ListNode", tree: "TreeNode"},
        cpp: {"int": "int", "bool": "bool", "str": "string", "int[]": "vector<int>", "str[]": "vector<string>", "bool[]": "vector<bool>", "int[][]": "vector<vector<int>>",
            list: "ListNode*", tree: "TreeNode*", "List<Integer>": "vector<int>", "List<String>": "vector<string>", "List<List<Integer>>": "vector<vector<int>>", "List<List<String>>": "vector<vector<string>>"}
    };
    const typeOf = (language, type) => TYPES[language][type] || type;
    const EMPTY = {"int": "0", "bool": "false", "str": "\"\"", "int[]": "new int[0]", "str[]": "new String[0]", "bool[]": "new boolean[0]", "int[][]": "new int[0][]", list: "null", tree: "null"};

    /** The first lines in the editor. */
    function starter(language, p) {
        const names = p.params.map(([name]) => name);
        const nodes = [...p.params.map(([, type]) => type), p.returns];
        const note = mark => (nodes.includes("list") ? `${mark} A ListNode has .val and .next\n`.replaceAll(".", language === "cpp" ? "->" : ".") : "")
            + (nodes.includes("tree") ? `${mark} A TreeNode has .val, .left and .right\n`.replaceAll(".", language === "cpp" ? "->" : ".") : "");
        if (language === "python") return `${note("#")}def ${p.fn}(${names.join(", ")}):\n    # Write your code here\n    pass\n`;
        if (language === "javascript") return `${note("//")}function ${p.fn}(${names.join(", ")}) {\n    // Write your code here\n}\n`;
        const args = p.params.map(([name, type]) => `${typeOf(language, type)} ${name}`).join(", ");
        if (language === "java") return `${note("//")}static ${typeOf("java", p.returns)} ${p.fn}(${args}) {\n    // Write your code here\n    return ${EMPTY[p.returns] || "new ArrayList<>()"};\n}\n`;
        return `${note("//")}${typeOf("cpp", p.returns)} ${p.fn}(${args}) {\n    // Write your code here\n    return ${{"int": "0", "bool": "false", list: "nullptr", tree: "nullptr"}[p.returns] || "{}"};\n}\n`;
    }

    const text = value => JSON.stringify(value).replace(/[\u007f-\uffff]/g, c => "\\u" + c.charCodeAt(0).toString(16).padStart(4, "0"));

    const LITERAL = {
        java(type, v) {
            if (type === "str") return text(v);
            if (type === "int[]" || type === "bool[]" || type === "str[]") return `new ${typeOf("java", type)}{${v.map(x => typeof x === "string" ? text(x) : x).join(", ")}}`;
            if (type === "int[][]") return `new int[][]{${v.map(row => `{${row.join(", ")}}`).join(", ")}}`;
            if (LIST.test(type)) return `${type}Of(new Integer[]{${v.join(", ").replace(/(^|, )(?=,|$)/g, "$1")}})`;
            return String(v);
        },
        cpp(type, v) {
            if (type === "str") return `string(${text(v)})`;
            if (type === "int[][]") return `vector<vector<int>>{${v.map(row => `vector<int>{${row.join(", ")}}`).join(", ")}}`;
            if (type.endsWith("[]")) return `${typeOf("cpp", type)}{${v.map(x => typeof x === "string" ? text(x) : x).join(", ")}}`;
            if (type === "list") return `listOf({${v.join(", ")}})`;
            if (type === "tree") return `treeOf({${v.map(x => x === null ? "NONE" : x).join(", ")}})`;
            return String(v);
        }
    };
    LITERAL.java = (original => (type, v) => LIST.test(type) ? `${type}Of(new Integer[]{${v.map(x => x === null ? "null" : x).join(", ")}})` : original(type, v))(LITERAL.java);

    /* ---------- the hidden part, one for each language ---------- */

    const PROGRAM = {
        python: (p, code, tests, lines) => `${code}

import json as _json, sys as _sys
class ListNode:
    def __init__(self, val=0, next=None):
        self.val, self.next = val, next
class TreeNode:
    def __init__(self, val=0, left=None, right=None):
        self.val, self.left, self.right = val, left, right
def _list(values):
    head = None
    for value in reversed(values):
        head = ListNode(value, head)
    return head
def _tree(values):
    if not values:
        return None
    root = TreeNode(values[0])
    line, i = [root], 1
    for node in line:
        for side in ("left", "right"):
            if i < len(values):
                if values[i] is not None:
                    setattr(node, side, TreeNode(values[i]))
                    line.append(getattr(node, side))
                i += 1
    return root
def _plain(value, kind=""):
    if value is None:
        return [] if kind in ("list", "tree") else None
    if isinstance(value, ListNode):
        out = []
        while value and len(out) < 1000:
            out.append(value.val)
            value = value.next
        return out
    if isinstance(value, TreeNode):
        out, line = [], [value]
        for node in line:
            if len(out) > 3000:
                break
            out.append(node.val if node else None)
            if node:
                line += [node.left, node.right]
        while out and out[-1] is None:
            out.pop()
        return out
    if isinstance(value, (list, tuple)):
        return [_plain(v) for v in value]
    return value
for _i, _args in enumerate(_json.loads(${text(JSON.stringify(tests.map(([args]) => args)))})):
    try:
        _args = [{"list": _list, "tree": _tree}.get(t, lambda v: v)(a) for t, a in zip(${JSON.stringify(p.params.map(([, type]) => type))}, _args)]
        _got = _plain(${p.fn}(*_args), ${JSON.stringify(p.returns)})
        try:
            _got = _json.dumps(_got, separators=(",", ":"), ensure_ascii=False)
        except TypeError:
            _got = _json.dumps(str(_got), ensure_ascii=False)
        print("\\n${MARK}", _i, "ok", _got)
    except Exception as _e:
        _at, _tb = 0, _e.__traceback__
        while _tb:
            if _tb.tb_lineno <= ${lines}:
                _at = _tb.tb_lineno
            _tb = _tb.tb_next
        print("\\n${MARK}", _i, "bad", type(_e).__name__ + ": " + str(_e).replace("\\n", " ") + (f" (line {_at})" if _at else ""))
`,

        javascript: (p, code, tests, lines) => `${code}
;
class ListNode { constructor(val = 0, next = null) { this.val = val; this.next = next; } }
class TreeNode { constructor(val = 0, left = null, right = null) { this.val = val; this.left = left; this.right = right; } }
{
    const make = {
        list: values => values.reduceRight((next, val) => new ListNode(val, next), null),
        tree: values => {
            if (!values.length) return null;
            const root = new TreeNode(values[0]), line = [root];
            let i = 1;
            for (const node of line) for (const side of ["left", "right"]) if (i < values.length) {
                if (values[i] !== null) line.push(node[side] = new TreeNode(values[i]));
                i++;
            }
            return root;
        }
    };
    const plain = value => {
        if (value instanceof ListNode) { const out = []; for (; value && out.length < 1000; value = value.next) out.push(value.val); return out; }
        if (value instanceof TreeNode) {
            const out = [], line = [value];
            for (const node of line) { if (out.length > 3000) break; out.push(node ? node.val : null); if (node) line.push(node.left, node.right); }
            while (out.length && out[out.length - 1] === null) out.pop();
            return out;
        }
        return Array.isArray(value) ? value.map(plain) : value === undefined ? null : Object.is(value, -0) ? 0 : value;
    };
    const kinds = ${JSON.stringify(p.params.map(([, type]) => type))};
    ${JSON.stringify(tests.map(([args]) => args))}.forEach((args, i) => {
        try {
            const got = ${p.fn}(...args.map((v, k) => make[kinds[k]] ? make[kinds[k]](v) : v));
            console.log("\\n${MARK} " + i + " ok " + JSON.stringify(got == null && ${LIST.test(p.returns)} ? [] : plain(got)));
        } catch (e) {
            const at = /your-code\\.js:(\\d+)/.exec(e && e.stack || "");
            console.log("\\n${MARK} " + i + " bad " + (e && e.name || "Error") + ": " + (e && e.message || e) + (at && at[1] - 2 <= ${lines} ? " (line " + (at[1] - 2) + ")" : ""));
        }
    });
}
`,

        java: (p, code, tests, lines) => `import java.util.*; class Main { ${code}
    static class ListNode { int val; ListNode next; ListNode() {} ListNode(int val) { this.val = val; } ListNode(int val, ListNode next) { this.val = val; this.next = next; } }
    static class TreeNode { int val; TreeNode left, right; TreeNode() {} TreeNode(int val) { this.val = val; } TreeNode(int val, TreeNode left, TreeNode right) { this.val = val; this.left = left; this.right = right; } }
    static ListNode listOf(Integer[] v) { ListNode head = null; for (int i = v.length - 1; i >= 0; i--) head = new ListNode(v[i], head); return head; }
    static TreeNode treeOf(Integer[] v) {
        if (v.length == 0) return null;
        TreeNode root = new TreeNode(v[0]);
        ArrayDeque<TreeNode> line = new ArrayDeque<>(); line.add(root);
        for (int i = 1; i < v.length; ) {
            TreeNode node = line.poll();
            if (v[i] != null) line.add(node.left = new TreeNode(v[i]));
            i++;
            if (i < v.length) { if (v[i] != null) line.add(node.right = new TreeNode(v[i])); i++; }
        }
        return root;
    }
    static String show$(Object o) {
        if (o == null) return "null";
        if (o instanceof String || o instanceof Character) {
            StringBuilder s = new StringBuilder("\\"");
            for (char c : o.toString().toCharArray()) { if (c == '"' || c == '\\\\') s.append('\\\\').append(c); else if (c == '\\n') s.append("\\\\n"); else if (c == '\\t') s.append("\\\\t"); else s.append(c); }
            return s.append('"').toString();
        }
        List<Object> items = new ArrayList<>();
        if (o instanceof ListNode) for (ListNode n = (ListNode) o; n != null && items.size() < 1000; n = n.next) items.add(n.val);
        else if (o instanceof TreeNode) {
            List<TreeNode> line = new ArrayList<>(); line.add((TreeNode) o);
            for (int i = 0; i < line.size() && i < 3000; i++) { TreeNode n = line.get(i); items.add(n == null ? null : n.val); if (n != null) { line.add(n.left); line.add(n.right); } }
            while (!items.isEmpty() && items.get(items.size() - 1) == null) items.remove(items.size() - 1);
        }
        else if (o instanceof Collection) items.addAll((Collection<?>) o);
        else if (o.getClass().isArray()) for (int i = 0; i < java.lang.reflect.Array.getLength(o); i++) items.add(java.lang.reflect.Array.get(o, i));
        else return o.toString();
        StringBuilder s = new StringBuilder("[");
        for (Object item : items) { if (s.length() > 1) s.append(','); s.append(show$(item)); }
        return s.append(']').toString();
    }
    static void bad$(int i, Throwable t) {
        String at = "";
        for (StackTraceElement e : t.getStackTrace()) if (e.getClassName().startsWith("Main") && e.getLineNumber() <= ${lines}) { at = " (line " + e.getLineNumber() + ")"; break; }
        System.out.println("\\n${MARK} " + i + " bad " + t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage().replace("\\n", " ")) + at);
    }
    public static void main(String[] none$) {
${tests.map(([args], i) => `        try { ${typeOf("java", p.returns)} got$ = ${p.fn}(${args.map((v, k) => LITERAL.java(p.params[k][1], v)).join(", ")}); System.out.println("\\n${MARK} ${i} ok " + ${LIST.test(p.returns) ? "(got$ == null ? \"[]\" : show$(got$))" : "show$(got$)"}); } catch (Throwable t) { bad$(${i}, t); }`).join("\n")}
    }
}
`,

        cpp: (p, code, tests) => `#define _GLIBCXX_DEBUG
#include <bits/stdc++.h>
using namespace std;
struct ListNode { int val; ListNode* next; ListNode(int v = 0, ListNode* n = nullptr) : val(v), next(n) {} };
struct TreeNode { int val; TreeNode *left, *right; TreeNode(int v = 0, TreeNode* l = nullptr, TreeNode* r = nullptr) : val(v), left(l), right(r) {} };
#line 1 "your_code"
${code}
#line 1 "tests"
const long long NONE = LLONG_MIN;
ListNode* listOf(vector<int> v) { ListNode* head = nullptr; for (int i = (int) v.size() - 1; i >= 0; i--) head = new ListNode(v[i], head); return head; }
TreeNode* treeOf(vector<long long> v) {
    if (v.empty()) return nullptr;
    TreeNode* root = new TreeNode(v[0]); deque<TreeNode*> line{root};
    for (size_t i = 1; i < v.size(); ) {
        TreeNode* node = line.front(); line.pop_front();
        if (v[i] != NONE) line.push_back(node->left = new TreeNode(v[i]));
        i++;
        if (i < v.size()) { if (v[i] != NONE) line.push_back(node->right = new TreeNode(v[i])); i++; }
    }
    return root;
}
string show_(int v) { return to_string(v); }
string show_(long long v) { return to_string(v); }
string show_(bool v) { return v ? "true" : "false"; }
string show_(const string& v) { string s = "\\""; for (char c : v) { if (c == '"' || c == '\\\\') s += '\\\\'; if (c == '\\n') s += "\\\\n"; else s += c; } return s + "\\""; }
string show_(ListNode* n) { string s = "["; for (int i = 0; n && i < 1000; n = n->next, i++) s += (i ? "," : "") + to_string(n->val); return s + "]"; }
string show_(TreeNode* root) {
    vector<string> out; vector<TreeNode*> line; if (root) line.push_back(root);
    for (size_t i = 0; i < line.size() && i < 3000; i++) { TreeNode* n = line[i]; out.push_back(n ? to_string(n->val) : "null"); if (n) { line.push_back(n->left); line.push_back(n->right); } }
    while (!out.empty() && out.back() == "null") out.pop_back();
    string s = "["; for (size_t i = 0; i < out.size(); i++) s += (i ? "," : "") + out[i]; return s + "]";
}
template <class T> string show_(const vector<T>& v) { string s = "["; for (size_t i = 0; i < v.size(); i++) { if (i) s += ","; s += show_((T) v[i]); } return s + "]"; }
int main() {
${tests.map(([args], i) => `    { ${args.map((v, k) => `auto a${k}_ = ${LITERAL.cpp(p.params[k][1], v)}; `).join("")}auto got_ = ${p.fn}(${args.map((_, k) => `a${k}_`).join(", ")}); cout << "\\n${MARK} ${i} ok " << show_(got_) << endl; }`).join("\n")}
}
`
    };

    /** The learner's code plus the hidden tests, ready to run. */
    const program = (language, p, code) => PROGRAM[language](p, code.trimEnd(), p.tests, code.trimEnd().split("\n").length);

    /** Takes the output apart: one result for each test, and what the learner printed. */
    function read(output, tests) {
        const printed = [];
        const results = tests.map(([, want]) => ({want: JSON.stringify(want), got: null, error: "", ok: false}));
        for (const line of output.replace(/\r/g, "").split("\n")) {
            const m = /^@@C2J (\d+) (ok|bad) ?(.*)$/.exec(line);
            if (!m || !results[m[1]]) { printed.push(line); continue; }
            const result = results[m[1]];
            if (m[2] === "bad") result.error = m[3];
            else { result.got = m[3]; result.ok = same(m[3], result.want); }
            result.ran = true;
        }
        return {results, printed: printed.join("\n").replace(/\n{2,}/g, "\n").trim()};
    }

    /** 3 and 3.0 are the same answer, true and 1 are not. */
    function same(got, want) {
        if (got === want) return true;
        try { return JSON.stringify(JSON.parse(got)) === want; } catch { return false; }
    }

    return {starter, program, read};
})();
if (typeof module !== "undefined") module.exports = C2JCode;
