function render() {
    const node = document.querySelector("main");
    const bytes = Uint8Array.from(atob(location.hash.slice(1)), c => c.charCodeAt(0));
    const text = new TextDecoder().decode(bytes);
    try {
        katex.render(text, node, { displayMode: true, trust: false, maxExpand: 500,
            maxSize: 12, throwOnError: true, output: "htmlAndMathml" });
    } catch {
        node.textContent = "请检查 LaTeX 语法  " + text;
    }
}
window.addEventListener("hashchange", render);
render();
