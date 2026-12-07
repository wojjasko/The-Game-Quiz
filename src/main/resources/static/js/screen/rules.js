// "ZASADY" button (bottom right) and the rules card shown over the main screen. ASCII only (screen font).
import { h } from '../core/dom.js';

const STAGES = [
    ['Etap 1 - Tablica pytan', [
        'Plansza ma 4 kolumny (kategorie) i 4 rzedy. Im nizej, tym trudniejsze pytanie.',
        'Kafelek warty jest 5, 10, 15 lub 20 punktow - zalezy od rzedu.',
        'Druzyny odpowiadaja na zmiane. Poprawna odpowiedz = kafelek w kolorze druzyny i punkty od razu.',
        'Kazda druzyna ma wlasny zegar - 6 minut.',
        'Kazda druzyna ma 2 "steale" - pozwalaja przejac kafelek, o ktory walczy druzyna przeciwna.',
        'Pelna linia (rzad, kolumna lub przekatna) w jednym kolorze to bonus +5 punktow.',
        'Na koniec za niewykorzystany czas jest dodatkowy bonus punktow.']],
    ['Etap 2 - Co to za gra?', [
        'Na ekranie pojawia sie okladka gry, bardzo mocno rozmyta.',
        'Co chwile okladka robi sie ostrzejsza - sa trzy poziomy wyrazistosci.',
        'Kto pierwszy zgadnie, jak nazywa sie gra, wygrywa to pytanie.',
        'Na koncu prowadzacy odkrywa okladke i pokazuje prawidlowa nazwe gry.',
        'Jest 8 okladek. Kazda ma swojego zwyciezce: druzyne niebieska, czerwona albo nikogo.']],
    ['Etap 3 - Karty', [
        'Na stole lezy 10 kart z kategoriami. Prowadzacy otwiera jedna z nich.',
        'Pytanie ma cztery odpowiedzi: A, B, C i D - tylko jedna jest dobra.',
        'Poprawna odpowiedz daje punkty wg mnoznika druzyny. Na start to 15 punktow.',
        'Z kazda kolejna dobra odpowiedzia mnoznik rosnie o 5. Zla odpowiedz zeruje go do 15.',
        'Kazda druzyna ma jedno kolo ratunkowe 50:50 - znika wtedy 2 zle odpowiedzi.']],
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
