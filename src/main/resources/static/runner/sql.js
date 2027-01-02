/* A small database (SQLite) in the browser. Every run starts with the same tables, so nothing can be broken. A course problem brings its own tables as input. */
const HOME = "https://cdn.jsdelivr.net/npm/sql.js@1.17.0/dist/";
importScripts(HOME + "sql-wasm.js");
const ready = initSqlJs({locateFile: file => HOME + file});
const TABLES = `
CREATE TABLE students (id INTEGER PRIMARY KEY, name TEXT, city TEXT, marks INTEGER);
INSERT INTO students VALUES (1,'Asha','Pune',91),(2,'Ravi','Delhi',67),(3,'Meera','Pune',78),(4,'John','Chennai',55),(5,'Zoya','Delhi',83);
CREATE TABLE payments (id INTEGER PRIMARY KEY, student_id INTEGER, amount INTEGER);
INSERT INTO payments VALUES (1,1,500),(2,1,300),(3,3,700),(4,5,200);`;

onmessage = async ({data}) => {
    let db;
    try {
        const SQL = await ready;
        db = new SQL.Database();
        db.run(data.input || TABLES);
        const tables = db.exec(data.code).map(t => ({columns: t.columns, rows: t.values.slice(0, 200)}));
        postMessage({text: tables.flatMap(t => t.rows.map(row => row.map(v => v ?? "NULL").join(" | "))).join("\n")});
        postMessage({done: true, ok: true, tables});
    } catch (error) {
        postMessage({done: true, ok: false, error: error.message});
    } finally {
        db?.close();
    }
};
