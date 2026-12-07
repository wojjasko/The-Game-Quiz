// "ZASADY" button (bottom right) and the rules card shown over the main screen. ASCII only (screen font).
import { h } from '../core/dom.js';

const STAGES = [
    ['Etap 1 - Matryca pytan', [
        'Druzyny na przemian wybieraja pola z tablicy 4x4, na ktore chca odpowiadac.',
        'Kolumny to kategorie pytan, a wiersze to trudnosc i punktacja: 5 pkt to najlatwiejsze pytania, 20 pkt - najtrudniejsze.',
        'Kazda druzyna ma 6 minut na caly etap i sama decyduje, jak je rozlozy.',
        'Czas plynie od chwili, gdy prowadzacy przeczyta pytanie, do odpowiedzi druzyny.',
        'Kazde 15 niewykorzystanych sekund to 5 punktow - mozna w ten sposob zdobyc maksymalnie 40 pkt (za 2 minuty).',
        'Poprawna odpowiedz daje druzynie punkty z danego pola.',
        'Kazda druzyna ma 2 steale: moze przejac pytanie przeciwnika, jesli ten odpowiedzial na nie blednie.',
        'Stealowac mozna tylko pytania za minimum 10 pkt (nie te za 5). Poprawna odpowiedz przy stealu to zawsze 10 pkt.',
        'Polaczenie 3 pol swojej druzyny w jednej linii (poziomo, pionowo lub ukosnie) daje dodatkowe 10 pkt za kazde takie polaczenie.']],
    ['Etap 2 - Co to za gra?', [
        'Zadanie: odgadnac 8 gier na podstawie ich okladek.',
        'Okladka ma 3 poziomy zablurowania. Poziom 1 jest zablurowany najmocniej - poprawna odpowiedz daje tu najwiecej: 20 pkt.',
        'Poziom 2 jest zablurowany slabiej: 15 pkt. Poziom 3 - najslabiej: 10 pkt.',
        'Kazdy poziom trwa 10 sekund.',
        'Aby odpowiedziec, jeden gracz z druzyny musi sie zglosic. Nie moze sie wtedy konsultowac - glos ma tylko on i tylko on odpowiada.',
        'Kazda druzyna moze zgadywac tylko raz wybrana gre. Jesli kolega z druzyny odpowie blednie, ta druzyna nie zgaduje juz tej gry.',
        'Po odpowiedzi okladka sama sie odkrywa i pojawia sie nazwa gry.']],
    ['Etap 3 - Karty', [
        'Druzyny maja przed soba 10 kart z kategoriami.',
        'Na poczatku etapu kazda druzyna moze (ale nie musi) wybrac 1 karte, ktora wymieni na inna, wylosowana.',
        'Po wybraniu karty na ekranie pojawia sie pytanie z tej kategorii: ma 4 odpowiedzi (A, B, C, D), a tylko jedna jest poprawna.',
        'Pierwsza poprawna odpowiedz druzyny daje 15 pkt, a kazda kolejna jest warta o 5 pkt wiecej (20, 25...).',
        'Bledna odpowiedz cofa wartosc do poczatkowych 15 pkt.',
        'Kazda druzyna ma jedno kolo ratunkowe 50/50, ktore odrzuca dwie bledne odpowiedzi.']],
    ['Wygrywa', [
        'Druzyna z najwieksza liczba punktow po trzech etapach. Powodzenia!']],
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
