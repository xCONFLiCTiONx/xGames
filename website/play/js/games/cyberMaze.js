import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba } from '../core/palette.js';

const MDIRS = {
  NONE: { dx: 0, dy: 0, key: 'NONE' },
  UP: { dx: 0, dy: -1, key: 'UP' },
  DOWN: { dx: 0, dy: 1, key: 'DOWN' },
  LEFT: { dx: -1, dy: 0, key: 'LEFT' },
  RIGHT: { dx: 1, dy: 0, key: 'RIGHT' },
};

function oppDir(d) {
  if (d === MDIRS.UP) return MDIRS.DOWN;
  if (d === MDIRS.DOWN) return MDIRS.UP;
  if (d === MDIRS.LEFT) return MDIRS.RIGHT;
  if (d === MDIRS.RIGHT) return MDIRS.LEFT;
  return MDIRS.NONE;
}

const HUNTERS_META = [
  { name: 'BLITZ', color: XColors.neonRose, sx: 17, sy: 1, delay: 0 },
  { name: 'VECTOR', color: XColors.neonViolet, sx: 1, sy: 1, delay: 2.2 },
  { name: 'PHANTOM', color: XColors.neonCyan, sx: 17, sy: 19, delay: 4.8 },
  { name: 'DRIFT', color: XColors.accent, sx: 1, sy: 19, delay: 7.5 },
];

const TEMPLATE = [
  '###################',
  '#........#........#',
  '#o##.###.#.###.##o#',
  '#.................#',
  '#.##.#.#####.#.##.#',
  '#....#...#...#....#',
  '####.### # ###.####',
  '   #.#       #.#   ',
  '####.# ##=## #.####',
  '    .  #   #  .    ',
  '####.# ##### #.####',
  '   #.#       #.#   ',
  '####.# ##### #.####',
  '#........#........#',
  '#.##.###.#.###.##.#',
  '#o.#..... .....#.o#',
  '##.#.#.#####.#.#.##',
  '#....#...#...#....#',
  '#.######.#.######.#',
  '#.................#',
  '###################',
];

export class CyberMazeGame {
  static meta = {
    id: 'cyber_maze',
    title: 'CYBER MAZE',
    classicInspiration: 'Classic Maze Chase',
    tagline: 'Exact Pac-Maze gameplay inside a laser-etched obsidian labyrinth with 4 distinct Hunter AIs, warp tunnels & Overdrive power surges.',
    accent: XColors.neonGold,
    secondary: XColors.neonViolet,
    badge: 'PLAYABLE · #04',
    secondaryLabel: 'BEST WAVE',
    controlsHint: 'Arrow Keys / WASD or Swipe to steer · Pre-queue corners & grab Power Cores',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.COLS = 19;
    this.ROWS = 21;
    this.TUNNEL_ROW = 9;
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(CyberMazeGame.meta.id);
    this.drag = null;
    this.reset();
  }

  setDifficulty(diff) { this.difficulty = diff; }
  setPaused(p) { if (!this.isGameOver) this.isPaused = p; }

  reset() {
    this.score = 0;
    this.wave = 1;
    this.lives = 3;
    this.totalPellets = 0;
    this.huntersCaught = 0;
    this.isGameOver = false;
    this.isPaused = false;
    this.hasStarted = false;
    this.freezeTimer = 0;
    this.fx.clear();
    this.#loadMaze();
    this.#resetPositions();
  }

  #loadMaze() {
    this.pelletsRemaining = 0;
    this.grid = TEMPLATE.map((row) =>
      [...row].map((ch) => {
        if (ch === '#') return 1;
        if (ch === '.') { this.pelletsRemaining++; return 2; }
        if (ch === 'o') { this.pelletsRemaining++; return 3; }
        if (ch === '=') return 4;
        return 0;
      })
    );
  }

  #resetPositions() {
    this.rx = 9;
    this.ry = 15;
    this.rDir = MDIRS.LEFT;
    this.qDir = MDIRS.NONE;
    this.mouthPhase = 0;
    this.trail = [];
    this.overdriveTimer = 0;
    this.overdriveChain = 0;
    this.scatterTimer = 0;

    const k = this.difficulty.key;
    const relScale = k === 'easy' ? 2.15 : k === 'normal' ? 1.0 : k === 'hard' ? 0.65
      : Math.max(0.85, Math.min(2.0, 2.0 - (this.wave - 1) * 0.18 - this.skillRating * 0.45));

    this.hunters = [
      { meta: HUNTERS_META[0], x: 9, y: 7, dir: MDIRS.LEFT, mode: 'ACTIVE', release: 0, lx: -1, ly: -1 },
      { meta: HUNTERS_META[1], x: 9, y: 9, dir: MDIRS.UP, mode: 'IN_CORE', release: HUNTERS_META[1].delay * relScale, lx: -1, ly: -1 },
      { meta: HUNTERS_META[2], x: 8, y: 9, dir: MDIRS.UP, mode: 'IN_CORE', release: HUNTERS_META[2].delay * relScale, lx: -1, ly: -1 },
      { meta: HUNTERS_META[3], x: 10, y: 9, dir: MDIRS.UP, mode: 'IN_CORE', release: HUNTERS_META[3].delay * relScale, lx: -1, ly: -1 },
    ];
  }

  #isWall(c, r) {
    if (r < 0 || r >= this.ROWS) return true;
    if (c < 0 || c >= this.COLS) return r !== this.TUNNEL_ROW;
    return this.grid[r][c] === 1;
  }

  #canEnter(c, r) {
    if (r < 0 || r >= this.ROWS) return false;
    if (c < 0 || c >= this.COLS) return r === this.TUNNEL_ROW;
    return this.grid[r][c] !== 1 && this.grid[r][c] !== 4;
  }

  #wrap(c) { return c < 0 ? this.COLS - 1 : c >= this.COLS ? 0 : c; }

  #runnerSpeed() { return Math.min(7.4, 5.4 + (this.wave - 1) * 0.25); }

  #hunterSpeed() {
    const k = this.difficulty.key;
    if (k === 'easy') return Math.min(4.8, 2.95 + (this.wave - 1) * 0.16);
    if (k === 'normal') return Math.min(6.8, 4.05 + (this.wave - 1) * 0.30);
    if (k === 'hard') return Math.min(7.5, 4.95 + (this.wave - 1) * 0.38);
    return Math.min(6.6, 3.10 + this.skillRating * 0.55 + (this.wave - 1) * 0.24);
  }

  queueDir(d) {
    if (this.isGameOver || this.isPaused || d === MDIRS.NONE) return;
    if (!this.hasStarted) {
      this.hasStarted = true;
      if (this.#canEnter(9 + d.dx, 15 + d.dy)) this.rDir = d;
    }
    this.qDir = d;
    if (d === oppDir(this.rDir)) {
      this.rDir = d;
      this.qDir = MDIRS.NONE;
    }
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isGameOver || this.isPaused || !this.hasStarted) return;
    const cdt = Math.min(0.05, dt);
    if (this.freezeTimer > 0) { this.freezeTimer = Math.max(0, this.freezeTimer - cdt); return; }

    this.scatterTimer += cdt;
    if (this.overdriveTimer > 0) {
      this.overdriveTimer = Math.max(0, this.overdriveTimer - cdt);
      if (this.overdriveTimer <= 0) {
        this.overdriveChain = 0;
        for (const h of this.hunters) if (h.mode === 'FRIGHTENED') h.mode = 'ACTIVE';
      }
    }

    this.#updateRunner(cdt);
    this.#updateHunters(cdt);
    this.#checkCollisions();
  }

  #updateRunner(dt) {
    const move = this.#runnerSpeed() * dt;
    const tx = Math.round(this.rx);
    const ty = Math.round(this.ry);
    const dist = Math.hypot(this.rx - tx, this.ry - ty);

    if (this.qDir !== MDIRS.NONE && dist <= 0.28) {
      if (this.#canEnter(this.#wrap(tx + this.qDir.dx), ty + this.qDir.dy)) {
        this.rx = tx;
        this.ry = ty;
        this.rDir = this.qDir;
        this.qDir = MDIRS.NONE;
      }
    }

    if (this.rDir !== MDIRS.NONE) {
      const blocked = !this.#canEnter(this.#wrap(tx + this.rDir.dx), ty + this.rDir.dy);
      if (blocked) {
        const sx = tx - this.rx;
        const sy = ty - this.ry;
        const rem = Math.hypot(sx, sy);
        if (rem <= move) { this.rx = tx; this.ry = ty; }
        else { this.rx += (sx / rem) * move; this.ry += (sy / rem) * move; }
      } else {
        if (this.rDir.dx !== 0) this.ry += (ty - this.ry) * 0.45;
        else this.rx += (tx - this.rx) * 0.45;
        this.rx += this.rDir.dx * move;
        this.ry += this.rDir.dy * move;
        this.mouthPhase = (this.mouthPhase + dt * 13) % (Math.PI * 2);
      }
    }

    if (this.rx < -0.45) { this.rx = this.COLS - 0.55; this.trail = []; }
    else if (this.rx > this.COLS - 0.55) { this.rx = -0.45; this.trail = []; }

    this.trail.unshift([this.rx, this.ry]);
    if (this.trail.length > 9) this.trail.pop();

    const cx = Math.max(0, Math.min(this.COLS - 1, Math.round(this.rx)));
    const cy = Math.max(0, Math.min(this.ROWS - 1, Math.round(this.ry)));
    const cell = this.grid[cy][cx];
    if (cell === 2 || cell === 3) {
      this.grid[cy][cx] = 0;
      this.pelletsRemaining--;
      this.totalPellets++;
      const isPower = cell === 3;
      this.score += isPower ? 50 : 10;
      if (isPower) {
        const k = this.difficulty.key;
        const dur = k === 'easy' ? 10.5 - (this.wave - 1) * 0.3 : k === 'normal' ? 7.5 - (this.wave - 1) * 0.45 : k === 'hard' ? 5.2 - (this.wave - 1) * 0.35 : 9.5 - this.skillRating * 1.4 - (this.wave - 1) * 0.45;
        this.overdriveTimer = Math.max(3.2, dur);
        this.overdriveChain = 0;
        for (const h of this.hunters) {
          if (h.mode === 'ACTIVE') { h.mode = 'FRIGHTENED'; h.dir = oppDir(h.dir); h.lx = -1; h.ly = -1; }
        }
        this.host.audio.playLineClear(3, 1);
        this.fx.triggerShake(0.6);
        this.fx.triggerFlash(XColors.neonViolet, 0.2);
        this.fx.emitShockwave(cx + 0.5, cy + 0.5, 5.2, XColors.neonGold);
        this.fx.emitBurst(cx + 0.5, cy + 0.5, XColors.neonGold, 18, 9);
        this.fx.emitCallout('OVERDRIVE!', 'HUNT THE HUNTERS', 9.5, 6.5, XColors.neonGold);
      } else {
        this.host.audio.playMove();
      }
      if (this.pelletsRemaining <= 0) {
        this.wave++;
        this.score += 500;
        this.#loadMaze();
        this.#resetPositions();
        this.freezeTimer = 0.65;
        this.host.audio.playLevelUp();
        this.fx.triggerFlash(XColors.neonGold, 0.24);
        this.fx.emitCallout(`WAVE ${this.wave}`, 'GRID RESTORED +500', 9.5, 10.5, XColors.neonGold);
      }
    }
  }

  #updateHunters(dt) {
    const k = this.difficulty.key;
    const scatLen = k === 'easy' ? 10 : k === 'normal' ? 6 : k === 'hard' ? 4 : Math.max(5, 9 - (this.wave - 1) * 0.7 - this.skillRating * 1.5);
    const isScatter = (this.scatterTimer % (scatLen + 16)) < scatLen;
    const blitz = this.hunters[0];

    for (const h of this.hunters) {
      if (h.mode === 'IN_CORE') {
        h.release -= dt;
        if (h.release <= 0) {
          const dx = 9 - h.x;
          const dy = 7 - h.y;
          const d = Math.hypot(dx, dy);
          const step = 4.2 * dt;
          if (d <= step) {
            h.x = 9; h.y = 7;
            h.mode = this.overdriveTimer > 0 ? 'FRIGHTENED' : 'ACTIVE';
            h.dir = Math.random() < 0.5 ? MDIRS.LEFT : MDIRS.RIGHT;
            h.lx = -1; h.ly = -1;
          } else { h.x += (dx / d) * step; h.y += (dy / d) * step; }
        }
        continue;
      }

      const spd = h.mode === 'FRIGHTENED' ? this.#hunterSpeed() * 0.58 : h.mode === 'EATEN' ? this.#hunterSpeed() * 1.75 : this.#hunterSpeed();
      const tx = Math.max(0, Math.min(this.COLS - 1, Math.round(h.x)));
      const ty = Math.max(0, Math.min(this.ROWS - 1, Math.round(h.y)));
      const d = Math.hypot(h.x - tx, h.y - ty);

      if (h.mode === 'EATEN' && tx === 9 && ty === 7 && d < 0.25) {
        h.x = 9; h.y = 9; h.mode = 'IN_CORE'; h.release = 1.4; continue;
      }

      if (d <= 0.16 && (tx !== h.lx || ty !== h.ly)) {
        h.x = tx; h.y = ty; h.lx = tx; h.ly = ty;
        const cands = [MDIRS.UP, MDIRS.LEFT, MDIRS.DOWN, MDIRS.RIGHT].filter((dir) => dir !== oppDir(h.dir) && this.#canEnter(this.#wrap(tx + dir.dx), ty + dir.dy));
        if (cands.length === 0) {
          const rev = oppDir(h.dir);
          h.dir = this.#canEnter(this.#wrap(tx + rev.dx), ty + rev.dy) ? rev : MDIRS.NONE;
        } else if (cands.length === 1) {
          h.dir = cands[0];
        } else if (h.mode === 'FRIGHTENED') {
          h.dir = cands[Math.floor(Math.random() * cands.length)];
        } else {
          let gx, gy;
          if (h.mode === 'EATEN') { gx = 9; gy = 7; }
          else if (isScatter) { gx = h.meta.sx; gy = h.meta.sy; }
          else if (h.meta.name === 'BLITZ') { gx = this.rx; gy = this.ry; }
          else if (h.meta.name === 'VECTOR') { gx = this.rx + this.rDir.dx * 4; gy = this.ry + this.rDir.dy * 4; }
          else if (h.meta.name === 'PHANTOM') {
            const ax = this.rx + this.rDir.dx * 2;
            const ay = this.ry + this.rDir.dy * 2;
            gx = ax + (ax - blitz.x); gy = ay + (ay - blitz.y);
          } else {
            if (Math.hypot(h.x - this.rx, h.y - this.ry) > 5) { gx = this.rx; gy = this.ry; }
            else { gx = h.meta.sx; gy = h.meta.sy; }
          }
          h.dir = cands.reduce((best, cur) => {
            const bd = (tx + best.dx - gx) ** 2 + (ty + best.dy - gy) ** 2;
            const cd = (tx + cur.dx - gx) ** 2 + (ty + cur.dy - gy) ** 2;
            return cd < bd ? cur : best;
          });
        }
      }

      h.x += h.dir.dx * spd * dt;
      h.y += h.dir.dy * spd * dt;
      if (h.x < -0.45) { h.x = this.COLS - 0.55; h.lx = -1; }
      else if (h.x > this.COLS - 0.55) { h.x = -0.45; h.lx = -1; }
    }
  }

  #checkCollisions() {
    for (const h of this.hunters) {
      if (h.mode === 'IN_CORE' || h.mode === 'EATEN') continue;
      if (Math.hypot(h.x - this.rx, h.y - this.ry) < 0.62) {
        if (h.mode === 'FRIGHTENED') {
          h.mode = 'EATEN'; h.lx = -1; h.ly = -1;
          this.overdriveChain++;
          this.huntersCaught++;
          const pts = 200 << Math.min(3, this.overdriveChain - 1);
          this.score += pts;
          this.freezeTimer = 0.14;
          this.host.audio.playLineClear(4, this.overdriveChain);
          this.fx.triggerShake(0.85);
          this.fx.emitShockwave(h.x + 0.5, h.y + 0.5, 4.5, XColors.neonCyan);
          this.fx.emitBurst(h.x + 0.5, h.y + 0.5, h.meta.color, 22, 10);
          this.fx.emitCallout(`+${pts}`, `${h.meta.name} PURGED`, Math.max(4, Math.min(15, h.x + 0.5)), Math.max(3, Math.min(18, h.y + 0.5)), XColors.neonCyan);
        } else {
          this.lives--;
          this.overdriveTimer = 0;
          this.overdriveChain = 0;
          if (this.lives <= 0) {
            this.isGameOver = true;
            this.host.audio.playGameOver();
            this.fx.triggerShake(1.5);
            this.fx.triggerFlash(XColors.danger, 0.3);
            const id = CyberMazeGame.meta.id;
            const isNewRecord = this.host.store.recordScore(id, this.score);
            this.host.store.recordBestSecondary(id, this.wave);
            this.host.store.recordSkillRun(id, Math.min(1, (this.wave - 1) / 4 + this.totalPellets / 260));
            this.host.onGameOver({
              score: this.score,
              highScore: this.host.store.getHighScore(id),
              isNewRecord,
              stats: [
                ['WAVE', String(this.wave)],
                ['PELLETS', String(this.totalPellets)],
                ['HUNTERS', String(this.huntersCaught)],
              ],
            });
          } else {
            this.host.audio.playHardDrop();
            this.fx.triggerShake(1.2);
            this.fx.triggerFlash(XColors.danger, 0.25);
            this.fx.emitBurst(this.rx + 0.5, this.ry + 0.5, XColors.neonGold, 24, 10);
            this.#resetPositions();
            this.freezeTimer = 0.75;
          }
          return;
        }
      }
    }
  }

  onKeyDown(code) {
    if (code === 'ArrowUp' || code === 'KeyW') this.queueDir(MDIRS.UP);
    else if (code === 'ArrowDown' || code === 'KeyS') this.queueDir(MDIRS.DOWN);
    else if (code === 'ArrowLeft' || code === 'KeyA') this.queueDir(MDIRS.LEFT);
    else if (code === 'ArrowRight' || code === 'KeyD') this.queueDir(MDIRS.RIGHT);
  }

  onPointerDown(x, y) { this.drag = { x, y }; }
  onPointerMove(x, y) {
    if (!this.drag) return;
    const dx = x - this.drag.x;
    const dy = y - this.drag.y;
    if (Math.abs(dx) >= 24 || Math.abs(dy) >= 24) {
      if (Math.abs(dx) > Math.abs(dy)) this.queueDir(dx > 0 ? MDIRS.RIGHT : MDIRS.LEFT);
      else this.queueDir(dy > 0 ? MDIRS.DOWN : MDIRS.UP);
      this.drag = { x, y };
    }
  }
  onPointerUp() { this.drag = null; }

  getHud() {
    const best = Math.max(this.host.store.getHighScore(CyberMazeGame.meta.id), this.score);
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.neonGold },
        { label: 'BEST', value: String(best), color: XColors.accentBright },
        { label: 'WAVE', value: String(this.wave), color: XColors.neonCobalt },
        { label: 'LIVES', value: '●'.repeat(Math.max(0, this.lives)) || '0', color: XColors.neonGold },
      ],
    };
  }

  render(ctx, width, height, elapsed) {
    const cell = Math.min((width - 16) / this.COLS, (height - 16) / this.ROWS);
    const boardW = cell * this.COLS;
    const boardH = cell * this.ROWS;
    const [sx, sy] = this.fx.getShakeOffset(cell);
    const ox = (width - boardW) * 0.5 + sx;
    const oy = (height - boardH) * 0.5 + sy;
    const inOD = this.overdriveTimer > 0;
    const wallCol = inOD ? XColors.neonViolet : XColors.neonCobalt;

    ctx.fillStyle = XColors.bgDeep;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cell * 0.5);
    ctx.fill();

    // Runner headlight
    const rx = ox + (this.rx + 0.5) * cell;
    const ry = oy + (this.ry + 0.5) * cell;
    const hg = ctx.createRadialGradient(rx, ry, 0, rx, ry, cell * 4.4);
    hg.addColorStop(0, hexToRgba(inOD ? XColors.neonGold : XColors.accent, 0.17));
    hg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = hg;
    ctx.beginPath();
    ctx.arc(rx, ry, cell * 4.4, 0, Math.PI * 2);
    ctx.fill();

    // Laser-etched walls
    const edgeW = Math.max(1.7, cell * 0.1);
    for (let r = 0; r < this.ROWS; r++) {
      for (let c = 0; c < this.COLS; c++) {
        const v = this.grid[r][c];
        const x = ox + c * cell;
        const y = oy + r * cell;
        if (v === 1) {
          ctx.fillStyle = '#151720';
          ctx.fillRect(x, y, cell + 0.5, cell + 0.5);
          const drawEdge = (x1, y1, x2, y2) => {
            ctx.strokeStyle = hexToRgba(wallCol, 0.28);
            ctx.lineWidth = edgeW * 2.6;
            ctx.lineCap = 'round';
            ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke();
            ctx.strokeStyle = hexToRgba(wallCol, 0.9);
            ctx.lineWidth = edgeW;
            ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke();
          };
          if (!this.#isWall(c, r - 1)) drawEdge(x, y + 1, x + cell, y + 1);
          if (!this.#isWall(c, r + 1)) drawEdge(x, y + cell - 1, x + cell, y + cell - 1);
          if (!this.#isWall(c - 1, r)) drawEdge(x + 1, y, x + 1, y + cell);
          if (!this.#isWall(c + 1, r)) drawEdge(x + cell - 1, y, x + cell - 1, y + cell);
        } else if (v === 4) {
          ctx.strokeStyle = '#FECDD3';
          ctx.lineWidth = cell * 0.12;
          ctx.beginPath(); ctx.moveTo(x, y + cell * 0.5); ctx.lineTo(x + cell, y + cell * 0.5); ctx.stroke();
        }
      }
    }

    // Pellets & Power Cores
    const pulse = 0.5 + 0.5 * Math.sin(elapsed * 6.5);
    for (let r = 0; r < this.ROWS; r++) {
      for (let c = 0; c < this.COLS; c++) {
        const v = this.grid[r][c];
        if (v !== 2 && v !== 3) continue;
        const cx = ox + (c + 0.5) * cell;
        const cy = oy + (r + 0.5) * cell;
        if (v === 2) {
          ctx.fillStyle = XColors.accentBright;
          ctx.beginPath(); ctx.arc(cx, cy, cell * 0.11, 0, Math.PI * 2); ctx.fill();
        } else {
          const pr = cell * (0.28 + pulse * 0.08);
          ctx.strokeStyle = hexToRgba(XColors.neonGold, 0.85);
          ctx.lineWidth = 1.5;
          ctx.beginPath(); ctx.arc(cx, cy, cell * (0.42 + pulse * 0.06), 0, Math.PI * 2); ctx.stroke();
          ctx.fillStyle = XColors.neonGold;
          ctx.beginPath(); ctx.arc(cx, cy, pr, 0, Math.PI * 2); ctx.fill();
          ctx.fillStyle = '#FFFFFF';
          ctx.beginPath(); ctx.arc(cx, cy, pr * 0.5, 0, Math.PI * 2); ctx.fill();
        }
      }
    }

    // Runner
    const baseAng = this.rDir === MDIRS.DOWN ? Math.PI * 0.5 : this.rDir === MDIRS.LEFT ? Math.PI : this.rDir === MDIRS.UP ? Math.PI * 1.5 : 0;
    const mouth = ((10 + (0.5 + 0.5 * Math.sin(this.mouthPhase)) * 32) * Math.PI) / 180;
    const rr = cell * 0.44;
    ctx.fillStyle = inOD ? '#FEF08A' : XColors.neonGold;
    ctx.beginPath();
    ctx.moveTo(rx, ry);
    ctx.arc(rx, ry, rr, baseAng + mouth, baseAng + Math.PI * 2 - mouth);
    ctx.closePath();
    ctx.fill();

    // Spectral Hunters
    const blink = inOD && this.overdriveTimer <= 2 && Math.floor(elapsed * 9) % 2 === 0;
    for (const h of this.hunters) {
      const hx = ox + (h.x + 0.5) * cell;
      const hy = oy + (h.y + 0.5) * cell;
      const hr = cell * 0.44;
      const isF = h.mode === 'FRIGHTENED';
      if (h.mode !== 'EATEN') {
        const col = isF ? (blink ? '#F4F4F5' : '#2563EB') : h.meta.color;
        ctx.fillStyle = col;
        ctx.beginPath();
        ctx.arc(hx, hy - hr * 0.05, hr * 0.92, Math.PI, 0);
        ctx.lineTo(hx + hr * 0.92, hy + hr * 0.88);
        ctx.lineTo(hx + hr * 0.45, hy + hr * 0.65);
        ctx.lineTo(hx, hy + hr * 0.88);
        ctx.lineTo(hx - hr * 0.45, hy + hr * 0.65);
        ctx.lineTo(hx - hr * 0.92, hy + hr * 0.88);
        ctx.closePath();
        ctx.fill();
      }
      for (const s of [-1, 1]) {
        const ex = hx + hr * 0.34 * s;
        const ey = hy - hr * 0.12;
        ctx.fillStyle = isF && !blink ? '#93C5FD' : '#FFFFFF';
        ctx.beginPath(); ctx.arc(ex, ey, hr * 0.24, 0, Math.PI * 2); ctx.fill();
        if (!isF) {
          ctx.fillStyle = XColors.bgDeep;
          ctx.beginPath(); ctx.arc(ex + h.dir.dx * hr * 0.1, ey + h.dir.dy * hr * 0.1, hr * 0.12, 0, Math.PI * 2); ctx.fill();
        }
      }
    }

    if (!this.hasStarted && !this.isGameOver) {
      ctx.fillStyle = 'rgba(18,18,20,0.85)';
      ctx.strokeStyle = hexToRgba(XColors.neonGold, 0.65);
      ctx.lineWidth = 1.4;
      const bw = Math.min(boardW * 0.85, 280);
      ctx.beginPath();
      ctx.roundRect(ox + (boardW - bw) * 0.5, oy + boardH - 46, bw, 32, 16);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = XColors.neonGold;
      ctx.font = '800 11px system-ui, sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('PRESS ARROW / WASD OR SWIPE TO ENTER', ox + boardW * 0.5, oy + boardH - 30);
    }

    this.fx.renderOverlays(ctx, ox, oy, cell, boardW, boardH, cell * 0.5);
  }
}
