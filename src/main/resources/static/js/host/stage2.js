// Host panel of stage 2: select a question, record who answered, unblur the cover.
import { h, role, ensureLayout } from '../core/dom.js';
import { OUTCOMES, OUTCOME_LABEL, TEAMS, TEAM_LABEL } from '../core/constants.js';

export function renderStage2Panel(root, host, ctx) {
  ensureLayout(root, 'stage2', (r) => r.append(
      h('section', { class: 'card' },
          h('h2', null, 'Etap 2 – Co to za gra?'),
          h('h3', null, '1. Wybór pytania'), h('div', { class: 'row', dataset: { role: 'questions' } }),
          h('p', { class: 'active-question' }, 'Poprawna odpowiedź: ', h('b', { class: 'correct-answer', dataset: { role: 'answer' } })),
          h('h3', null, '2. Kto odpowiedział na pytanie ', h('span', { dataset: { role: 'selected-label' } })),
          h('p', { class: 'muted' }, 'Punkty naliczają się same: poziom 1 = 20, poziom 2 = 15, poziom 3 = 10. Po wyborze okładka sama się odkryje po ok. 2 s. Najpierw ustaw poziom okładki (krok 3), potem kliknij, kto odpowiedział.'),
          h('div', { class: 'row', dataset: { role: 'outcomes' } }),
          h('h3', null, '3. Okładka (poziom odblurowania)'), h('div', { class: 'row', dataset: { role: 'levels' } }),
          h('h3', null, '4. Zgłoszenia graczy'),
          h('p', { class: 'muted' }, 'Kolejność zgłoszeń wg serwera (lista czyści się przy zmianie pytania). Po błędnej odpowiedzi możesz zablokować drużynę – jej gracze nie zgłoszą się już do tej gry.'),
          h('ol', { class: 'buzz-list', dataset: { role: 'buzzes' } }),
          h('div', { class: 'row', dataset: { role: 'buzz-actions' } }))));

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

  const buzzes = host.stage2Buzzes || [];
  role(root, 'buzzes').replaceChildren(...(buzzes.length
      ? buzzes.map((b) => h('li', null, `${b.playerName} (${TEAM_LABEL[b.team]})`,
          h('span', { class: 'muted' }, b.position === 1 ? '  – pierwszy' : `  +${(b.offsetMillis / 1000).toFixed(2)} s`)))
      : [h('li', { class: 'muted' }, 'Brak zgłoszeń.')]));
  const blocked = s2.blockedTeams || [];
  role(root, 'buzz-actions').replaceChildren(
      ...TEAMS.map((team) => {
        const isBlocked = blocked.includes(team);
        return h('button', { type: 'button', class: `btn q-btn${isBlocked ? ' on' : ''}`,
              onclick: () => ctx.run(ctx.api.blockTeam(team, !isBlocked)) },
            `${isBlocked ? 'Odblokuj' : 'Zablokuj'}: ${TEAM_LABEL[team]}`);
      }),
      h('button', { type: 'button', class: 'btn q-btn', onclick: () => ctx.run(ctx.api.clearBuzzer()) }, 'Wyczyść listę'));
}
