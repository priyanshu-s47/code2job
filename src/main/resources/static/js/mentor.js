(() => {
    const {$} = C2J;
    const ask = C2JAsk({board: $("#board")});

    // A question typed on another page.
    try {
        const waiting = sessionStorage.getItem("c2j-question");
        if (waiting) {
            sessionStorage.removeItem("c2j-question");
            ask(waiting);
        }
    } catch { /* storage is blocked, start empty */ }
})();
