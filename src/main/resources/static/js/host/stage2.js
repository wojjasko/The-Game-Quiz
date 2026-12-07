// Host panel of stage 2: select a question, record who answered, unblur the cover.
import { h, role, ensureLayout } from '../core/dom.js';
import { OUTCOMES, OUTCOME_LABEL } from '../core/constants.js';

export function renderStage2Panel(root, host, ctx) {
  ensureLayout(root, 'stage2', (r) => r.append(
      h('section', { class: 'card' },
          h('h2', null, 'Etap 2 – Co to za gra?'),
          h('h3', null, '1. Wybór pytania'), h('div', { class: 'row', dataset: { role: 'questions' } }),
          h('p', { class: 'active-question' }, 'Poprawna odpowiedź: ', h('b', { class: 'correct-answer', dataset: { role: 'answer' } })),
          h('h3', null, '2. Kto odpowiedział na pytanie ', h('span', { dataset: { role: 'selected-label' } })),
          h('p', { class: 'muted' }, 'Punkty naliczają się same: poziom 1 = 20, poziom 2 = 15, poziom 3 = 10. Po wyborze okładka sama się odkryje po ok. 2 s. Najpierw ustaw poziom okładki (krok 3), potem kliknij, kto odpowiedział.'),
          h('div', { class: 'row', dataset: { role: 'outcomes' } }),
          h('h3', null, '3. Okładka (poziom odblurowania)'), h('div', { class: 'row', dataset: { role: 'levels' } }))));

  const s2 = host.game.stage2;
  const selected = s2.selectedQuestion;
  role(root, 'selected-label').textContent = String(selected);
  role(root, 'answer').textContent = host.stage2Questions[selected - 1].answer;

  role(root, 'questions').replaceChildren(...s2.outcomes.map((outcome, i) => {
    const number = i + 1;
    return h('button', { type: 'button', class: `btn q-btn status-${outcome}${number === selected ? ' active' : ''}`,
      dataset: { number }, onclick: () => ctx.run(ctx.api.selectQuestion(number)) }, `Pytanie ${number}`);
  }));

  const current = s2.outcomes[selected - 1];
  role(root, 'outcomes').replaceChildren(...OUTCOMES.map((outcome) =>
      h('button', { type: 'button', class: `btn q-btn status-${outcome}${outcome === current ? ' on' : ''}`,
        dataset: { outcome }, onclick: () => ctx.run(ctx.api.setOutcome(selected, outcome)) }, OUTCOME_LABEL[outcome])));

  const LEVELS = [[0, 'Ukryj'], [1, 'Poziom 1'], [2, 'Poziom 2'], [3, 'Poziom 3'], [4, 'ODKRYJ']];
  role(root, 'levels').replaceChildren(...LEVELS.map(([level, label]) =>
      h('button', { type: 'button', class: `btn q-btn${level === s2.level ? ' on' : ''}${level === 4 ? ' btn-ok' : ''}`,
        dataset: { level }, onclick: () => ctx.run(ctx.api.setLevel(level)) }, label)));
}
