// Game output on its way to the window. A starting game prints thousands of lines; sending each one on its own
// keeps both processes busy exactly while the game needs the processor, so they go in small batches.
const BATCH_MS = 100;
/** The window keeps this many lines (MAX_LOG_LINES in renderer/app.js); more in one batch would be thrown away. */
const MAX_LINES = 2000;

/** { add(line), flush() }: send(lines) gets every line in order, at most once per BATCH_MS. */
function logBatcher(send, { wait = BATCH_MS } = {}) {
  let lines = [];
  let timer = null;
  const flush = () => {
    clearTimeout(timer);
    timer = null;
    if (!lines.length) return;
    const batch = lines;
    lines = [];
    send(batch.length > MAX_LINES ? batch.slice(-MAX_LINES) : batch);
  };
  return {
    add(line) {
      lines.push(line);
      if (!timer) timer = setTimeout(flush, wait);
    },
    flush,
  };
}

module.exports = { logBatcher };
