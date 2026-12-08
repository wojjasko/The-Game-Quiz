// "ZASADY" button (bottom right) and the rules card shown over the main screen. The card uses Exo 2 (Polish letters).
import { h } from '../core/dom.js';

const STAGES = [
    ['Etap 1 – Tablica pytań', [
        'Drużyny na przemian wybierają pola z tablicy 4×4, na które chcą odpowiadać.',
        'Kolumny to kategorie pytań, a wiersze to trudność i punktacja: 5 pkt to najłatwiejsze pytania, 20 pkt – najtrudniejsze.',
        'Każda drużyna ma 6 minut na cały etap i sama decyduje, jak je rozłoży.',
        'Czas płynie od chwili, gdy prowadzący przeczyta pytanie, do odpowiedzi drużyny.',
        'Każde 15 niewykorzystanych sekund to 5 punktów – w ten sposób można zdobyć maksymalnie 40 pkt (za 2 minuty).',
        'Poprawna odpowiedź daje drużynie punkty z danego pola.',
        'Każda drużyna ma 2 steale: może przejąć pytanie przeciwnika, jeśli ten odpowiedział na nie błędnie.',
        'Stealować można tylko pytania za minimum 10 pkt (nie te za 5). Poprawna odpowiedź przy stealu to zawsze 10 pkt.',
        'Połączenie 3 pól swojej drużyny w jednej linii (poziomo, pionowo lub ukośnie) daje dodatkowe 10 pkt za każde takie połączenie.']],
    ['Etap 2 – Co to za gra?', [
        'Zadanie: odgadnąć 8 gier na podstawie ich okładek.',
        'Okładka ma 3 poziomy zablurowania. Poziom 1 jest zablurowany najmocniej – poprawna odpowiedź daje tu najwięcej: 20 pkt.',
        'Poziom 2 jest zablurowany słabiej: 15 pkt. Poziom 3 – najsłabiej: 10 pkt.',
        'Każdy poziom trwa 10 sekund.',
        'Aby odpowiedzieć, jeden gracz z drużyny musi się zgłosić. Nie może się wtedy konsultować – głos ma tylko on i tylko on odpowiada.',
        'Każda drużyna może odpowiadać tylko raz na daną grę. Jeśli kolega z drużyny odpowie błędnie, ta drużyna nie zgaduje już tej gry.',
        'Po odpowiedzi okładka sama się odkrywa i pojawia się nazwa gry.']],
    ['Etap 3 – Karty', [
        'Drużyny mają przed sobą 10 kart z kategoriami.',
        'Na początku etapu każda drużyna może (ale nie musi) wybrać 1 kartę, którą wymieni na inną, wylosowaną.',
        'Po wybraniu karty na ekranie pojawia się pytanie z tej kategorii: ma 4 odpowiedzi (A, B, C, D), a tylko jedna jest poprawna.',
        'Pierwsza poprawna odpowiedź drużyny daje 15 pkt, a każda kolejna jest warta o 5 pkt więcej (20, 25…).',
        'Błędna odpowiedź cofa wartość do początkowych 15 pkt.',
        'Każda drużyna ma jedno koło ratunkowe 50/50, które odrzuca dwie błędne odpowiedzi.']],
    ['Wygrywa', [
        'Drużyna z największą liczbą punktów po trzech etapach. Powodzenia!']],
];

function buildCard(close) {
    return h('div', { class: 'rules-card', role: 'dialog', 'aria-label': 'Zasady gry' },
        h('h2', null, 'ZASADY GRY'),
        h('div', { class: 'rules-body' }, ...STAGES.map(([title, lines]) =>
            h('section', null, h('h3', null, title), h('ul', null, ...lines.map((l) => h('li', null, l)))))),
        h('button', { type: 'button', class: 'rules-close', onclick: close }, 'ZAMKNIJ'));
}

/** Adds the button and the (initially hidden) overlay. Safe to call more than once. */
export function installRules() {
    const doc = globalThis.document;
    if (doc.querySelector('.rules-toggle')) return;
    const overlay = h('div', { class: 'rules-overlay', hidden: true });
    const close = () => { overlay.hidden = true; };
    const open = () => { overlay.replaceChildren(buildCard(close)); overlay.hidden = false; };
    overlay.addEventListener('click', (e) => { if (e.target === overlay) close(); });
    doc.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); });
    doc.body.append(overlay, h('button', { type: 'button', class: 'rules-toggle', onclick: open }, 'ZASADY'));
}
