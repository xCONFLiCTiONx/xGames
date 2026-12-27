import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba, lerpColor } from '../core/palette.js';

const DIRS = {
  UP: { dx: 0, dy: -1 },
  DOWN: { dx: 0, dy: 1 },
  LEFT: { dx: -1, dy: 0 },
  RIGHT: { dx: 1, dy: 0 },
};

function isOpposite(a, b) {
  return a.dx + b.dx === 0 && a.dy + b.dy === 0;
}

export class NeonSerpentGame {
  static meta = {
    id: 'neon_serpent',
    title: 'NEON SERPENT',
    classicInspiration: 'Classic Snake',
    tagline: 'Exact grid-based Snake reimagined as a 120fps bioluminescent plasma ribbon with magnetic pulse orbs, digest waves & overdrive bonuses.',
    accent: XColors.neonEmerald,
    secondary: XColors.neonCyan,
    badge: 'PLAYABLE · #02',
    secondaryLabel: 'BEST LENGTH',
    controlsHint: 'Arrow Keys / WASD or Swipe anywhere to steer · Grab Golden Overdrive Orbs',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.cols = 18;
    this.rows = 24;
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(NeonSerpentGame.meta.id);
    this.drag = null;
    this.reset();
  }

  setDifficulty(diff) {
    this.difficulty = diff;
  }

  setPaused(p) {
    if (!this.isGameOver) this.isPaused = p;
  }

  reset() {
    const sx = Math.floor(this.cols / 2);
    const sy = Math.floor(this.rows / 2);
    this.segments = [];
    this.prevSegments = [];
    for (let i = 0; i < 4; i++) {
      this.segments.push({ x: sx - i, y: sy });
      this.prevSegments.push({ x: sx - i, y: sy });
    }
    this.dir = DIRS.RIGHT;
    this.turnQueue = [];
    this.score = 0;
    this.orbsEaten = 0;
    this.speedTier = 1;
    this.streak = 0;
    this.maxStreak = 0;
    this.isGameOver = false;
    this.isPaused = false;
    this.hasStarted = false;
    this.stepAccum = 0;
    this.stepProgress = 1;
    this.pendingGrowth = 0;
    this.bonusOrb = null;
    this.timeSinceEat = 0;
    this.digestWave = 1.5;
    this.fx.clear();
    this.#spawnFood();
  }

  queueDir(next) {
    if (this.isGameOver || this.isPaused) return;
    if (!this.hasStarted) {
      if (isOpposite(next, this.dir)) return;
      this.hasStarted = true;
    }
    const ref = this.turnQueue.length ? this.turnQueue[this.turnQueue.length - 1] : this.dir;
    if (next === ref || isOpposite(next, ref)) return;
    if (this.turnQueue.length < 2) this.turnQueue.push(next);
  }

  #stepInterval() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.max(0.098, 0.200 - this.orbsEaten * 0.0014);
    if (k === 'normal') return Math.max(0.062, 0.148 - this.orbsEaten * 0.0022);
    if (k === 'hard') return Math.max(0.052, 0.108 - this.orbsEaten * 0.0020);
    const base = 0.188 - this.skillRating * 0.028;
    return Math.max(0.068, base - this.orbsEaten * 0.0018);
  }

  #findFree(extra) {
    const occ = new Set(this.segments.map((s) => `${s.x},${s.y}`));
    if (extra) occ.add(`${extra.x},${extra.y}`);
    for (let i = 0; i < 40; i++) {
      const x = Math.floor(Math.random() * this.cols);
      const y = Math.floor(Math.random() * this.rows);
      if (!occ.has(`${x},${y}`)) return { x, y };
    }
    for (let y = 0; y < this.rows; y++) {
      for (let x = 0; x < this.cols; x++) {
        if (!occ.has(`${x},${y}`)) return { x, y };
      }
    }
    return null;
  }

  #spawnFood() {
    const f = this.#findFree(this.bonusOrb?.pos);
    if (f) this.food = f;
  }

  #spawnBonus() {
    const pos = this.#findFree(this.food);
    if (!pos) return;
    const k = this.difficulty.key;
    const dur = k === 'easy' ? 9.5 : k === 'normal' ? 6.5 : k === 'hard' ? 5.0 : 8.5 - this.skillRating * 1.5;
    this.bonusOrb = { pos, time: dur, max: dur };
    this.host.audio.playHold();
    this.fx.emitShockwave(pos.x + 0.5, pos.y + 0.5, 4.2, XColors.neonGold);
  }

  #step() {
    if (this.turnQueue.length) {
      const nd = this.turnQueue.shift();
      if (!isOpposite(nd, this.dir)) {
        this.dir = nd;
        this.host.audio.playMove();
      }
    }
    const head = this.segments[0];
    const next = { x: head.x + this.dir.dx, y: head.y + this.dir.dy };
    if (next.x < 0 || next.x >= this.cols || next.y < 0 || next.y >= this.rows) {
      this.#crash(head);
      return;
    }
    const checkLen = this.pendingGrowth > 0 ? this.segments.length : this.segments.length - 1;
    for (let i = 0; i < checkLen; i++) {
      if (this.segments[i].x === next.x && this.segments[i].y === next.y) {
        this.#crash(next);
        return;
      }
    }

    this.prevSegments = this.segments.map((s) => ({ ...s }));
    this.segments.unshift(next);
    if (this.pendingGrowth > 0) {
      this.pendingGrowth--;
      this.prevSegments.push({ ...this.prevSegments[this.prevSegments.length - 1] });
    } else {
      this.segments.pop();
    }

    if (next.x === this.food.x && next.y === this.food.y) {
      this.orbsEaten++;
      this.pendingGrowth++;
      this.streak = this.timeSinceEat <= 4.2 ? this.streak + 1 : 1;
      if (this.streak > this.maxStreak) this.maxStreak = this.streak;
      this.timeSinceEat = 0;
      this.digestWave = 0;
      const pts = 100 + Math.max(0, this.streak - 1) * 25;
      this.score += pts;

      const tier = Math.floor(this.orbsEaten / 6) + 1;
      if (tier > this.speedTier) {
        this.speedTier = tier;
        this.host.audio.playLevelUp();
        this.fx.emitCallout(`SPEED TIER ${tier}`, 'VELOCITY UP', this.cols * 0.5, 5.5, XColors.neonCyan);
      }

      this.host.audio.playLineClear(1, this.streak);
      this.fx.emitBurst(next.x + 0.5, next.y + 0.5, XColors.accent, 16, 8.5);
      this.fx.emitShockwave(next.x + 0.5, next.y + 0.5, 3.8, XColors.neonEmerald);
      this.fx.emitCallout(
        this.streak >= 3 ? `STREAK x${this.streak}` : `+${pts}`,
        this.streak >= 3 ? `+${pts}` : null,
        Math.max(3, Math.min(this.cols - 3, next.x + 0.5)),
        Math.max(3, Math.min(this.rows - 3, next.y + 0.5)),
        this.streak >= 3 ? XColors.neonEmerald : XColors.accentBright
      );

      this.#spawnFood();
      if (this.orbsEaten % 5 === 0 && !this.bonusOrb) this.#spawnBonus();
    }

    if (this.bonusOrb && next.x === this.bonusOrb.pos.x && next.y === this.bonusOrb.pos.y) {
      const pts = 300 + Math.round((this.bonusOrb.time / this.bonusOrb.max) * 250);
      this.bonusOrb = null;
      this.pendingGrowth++;
      this.streak++;
      if (this.streak > this.maxStreak) this.maxStreak = this.streak;
      this.timeSinceEat = 0;
      this.digestWave = 0;
      this.score += pts;
      this.host.audio.playLineClear(4, this.streak);
      this.fx.triggerShake(0.9);
      this.fx.triggerFlash(XColors.neonGold, 0.22);
      this.fx.emitBurst(next.x + 0.5, next.y + 0.5, XColors.neonGold, 26, 11);
      this.fx.emitShockwave(next.x + 0.5, next.y + 0.5, 6.2, XColors.neonGold);
      this.fx.emitCallout('OVERDRIVE!', `+${pts}`, Math.max(4, Math.min(this.cols - 4, next.x + 0.5)), Math.max(3, Math.min(this.rows - 3, next.y + 0.5)), XColors.neonGold);
    }
  }

  #crash(pos) {
    if (this.isGameOver) return;
    this.isGameOver = true;
    this.host.audio.playGameOver();
    this.fx.triggerShake(1.4);
    this.fx.triggerFlash(XColors.danger, 0.3);
    this.fx.emitBurst(pos.x + 0.5, pos.y + 0.5, XColors.danger, 32, 12);
    this.fx.emitShockwave(pos.x + 0.5, pos.y + 0.5, 7, XColors.danger);
    const id = NeonSerpentGame.meta.id;
    const isNewRecord = this.host.store.recordScore(id, this.score);
    this.host.store.recordBestSecondary(id, this.segments.length);
    this.host.store.recordSkillRun(id, Math.min(1, this.orbsEaten / 35));
    this.host.onGameOver({
      score: this.score,
      highScore: this.host.store.getHighScore(id),
      isNewRecord,
      stats: [
        ['LENGTH', String(this.segments.length)],
        ['ORBS', String(this.orbsEaten)],
        ['STREAK', this.maxStreak >= 2 ? `x${this.maxStreak}` : '—'],
      ],
    });
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isGameOver || this.isPaused || !this.hasStarted) return;
    const cdt = Math.min(0.1, dt);
    this.timeSinceEat += cdt;
    if (this.timeSinceEat > 4.2) this.streak = 0;
    if (this.digestWave < 1.3) this.digestWave += cdt * 1.9;
    if (this.bonusOrb) {
      this.bonusOrb.time -= cdt;
      if (this.bonusOrb.time <= 0) this.bonusOrb = null;
    }
    const interval = this.#stepInterval();
    this.stepAccum += cdt;
    while (this.stepAccum >= interval && !this.isGameOver) {
      this.stepAccum -= interval;
      this.#step();
    }
    this.stepProgress = this.isGameOver ? 1 : Math.min(1, this.stepAccum / interval);
  }

  onKeyDown(code) {
    if (code === 'ArrowUp' || code === 'KeyW') this.queueDir(DIRS.UP);
    else if (code === 'ArrowDown' || code === 'KeyS') this.queueDir(DIRS.DOWN);
    else if (code === 'ArrowLeft' || code === 'KeyA') this.queueDir(DIRS.LEFT);
    else if (code === 'ArrowRight' || code === 'KeyD') this.queueDir(DIRS.RIGHT);
  }

  onPointerDown(x, y) {
    this.drag = { x, y };
  }

  onPointerMove(x, y) {
    if (!this.drag) return;
    const dx = x - this.drag.x;
    const dy = y - this.drag.y;
    if (Math.abs(dx) >= 24 || Math.abs(dy) >= 24) {
      if (Math.abs(dx) > Math.abs(dy)) this.queueDir(dx > 0 ? DIRS.RIGHT : DIRS.LEFT);
      else this.queueDir(dy > 0 ? DIRS.DOWN : DIRS.UP);
      this.drag = { x, y };
    }
  }

  onPointerUp() {
    this.drag = null;
  }

  getHud() {
    const best = Math.max(this.host.store.getHighScore(NeonSerpentGame.meta.id), this.score);
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.neonEmerald },
        { label: 'BEST', value: String(best), color: XColors.accentBright },
        { label: 'LENGTH', value: String(this.segments.length), color: XColors.neonCyan },
        { label: 'SPEED', value: `x${this.speedTier}`, color: XColors.accent },
      ],
    };
  }

  render(ctx, width, height, elapsed) {
    const cell = Math.min((width - 20) / this.cols, (height - 16) / this.rows);
    const boardW = cell * this.cols;
    const boardH = cell * this.rows;
    const [sx, sy] = this.fx.getShakeOffset(cell);
    const ox = (width - boardW) * 0.5 + sx;
    const oy = (height - boardH) * 0.5 + sy;
    const cr = cell * 0.65;

    const spine = this.segments.map((curr, i) => {
      const prev = this.prevSegments[i] || curr;
      return {
        x: ox + (prev.x + (curr.x - prev.x) * this.stepProgress + 0.5) * cell,
        y: oy + (prev.y + (curr.y - prev.y) * this.stepProgress + 0.5) * cell,
      };
    });
    const head = spine[0];
    const foodPt = { x: ox + (this.food.x + 0.5) * cell, y: oy + (this.food.y + 0.5) * cell };

    // Arena floor
    ctx.fillStyle = XColors.bgDeep;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.fill();

    // Head & Food ambient glows
    const hg = ctx.createRadialGradient(head.x, head.y, 0, head.x, head.y, cell * 5);
    hg.addColorStop(0, hexToRgba(XColors.neonEmerald, 0.14));
    hg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = hg;
    ctx.beginPath();
    ctx.arc(head.x, head.y, cell * 5, 0, Math.PI * 2);
    ctx.fill();

    const fg = ctx.createRadialGradient(foodPt.x, foodPt.y, 0, foodPt.x, foodPt.y, cell * 3.5);
    fg.addColorStop(0, hexToRgba(XColors.accent, 0.18));
    fg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = fg;
    ctx.beginPath();
    ctx.arc(foodPt.x, foodPt.y, cell * 3.5, 0, Math.PI * 2);
    ctx.fill();

    // Proximity-lit micro-dot grid
    const baseR = Math.max(1.1, cell * 0.055);
    for (let r = 1; r < this.rows; r++) {
      for (let c = 1; c < this.cols; c++) {
        const px = ox + c * cell;
        const py = oy + r * cell;
        const hb = Math.max(0, 1 - Math.hypot(px - head.x, py - head.y) / (cell * 4.2));
        const fb = Math.max(0, 1 - Math.hypot(px - foodPt.x, py - foodPt.y) / (cell * 3.0));
        ctx.fillStyle = fb > hb && fb > 0.15 ? hexToRgba(XColors.accent, 0.4 + fb * 0.4)
          : hb > 0.15 ? hexToRgba(XColors.neonEmerald, 0.4 + hb * 0.4)
          : hexToRgba(XColors.border, 0.4);
        ctx.beginPath();
        ctx.arc(px, py, baseR * (1 + Math.max(hb, fb) * 0.7), 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Food orb
    this.#drawOrb(ctx, foodPt.x, foodPt.y, cell, XColors.accent, XColors.accentBright, elapsed, null);
    if (this.bonusOrb) {
      const bx = ox + (this.bonusOrb.pos.x + 0.5) * cell;
      const by = oy + (this.bonusOrb.pos.y + 0.5) * cell;
      this.#drawOrb(ctx, bx, by, cell * 1.12, XColors.neonGold, '#FFFFFF', elapsed * 1.6, this.bonusOrb.time / this.bonusOrb.max);
    }

    // Tapered bioluminescent ribbon
    if (spine.length >= 2) {
      ctx.save();
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.beginPath();
      ctx.moveTo(spine[0].x, spine[0].y);
      for (let i = 1; i < spine.length; i++) ctx.lineTo(spine[i].x, spine[i].y);
      ctx.strokeStyle = hexToRgba(XColors.neonEmerald, 0.18);
      ctx.lineWidth = cell * 1.25;
      ctx.stroke();

      for (let i = spine.length - 1; i >= 1; i--) {
        const frac = i / Math.max(1, spine.length - 1);
        const waveBoost = Math.max(0, 1 - Math.abs(frac - this.digestWave) / 0.16);
        const w = cell * ((0.78 - frac * 0.42) + waveBoost * 0.24);
        ctx.strokeStyle = waveBoost > 0.05 ? '#FFFFFF' : lerpColor(XColors.neonEmerald, XColors.neonCyan, frac);
        ctx.lineWidth = w;
        ctx.beginPath();
        ctx.moveTo(spine[i].x, spine[i].y);
        ctx.lineTo(spine[i - 1].x, spine[i - 1].y);
        ctx.stroke();

        ctx.strokeStyle = `rgba(255,255,255,${0.45 - frac * 0.22 + waveBoost * 0.35})`;
        ctx.lineWidth = w * 0.32;
        ctx.beginPath();
        ctx.moveTo(spine[i].x, spine[i].y);
        ctx.lineTo(spine[i - 1].x, spine[i - 1].y);
        ctx.stroke();
      }
      ctx.restore();

      // Head + tracking eyes
      const neck = spine[1];
      const ang = Math.atan2(head.y - neck.y, head.x - neck.x);
      const hr = cell * 0.46;
      const hCol = this.isGameOver ? XColors.danger : XColors.neonEmerald;
      ctx.fillStyle = hexToRgba(hCol, 0.35);
      ctx.beginPath();
      ctx.arc(head.x, head.y, hr * 1.45, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = hCol;
      ctx.beginPath();
      ctx.arc(head.x, head.y, hr, 0, Math.PI * 2);
      ctx.fill();

      const perp = ang + Math.PI / 2;
      const look = Math.atan2(foodPt.y - head.y, foodPt.x - head.x);
      for (const s of [-1, 1]) {
        const ex = head.x + Math.cos(ang) * hr * 0.3 + Math.cos(perp) * hr * 0.42 * s;
        const ey = head.y + Math.sin(ang) * hr * 0.3 + Math.sin(perp) * hr * 0.42 * s;
        ctx.fillStyle = XColors.bgDeep;
        ctx.beginPath();
        ctx.arc(ex, ey, cell * 0.13, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#FFFFFF';
        ctx.beginPath();
        ctx.arc(ex + Math.cos(look) * cell * 0.045, ey + Math.sin(look) * cell * 0.045, cell * 0.065, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    if (!this.hasStarted && !this.isGameOver) {
      ctx.fillStyle = 'rgba(18,18,20,0.85)';
      ctx.strokeStyle = hexToRgba(XColors.neonEmerald, 0.65);
      ctx.lineWidth = 1.4;
      const pw = Math.min(boardW * 0.85, 290);
      ctx.beginPath();
      ctx.roundRect(ox + (boardW - pw) * 0.5, oy + boardH - 52, pw, 32, 16);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = XColors.neonEmerald;
      ctx.font = '800 11px system-ui, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('PRESS ARROW / WASD OR SWIPE TO LAUNCH', ox + boardW * 0.5, oy + boardH - 36);
    }

    ctx.strokeStyle = this.isGameOver ? hexToRgba(XColors.danger, 0.8) : this.bonusOrb ? hexToRgba(XColors.neonGold, 0.72) : XColors.border;
    ctx.lineWidth = 2.4;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.stroke();

    this.fx.renderOverlays(ctx, ox, oy, cell, boardW, boardH, cr);
  }

  #drawOrb(ctx, x, y, cell, col, core, elapsed, countdown) {
    const pulse = 0.5 + 0.5 * Math.sin(elapsed * 6);
    const r = cell * (0.34 + pulse * 0.06);
    const g = ctx.createRadialGradient(x, y, 0, x, y, cell * 1.05);
    g.addColorStop(0, hexToRgba(col, 0.45));
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(x, y, cell * 1.05, 0, Math.PI * 2);
    ctx.fill();

    const start = (elapsed * 2.4) % (Math.PI * 2);
    ctx.strokeStyle = hexToRgba(col, 0.75);
    ctx.lineWidth = Math.max(1.4, cell * 0.08);
    ctx.beginPath();
    ctx.arc(x, y, cell * 0.56, start, start + 1.9);
    ctx.stroke();

    if (countdown !== null) {
      ctx.strokeStyle = col;
      ctx.lineWidth = Math.max(2, cell * 0.11);
      ctx.beginPath();
      ctx.arc(x, y, cell * 0.8, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * Math.max(0, countdown));
      ctx.stroke();
    }

    ctx.fillStyle = col;
    ctx.beginPath();
    ctx.arc(x, y, r, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = core;
    ctx.beginPath();
    ctx.arc(x, y, r * 0.52, 0, Math.PI * 2);
    ctx.fill();
  }
}
