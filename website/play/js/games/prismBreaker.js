import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba } from '../core/palette.js';

const POWER_UPS = [
  { key: 'MULTI', label: 'MULTI x3', color: XColors.neonCyan },
  { key: 'WIDE', label: 'WIDE', color: XColors.neonEmerald },
  { key: 'FIRE', label: 'PLASMA', color: XColors.accent },
  { key: 'LIFE', label: '+1 LIFE', color: XColors.neonRose },
];

export class PrismBreakerGame {
  static meta = {
    id: 'prism_breaker',
    title: 'PRISM BREAKER',
    classicInspiration: 'Classic Breakout',
    tagline: 'Exact Breakout deflection physics with fracturing crystal bricks, volumetric plasma comets, multi-ball, wide paddle & plasma overdrive.',
    accent: XColors.neonCyan,
    secondary: XColors.accent,
    badge: 'PLAYABLE · #03',
    secondaryLabel: 'BEST STAGE',
    controlsHint: 'Move Mouse / Drag Touch / ←→ Keys · Click or Space to Launch Plasma Orb',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.WORLD_W = 10;
    this.WORLD_H = 16;
    this.PADDLE_Y = 14.35;
    this.PADDLE_H = 0.36;
    this.BALL_R = 0.22;
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(PrismBreakerGame.meta.id);
    this.keys = { left: false, right: false };
    this.reset();
  }

  setDifficulty(diff) {
    this.difficulty = diff;
  }

  setPaused(p) {
    if (!this.isGameOver) this.isPaused = p;
  }

  reset() {
    this.score = 0;
    this.stage = 1;
    this.lives = 3;
    this.bricksBroken = 0;
    this.combo = 0;
    this.maxCombo = 0;
    this.wideTimer = 0;
    this.fireTimer = 0;
    this.paddleX = 5;
    this.paddleW = this.#basePaddleW();
    this.paddleFlash = 0;
    this.isGameOver = false;
    this.isPaused = false;
    this.capsules = [];
    this.fx.clear();
    this.#buildStage(1);
    this.#spawnDocked();
  }

  #basePaddleW() {
    const k = this.difficulty.key;
    if (k === 'easy') return 2.75;
    if (k === 'normal') return 2.25;
    if (k === 'hard') return 1.92;
    return Math.max(2.15, Math.min(2.65, 2.58 - this.skillRating * 0.28 - (this.stage - 1) * 0.04));
  }

  #baseSpeed() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.min(10.5, 7.0 + (this.stage - 1) * 0.35);
    if (k === 'normal') return Math.min(13.8, 9.2 + (this.stage - 1) * 0.65);
    if (k === 'hard') return Math.min(15.2, 11.0 + (this.stage - 1) * 0.75);
    return Math.min(13.2, 7.5 + this.skillRating * 1.1 + (this.stage - 1) * 0.48);
  }

  #setPaddle(wx) {
    const half = this.paddleW * 0.5;
    this.paddleX = Math.max(half + 0.12, Math.min(this.WORLD_W - half - 0.12, wx));
    for (const b of this.balls) {
      if (b.docked) {
        b.x = this.paddleX;
        b.y = this.PADDLE_Y - this.PADDLE_H * 0.5 - b.r - 0.04;
      }
    }
  }

  #spawnDocked() {
    this.balls = [{
      x: this.paddleX,
      y: this.PADDLE_Y - this.PADDLE_H * 0.5 - this.BALL_R - 0.04,
      vx: 0,
      vy: 0,
      r: this.BALL_R,
      docked: true,
      trail: [],
    }];
  }

  launch() {
    if (this.isGameOver || this.isPaused) return;
    let launched = false;
    const spd = this.#baseSpeed();
    for (const b of this.balls) {
      if (b.docked) {
        b.docked = false;
        const rad = ((-90 + (Math.random() * 32 - 16)) * Math.PI) / 180;
        b.vx = Math.cos(rad) * spd;
        b.vy = Math.sin(rad) * spd;
        launched = true;
      }
    }
    if (launched) this.host.audio.playRotate();
  }

  #buildStage(num) {
    this.bricks = [];
    const cols = 8;
    const rows = 7;
    const mx = 0.35;
    const topY = 1.45;
    const gap = 0.12;
    const bw = (this.WORLD_W - mx * 2 - gap * (cols - 1)) / cols;
    const bh = 0.56;
    const pal = [
      [XColors.neonRose, '#FECDD3'],
      [XColors.accent, XColors.accentBright],
      [XColors.neonGold, '#FEF08A'],
      [XColors.neonEmerald, '#A7F3D0'],
      [XColors.neonCyan, '#A5F3FC'],
      [XColors.neonCobalt, '#BFDBFE'],
      [XColors.neonViolet, '#E9D5FF'],
    ];
    const pat = (num - 1) % 4;
    const armor = Math.min(1, Math.floor((num - 1) / 4));

    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const inc =
          pat === 0 ? true :
          pat === 1 ? Math.abs(c - 3.5) + Math.abs(r - 3) <= 4.4 :
          pat === 2 ? (c !== 3 && c !== 4) || r === 0 || r === rows - 1 :
          (r + c) % 2 === 0 || r === 0 || r === rows - 1;
        if (!inc) continue;
        const hp = r === 0 ? Math.min(3, 2 + armor) : r === 1 && (c === 0 || c === cols - 1 || num >= 2) ? Math.min(3, 2 + armor) : 1 + armor;
        const [color, hi] = pal[r % pal.length];
        this.bricks.push({ x: mx + c * (bw + gap), y: topY + r * (bh + gap), w: bw, h: bh, hp, maxHp: hp, color, hi, flash: 0 });
      }
    }
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isGameOver || this.isPaused) return;
    const cdt = Math.min(0.05, dt);

    if (this.keys.left) this.#setPaddle(this.paddleX - 9.5 * cdt);
    if (this.keys.right) this.#setPaddle(this.paddleX + 9.5 * cdt);

    this.paddleFlash = Math.max(0, this.paddleFlash - cdt * 3.8);
    if (this.wideTimer > 0) this.wideTimer = Math.max(0, this.wideTimer - cdt);
    if (this.fireTimer > 0) this.fireTimer = Math.max(0, this.fireTimer - cdt);
    const targetW = this.wideTimer > 0 ? 3.25 : this.#basePaddleW();
    this.paddleW += (targetW - this.paddleW) * Math.min(1, cdt * 10);
    this.#setPaddle(this.paddleX);

    for (const br of this.bricks) {
      if (br.flash > 0) br.flash = Math.max(0, br.flash - cdt * 4.5);
    }

    // Capsules
    for (let i = this.capsules.length - 1; i >= 0; i--) {
      const cap = this.capsules[i];
      cap.y += 3.6 * cdt;
      if (cap.y > this.WORLD_H + 0.5) {
        this.capsules.splice(i, 1);
      } else if (Math.abs(cap.y - this.PADDLE_Y) <= this.PADDLE_H * 0.5 + 0.3 && Math.abs(cap.x - this.paddleX) <= this.paddleW * 0.5 + 0.3) {
        this.#applyPower(cap);
        this.capsules.splice(i, 1);
      }
    }

    // Sub-step balls
    const subDt = cdt / 3;
    for (let s = 0; s < 3; s++) {
      this.#stepBalls(subDt);
      if (this.isGameOver) return;
    }

    for (const b of this.balls) {
      if (!b.docked) {
        b.trail.unshift({ x: b.x, y: b.y });
        if (b.trail.length > 12) b.trail.pop();
      }
    }
  }

  #stepBalls(dt) {
    const isFire = this.fireTimer > 0;
    for (let i = this.balls.length - 1; i >= 0; i--) {
      const b = this.balls[i];
      if (b.docked) continue;
      b.x += b.vx * dt;
      b.y += b.vy * dt;

      if (b.x - b.r < 0) { b.x = b.r; b.vx = Math.abs(b.vx); this.host.audio.playMove(); }
      else if (b.x + b.r > this.WORLD_W) { b.x = this.WORLD_W - b.r; b.vx = -Math.abs(b.vx); this.host.audio.playMove(); }
      if (b.y - b.r < 0) { b.y = b.r; b.vy = Math.abs(b.vy); this.host.audio.playMove(); }

      // Paddle
      if (b.vy > 0) {
        const top = this.PADDLE_Y - this.PADDLE_H * 0.5;
        const bot = this.PADDLE_Y + this.PADDLE_H * 0.5;
        const half = this.paddleW * 0.5;
        if (b.y + b.r >= top && b.y - b.r <= bot && b.x + b.r >= this.paddleX - half && b.x - b.r <= this.paddleX + half) {
          b.y = top - b.r;
          const norm = Math.max(-1, Math.min(1, (b.x - this.paddleX) / half));
          const ang = norm * ((64 * Math.PI) / 180);
          const spd = Math.max(this.#baseSpeed(), Math.min(this.#baseSpeed() + 3.2, Math.hypot(b.vx, b.vy)));
          b.vx = Math.sin(ang) * spd;
          b.vy = -Math.cos(ang) * spd;
          this.combo = 0;
          this.paddleFlash = 1;
          this.host.audio.playSoftLock();
          this.fx.emitBurst(b.x, top, XColors.neonCyan, 8, 4.2, 0.05, 0.12, 8);
        }
      }

      // Bricks
      for (let j = this.bricks.length - 1; j >= 0; j--) {
        const br = this.bricks[j];
        const cx = Math.max(br.x, Math.min(br.x + br.w, b.x));
        const cy = Math.max(br.y, Math.min(br.y + br.h, b.y));
        const dx = b.x - cx;
        const dy = b.y - cy;
        if (dx * dx + dy * dy <= b.r * b.r) {
          if (!(isFire && br.hp <= 1)) {
            const ol = b.x + b.r - br.x;
            const or = br.x + br.w - (b.x - b.r);
            const ot = b.y + b.r - br.y;
            const ob = br.y + br.h - (b.y - b.r);
            if (Math.min(ol, or) < Math.min(ot, ob)) b.vx = ol < or ? -Math.abs(b.vx) : Math.abs(b.vx);
            else b.vy = ot < ob ? -Math.abs(b.vy) : Math.abs(b.vy);
          }
          br.hp -= isFire ? 2 : 1;
          br.flash = 1;
          this.combo++;
          if (this.combo > this.maxCombo) this.maxCombo = this.combo;
          const destroyed = br.hp <= 0;
          const pts = (destroyed ? 60 * br.maxHp : 20) * (1 + Math.min(6, Math.floor(this.combo / 3)));
          this.score += pts;
          const bx = br.x + br.w * 0.5;
          const by = br.y + br.h * 0.5;
          if (destroyed) {
            this.bricks.splice(j, 1);
            this.bricksBroken++;
            this.host.audio.playLineClear(this.combo >= 6 ? 2 : 1, Math.min(8, this.combo));
            this.fx.emitBurst(bx, by, br.color, 15, 7, 0.06, 0.16, 12);
            if (this.capsules.length < 3 && Math.random() < 0.19) {
              const p = POWER_UPS[Math.floor(Math.random() * POWER_UPS.length)];
              this.capsules.push({ ...p, x: bx, y: by });
            }
          } else {
            this.host.audio.playHold();
            this.fx.emitBurst(bx, by, br.hi, 6, 4.2, 0.04, 0.1, 10);
          }
          break;
        }
      }

      if (b.y - b.r > this.WORLD_H + 0.35) {
        this.balls.splice(i, 1);
      }
    }

    if (this.balls.length === 0) {
      this.lives--;
      this.combo = 0;
      this.wideTimer = 0;
      this.fireTimer = 0;
      if (this.lives <= 0) {
        this.isGameOver = true;
        this.host.audio.playGameOver();
        this.fx.triggerShake(1.4);
        this.fx.triggerFlash(XColors.danger, 0.3);
        const id = PrismBreakerGame.meta.id;
        const isNewRecord = this.host.store.recordScore(id, this.score);
        this.host.store.recordBestSecondary(id, this.stage);
        this.host.store.recordSkillRun(id, Math.min(1, (this.stage - 1) / 5 + this.bricksBroken / 180));
        this.host.onGameOver({
          score: this.score,
          highScore: this.host.store.getHighScore(id),
          isNewRecord,
          stats: [
            ['STAGE', String(this.stage)],
            ['BRICKS', String(this.bricksBroken)],
            ['MAX COMBO', this.maxCombo >= 2 ? `x${this.maxCombo}` : '—'],
          ],
        });
      } else {
        this.host.audio.playHardDrop();
        this.fx.triggerShake(1.0);
        this.fx.triggerFlash(XColors.danger, 0.24);
        this.fx.emitCallout(`${this.lives} ${this.lives === 1 ? 'LIFE' : 'LIVES'} LEFT`, 'CLICK / SPACE TO LAUNCH', 5, 9.5, XColors.danger);
        this.#spawnDocked();
      }
    }

    if (this.bricks.length === 0 && !this.isGameOver) {
      this.stage++;
      this.combo = 0;
      this.capsules = [];
      this.#buildStage(this.stage);
      this.#spawnDocked();
      this.host.audio.playLevelUp();
      this.fx.triggerFlash(XColors.neonCyan, 0.24);
      this.fx.emitShockwave(5, 6, 6.5, XColors.neonCyan);
      this.fx.emitCallout(`STAGE ${this.stage}`, 'PRISM WALL REBUILT', 5, 8.5, XColors.neonCyan);
    }
  }

  #applyPower(cap) {
    if (cap.key === 'MULTI') {
      const src = this.balls[0];
      if (src && this.balls.length < 6) {
        const spd = Math.max(this.#baseSpeed(), Math.hypot(src.vx, src.vy));
        for (const deg of [-32, 32]) {
          if (this.balls.length >= 6) break;
          const rad = ((-90 + deg) * Math.PI) / 180;
          this.balls.push({ x: src.x, y: src.y, vx: Math.cos(rad) * spd, vy: Math.sin(rad) * spd, r: this.BALL_R, docked: false, trail: [] });
        }
      }
    } else if (cap.key === 'WIDE') this.wideTimer = 12;
    else if (cap.key === 'FIRE') this.fireTimer = 7.5;
    else if (cap.key === 'LIFE') this.lives = Math.min(5, this.lives + 1);
    this.score += 150;
    this.host.audio.playLineClear(4, 2);
    this.fx.emitShockwave(cap.x, cap.y, 3.6, cap.color);
    this.fx.emitCallout(cap.label, '+150', Math.max(2.5, Math.min(7.5, cap.x)), Math.max(3, cap.y - 1.2), cap.color);
  }

  onKeyDown(code) {
    if (code === 'ArrowLeft' || code === 'KeyA') this.keys.left = true;
    else if (code === 'ArrowRight' || code === 'KeyD') this.keys.right = true;
    else if (code === 'Space' || code === 'ArrowUp' || code === 'KeyW') this.launch();
  }

  onKeyUp(code) {
    if (code === 'ArrowLeft' || code === 'KeyA') this.keys.left = false;
    else if (code === 'ArrowRight' || code === 'KeyD') this.keys.right = false;
  }

  onPointerDown(x, y, btn, rect) {
    this.#pointerToPaddle(x, rect);
    if (this.balls.some((b) => b.docked)) this.launch();
  }

  onPointerMove(x, y, rect) {
    this.#pointerToPaddle(x, rect);
  }

  #pointerToPaddle(x, rect) {
    const unit = Math.min(rect.width / this.WORLD_W, rect.height / this.WORLD_H);
    const ox = (rect.width - unit * this.WORLD_W) * 0.5;
    this.#setPaddle((x - ox) / unit);
  }

  getHud() {
    const best = Math.max(this.host.store.getHighScore(PrismBreakerGame.meta.id), this.score);
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.neonCyan },
        { label: 'BEST', value: String(best), color: XColors.accentBright },
        { label: 'STAGE', value: String(this.stage), color: XColors.accent },
        { label: 'LIVES', value: '●'.repeat(Math.max(0, this.lives)) || '0', color: XColors.neonRose },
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
    const isFire = this.fireTimer > 0;
    const ballCol = isFire ? XColors.accent : XColors.neonCyan;

    ctx.fillStyle = XColors.bgDeep;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.fill();

    // Ball ambient light
    const lead = this.balls[0];
    if (lead) {
      const bx = ox + lead.x * unit;
      const by = oy + lead.y * unit;
      const g = ctx.createRadialGradient(bx, by, 0, bx, by, unit * 4.5);
      g.addColorStop(0, hexToRgba(ballCol, 0.14));
      g.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(bx, by, unit * 4.5, 0, Math.PI * 2);
      ctx.fill();
    }

    // Bricks
    for (const br of this.bricks) {
      const bx = ox + br.x * unit;
      const by = oy + br.y * unit;
      const bw = br.w * unit;
      const bh = br.h * unit;
      const bcr = unit * 0.13;

      ctx.fillStyle = hexToRgba(br.color, 0.18);
      ctx.beginPath();
      ctx.roundRect(bx - 1.5, by - 1.5, bw + 3, bh + 3, bcr + 2);
      ctx.fill();

      const bg = ctx.createLinearGradient(bx, by, bx + bw, by + bh);
      bg.addColorStop(0, br.color);
      bg.addColorStop(1, hexToRgba(br.color, 0.55));
      ctx.fillStyle = bg;
      ctx.beginPath();
      ctx.roundRect(bx, by, bw, bh, bcr);
      ctx.fill();

      ctx.fillStyle = hexToRgba(br.hi, 0.5);
      ctx.beginPath();
      ctx.roundRect(bx + bw * 0.08, by + bh * 0.1, bw * 0.84, bh * 0.26, unit * 0.06);
      ctx.fill();

      if (br.hp < br.maxHp) {
        ctx.strokeStyle = 'rgba(255,255,255,0.85)';
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        ctx.moveTo(bx + bw * 0.22, by + bh * 0.12);
        ctx.lineTo(bx + bw * 0.46, by + bh * 0.54);
        ctx.lineTo(bx + bw * 0.38, by + bh * 0.88);
        ctx.moveTo(bx + bw * 0.46, by + bh * 0.54);
        ctx.lineTo(bx + bw * 0.74, by + bh * 0.36);
        ctx.stroke();
      }
      if (br.flash > 0.02) {
        ctx.fillStyle = `rgba(255,255,255,${br.flash * 0.7})`;
        ctx.beginPath();
        ctx.roundRect(bx, by, bw, bh, bcr);
        ctx.fill();
      }
    }

    // Power-up capsules
    for (const cap of this.capsules) {
      const cx = ox + cap.x * unit;
      const cy = oy + cap.y * unit;
      const cw = unit * 1.42;
      const ch = unit * 0.48;
      ctx.fillStyle = XColors.raised;
      ctx.strokeStyle = cap.color;
      ctx.lineWidth = 1.8;
      ctx.beginPath();
      ctx.roundRect(cx - cw * 0.5, cy - ch * 0.5, cw, ch, ch * 0.5);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = cap.color;
      ctx.font = `800 ${Math.round(unit * 0.23)}px ui-monospace, monospace`;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(cap.label, cx, cy);
    }

    // Energy-Core Paddle
    const pAccent = isFire ? XColors.accent : this.wideTimer > 0 ? XColors.neonEmerald : XColors.neonCyan;
    const pw = this.paddleW * unit;
    const ph = this.PADDLE_H * unit;
    const pl = ox + this.paddleX * unit - pw * 0.5;
    const pt = oy + this.PADDLE_Y * unit - ph * 0.5;
    ctx.fillStyle = hexToRgba(pAccent, 0.26 + this.paddleFlash * 0.35);
    ctx.beginPath();
    ctx.roundRect(pl - 3, pt - 3, pw + 6, ph + 6, ph * 0.7);
    ctx.fill();
    ctx.fillStyle = XColors.raised;
    ctx.strokeStyle = pAccent;
    ctx.lineWidth = 1.6;
    ctx.beginPath();
    ctx.roundRect(pl, pt, pw, ph, ph * 0.5);
    ctx.fill();
    ctx.stroke();
    const pg = ctx.createLinearGradient(pl, 0, pl + pw, 0);
    pg.addColorStop(0, pAccent);
    pg.addColorStop(0.5, '#FFFFFF');
    pg.addColorStop(1, pAccent);
    ctx.fillStyle = pg;
    ctx.beginPath();
    ctx.roundRect(pl + pw * 0.08, pt + ph * 0.16, pw * 0.84, ph * 0.32, ph * 0.2);
    ctx.fill();

    // Balls + comet trails
    for (const b of this.balls) {
      for (let i = 0; i < b.trail.length - 1; i++) {
        const frac = 1 - i / b.trail.length;
        ctx.strokeStyle = hexToRgba(ballCol, frac * 0.45);
        ctx.lineWidth = b.r * unit * 1.7 * frac;
        ctx.lineCap = 'round';
        ctx.beginPath();
        ctx.moveTo(ox + b.trail[i].x * unit, oy + b.trail[i].y * unit);
        ctx.lineTo(ox + b.trail[i + 1].x * unit, oy + b.trail[i + 1].y * unit);
        ctx.stroke();
      }
      const bx = ox + b.x * unit;
      const by = oy + b.y * unit;
      const r = b.r * unit;
      const bg = ctx.createRadialGradient(bx, by, 0, bx, by, r * 2.8);
      bg.addColorStop(0, hexToRgba(ballCol, 0.6));
      bg.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = bg;
      ctx.beginPath();
      ctx.arc(bx, by, r * 2.8, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = ballCol;
      ctx.beginPath();
      ctx.arc(bx, by, r, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#FFFFFF';
      ctx.beginPath();
      ctx.arc(bx, by, r * 0.55, 0, Math.PI * 2);
      ctx.fill();
    }

    if (this.balls.some((b) => b.docked) && !this.isGameOver) {
      ctx.fillStyle = 'rgba(18,18,20,0.85)';
      ctx.strokeStyle = hexToRgba(XColors.neonCyan, 0.65);
      ctx.lineWidth = 1.4;
      const bw = Math.min(boardW * 0.82, 260);
      ctx.beginPath();
      ctx.roundRect(ox + (boardW - bw) * 0.5, oy + boardH * 0.68, bw, 32, 16);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = XColors.neonCyan;
      ctx.font = '800 11px system-ui, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('CLICK OR PRESS SPACE TO LAUNCH', ox + boardW * 0.5, oy + boardH * 0.68 + 16);
    }

    ctx.strokeStyle = isFire ? hexToRgba(XColors.accent, 0.8) : XColors.border;
    ctx.lineWidth = 2.4;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.stroke();

    this.fx.renderOverlays(ctx, ox, oy, unit, boardW, boardH, cr);
  }
}
