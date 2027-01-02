"""Helper of check.js. Runs the Python and SQL answers. stdin: {"python": [{code, tests}], "sql": [{setup, code, after}]}"""
import io, json, sqlite3, sys, traceback


def python(job):
    results, real = [], (sys.stdin, sys.stdout)
    for given, _ in job["tests"]:
        sys.stdin, sys.stdout = io.StringIO(given + "\n"), io.StringIO()
        error = ""
        try:
            exec(compile(job["code"], "your_code.py", "exec"), {"__name__": "__main__"})
        except SystemExit:
            pass
        except BaseException:
            error = traceback.format_exc(limit=-1)
        printed = sys.stdout.getvalue()
        sys.stdin, sys.stdout = real
        results.append([printed, error])
    return results


def sql(job):
    shop = sqlite3.connect(":memory:")
    shop.executescript(job["setup"])
    rows, part = [], ""
    for piece in job["code"].split(";"):
        part += piece + ";"
        if sqlite3.complete_statement(part) and part.strip(" ;\n"):
            rows, part = shop.execute(part).fetchall(), ""
    return [list(row) for row in (shop.execute(job["after"]).fetchall() if job["after"] else rows)]


work = json.load(sys.stdin)
print(json.dumps({"python": [python(j) for j in work["python"]], "sql": [sql(j) for j in work["sql"]]}))
