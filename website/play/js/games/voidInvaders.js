import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba } from '../core/palette.js';

const TIERS = [
  { name: 'COMMANDER', pts: 30, color: XColors.neonViolet, hi: '#E9D5FF' },
  { name: 'SENTINEL', pts: 20, color: XColors.neonRose, hi: '#FECDD3' },
  { name: 'SCOUT', pts: 10, color: XColors.neonCyan, hi: '#A5F3FC' },
];

export class VoidInvadersGame {
  static meta = {
    id: 'void_invaders',
    title: 'VOID INVADERS',
    classicInspiration: 'Classic Space Invaders',
    tagline: 'Exact Space Invaders formation warfare reimagined with geometric neon fleets, destructible holographic shields & twin-ion interceptors.',
    accent: XColors.neonViolet,
    secondary: XColors.neonRose,
    badge: 'PLAYABLE · #05',
    secondaryLabel: 'BEST WAVE',
    controlsHint: 'Move Mouse / Drag Touch / ←→ Keys to steer · Auto-Fire Active (or Space/Click)',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.WORLD_W = 10;
    this.WORLD_H = 16;
    this.PLAYER_Y = 14.35;
    this.DEFENSE_Y = 13.55;
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(VoidInvadersGame.meta.id);
    this.keys = { left: false, right: false };
    this.stars = Array.from({ length: 42 }, () => [Math.random(), Math.random(), 0.4 + Math.random() * 0.9]);
    this.reset();
  }

  setDifficulty(diff) { this.difficulty = diff; }
  setPaused(p) { if (!this.isGameOver) this.isPaused = p; }

  reset() {
    this.score = 0;
    this.wave = 1;
    this.lives = 3;
    this.destroyed = 0;
    this.playerX = 5;
    this.invuln = 0;
    this.isGameOver = false;
    this.isPaused = false;
    this.fireCd = 0;
    this.saucer = null;
    this.saucerTimer = 10;
    this.bolts = [];
    this.fx.clear();
    this.#buildShields();
    this.#buildWave(1);
  }

  #buildShields() {
    this.shields = [];
    for (const cx of [1.65, 3.88, 6.12, 8.35]) {
      const left = cx - 0.7;
      for (let r = 0; r < 3; r++) {
        for (let c = 0; c < 5; c++) {
          if (r === 0 && (c === 0 || c === 4)) continue;
          if (r === 2 && c === 2) continue;
          this.shields.push({ x: left + c * 0.28, y: 12.15 + r * 0.24, w: 0.26, h: 0.22, hp: 2 });
        }
      }
    }
  }

  #buildWave(w) {
    this.invaders = [];
    this.formDir = 1;
    const startY = Math.min(3.1, 2.1 + ((w - 1) % 3) * 0.35);
    for (let r = 0; r < 5; r++) {
      const tier = r === 0 ? TIERS[0] : r <= 2 ? TIERS[1] : TIERS[2];
      for (let c = 0; c < 8; c++) {
        this.invaders.push({ r, c, tier, x: 1.25 + c * 1.05, y: startY + r * 0.86, alive: true });
      }
    }
    this.enemyFireTimer = this.#enemyFireInterval();
  }

  #marchSpeed() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.min(1.35, 0.62 + (this.wave - 1) * 0.10);
    if (k === 'normal') return Math.min(2.3, 1.0 + (this.wave - 1) * 0.18);
    if (k === 'hard') return Math.min(2.8, 1.32 + (this.wave - 1) * 0.22);
    return Math.min(2.1, 0.72 + this.skillRating * 0.28 + (this.wave - 1) * 0.14);
  }

  #enemyFireInterval() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.max(0.85, 1.75 - (this.wave - 1) * 0.08);
    if (k === 'normal') return Math.max(0.42, 1.15 - (this.wave - 1) * 0.10);
    if (k === 'hard') return Math.max(0.30, 0.82 - (this.wave - 1) * 0.08);
    return Math.max(0.48, 1.55 - this.skillRating * 0.30 - (this.wave - 1) * 0.11);
  }

  #enemyBoltSpeed() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.min(7.2, 4.8 + (this.wave - 1) * 0.25);
    if (k === 'normal') return Math.min(9.8, 6.6 + (this.wave - 1) * 0.45);
    if (k === 'hard') return Math.min(11.4, 8.0 + (this.wave - 1) * 0.55);
    return Math.min(9.2, 5.4 + this.skillRating * 0.9 + (this.wave - 1) * 0.35);
  }

  fire() {
    if (this.isGameOver || this.isPaused || this.fireCd > 0) return;
    if (this.bolts.filter((b) => b.isPlayer).length >= 2) return;
    this.bolts.push({ x: this.playerX, y: this.PLAYER_Y - 0.42, vy: -14.5, isPlayer: true, color: XColors.accentBright });
    this.fireCd = this.difficulty.key === 'easy' ? 0.28 : this.difficulty.key === 'hard' ? 0.38 : 0.31;
    this.host.audio.playMove();
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isGameOver || this.isPaused) return;
    const cdt = Math.min(0.05, dt);

    if (this.keys.left) this.playerX = Math.max(0.74, this.playerX - 8.5 * cdt);
    if (this.keys.right) this.playerX = Math.min(this.WORLD_W - 0.74, this.playerX + 8.5 * cdt);

    this.fireCd = Math.max(0, this.fireCd - cdt);
    this.invuln = Math.max(0, this.invuln - cdt);
    if (this.fireCd <= 0) this.fire();

    // Formation march
    const alive = this.invaders.filter((i) => i.alive);
    if (alive.length === 0) {
      this.wave++;
      this.score += 250;
      this.bolts = [];
      this.saucer = null;
      if (this.wave % 2 === 1) this.#buildShields();
      this.#buildWave(this.wave);
      this.host.audio.playLevelUp();
      this.fx.triggerFlash(XColors.neonViolet, 0.22);
      this.fx.emitCallout(`WAVE ${this.wave}`, 'FLEET INCOMING +250', 5, 7.5, XColors.neonViolet);
      return;
    }

    const ratio = 1 - alive.length / 40;
    const spd = this.#marchSpeed() * (1 + ratio * 1.45);
    let edge = false;
    for (const inv of alive) {
      inv.x += this.formDir * spd * cdt;
      if ((this.formDir > 0 && inv.x >= this.WORLD_W - 0.59) || (this.formDir < 0 && inv.x <= 0.59)) edge = true;
    }
    if (edge) {
      this.formDir = -this.formDir;
      const drop = this.difficulty.key === 'easy' ? 0.3 : this.difficulty.key === 'hard' ? 0.46 : 0.35;
      for (const inv of alive) {
        inv.y += drop;
        inv.x = Math.max(0.6, Math.min(this.WORLD_W - 0.6, inv.x));
      }
    }
    if (alive.some((i) => i.y + 0.25 >= this.DEFENSE_Y)) {
      this.lives = 0;
      this.#triggerGameOver();
      return;
    }

    // Saucer
    if (!this.saucer) {
      this.saucerTimer -= cdt;
      if (this.saucerTimer <= 0) {
        const fromL = Math.random() < 0.5;
        const pts = [150, 200, 250, 300][Math.floor(Math.random() * 4)];
        this.saucer = { x: fromL ? -0.6 : 10.6, y: 1.05, vx: fromL ? 2.5 : -2.5, pts };
        this.saucerTimer = 14 + Math.random() * 6;
      }
    } else {
      this.saucer.x += this.saucer.vx * cdt;
      if (this.saucer.x < -1.2 || this.saucer.x > 11.2) this.saucer = null;
    }

    // Enemy firing
    this.enemyFireTimer -= cdt;
    if (this.enemyFireTimer <= 0) {
      const maxEB = this.difficulty.key === 'hard' ? 4 : this.difficulty.key === 'normal' ? 3 : 2;
      if (this.bolts.filter((b) => !b.isPlayer).length < maxEB) {
        const byCol = new Map();
        for (const inv of alive) {
          const prev = byCol.get(inv.c);
          if (!prev || inv.r > prev.r) byCol.set(inv.c, inv);
        }
        const shooters = [...byCol.values()];
        if (shooters.length) {
          const sh = shooters[Math.floor(Math.random() * shooters.length)];
          this.bolts.push({ x: sh.x, y: sh.y + 0.35, vy: this.#enemyBoltSpeed(), isPlayer: false, color: sh.tier.color });
        }
      }
      this.enemyFireTimer = this.#enemyFireInterval() * (0.75 + Math.random() * 0.5);
    }

    // Bolts
    for (let i = this.bolts.length - 1; i >= 0; i--) {
      const b = this.bolts[i];
      b.y += b.vy * cdt;
      if (b.y < 0 || b.y > this.WORLD_H) { this.bolts.splice(i, 1); continue; }

      const sh = this.shields.find((s) => s.hp > 0 && b.x >= s.x && b.x <= s.x + s.w && b.y >= s.y && b.y <= s.y + s.h);
      if (sh) {
        sh.hp--;
        this.fx.emitBurst(b.x, b.y, XColors.neonEmerald, 5, 3.6, 0.04, 0.09, 6);
        this.bolts.splice(i, 1);
        continue;
      }

      if (b.isPlayer) {
        if (this.saucer && Math.abs(b.x - this.saucer.x) <= 0.65 && Math.abs(b.y - this.saucer.y) <= 0.34) {
          this.score += this.saucer.pts;
          this.host.audio.playLineClear(4, 2);
          this.fx.triggerShake(0.95);
          this.fx.emitShockwave(this.saucer.x, this.saucer.y, 3.8, XColors.neonRose);
          this.fx.emitBurst(this.saucer.x, this.saucer.y, XColors.neonRose, 22, 9, 0.06, 0.16, 3);
          this.fx.emitCallout(`+${this.saucer.pts}`, 'COMMAND SAUCER', Math.max(2.6, Math.min(7.4, this.saucer.x)), 2.4, XColors.neonRose);
          this.saucer = null;
          this.bolts.splice(i, 1);
          continue;
        }
        const hit = alive.find((inv) => inv.alive && Math.abs(b.x - inv.x) <= 0.42 && Math.abs(b.y - inv.y) <= 0.37);
        if (hit) {
          hit.alive = false;
          this.destroyed++;
          this.score += hit.tier.pts * Math.min(3, this.wave);
          this.host.audio.playRotate();
          this.fx.emitBurst(hit.x, hit.y, hit.tier.color, 13, 6.2, 0.06, 0.15, 4);
          this.bolts.splice(i, 1);
          continue;
        }
      } else if (this.invuln <= 0 && Math.abs(b.x - this.playerX) <= 0.48 && Math.abs(b.y - this.PLAYER_Y) <= 0.36) {
        this.bolts.splice(i, 1);
        this.lives--;
        this.invuln = 1.8;
        if (this.lives <= 0) {
          this.#triggerGameOver();
          return;
        } else {
          this.host.audio.playHardDrop();
          this.fx.triggerShake(1.25);
          this.fx.triggerFlash(XColors.danger, 0.26);
          this.fx.emitBurst(this.playerX, this.PLAYER_Y, XColors.accent, 20, 8, 0.06, 0.16, 4);
          this.fx.emitCallout('HULL HIT!', `${this.lives} ${this.lives === 1 ? 'SHIP' : 'SHIPS'} LEFT`, 5, 9.5, XColors.danger);
        }
      }
    }
  }

  #triggerGameOver() {
    if (this.isGameOver) return;
    this.isGameOver = true;
    this.host.audio.playGameOver();
    this.fx.triggerShake(1.5);
    this.fx.triggerFlash(XColors.danger, 0.32);
    const id = VoidInvadersGame.meta.id;
    const isNewRecord = this.host.store.recordScore(id, this.score);
    this.host.store.recordBestSecondary(id, this.wave);
    this.host.store.recordSkillRun(id, Math.min(1, (this.wave - 1) / 5 + this.destroyed / 160));
    this.host.onGameOver({
      score: this.score,
      highScore: this.host.store.getHighScore(id),
      isNewRecord,
      stats: [
        ['WAVE', String(this.wave)],
        ['DRONES', String(this.destroyed)],
        ['MODE', this.difficulty.shortLabel],
      ],
    });
  }

  onKeyDown(code) {
    if (code === 'ArrowLeft' || code === 'KeyA') this.keys.left = true;
    else if (code === 'ArrowRight' || code === 'KeyD') this.keys.right = true;
    else if (code === 'Space') this.fire();
  }
  onKeyUp(code) {
    if (code === 'ArrowLeft' || code === 'KeyA') this.keys.left = false;
    else if (code === 'ArrowRight' || code === 'KeyD') this.keys.right = false;
  }
  onPointerDown(x, y, btn, rect) { this.#steer(x, rect); this.fire(); }
  onPointerMove(x, y, rect) { this.#steer(x, rect); }
  #steer(x, rect) {
    const unit = Math.min(rect.width / this.WORLD_W, rect.height / this.WORLD_H);
    const ox = (rect.width - unit * this.WORLD_W) * 0.5;
    this.playerX = Math.max(0.74, Math.min(this.WORLD_W - 0.74, (x - ox) / unit));
  }

  getHud() {
    const best = Math.max(this.host.store.getHighScore(VoidInvadersGame.meta.id), this.score);
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.neonViolet },
        { label: 'BEST', value: String(best), color: XColors.accentBright },
        { label: 'WAVE', value: String(this.wave), color: XColors.neonCyan },
        { label: 'SHIPS', value: '●'.repeat(Math.max(0, this.lives)) || '0', color: XColors.accent },
      ],
    };
  }

  render(ctx, width, height, elapsed) {
    const unit = Math.min((width - 16) / this.WORLD_W, (height - 16) / this.WORLD_H);
    const boardW = unit * this.WORLD_W;
    const boardH = unit * this.WORLD_H;
    const [sx, sy] = this.fx.getShakeOffset(unit);
    const ox = (width - boardW) * 0.5 + sx;
    const oy = (height - boardH) * 0.5 + sy;
    const cr = unit * 0.42;

    ctx.fillStyle = XColors.bgDeep;
    ctx.beginPath(); ctx.roundRect(ox, oy, boardW, boardH, cr); ctx.fill();

    // Stars
    for (const [stx, sty, spd] of this.stars) {
      const yf = (sty + elapsed * 0.03 * spd) % 1;
      ctx.fillStyle = `rgba(255,255,255,${0.18 + 0.28 * (0.5 + 0.5 * Math.sin(elapsed * 3 * spd + stx * 20))})`;
      ctx.beginPath(); ctx.arc(ox + stx * boardW, oy + yf * boardH, Math.max(1.1, unit * 0.03 * spd), 0, Math.PI * 2); ctx.fill();
    }

    // Shields
    for (const s of this.shields) {
      if (s.hp <= 0) continue;
      ctx.fillStyle = hexToRgba(XColors.neonEmerald, s.hp >= 2 ? 0.85 : 0.42);
      ctx.beginPath(); ctx.roundRect(ox + s.x * unit, oy + s.y * unit, s.w * unit, s.h * unit, 2); ctx.fill();
    }

    // Saucer
    if (this.saucer) {
      const mx = ox + this.saucer.x * unit;
      const my = oy + this.saucer.y * unit;
      ctx.fillStyle = XColors.neonRose;
      ctx.beginPath(); ctx.ellipse(mx, my, unit * 0.56, unit * 0.2, 0, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = '#FECDD3';
      ctx.beginPath(); ctx.ellipse(mx, my - unit * 0.08, unit * 0.26, unit * 0.13, 0, 0, Math.PI * 2); ctx.fill();
    }

    // Invaders
    const osc = Math.sin(elapsed * 6) * unit * 0.06;
    for (const inv of this.invaders) {
      if (!inv.alive) continue;
      const ix = ox + inv.x * unit;
      const iy = oy + inv.y * unit;
      const hw = unit * 0.34;
      const hh = unit * 0.25;
      ctx.fillStyle = inv.tier.color;
      ctx.beginPath();
      ctx.moveTo(ix, iy - hh);
      ctx.lineTo(ix + hw, iy + hh * 0.4 + osc);
      ctx.lineTo(ix, iy + hh * 0.9);
      ctx.lineTo(ix - hw, iy + hh * 0.4 + osc);
      ctx.closePath();
      ctx.fill();
      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath(); ctx.arc(ix, iy, unit * 0.075, 0, Math.PI * 2); ctx.fill();
    }

    // Player Interceptor
    if (!this.isGameOver && !(this.invuln > 0 && Math.floor(elapsed * 16) % 2 === 0)) {
      const px = ox + this.playerX * unit;
      const py = oy + this.PLAYER_Y * unit;
      const hw = unit * 0.56;
      const hh = unit * 0.40;
      ctx.fillStyle = XColors.accent;
      ctx.beginPath();
      ctx.moveTo(px, py - hh * 1.15);
      ctx.lineTo(px + hw, py + hh * 0.85);
      ctx.lineTo(px, py + hh * 0.42);
      ctx.lineTo(px - hw, py + hh * 0.85);
      ctx.closePath();
      ctx.fill();
      ctx.fillStyle = XColors.neonCyan;
      ctx.beginPath(); ctx.arc(px, py - hh * 0.08, unit * 0.11, 0, Math.PI * 2); ctx.fill();
    }

    // Bolts
    for (const b of this.bolts) {
      const bx = ox + b.x * unit;
      const by = oy + b.y * unit;
      const dir = b.isPlayer ? 1 : -1;
      ctx.strokeStyle = hexToRgba(b.color, 0.45);
      ctx.lineWidth = unit * 0.22;
      ctx.lineCap = 'round';
      ctx.beginPath(); ctx.moveTo(bx, by); ctx.lineTo(bx, by + dir * unit * 0.5); ctx.stroke();
      ctx.strokeStyle = '#FFFFFF';
      ctx.lineWidth = unit * 0.08;
      ctx.beginPath(); ctx.moveTo(bx, by); ctx.lineTo(bx, by + dir * unit * 0.35); ctx.stroke();
    }

    ctx.strokeStyle = XColors.border;
    ctx.lineWidth = 2.4;
    ctx.beginPath(); ctx.roundRect(ox, oy, boardW, boardH, cr); ctx.stroke();

    this.fx.renderOverlays(ctx, ox, oy, unit, boardW, boardH, cr);
  }
}
