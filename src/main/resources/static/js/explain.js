/* Says in plain words what each line of a program does. Only rules, no AI: instant, free and the same every time. */
const C2JExplain = (() => {
    const NAME = "([A-Za-z_$][\\w$]*)", PLACE = "([A-Za-z_$][\\w$.>-]*(?:\\[(?:[^\\[\\]]|\\[[^\\]]*\\])*\\][\\w.]*)*)";
    const WORDS = "(?:(?:public|private|protected|static|final|const|constexpr|readonly|mut|unsigned|volatile|abstract|override|virtual|async|inline)\\s+)*";
    const TYPE = WORDS + "(?:struct\\s+\\w+|long long|unsigned int|[A-Za-z_][\\w:.]*(?:<[^=();]*>)?)(?:\\[\\])*(?:\\s*[*&]+\\s*|\\s+)";
    const NEW = `(?:(?:let|const|var|val|let mut)\\s+(?:mut\\s+)?|${TYPE})`;
    const NOT_A_TYPE = /^(return|else|throw|new|delete|import|package|using|goto|case|await|yield|raise|del|global|not|in|puts|echo|print|throws)\b/;
    const r = (...parts) => new RegExp("^" + parts.join("") + "$");

    /* [pattern, sentence, languages]. The brackets of the pattern fill [0], [1] and so on. The first pattern that fits wins. */
    const SQL = [
        [/^SELECT DISTINCT (.+)$/i, "Shows [0], every different row only once."], [/^SELECT (.+)$/i, "Chooses what to show: [0]."], [/^SELECT$/i, "Chooses the columns to show. They follow below."],
        [/^WITH (\w+).*$/i, "Gives the result of a small query the name [0], so that you can use it below."], [/^FROM \($/i, "Takes the rows from the small query in brackets."], [/^FROM (.+)$/i, "Takes the rows from the table [0]."],
        [/^LEFT (?:OUTER )?JOIN (.+?) ON (.+)$/i, "Adds the fitting rows of [0], where [1]. Rows without a partner stay, with empty fields."], [/^(?:INNER )?JOIN (.+?) ON (.+)$/i, "Adds the fitting rows of [0], where [1]. Rows without a partner disappear."],
        [/^WHERE (.+)$/i, "Keeps only the rows where [0]."], [/^AND (.+)$/i, "This must be true too: [0]."], [/^OR (.+)$/i, "This is enough as well: [0]."], [/^GROUP BY (.+)$/i, "Makes one group for each different value of [0]."],
        [/^HAVING (.+)$/i, "Keeps only the groups where [0]."], [/^ORDER BY (.+) DESC$/i, "Sorts by [0], the biggest first."], [/^ORDER BY (.+)$/i, "Sorts by [0]."], [/^LIMIT (\d+) OFFSET (\d+)$/i, "Skips [1] rows and then keeps [0]."], [/^LIMIT (.+)$/i, "Keeps only the first [0] rows."],
        [/^INSERT INTO (\w+).*$/i, "Puts new rows into the table [0]."], [/^VALUES (.+)$/i, "These are the values: [0]."], [/^UPDATE (\w+)(?: SET (.+))?$/i, "Changes rows of the table [0]."], [/^SET (.+)$/i, "This is the change: [0]."], [/^DELETE FROM (\w+).*$/i, "Removes rows from the table [0]."],
        [/^CREATE TABLE (\w+).*$/i, "Makes a new table with the name [0]."], [/^CASE(?: .*)?$/i, "Starts a choice: the first rule that fits decides the value."], [/^WHEN (.+) THEN (.+)$/i, "If [0], the value is [1]."], [/^ELSE (.+)$/i, "If nothing above fits, the value is [0]."],
        [/^END(?: AS)? (\w+),?$/i, "The choice ends here. The new column is called [0]."], [/^\)+$/, "The brackets close here."], [/^UNION(?: ALL)?$/i, "Puts the rows of both queries under each other."], [/^(\w+) (INTEGER|TEXT|REAL)\b.*$/i, "A column called [0]. It holds [1]."],
        [/^(\w+) AS \($/i, "Gives the result of a small query the name [0], so that you can use it below."], [/^(?:ROW_NUMBER|RANK|DENSE_RANK)\(\) OVER \((.+?)\)(?: AS \w+)?,?$/i, "Gives every row a number. The brackets say where the counting starts again and in which order: [0]."],
        [/^(.+?) OVER \(\)(?: AS \w+)?,?$/i, "Works out [0] over all rows and writes it next to every row."],
        [/^(.+?) OVER \((.+)\)(?: AS \w+)?,?$/i, "Works out [0] next to every row, without joining the rows into one. The brackets say which rows count: [1]."], [/^(\(.+\)),?$/, "One more row of values: [0]."],
        [/^(.+) AS (\w+),?$/i, "Shows [0] in a column called [1]."], [/^([\w.]+),?$/, "Also shows the column [0]."], [/^((?:SUM|COUNT|AVG|MIN|MAX|ROUND|CASE)\b.+?),?$/i, "Also shows [0]."], [/^\),$/, "The small query ends here."]
    ];
    const CODE = [
        // endings and frames
        [/^[})\];,]+$|^end$|^\}\s*\)?\s*\(\s*\)$/, "The block ends here."], [/^\{$/, "The block starts here."],
        [/^#include\s*[<"](.+)[>"]$/, "Brings in ready-made tools from [0]."], [/^(?:import|using|use|from)\s+(.+?)(?:\s+import\s+.+)?$/, "Brings in ready-made tools from [0]."], [/^using namespace std$/, "Lets you write cout instead of std::cout."], [/^package (\w+)$/, "This file belongs to the package [0]."], [/^<\?php$/, "PHP code starts here."],
        [/^(?:public\s+|final\s+)*class (?:Main|Program)$/, "The program stands inside a class. This language wants it that way."],
        [/^(?:int|void|auto)\s+main\s*\(.*\)$|^(?:public\s+)?static\s+(?:void|int|async Task)\s+[Mm]ain\s*\(.*\)$|^(?:func|fn) main\(\)$/, "The program starts here."],
        [/^(?:public|private|protected):?$/, "Says who may use the lines below."], [/^(?:abstract\s+|public\s+|final\s+)*class (\w+)(?:\((\w+)\)|\s+extends (\w+).*|\s*:\s*public (\w+).*)$/, "Starts the class [0]. It gets everything from [1] and can add more."], [/^(?:abstract\s+|public\s+|static\s+|final\s+)*(?:class|struct|typedef struct|interface) (\w+)(?: implements .+)?$/, "Starts a plan for your own kind of object: [0]."], [/^typedef struct$/, "Starts a plan that keeps several values together."],
        [/^@Override$/, "Tells Java that the next method replaces one of the parent class."],
        // decisions
        [/^(?:elif|else if|elsif)\s*\(?(.+?)\)?$/, "If nothing above was true, asks the next question: [0]?", s => s], [/^else$/, "If nothing above was true, the lines below run."],
        [/^if\s+not\s+(.+)$/, "Runs the lines below only if this is not true: [0]."], [/^if\s*(.+)$/, "Runs the lines below only if this is true: [0]."], [/^switch\s*\((.+)\)$/, "Looks at [0] and jumps to the fitting case."], [/^case (.+):?$/, "The lines for the value [0]."], [/^default:?$/, "The lines for every other value."],
        // loops
        [/^for (\w+) in range\((\w+)\)$/, "Repeats the lines below [1] times. [0] counts 0, 1, 2 and so on."], [/^for (\w+) in range\(([^,]+), ([^,]+)\)$/, "Repeats the lines below. [0] starts at [1] and stops before [2]."], [/^for (\w+) in range\(([^,]+), ([^,]+), ([^,]+)\)$/, "Repeats the lines below. [0] starts at [1], moves by [2] each time and stops before [3].", ([n, a, b, c]) => [n, a, c, b]],
        [/^for (\w+), (\w+) in enumerate\((.+)\)$/, "Takes the values of [2] one by one. [0] is the position, [1] the value."], [/^for (\w+(?:, \w+)*) in (.+)$/, "Takes the values of [1] one by one. Each one is called [0]."],
        [r("for\\s*\\(\\s*", NEW, NAME, "\\s*=\\s*([^;]+);\\s*\\1\\s*<(?!=)\\s*([^;]+);\\s*(?:\\1\\+\\+|\\+\\+\\1)\\s*\\)"), "Repeats the lines below. [0] starts at [1] and stops before [2]."],
        [r("for\\s*\\(\\s*", NEW, NAME, "\\s*=\\s*([^;]+);\\s*\\1\\s*<=\\s*([^;]+);\\s*(?:\\1\\+\\+|\\+\\+\\1)\\s*\\)"), "Repeats the lines below. [0] starts at [1] and goes up to [2], which is included."],
        [r("for\\s*\\(\\s*", NEW, NAME, "\\s*=\\s*([^;]+);\\s*\\1\\s*>=\\s*([^;]+);\\s*(?:\\1--|--\\1)\\s*\\)"), "Repeats the lines below. [0] starts at [1] and counts down to [2], which is included."],
        [/^for\s*\((.*);(.*);(.*)\)$/, "Repeats the lines below. It starts with [0], goes on while [1], and does [2] after each round."], [r("for\\s*\\(\\s*", NEW, NAME, "\\s*(?::|of|in)\\s*(.+)\\)"), "Takes the values of [1] one by one. Each one is called [0]."], [r("for\\s*\\(\\s*", NEW, "(\\[.+?\\])\\s*(?::|of)\\s*(.+)\\)"), "Takes the values of [1] one by one. Each one is called [0]."],
        [/^for\s*\((?:const|let) (\{.+\}) of (.+)\)$/, "Takes the values of [1] one by one. Each one is called [0]."],
        [/^while\s*\(?(True|true|1)\)?$/, "Repeats the lines below until a break stops it."], [/^(?:\} )?while\s*\((.+)\)$|^while (.+)$/, "Repeats the lines below as long as this is true: [0]."], [/^do$/, "Runs the lines below once, then asks the question at the end."], [/^break$/, "Leaves the loop at once."], [/^continue$/, "Skips the rest of this round and goes on with the next one."], [/^pass$/, "Does nothing. Python needs a line here."],
        // errors
        [/^try$/, "Tries the lines below. If one of them fails, the program does not stop."], [/^except$|^catch\s*(?:\(\.\.\.\))?$/, "Runs only if something above failed."], [/^except (.+?)(?: as \w+)?$|^catch\s*\((.+?)(?:\s+&?\w+)?\)$/, "Runs only if this went wrong above: [0]."], [/^finally$/, "These lines always run at the end, with or without an error."], [/^(?:raise|throw)\s+(?:new )?(.+)$/, "Stops here and reports a problem: [0]."],
        // functions
        [/^return 0$/, "Tells the computer that everything went well."], [/^return$/, "Leaves the function."], [/^return (.+)$/, "Gives back [0] and leaves the function."],
        [/^def __init__\(self(?:, )?(.*)\)$/, "Runs when a new object is made. It gets [0]."], [/^constructor\((.*)\)$/, "Runs when a new object is made. It gets [0]."], [/^def (\w+)\((?:self)?\)$|^(?:async )?function (\w+)\(\)$/, "Makes the function [0]. It needs no values."], [/^def (\w+)\((?:self, )?(.+)\)$|^(?:async )?function (\w+)\((.+)\)$/, "Makes the function [0]. It gets [1]."],
        [/^(?:const|let) (\w+) = (?:async )?\(?([^()=]*)\)? =>(?: (.+))?$/, "Makes the function [0]. It gets [1]."], [/^(?:public\s+)?(\w+)\(\)$/, "Runs [0]."],
        // showing things
        [/^print\(\)$|^System\.out\.println\(\)$|^console\.log\(\)$|^(?:std::)?cout << (?:std::)?endl$|^printf\("\\n"\)$|^cout << "\\n"$/, "Ends the line on the screen."], [/^print\((.+), end=(""|'')\)$|^System\.out\.print\((.+)\)$/, "Shows this and stays in the same line: [0]."], [/^print\((.+)\)$|^console\.log\((.+)\)$|^System\.out\.println\((.+)\)$|^Console\.WriteLine\((.+)\)$|^fmt\.Println\((.+)\)$|^println!\((.+)\)$|^puts (.+)$|^echo (.+)$|^printf\((.+)\)$|^System\.out\.printf\((.+)\)$|^fmt\.Printf\((.+)\)$/, "Shows this on the screen: [0]."],
        [/^(?:std::)?cout << (.+?)(?: << (?:(?:std::)?endl|"\\n"|'\\n'))$/, "Shows this on the screen and ends the line: [0]."], [/^(?:std::)?cout << (.+)$/, "Shows this and stays in the same line: [0]."],
        // reading input
        [/^(\w+) = int\(input\(\)\)$|^(?:let|const) (\w+) = (?:Number|parseInt)\(prompt\(\)\)$|^int (\w+) = \w+\.nextInt\(\)$|^int (\w+) = Integer\.parseInt\(\w+\.nextLine\(\)(?:\.trim\(\))?\)$/, "Reads one whole number and keeps it in [0]."], [/^(\w+) = input\(\)$|^(?:let|const) (\w+) = prompt\(\)$|^String (\w+) = \w+\.nextLine\(\)$|^(?:std::)?getline\((?:std::)?cin, (\w+)\)$|^fgets\((\w+),.+\)$/, "Reads one line of text and keeps it in [0]."],
        [/^(\w+) = (?:list\()?\[?(?:map\(int, input\(\)\.split\(\)\)|int\(\w+\) for \w+ in input\(\)\.split\(\))[\])]?$|^(?:let|const) (\w+) = prompt\(\)\.(?:trim\(\)\.)?split\(.+\)\.map\(Number\)$/, "Reads a line of numbers and keeps them as a list in [0]."], [/^Scanner (\w+) = new Scanner\(System\.in\)$/, "Gets [0] ready to read the input."], [/^(?:std::)?cin >> (.+)$/, "Reads the next value from the input and keeps it in [0].", ([a]) => [a.replaceAll(" >> ", ", ")]], [/^scanf\(".*",\s*(.+)\)$/, "Reads the next value from the input and keeps it in [0].", ([a]) => [a.replaceAll("&", "")]],
        // changing values
        [/^\*(\w+)\s*=\s*(.+)$/, "Goes to the place that [0] points to and stores this there: [1]."], [/^\*(\w+)\s*\+=\s*(.+)$/, "Goes to the place that [0] points to and adds [1] there."],
        [/^(?:const|let)\s*([\[{].+[\]}])\s*=\s*(.+)$/, "Takes [1] apart and gives each piece a name: [0]."], [/^(?:\w+ )*[\w&]+ &?operator(\S+)\((.+)\)(?: const)?$/, "Says what the sign [0] means for these objects."], [/^out << (.+)$/, "Writes this: [0]."],
        [/^(.+?)\.sort\(.*(?:=>|->)$/, "Sorts [0] by the rule below."],
        [r(PLACE, "\\+\\+"), "Adds 1 to [0]."], [r(PLACE, "--"), "Takes 1 away from [0]."], [r(PLACE, "\\s*\\+=\\s*([\"'`].*)"), "Puts [1] at the end of the text [0]."], [r(PLACE, "\\s*\\+=\\s*(.+)"), "Adds [1] to [0]."], [r(PLACE, "\\s*-=\\s*(.+)"), "Takes [1] away from [0]."], [r(PLACE, "\\s*\\*=\\s*(.+)"), "Multiplies [0] by [1]."], [r(PLACE, "\\s*/(?:/)?=\\s*(.+)"), "Divides [0] by [1]."], [r(PLACE, "\\s*%=\\s*(.+)"), "Keeps in [0] only what is left after dividing by [1]."],
        [/^(.+?)\.(?:append|push|add|push_back)\((.+)\)$/, "Puts [1] into [0], after the values that are there."], [/^(.+?)\.(?:sort)\(.*\)$|^(?:Collections|Arrays)\.sort\((\w+).*\)$|^(?:std::)?sort\((\w+)\.begin\(\).*\)$/, "Sorts [0]."], [/^(.+?)\.put\((.+?), (.+)\)$/, "Stores [2] under [1] in [0]."], [/^(.+?)\.(?:pop|pop_back)\(\)$/, "Takes the last value out of [0]."],
        [/^free\((.+)\)$|^delete(?:\[\])? (.+)$/, "Gives the memory of [0] back."],
        // variables
        [r(NEW, NAME, "\\s*=\\s*\\w+\\.next(?:Int|Long)\\(\\)"), "Reads one whole number and keeps it in [0]."],
        [r("(?:let|const|var)\\s+", NAME, "\\s*=\\s*(.+)"), "Makes the variable [0] and puts this into it: [1]."], [r(TYPE, NAME, "(?:\\[[^\\]]*\\])*\\s*=\\s*(.+)"), "Makes the variable [0] and puts this into it: [1]."],
        [r(PLACE, "\\[([^\\]]+)\\]\\s*=\\s*(.+)"), "Stores [2] at place [1] of [0]."], [r("(?:let|var)\\s+", NAME), "Makes the variable [0]. It is still empty."], [/^(?:static |public |private )*[\w<>:\[\], ]+[\s*&]+(\w+)\(\)(?: const| throws \w+)?$/, "Makes the function [0]. It needs no values."], [/^(?:static |public |private |virtual |abstract )*[\w<>:\[\], ]+[\s*&]+(\w+)\(((?:const |struct )*[\w:]+(?:<[^()]*>)?(?:\[\])?[\s*&]+\w+[^()"]*)\)(?: const| throws \w+)?$/, "Makes the function [0]. It gets [1]."],
        [r(TYPE, "([A-Za-z_]\\w*(?:\\[[^\\]]*\\])*(?:\\([^()]*\\))?(?:,\\s*\\*?\\w+(?:\\[[^\\]]*\\])*)*)"), "Makes room for [0]."], [r(PLACE, "\\s*:?=\\s*(.+)"), "Puts this into [0]: [1]."], [r("(", NAME, "(?:,\\s*", NAME, ")+)\\s*=\\s*(.+)"), "Fills [0] in one step with [1].", a => [a[0], a.at(-1)]],
        [/^(?:await\s+)?([\w.>-]+)\((.*)\)$/, "Runs [0] with [1]."]
    ];

    /** Cuts the comment at the end of a line, but not a # or // inside text. */
    function withoutComment(line, language) {
        const signs = language === "sql" ? /(["'])(?:\\.|(?!\1).)*\1|--.*$/g : /^(python|ruby)$/.test(language) ? /(["'])(?:\\.|(?!\1).)*\1|#.*$/g : /(["'`])(?:\\.|(?!\1).)*\1|\/\/.*$/g;
        return line.replace(signs, m => /^(#|\/\/|--)/.test(m) ? "" : m);
    }

    /** "if (a > b) return a" as ["a > b", "return a"], or null when the question stands alone. */
    function afterBrackets(text) {
        const start = /^if\s*\(/.exec(text)?.[0].length;
        if (!start) return null;
        let open = 1, at = start;
        while (at < text.length && open) open += {"(": 1, ")": -1}[text[at++]] || 0;
        const rest = text.slice(at).trim();
        return /^(\w|\+\+|--)/.test(rest) ? [text.slice(start, at - 1), rest] : null;
    }

    /** ["Adds [1] to [0].", "total", "price"], or null when no rule fits. */
    function line(text, language) {
        const code = withoutComment(text, language).trim();
        if (!code) return text.trim() ? ["A note for people. The computer skips it."] : null;
        let clean = code.replace(/;$/, "").trim();
        const rules = language === "sql" ? SQL : CODE;
        // Date(int day) { in Java or C++ makes a new object.
        const made = /^(?:java|cpp|csharp)$/.test(language) && /^(?:public\s+)?[A-Z]\w*\((.*)\)\s*(?::.*)?\{/.exec(clean);
        if (made) return made[1] ? ["Runs when a new object is made. It gets [0].", made[1]] : ["Runs when a new object is made."];
        if (language !== "sql" && clean.length > 1) {
            clean = clean.replace(/^\}\s*(?=else|catch|finally|while)/, "").replace(/\s*\{$/, "").replace(language === "python" ? /:$/ : /$^/, "").trim() || clean;
const short = afterBrackets(clean);
            if (short) return ["If this is true: [0], it does this: [1].", ...short];
        }
        for (const [pattern, sentence, change] of rules) {
            const m = pattern.exec(clean);
            if (!m || rules === CODE && sentence.startsWith("Makes") && NOT_A_TYPE.test(clean)) continue;
            const values = m.slice(1).filter(v => v !== undefined).map(v => v.trim());
            if (/^(Runs the lines below only if this is true|Runs \[0\] with)/.test(sentence) && /^\(.*\)$/.test(values[0])) values[0] = values[0].slice(1, -1);
            const said = change ? change(values) : values;
            if (sentence === "Runs [0] with [1]." && !said[1]) return ["Runs [0].", said[0]];
            if (/It gets \[\d\]/.test(sentence) && !said.at(-1)) return ["Runs when a new object is made."];
            return [sentence, ...said];
        }
        return null;
    }

    return {line, program: (code, language) => code.split("\n").map(text => [text, line(text, language)])};
})();
if (typeof module !== "undefined") module.exports = C2JExplain;
