// Short sound effects triggered by changes between two consecutive game snapshots.
// The server sends no "events": the screen compares the previous snapshot with the new one (detectEvents)
// and plays the matching file from media/sounds. Nothing is played for the first snapshot of a visit.
import { isSoundReady } from './sound.js';

export const EFFECT_FILES = {
  join: 'player-join-lobby',
  reveal: 'question-reveal',
  correct: 'player-correct-answer',
  wrong: 'player-wrong-answer',
  steal: 'steal-used',
  sweep: 'small-sweep-transition',
  outOfTime: 'out-of-time',
  stage: 'change-etap',
  line: 'three-in-order',
  fifty: 'two-answers-out',
  timerStart: 'timer-starts',
};
const VOLUME = 0.7;
/** Stage-1 texts that are not a question (see Stage1State.IDLE_PROMPT / RESET_PROMPT). */
const NO_QUESTION_TEXTS = new Set(['Wybierz kafelek, aby wyświetlić pytanie.', 'Plansza zresetowana. Wybierz kafelek.']);
const TAKEN = new Set(['BLUE', 'RED', 'BLUE_STEAL', 'RED_STEAL']);
const PRIORITY = ['stage', 'line', 'steal', 'correct', 'wrong', 'fifty', 'sweep', 'reveal', 'join'];
/** The "out of time" sound (5 s long) starts when this many seconds are left. */
const OUT_OF_TIME_SECONDS = 4;

const cache = new Map();

function playerCount(snap) {
  return Object.values(snap.teams || {}).reduce((sum, team) => sum + (team.players || []).length, 0);
}

function stage1Events(prev, next, events) {
  for (const team of Object.keys(next.steals || {})) {
    if ((next.steals[team] ?? 0) < (prev.steals[team] ?? 0)) events.add('steal');
  }
  next.board.forEach((row, r) => row.forEach((status, c) => {
    const before = prev.board[r] && prev.board[r][c];
    if (before === status) return;
    if (TAKEN.has(status)) events.add('correct');
    else if (status === 'INCORRECT') events.add('wrong');
  }));
  if ((next.completedLines || []).length > (prev.completedLines || []).length) events.add('line');
  const key = [next.question, next.imageUrl, next.soundUrl].join('|');
  const before = [prev.question, prev.imageUrl, prev.soundUrl].join('|');
  if (key !== before && next.question && !NO_QUESTION_TEXTS.has(next.question)) events.add('reveal');
}

function stage2Events(prev, next, events) {
  if (prev.selectedQuestion === next.selectedQuestion && prev.level !== next.level) {
    if (next.level === 1 && prev.level === 0) events.add('reveal'); // the first blurred cover appears
    else if (next.level >= 1 && next.level <= 3) events.add('sweep'); // blur changes
    else if (next.level === 4) {
      // Nobody answered (an answer has its own sound): the cover is revealed on its own.
      const outcome = next.outcomes[next.selectedQuestion - 1];
      if (outcome !== 'BLUE' && outcome !== 'RED') events.add('stage');
    }
  }
  next.outcomes.forEach((outcome, i) => {
    if (outcome !== prev.outcomes[i] && (outcome === 'BLUE' || outcome === 'RED')) events.add('correct');
  });
}

function stage3Events(prev, next, events) {
  if (!prev.question && next.question) events.add('reveal');
  const before = new Map(prev.table.map((card) => [card.id, card.result]));
  const swappedBefore = new Set(prev.table.filter((card) => card.swapped).map((card) => card.id));
  for (const team of Object.keys(next.lifelineUsed || {})) {
    if (next.lifelineUsed[team] && !(prev.lifelineUsed || {})[team]) events.add('fifty');
  }
  for (const card of next.table) {
    if (card.swapped && !swappedBefore.has(card.id)) events.add('sweep');
    if (!before.has(card.id) || before.get(card.id) === card.result) continue;
    if (card.result.endsWith('_CORRECT')) events.add('correct');
    else if (card.result.endsWith('_WRONG')) events.add('wrong');
  }
}

/** @return the effect names (keys of EFFECT_FILES) that the change from `prev` to `next` calls for, most important first */
export function detectEvents(prev, next) {
  const events = new Set();
  if (!prev || !next) return [];
  if (prev.phase !== next.phase) return next.phase === 'LOBBY' ? [] : ['stage'];
  if (next.phase === 'LOBBY' && playerCount(next) > playerCount(prev)) events.add('join');
  if (next.phase === 'STAGE_1' && prev.stage1 && next.stage1) stage1Events(prev.stage1, next.stage1, events);
  if (next.phase === 'STAGE_2' && prev.stage2 && next.stage2) stage2Events(prev.stage2, next.stage2, events);
  if (next.phase === 'STAGE_3' && prev.stage3 && next.stage3) stage3Events(prev.stage3, next.stage3, events);
  return PRIORITY.filter((name) => events.has(name));
}

/**
 * Timer sounds, from a map `{BLUE: {remainingSeconds, running}, RED: ...}` (the timers topic and the snapshots
 * carry the same shape, so `state.prevTimers` is shared). @return the effect names to play
 */
export function detectTimerEvents(prev, next) {
  const events = [];
  if (!prev || !next) return events;
  for (const team of Object.keys(next)) {
    const before = prev[team];
    const now = next[team];
    if (!before || !now) continue;
    if (!before.running && now.running) events.push('timerStart');
    if (now.running && before.remainingSeconds > OUT_OF_TIME_SECONDS
        && now.remainingSeconds <= OUT_OF_TIME_SECONDS && now.remainingSeconds > 0) events.push('outOfTime');
  }
  return events;
}

/** Plays the timer sounds for a new timers map and stops the "out of time" sound when no timer is in its last seconds. */
export function playTimerEffects(state, timers) {
  const events = detectTimerEvents(state.prevTimers, timers);
  state.prevTimers = timers;
  const urgent = Object.values(timers || {}).some((t) => t.running && t.remainingSeconds <= OUT_OF_TIME_SECONDS && t.remainingSeconds > 0);
  if (!urgent) stopEffect('outOfTime');
  events.forEach(playEffect);
}

function stopEffect(name) {
  const audio = cache.get(name);
  if (audio && !audio.paused) {
    audio.pause();
    try { audio.currentTime = 0; } catch { /* ignore */ }
  }
}

export function playEffect(name) {
  if (!isSoundReady() || !EFFECT_FILES[name]) return;
  let audio = cache.get(name);
  if (!audio) {
    audio = new globalThis.Audio(`/media/sounds/${EFFECT_FILES[name]}.wav`);
    audio.preload = 'auto';
    audio.volume = VOLUME;
    cache.set(name, audio);
  }
  try { audio.currentTime = 0; } catch { /* not loaded yet */ }
  const result = audio.play();
  if (result && typeof result.catch === 'function') result.catch(() => { /* blocked or interrupted */ });
}

/**
 * Plays the effect of a change. Only the most important one is played (verdicts first), so sounds do not pile up.
 */
export function playEffectsFor(prev, next) {
  const events = detectEvents(prev, next);
  if (events.length) playEffect(events[0]);
}
