// Stage-2 buzzer for a joined player: one button, one press per question. The order is decided by the server.
import { h, toast } from '../core/dom.js';
import { buzz } from '../core/api.js';

let button = null;

function ensureButton() {
    if (button && globalThis.document.body.contains(button)) return button;
    button = h('button', { type: 'button', class: 'buzzer-btn', hidden: true }, 'ZGLASZAM SIE');
    globalThis.document.body.appendChild(button);
    return button;
}

/**
 * Shows the button for a joined player while a cover is blurred (levels 1..3), otherwise hides it.
 * `ctx.state.buzzed` remembers the question the player already pressed for (and his place).
 */
export function updateBuzzer(snap, ctx) {
    const btn = ensureButton();
    const stage2 = snap.phase === 'STAGE_2' ? snap.stage2 : null;
    const open = !!(stage2 && ctx.playerId && stage2.level >= 1 && stage2.level <= 3);
    btn.hidden = !open;
    if (!open) return;

    const mine = ctx.state.buzzed;
    if (mine && mine.question !== stage2.selectedQuestion) ctx.state.buzzed = null; // another question: free again
    const done = ctx.state.buzzed;
    btn.disabled = !!done;
    btn.classList.toggle('done', !!done);
    btn.textContent = done ? `ZGLOSZONO - MIEJSCE ${done.position}` : 'ZGLASZAM SIE';
    btn.onclick = async () => {
        if (ctx.state.buzzed) return;
        btn.disabled = true;
        try {
            const res = await buzz(snap.code, ctx.playerId);
            ctx.state.buzzed = { question: stage2.selectedQuestion, position: res.position };
        } catch (e) {
            if (/already pressed/.test(e.message)) {
                ctx.state.buzzed = { question: stage2.selectedQuestion, position: '?' };
            } else if (/Player not found/.test(e.message)) {
                ctx.forget();
                toast('Nie ma Cie juz w tej grze - dolacz ponownie.');
            } else {
                btn.disabled = false;
                toast(e.message);
            }
        }
        updateBuzzer(snap, ctx);
    };
}
