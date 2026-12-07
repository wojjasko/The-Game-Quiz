import { plain } from '../core/text.js';
import { h, role, ensureLayout, protectMedia } from '../core/dom.js';

function build(root) {
  root.append(h('div', { class: 'stage2 stage-container' },
      h('div', { class: 'numbers-nav', dataset: { role: 'nav' } }),
      h('div', { class: 'cover-frame', dataset: { role: 'frame' } },
          h('div', { class: 'cover-placeholder', dataset: { role: 'placeholder' } }, '?'),
          h('div', { class: 'cover-img', dataset: { role: 'cover' } })),
      h('div', { class: 'level-dots', dataset: { role: 'dots' } },
          ...[1, 2, 3].map((n) => h('span', { class: 'dot', dataset: { dot: n } }))),
      h('div', { class: 'cover-points', dataset: { role: 'points' } }),
      h('div', { class: 'game-name', dataset: { role: 'name' } })));
}

export function renderStage2(root, stage2) {
  ensureLayout(root, 'stage2', build);
  const nav = role(root, 'nav');
  nav.replaceChildren(...Array.from({ length: 8 }, (_, i) => {
    const n = i + 1;
    const outcome = stage2.outcomes[i] || 'PENDING';
    return h('div', {
      class: `num-btn status-${outcome}${stage2.selectedQuestion === n ? ' active' : ''}`,
      dataset: { number: n, outcome },
    }, n);
  }));

  const level = stage2.level || 0;
  const frame = role(root, 'frame');
  frame.classList.toggle('revealed', level >= 4);
  role(root, 'placeholder').classList.toggle('hidden', level > 0);

  // Crossfade: a new layer is added on top and the old ones are removed once it has loaded.
  const cover = role(root, 'cover');
  const url = stage2.coverUrl || '';
  if (cover.dataset.url !== url) {
    cover.dataset.url = url;
    if (!url) {
      cover.replaceChildren();
    } else {
      const img = protectMedia(h('img', { class: 'layer', alt: '' }));
      img.onload = () => {
        img.classList.add('in');
        setTimeout(() => {
          Array.from(cover.children).filter((c) => c !== img).forEach((c) => c.remove());
        }, 700);
      };
      img.onerror = () => { cover.dataset.url = ''; };
      img.src = url;
      cover.append(img);
    }
  }

  root.querySelectorAll('.dot').forEach((dot) => {
    dot.classList.toggle('on', Number(dot.dataset.dot) <= level);
  });
  const points = role(root, 'points');
  points.textContent = stage2.points > 0 ? `${stage2.points} PKT` : '';
  const name = role(root, 'name');
  const answer = plain(stage2.answer || '');
  if (name.textContent !== answer) name.textContent = answer;
  name.classList.toggle('show', !!answer);
}
