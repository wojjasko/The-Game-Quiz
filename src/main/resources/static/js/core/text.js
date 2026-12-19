// The projector font (Orbitron) has no Polish letters, so everything shown on the player screen is
// folded to plain ASCII: ą -> a, ł -> l, ... The data files can keep proper Polish spelling.

/** Removes diacritics: "Wiedźmin Łódź" -> "Wiedzmin Lodz". */
export function plain(value) {
    return String(value ?? '')
        .normalize('NFD')
        .replace(/[̀-ͯ]/g, '')
        .replace(/ł/g, 'l')
        .replace(/Ł/g, 'L');
}

/**
 * Shrinks the font of {@code el} (in 0.5px steps, down to {@code minPx}) until its widest line fits,
 * so a long word is never broken in the middle. Call it after the element is in the DOM.
 */
export function fitText(el, maxPx, minPx) {
    if (!el || !el.isConnected) {
        return;
    }
    const style = getComputedStyle(el);
    const available = el.clientWidth - parseFloat(style.paddingLeft) - parseFloat(style.paddingRight);
    if (available <= 0) {
        return;
    }
    const range = document.createRange();
    range.selectNodeContents(el);
    let size = maxPx;
    el.style.fontSize = size + 'px';
    while (size > minPx && range.getBoundingClientRect().width > available + 0.5) {
        size -= 0.5;
        el.style.fontSize = size + 'px';
    }
}

/** Runs {@code fn} now and again once web fonts are loaded (their metrics change the text width). */
export function afterFonts(fn) {
    fn();
    if (document.fonts && document.fonts.ready) {
        document.fonts.ready.then(fn);
    }
}
