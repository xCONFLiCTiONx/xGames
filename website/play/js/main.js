import { DIFFICULTY_LIST, GameDifficulty } from './core/difficulty.js';
import { GameScoreStore } from './core/storage.js';
import { SynthAudioEngine } from './core/audio.js';
import { XColors, hexToRgba } from './core/palette.js';
import { PrismStackGame, drawCrystalBlock } from './games/prismStack.js';
import { NeonSerpentGame } from './games/neonSerpent.js';
import { PrismBreakerGame } from './games/prismBreaker.js';
import { CyberMazeGame } from './games/cyberMaze.js';
import { VoidInvadersGame } from './games/voidInvaders.js';
import { HexSweeperGame } from './games/hexSweeper.js';

const GAME_CLASSES = [
  PrismStackGame,
  NeonSerpentGame,
  PrismBreakerGame,
  CyberMazeGame,
  VoidInvadersGame,
  HexSweeperGame,
];

const store = new GameScoreStore();
const audio = new SynthAudioEngine(store);

// DOM references
const hubView = document.getElementById('hub-view');
const gameView = document.getElementById('game-view');
const hubGrid = document.getElementById('hub-grid');
const hubModeSubtitle = document.getElementById('hub-mode-subtitle');
const hubTotalRuns = document.getElementById('hub-total-runs');
const hubSoundBtn = document.getElementById('hub-sound-btn');
const hubSettingsBtn = document.getElementById('hub-settings-btn');

const gameBackBtn = document.getElementById('game-back-btn');
const gameTitleEl = document.getElementById('game-title');
const gameSubtitleEl = document.getElementById('game-subtitle');
const gameSoundBtn = document.getElementById('game-sound-btn');
const gamePauseBtn = document.getElementById('game-pause-btn');
const gameHudEl = document.getElementById('game-hud');
const controlsHintEl = document.getElementById('controls-hint');
const canvas = document.getElementById('game-canvas');
const ctx = canvas.getContext('2d');

const settingsDialog = document.getElementById('settings-dialog');
const pauseDialog = document.getElementById('pause-dialog');
const gameOverDialog = document.getElementById('gameover-dialog');

// Fallback light-dismiss for browsers without <dialog closedby="any"> (e.g. Safari)
if (!('closedBy' in HTMLDialogElement.prototype)) {
  const outside = (e, dlg) => {
    const r = dlg.getBoundingClientRect();
    return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
  };
  for (const dlg of document.querySelectorAll('dialog[closedby="any"]')) {
    let downOut = false;
    dlg.addEventListener('pointerdown', (e) => { downOut = outside(e, dlg); });
    dlg.addEventListener('pointerup', (e) => { if (downOut && outside(e, dlg)) dlg.close(); });
  }
}

let activeGame = null;
let activeGameClass = null;
let lastFrameTime = 0;
let elapsedSec = 0;
let hudSyncTimer = 0;
let pointerDown = false;

function syncSoundButtons() {
  const on = store.soundEnabled;
  for (const btn of [hubSoundBtn, gameSoundBtn]) {
    btn.textContent = on ? '🔊' : '🔇';
    btn.classList.toggle('active', on);
  }
}

function renderHub() {
  hubModeSubtitle.textContent = `CLASSIC GAMEPLAY · ${store.difficulty.label.toUpperCase()} MODE`;
  hubTotalRuns.textContent = `${store.getTotalPlays(GAME_CLASSES.map((G) => G.meta.id))} RUNS`;
  syncSoundButtons();

  hubGrid.innerHTML = '';
  for (const GameClass of GAME_CLASSES) {
    const m = GameClass.meta;
    const hi = store.getHighScore(m.id);
    const sec = store.getBestSecondary(m.id);
    const runs = store.getPlayCount(m.id);

    const card = document.createElement('article');
    card.className = 'game-card';
    card.innerHTML = `
      <div class="card-art">
        <canvas width="320" height="124" data-art="${m.id}"></canvas>
        <span class="card-badge"><span class="dot"></span>${m.badge}</span>
      </div>
      <h2 class="card-title">${m.title}</h2>
      <p class="card-insp" style="color:${m.accent}">REIMAGINES: ${m.classicInspiration}</p>
      <p class="card-desc">${m.tagline}</p>
      <div class="card-stats">
        <div class="mini-stat"><span class="k" style="color:${m.accent}">HIGH SCORE</span><span class="v">${hi}</span></div>
        <div class="mini-stat"><span class="k" style="color:${m.secondary}">${m.secondaryLabel}</span><span class="v">${sec}</span></div>
        <div class="mini-stat"><span class="k" style="color:${XColors.textMuted}">RUNS</span><span class="v">${runs}</span></div>
      </div>
      <button type="button" class="btn-primary">PLAY ${m.title}</button>
    `;
    card.querySelector('.btn-primary').addEventListener('click', () => launchGame(GameClass));
    hubGrid.appendChild(card);

    drawCardArt(card.querySelector('canvas'), m.id);
  }
}

function drawCardArt(cvs, id) {
  const c = cvs.getContext('2d');
  const w = cvs.width;
  const h = cvs.height;
  c.fillStyle = XColors.bgDeep;
  c.fillRect(0, 0, w, h);

  // Subtle grid dots
  c.fillStyle = hexToRgba(XColors.border, 0.45);
  for (let gx = 20; gx < w; gx += 20) {
    for (let gy = 20; gy < h; gy += 20) {
      c.beginPath(); c.arc(gx, gy, 1.1, 0, Math.PI * 2); c.fill();
    }
  }

  if (id === 'prism_stack') {
    const s = 22;
    drawCrystalBlock(c, w * 0.56, 22, s, 'L', 0, true);
    drawCrystalBlock(c, w * 0.56 - s, 22 + s, s, 'L', 0, true);
    drawCrystalBlock(c, w * 0.56, 22 + s, s, 'L', 0, true);
    drawCrystalBlock(c, w * 0.56 + s, 22 + s, s, 'L', 0, true);
    for (let i = 0; i < 4; i++) drawCrystalBlock(c, w * 0.44 + i * s, 80, s, 'I', 0, true);
  } else if (id === 'neon_serpent') {
    c.lineCap = 'round';
    c.strokeStyle = XColors.neonEmerald;
    c.lineWidth = 12;
    c.beginPath();
    c.moveTo(40, 74);
    c.bezierCurveTo(100, 26, 160, 105, 220, 56);
    c.stroke();
    c.fillStyle = XColors.accent;
    c.beginPath(); c.arc(268, 56, 9, 0, Math.PI * 2); c.fill();
    c.fillStyle = '#FFFFFF';
    c.beginPath(); c.arc(268, 56, 4, 0, Math.PI * 2); c.fill();
  } else if (id === 'prism_breaker') {
    const cols = [XColors.neonRose, XColors.accent, XColors.neonGold, XColors.neonEmerald, XColors.neonCyan];
    for (let i = 0; i < 5; i++) {
      c.fillStyle = cols[i];
      c.beginPath(); c.roundRect(28 + i * 54, 22, 46, 14, 4); c.fill();
    }
    c.fillStyle = XColors.neonCyan;
    c.beginPath(); c.arc(165, 68, 7, 0, Math.PI * 2); c.fill();
    c.beginPath(); c.roundRect(118, 98, 86, 11, 6); c.fill();
  } else if (id === 'cyber_maze') {
    c.strokeStyle = XColors.neonCobalt;
    c.lineWidth = 2.5;
    c.beginPath(); c.moveTo(0, 32); c.lineTo(w, 32); c.moveTo(0, 92); c.lineTo(w, 92); c.stroke();
    c.fillStyle = XColors.neonGold;
    c.beginPath(); c.moveTo(140, 62); c.arc(140, 62, 16, 0.45, Math.PI * 2 - 0.45); c.closePath(); c.fill();
    c.fillStyle = XColors.neonRose;
    c.beginPath(); c.arc(72, 62, 14, Math.PI, 0); c.lineTo(86, 76); c.lineTo(58, 76); c.closePath(); c.fill();
    for (let i = 0; i < 4; i++) {
      c.fillStyle = i === 3 ? XColors.neonGold : XColors.accentBright;
      c.beginPath(); c.arc(185 + i * 32, 62, i === 3 ? 7 : 3, 0, Math.PI * 2); c.fill();
    }
  } else if (id === 'void_invaders') {
    const cols = [XColors.neonViolet, XColors.neonRose, XColors.neonCyan];
    for (let i = 0; i < 5; i++) {
      c.fillStyle = cols[i % 3];
      const cx = 64 + i * 48;
      c.beginPath(); c.moveTo(cx, 24); c.lineTo(cx + 10, 38); c.lineTo(cx - 10, 38); c.closePath(); c.fill();
    }
    c.fillStyle = XColors.accent;
    c.beginPath(); c.moveTo(160, 88); c.lineTo(176, 108); c.lineTo(144, 108); c.closePath(); c.fill();
  } else if (id === 'hex_sweeper') {
    for (let r = 0; r < 3; r++) {
      for (let col = 0; col < 6; col++) {
        const x = 64 + col * 32;
        const y = 20 + r * 30;
        const isFlag = r === 1 && col === 4;
        const isOpen = r === 1 && col >= 1 && col <= 3;
        c.fillStyle = isFlag ? XColors.accentContainer : isOpen ? '#0E0E13' : '#22222B';
        c.strokeStyle = isFlag ? XColors.accent : isOpen ? XColors.neonCyan : XColors.border;
        c.lineWidth = 1.2;
        c.beginPath(); c.roundRect(x, y, 26, 24, 5); c.fill(); c.stroke();
      }
    }
  }
}

function launchGame(GameClass) {
  audio.unlock();
  activeGameClass = GameClass;
  const m = GameClass.meta;
  gameTitleEl.textContent = m.title;
  gameSubtitleEl.textContent = `${m.classicInspiration} · Reimagined`;
  gameSubtitleEl.style.color = m.accent;
  controlsHintEl.textContent = m.controlsHint;

  activeGame = new GameClass({
    store,
    audio,
    onGameOver: (summary) => showGameOver(m, summary),
  });

  hubView.classList.add('hidden');
  gameView.classList.remove('hidden');
  resizeCanvas();
  renderHud();
}

function exitToHub() {
  if (pauseDialog.open) pauseDialog.close();
  if (gameOverDialog.open) gameOverDialog.close();
  activeGame = null;
  activeGameClass = null;
  gameView.classList.add('hidden');
  hubView.classList.remove('hidden');
  renderHub();
}

function renderHud() {
  if (!activeGame) return;
  const hud = activeGame.getHud();
  gameHudEl.innerHTML = hud.pills
    .map((p) => `<div class="stat-pill"><span class="k" style="color:${p.color}">${p.label}</span><span class="v">${p.value}</span></div>`)
    .join('');
}

function resizeCanvas() {
  if (!activeGame) return;
  const rect = canvas.parentElement.getBoundingClientRect();
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  canvas.width = Math.max(1, Math.floor(rect.width * dpr));
  canvas.height = Math.max(1, Math.floor(rect.height * dpr));
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
}

// Difficulty selector builder
function renderDifficultyRow(container, descEl, onChange) {
  const current = store.difficulty;
  container.innerHTML = '';
  for (const diff of DIFFICULTY_LIST) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `diff-pill${diff.key === current.key ? ' selected' : ''}`;
    btn.textContent = diff.shortLabel;
    btn.addEventListener('click', () => {
      store.difficulty = diff;
      if (activeGame) activeGame.setDifficulty(diff);
      onChange(diff);
    });
    container.appendChild(btn);
  }
  descEl.textContent = current.description;
}

function openSettings() {
  const diffRow = document.getElementById('settings-diff-row');
  const diffDesc = document.getElementById('settings-diff-desc');
  const skillsBox = document.getElementById('settings-skills-box');
  const sfxBtn = document.getElementById('settings-sfx-btn');
  const hapBtn = document.getElementById('settings-haptics-btn');
  const resetBtn = document.getElementById('settings-reset-skills-btn');

  const refresh = () => {
    renderDifficultyRow(diffRow, diffDesc, refresh);
    const isProg = store.difficulty.key === GameDifficulty.PROGRESSIVE.key;
    skillsBox.classList.toggle('hidden', !isProg);
    resetBtn.classList.toggle('hidden', !isProg);
    if (isProg) {
      skillsBox.innerHTML = `<span class="field-label" style="color:${XColors.textMuted}">ADAPTIVE SKILL PER GAME</span>` +
        GAME_CLASSES.map((G) => {
          const rating = store.getSkillRating(G.meta.id);
          const tier = Math.floor(rating * 4) + 1;
          const pct = Math.round(rating * 100);
          return `<div class="skill-row"><span>${G.meta.title}</span><span class="mono" style="color:${G.meta.accent}">TIER ${tier} · ${pct}%</span></div>`;
        }).join('');
    }
    sfxBtn.textContent = store.soundEnabled ? 'SFX: ON' : 'SFX: OFF';
    sfxBtn.classList.toggle('active', store.soundEnabled);
    hapBtn.textContent = store.hapticsEnabled ? 'VIBRATION: ON' : 'VIBRATION: OFF';
    hapBtn.classList.toggle('active', store.hapticsEnabled);
    hubModeSubtitle.textContent = `CLASSIC GAMEPLAY · ${store.difficulty.label.toUpperCase()} MODE`;
    syncSoundButtons();
  };

  sfxBtn.onclick = () => { store.soundEnabled = !store.soundEnabled; refresh(); };
  hapBtn.onclick = () => { store.hapticsEnabled = !store.hapticsEnabled; refresh(); };
  resetBtn.onclick = () => { store.resetAllSkillRatings(GAME_CLASSES.map((G) => G.meta.id)); refresh(); };

  refresh();
  settingsDialog.showModal();
}

function openPause() {
  if (!activeGame || activeGame.isGameOver) return;
  activeGame.setPaused(true);
  document.getElementById('pause-title').textContent = activeGameClass.meta.title;
  const diffRow = document.getElementById('pause-diff-row');
  const diffDesc = document.getElementById('pause-diff-desc');
  const refresh = () => renderDifficultyRow(diffRow, diffDesc, refresh);
  refresh();
  if (!pauseDialog.open) pauseDialog.showModal();
}

function showGameOver(meta, summary) {
  document.getElementById('go-record-badge').classList.toggle('hidden', !summary.isNewRecord);
  document.getElementById('gameover-title').textContent = String(summary.score);
  document.getElementById('go-best-sub').textContent = `BEST ${summary.highScore} · ${meta.title}`;
  document.getElementById('go-stats-row').innerHTML = summary.stats
    .map(([k, v]) => `<div class="stat-pill"><span class="k" style="color:${meta.accent}">${k}</span><span class="v">${v}</span></div>`)
    .join('');
  if (!gameOverDialog.open) gameOverDialog.showModal();
}

// Wire header & dialog buttons
hubSoundBtn.addEventListener('click', () => { store.soundEnabled = !store.soundEnabled; syncSoundButtons(); });
gameSoundBtn.addEventListener('click', () => { store.soundEnabled = !store.soundEnabled; syncSoundButtons(); });
hubSettingsBtn.addEventListener('click', openSettings);
gameBackBtn.addEventListener('click', exitToHub);
gamePauseBtn.addEventListener('click', openPause);

pauseDialog.addEventListener('close', () => {
  pauseDialog.returnValue = '';
  if (activeGame && !activeGame.isGameOver) activeGame.setPaused(false);
});
document.getElementById('pause-resume-btn').addEventListener('click', () => pauseDialog.close());
document.getElementById('pause-restart-btn').addEventListener('click', () => {
  pauseDialog.close();
  if (activeGame) activeGame.reset();
});
document.getElementById('pause-exit-btn').addEventListener('click', exitToHub);

document.getElementById('go-again-btn').addEventListener('click', () => {
  gameOverDialog.close();
  if (activeGame) activeGame.reset();
});
document.getElementById('go-exit-btn').addEventListener('click', exitToHub);

// Keyboard & Pointer inputs
window.addEventListener('keydown', (e) => {
  if (!activeGame) return;
  if (e.code === 'Escape' || e.code === 'KeyP') {
    if (!pauseDialog.open && !gameOverDialog.open) {
      e.preventDefault();
      openPause();
    }
    return;
  }
  if (pauseDialog.open || gameOverDialog.open) return;
  if (['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Space'].includes(e.code)) {
    e.preventDefault();
  }
  audio.unlock();
  activeGame.onKeyDown?.(e.code);
});

window.addEventListener('keyup', (e) => {
  if (!activeGame || pauseDialog.open || gameOverDialog.open) return;
  activeGame.onKeyUp?.(e.code);
});

canvas.addEventListener('pointerdown', (e) => {
  if (!activeGame || pauseDialog.open || gameOverDialog.open) return;
  audio.unlock();
  pointerDown = true;
  const rect = canvas.getBoundingClientRect();
  activeGame.onPointerDown?.(e.clientX - rect.left, e.clientY - rect.top, e.button, rect);
});

canvas.addEventListener('pointermove', (e) => {
  if (!activeGame || pauseDialog.open || gameOverDialog.open) return;
  const rect = canvas.getBoundingClientRect();
  if (pointerDown || e.pointerType === 'mouse') {
    activeGame.onPointerMove?.(e.clientX - rect.left, e.clientY - rect.top, rect);
  }
});

window.addEventListener('pointerup', () => {
  if (!activeGame) return;
  if (pointerDown) {
    pointerDown = false;
    activeGame.onPointerUp?.();
  }
});

canvas.addEventListener('contextmenu', (e) => {
  e.preventDefault();
  if (!activeGame || pauseDialog.open || gameOverDialog.open) return;
  const rect = canvas.getBoundingClientRect();
  activeGame.onContextMenu?.(e.clientX - rect.left, e.clientY - rect.top, rect);
});

window.addEventListener('resize', resizeCanvas);

// 60/120fps main loop
function loop(ts) {
  if (!lastFrameTime) lastFrameTime = ts;
  const dt = Math.min(0.05, Math.max(0, (ts - lastFrameTime) / 1000));
  lastFrameTime = ts;
  elapsedSec += dt;

  if (activeGame) {
    activeGame.update(dt);
    const rect = canvas.getBoundingClientRect();
    ctx.clearRect(0, 0, rect.width, rect.height);
    activeGame.render(ctx, rect.width, rect.height, elapsedSec);

    hudSyncTimer += dt;
    if (hudSyncTimer >= 0.08) {
      hudSyncTimer = 0;
      renderHud();
    }
  }
  requestAnimationFrame(loop);
}

renderHub();
requestAnimationFrame(loop);
