import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba } from '../core/palette.js';

const TETROMINOES = {
  I: {
    color: XColors.neonCyan, hi: '#A5F3FC', core: '#0E7490',
    states: [
      [[0, 1], [1, 1], [2, 1], [3, 1]],
      [[2, 0], [2, 1], [2, 2], [2, 3]],
      [[0, 2], [1, 2], [2, 2], [3, 2]],
      [[1, 0], [1, 1], [1, 2], [1, 3]],
    ],
  },
  O: {
    color: XColors.neonGold, hi: '#FEF08A', core: '#B45309',
    states: [
      [[1, 0], [2, 0], [1, 1], [2, 1]],
      [[1, 0], [2, 0], [1, 1], [2, 1]],
      [[1, 0], [2, 0], [1, 1], [2, 1]],
      [[1, 0], [2, 0], [1, 1], [2, 1]],
    ],
  },
  T: {
    color: XColors.neonViolet, hi: '#E9D5FF', core: '#6B21A8',
    states: [
      [[1, 0], [0, 1], [1, 1], [2, 1]],
      [[1, 0], [1, 1], [2, 1], [1, 2]],
      [[0, 1], [1, 1], [2, 1], [1, 2]],
      [[1, 0], [0, 1], [1, 1], [1, 2]],
    ],
  },
  S: {
    color: XColors.neonEmerald, hi: '#A7F3D0', core: '#047857',
    states: [
      [[1, 0], [2, 0], [0, 1], [1, 1]],
      [[1, 0], [1, 1], [2, 1], [2, 2]],
      [[1, 1], [2, 1], [0, 2], [1, 2]],
      [[0, 0], [0, 1], [1, 1], [1, 2]],
    ],
  },
  Z: {
    color: XColors.neonRose, hi: '#FECDD3', core: '#BE123C',
    states: [
      [[0, 0], [1, 0], [1, 1], [2, 1]],
      [[2, 0], [1, 1], [2, 1], [1, 2]],
      [[0, 1], [1, 1], [1, 2], [2, 2]],
      [[1, 0], [0, 1], [1, 1], [0, 2]],
    ],
  },
  J: {
    color: XColors.neonCobalt, hi: '#BFDBFE', core: '#1D4ED8',
    states: [
      [[0, 0], [0, 1], [1, 1], [2, 1]],
      [[1, 0], [2, 0], [1, 1], [1, 2]],
      [[0, 1], [1, 1], [2, 1], [2, 2]],
      [[1, 0], [1, 1], [0, 2], [1, 2]],
    ],
  },
  L: {
    color: XColors.accent, hi: XColors.accentBright, core: '#9A3412',
    states: [
      [[2, 0], [0, 1], [1, 1], [2, 1]],
      [[1, 0], [1, 1], [1, 2], [2, 2]],
      [[0, 1], [1, 1], [2, 1], [0, 2]],
      [[0, 0], [1, 0], [1, 1], [1, 2]],
    ],
  },
};

const KEYS = Object.keys(TETROMINOES);

const JLSTZ_KICKS = {
  '0>1': [[0, 0], [-1, 0], [-1, -1], [0, 2], [-1, 2]],
  '1>0': [[0, 0], [1, 0], [1, 1], [0, -2], [1, -2]],
  '1>2': [[0, 0], [1, 0], [1, 1], [0, -2], [1, -2]],
  '2>1': [[0, 0], [-1, 0], [-1, -1], [0, 2], [-1, 2]],
  '2>3': [[0, 0], [1, 0], [1, -1], [0, 2], [1, 2]],
  '3>2': [[0, 0], [-1, 0], [-1, 1], [0, -2], [-1, -2]],
  '3>0': [[0, 0], [-1, 0], [-1, 1], [0, -2], [-1, -2]],
  '0>3': [[0, 0], [1, 0], [1, -1], [0, 2], [1, 2]],
};

const I_KICKS = {
  '0>1': [[0, 0], [-2, 0], [1, 0], [-2, 1], [1, -2]],
  '1>0': [[0, 0], [2, 0], [-1, 0], [2, -1], [-1, 2]],
  '1>2': [[0, 0], [-1, 0], [2, 0], [-1, -2], [2, 1]],
  '2>1': [[0, 0], [1, 0], [-2, 0], [1, 2], [-2, -1]],
  '2>3': [[0, 0], [2, 0], [-1, 0], [2, -1], [-1, 2]],
  '3>2': [[0, 0], [-2, 0], [1, 0], [-2, 1], [1, -2]],
  '3>0': [[0, 0], [1, 0], [-2, 0], [1, 2], [-2, -1]],
  '0>3': [[0, 0], [-1, 0], [2, 0], [-1, -2], [2, 1]],
};

export function drawCrystalBlock(ctx, x, y, sizePx, typeKey, pulseGlow = 0, isActive = false) {
  const def = TETROMINOES[typeKey];
  if (!def) return;
  const pad = sizePx * 0.055;
  const s = sizePx - pad * 2;
  const r = sizePx * 0.21;

  // Outer bloom
  ctx.fillStyle = hexToRgba(def.color, isActive ? 0.24 : 0.14);
  ctx.beginPath();
  ctx.roundRect(x - sizePx * 0.04, y - sizePx * 0.04, sizePx * 1.08, sizePx * 1.08, sizePx * 0.28);
  ctx.fill();

  // Main faceted gradient
  const grad = ctx.createLinearGradient(x, y, x + sizePx, y + sizePx);
  grad.addColorStop(0, def.color);
  grad.addColorStop(1, def.core);
  ctx.fillStyle = grad;
  ctx.beginPath();
  ctx.roundRect(x + pad, y + pad, s, s, r);
  ctx.fill();

  // Inner facet
  const inPad = sizePx * 0.21;
  const inS = sizePx - inPad * 2;
  if (inS > 2) {
    ctx.fillStyle = 'rgba(0,0,0,0.22)';
    ctx.beginPath();
    ctx.roundRect(x + inPad, y + inPad, inS, inS, sizePx * 0.11);
    ctx.fill();
  }

  // Top-left specular highlight
  const hiGrad = ctx.createLinearGradient(0, y + pad, 0, y + pad + s * 0.42);
  hiGrad.addColorStop(0, hexToRgba(def.hi, 0.72));
  hiGrad.addColorStop(1, 'rgba(255,255,255,0)');
  ctx.fillStyle = hiGrad;
  ctx.beginPath();
  ctx.roundRect(x + pad + s * 0.1, y + pad + s * 0.07, s * 0.8, s * 0.3, sizePx * 0.1);
  ctx.fill();

  if (pulseGlow > 0.01) {
    ctx.fillStyle = `rgba(255,255,255,${pulseGlow})`;
    ctx.beginPath();
    ctx.roundRect(x + pad, y + pad, s, s, r);
    ctx.fill();
  }

  ctx.strokeStyle = hexToRgba(def.hi, isActive ? 0.7 : 0.42);
  ctx.lineWidth = Math.max(1.1, sizePx * 0.045);
  ctx.beginPath();
  ctx.roundRect(x + pad, y + pad, s, s, r);
  ctx.stroke();
}

export class PrismStackGame {
  static meta = {
    id: 'prism_stack',
    title: 'PRISM STACK',
    classicInspiration: 'Classic Falling Blocks',
    tagline: 'Exact SRS & 7-bag gameplay inside a luminous obsidian crystal chamber with plasma trails, shockwaves & synth harmonics.',
    accent: XColors.accent,
    secondary: XColors.neonCyan,
    badge: 'PLAYABLE · #01',
    secondaryLabel: 'BEST LINES',
    controlsHint: '←/→ Move · ↑/Z Rotate · ↓ Soft Drop · Space Hard Drop · C/Shift Hold · Drag/Tap on Touch',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.COLS = 10;
    this.VISIBLE_ROWS = 20;
    this.BUFFER_ROWS = 2;
    this.TOTAL_ROWS = 22;
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(PrismStackGame.meta.id);
    this.dragState = null;
    this.reset();
  }

  setDifficulty(diff) {
    this.difficulty = diff;
  }

  setPaused(p) {
    if (!this.isGameOver) this.isPaused = p;
  }

  reset() {
    this.board = Array.from({ length: this.TOTAL_ROWS }, () => Array(this.COLS).fill(null));
    this.queue = [];
    this.holdPiece = null;
    this.canHold = true;
    this.activePiece = null;
    this.score = 0;
    this.lines = 0;
    this.level = 1;
    this.combo = -1;
    this.maxCombo = 0;
    this.backToBack = false;
    this.isGameOver = false;
    this.isPaused = false;
    this.lockTimer = 0;
    this.lockResetCount = 0;
    this.gravityAccum = 0;
    this.lastActionWasRotation = false;
    this.clearingRows = [];
    this.clearFlashTimer = 0;
    this.fx.clear();
    this.#refillQueue();
    this.#spawnNext();
  }

  #refillQueue() {
    while (this.queue.length < 7) {
      const bag = [...KEYS];
      for (let i = bag.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1));
        [bag[i], bag[j]] = [bag[j], bag[i]];
      }
      this.queue.push(...bag);
    }
  }

  #cellsOf(piece) {
    const st = TETROMINOES[piece.type].states[((piece.rotation % 4) + 4) % 4];
    return st.map(([dx, dy]) => [piece.x + dx, piece.y + dy]);
  }

  #isValid(piece) {
    for (const [cx, cy] of this.#cellsOf(piece)) {
      if (cx < 0 || cx >= this.COLS || cy >= this.TOTAL_ROWS) return false;
      if (cy >= 0 && this.board[cy][cx] !== null) return false;
    }
    return true;
  }

  #isOnGround(piece) {
    return !this.#isValid({ ...piece, y: piece.y + 1 });
  }

  #ghostY() {
    if (!this.activePiece) return null;
    let y = this.activePiece.y;
    while (this.#isValid({ ...this.activePiece, y: y + 1 })) y++;
    return y;
  }

  #lockDelaySeconds() {
    const key = this.difficulty.key;
    if (key === 'easy') return 0.68;
    if (key === 'normal') return 0.50;
    if (key === 'hard') return 0.42;
    return Math.max(0.48, Math.min(0.64, 0.62 - this.skillRating * 0.08 - (this.level - 1) * 0.01));
  }

  #gravityInterval() {
    const clamped = Math.max(1, Math.min(20, this.level));
    const key = this.difficulty.key;
    if (key === 'easy') {
      return Math.max(0.18, Math.pow(0.90 - (clamped - 1) * 0.004, clamped - 1) * 1.18);
    }
    if (key === 'normal') {
      return Math.max(0.045, Math.pow(0.85 - (clamped - 1) * 0.007, clamped - 1) * 0.85);
    }
    if (key === 'hard') {
      const eff = Math.min(20, clamped + 4);
      return Math.max(0.035, Math.pow(0.83 - (eff - 1) * 0.008, eff - 1) * 0.72);
    }
    const startBase = 1.08 - this.skillRating * 0.22;
    return Math.max(0.055, Math.pow(0.87 - (clamped - 1) * 0.006, clamped - 1) * startBase);
  }

  #spawnNext() {
    this.#refillQueue();
    const type = this.queue.shift();
    this.#refillQueue();
    this.#spawnPiece(type);
  }

  #spawnPiece(type) {
    const p = { type, x: 3, y: this.BUFFER_ROWS - 1, rotation: 0 };
    this.activePiece = p;
    if (!this.#isValid(p)) {
      this.#triggerGameOver();
    }
  }

  #resetLockIfGrounded() {
    if (this.activePiece && this.#isOnGround(this.activePiece) && this.lockResetCount < 15) {
      this.lockTimer = 0;
      this.lockResetCount++;
    }
  }

  moveHorizontal(dx) {
    if (this.isGameOver || this.isPaused || this.clearingRows.length || !this.activePiece) return false;
    const moved = { ...this.activePiece, x: this.activePiece.x + dx };
    if (!this.#isValid(moved)) return false;
    this.activePiece = moved;
    this.lastActionWasRotation = false;
    this.#resetLockIfGrounded();
    this.host.audio.playMove();
    return true;
  }

  softDrop() {
    if (this.isGameOver || this.isPaused || this.clearingRows.length || !this.activePiece) return false;
    const moved = { ...this.activePiece, y: this.activePiece.y + 1 };
    if (!this.#isValid(moved)) return false;
    this.activePiece = moved;
    this.score += 1;
    this.gravityAccum = 0;
    this.lastActionWasRotation = false;
    return true;
  }

  hardDrop() {
    if (this.isGameOver || this.isPaused || this.clearingRows.length || !this.activePiece) return;
    const startY = this.activePiece.y;
    const gy = this.#ghostY();
    if (gy === null) return;
    const dist = Math.max(0, gy - startY);
    this.activePiece = { ...this.activePiece, y: gy };
    this.score += dist * 2;
    if (dist > 0) this.lastActionWasRotation = false;
    const cellsX = [...new Set(this.#cellsOf(this.activePiece).map(([x]) => x))];
    const col = TETROMINOES[this.activePiece.type].color;
    this.fx.emitDropBeam(cellsX, startY - this.BUFFER_ROWS, gy - this.BUFFER_ROWS, col);
    this.fx.triggerShake(0.65);
    const avgX = cellsX.reduce((a, b) => a + b, 0) / cellsX.length + 0.5;
    this.fx.emitBurst(avgX, gy - this.BUFFER_ROWS + 1, col, 16, 6.5);
    this.host.audio.playHardDrop();
    this.#lockActive();
  }

  rotate(cw = true) {
    if (this.isGameOver || this.isPaused || this.clearingRows.length || !this.activePiece) return false;
    const p = this.activePiece;
    const from = p.rotation;
    const to = cw ? (from + 1) % 4 : (from + 3) % 4;
    const kicks = p.type === 'O' ? [[0, 0]] : (p.type === 'I' ? I_KICKS : JLSTZ_KICKS)[`${from}>${to}`] || [[0, 0]];
    for (const [kx, ky] of kicks) {
      const cand = { ...p, x: p.x + kx, y: p.y + ky, rotation: to };
      if (this.#isValid(cand)) {
        this.activePiece = cand;
        this.lastActionWasRotation = true;
        this.#resetLockIfGrounded();
        this.host.audio.playRotate();
        return true;
      }
    }
    return false;
  }

  hold() {
    if (this.isGameOver || this.isPaused || this.clearingRows.length || !this.canHold || !this.activePiece) return;
    const prev = this.holdPiece;
    this.holdPiece = this.activePiece.type;
    this.canHold = false;
    this.lockTimer = 0;
    this.lockResetCount = 0;
    this.gravityAccum = 0;
    this.lastActionWasRotation = false;
    if (prev === null) this.#spawnNext();
    else this.#spawnPiece(prev);
    this.host.audio.playHold();
  }

  #detectTSpin(piece) {
    if (piece.type !== 'T' || !this.lastActionWasRotation) return false;
    const cx = piece.x + 1;
    const cy = piece.y + 1;
    const corners = [[cx - 1, cy - 1], [cx + 1, cy - 1], [cx - 1, cy + 1], [cx + 1, cy + 1]];
    let occ = 0;
    for (const [x, y] of corners) {
      if (x < 0 || x >= this.COLS || y < 0 || y >= this.TOTAL_ROWS || this.board[y][x] !== null) occ++;
    }
    return occ >= 3;
  }

  #lockActive() {
    const p = this.activePiece;
    if (!p) return;
    const cells = this.#cellsOf(p);
    const isTSpin = this.#detectTSpin(p);
    let aboveVisible = true;
    for (const [cx, cy] of cells) {
      if (cy >= 0 && cy < this.TOTAL_ROWS && cx >= 0 && cx < this.COLS) {
        this.board[cy][cx] = p.type;
      }
      if (cy >= this.BUFFER_ROWS) aboveVisible = false;
    }
    this.host.audio.playSoftLock();
    this.activePiece = null;
    this.canHold = true;
    this.lockTimer = 0;
    this.lockResetCount = 0;
    this.gravityAccum = 0;

    if (aboveVisible) {
      this.#triggerGameOver();
      return;
    }

    const fullRows = [];
    for (let r = 0; r < this.TOTAL_ROWS; r++) {
      if (this.board[r].every((c) => c !== null)) fullRows.push(r);
    }

    if (fullRows.length > 0) {
      this.combo++;
      if (this.combo > this.maxCombo) this.maxCombo = this.combo;
      const count = fullRows.length;
      const difficult = count === 4 || isTSpin;
      const base =
        isTSpin && count === 1 ? 800 :
        isTSpin && count === 2 ? 1200 :
        isTSpin && count >= 3 ? 1600 :
        count === 1 ? 100 : count === 2 ? 300 : count === 3 ? 500 : 800;
      const b2b = difficult && this.backToBack;
      const awarded = Math.round(base * this.level * (b2b ? 1.5 : 1)) + (this.combo > 0 ? 50 * this.combo * this.level : 0);
      this.score += awarded;
      this.lines += count;
      this.backToBack = difficult;

      const newLvl = Math.floor(this.lines / 10) + 1;
      if (newLvl > this.level) {
        this.level = newLvl;
        this.host.audio.playLevelUp();
        this.fx.emitCallout(`LEVEL ${newLvl}`, 'SPEED BOOST', 5, 5, XColors.success);
      }

      this.clearingRows = fullRows;
      this.clearFlashTimer = 0.14;
      this.host.audio.playLineClear(count, this.combo);

      for (const r of fullRows) {
        const vr = r - this.BUFFER_ROWS;
        for (let c = 0; c < this.COLS; c++) {
          const col = TETROMINOES[this.board[r][c]]?.color || XColors.accent;
          this.fx.emitBurst(c + 0.5, vr + 0.5, col, count >= 4 ? 6 : 4, count >= 4 ? 11 : 7.5);
        }
      }
      const midRow = fullRows.reduce((a, b) => a + (b - this.BUFFER_ROWS), 0) / fullRows.length + 0.5;
      const callCol = isTSpin ? XColors.neonViolet : count >= 4 ? XColors.neonCyan : count === 3 ? XColors.accentBright : XColors.accent;
      this.fx.emitShockwave(5, midRow, count >= 4 ? 7.5 : 5, callCol);
      this.fx.triggerShake(count >= 4 ? 1.35 : 0.75);
      this.fx.triggerFlash(callCol, count >= 4 ? 0.24 : 0.12);
      const title = isTSpin ? 'T-SPIN!' : count >= 4 ? 'QUAD PRISM!' : count === 3 ? 'TRIPLE!' : count === 2 ? 'DOUBLE!' : 'CLEAR';
      this.fx.emitCallout(title, `+${awarded}`, 5, Math.max(3, Math.min(16, midRow)), callCol);
    } else {
      this.combo = -1;
      this.#spawnNext();
    }
  }

  #collapseCleared() {
    const clearSet = new Set(this.clearingRows);
    this.clearingRows = [];
    let write = this.TOTAL_ROWS - 1;
    for (let read = this.TOTAL_ROWS - 1; read >= 0; read--) {
      if (!clearSet.has(read)) {
        if (write !== read) this.board[write] = [...this.board[read]];
        write--;
      }
    }
    while (write >= 0) {
      this.board[write] = Array(this.COLS).fill(null);
      write--;
    }
  }

  #triggerGameOver() {
    if (this.isGameOver) return;
    this.isGameOver = true;
    this.host.audio.playGameOver();
    this.fx.triggerShake(1.2);
    this.fx.triggerFlash(XColors.danger, 0.28);
    const id = PrismStackGame.meta.id;
    const isNewRecord = this.host.store.recordScore(id, this.score);
    this.host.store.recordBestSecondary(id, this.lines);
    this.host.store.recordSkillRun(id, Math.min(1, this.lines / 60));
    this.host.onGameOver({
      score: this.score,
      highScore: this.host.store.getHighScore(id),
      isNewRecord,
      stats: [
        ['LINES', String(this.lines)],
        ['LEVEL', String(this.level)],
        ['MAX COMBO', this.maxCombo >= 1 ? `x${this.maxCombo + 1}` : '—'],
      ],
    });
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isGameOver || this.isPaused) return;
    const cdt = Math.min(0.1, dt);

    if (this.clearingRows.length > 0) {
      this.clearFlashTimer -= cdt;
      if (this.clearFlashTimer <= 0) {
        this.#collapseCleared();
        this.#spawnNext();
      }
      return;
    }

    if (!this.activePiece) return;
    if (this.#isOnGround(this.activePiece)) {
      this.lockTimer += cdt;
      if (this.lockTimer >= this.#lockDelaySeconds()) this.#lockActive();
    } else {
      this.lockTimer = 0;
      const interval = this.#gravityInterval();
      this.gravityAccum += cdt;
      while (this.gravityAccum >= interval) {
        this.gravityAccum -= interval;
        const moved = { ...this.activePiece, y: this.activePiece.y + 1 };
        if (this.#isValid(moved)) {
          this.activePiece = moved;
          this.lastActionWasRotation = false;
        } else {
          this.gravityAccum = 0;
          break;
        }
      }
    }
  }

  onKeyDown(code) {
    if (code === 'ArrowLeft' || code === 'KeyA') this.moveHorizontal(-1);
    else if (code === 'ArrowRight' || code === 'KeyD') this.moveHorizontal(1);
    else if (code === 'ArrowDown' || code === 'KeyS') this.softDrop();
    else if (code === 'ArrowUp' || code === 'KeyX' || code === 'KeyW') this.rotate(true);
    else if (code === 'KeyZ') this.rotate(false);
    else if (code === 'Space') this.hardDrop();
    else if (code === 'KeyC' || code === 'ShiftLeft' || code === 'ShiftRight') this.hold();
  }

  onPointerDown(x, y) {
    this.dragState = { startX: x, startY: y, accX: 0, accY: 0, lastX: x, lastY: y, moved: false, hardDropped: false };
  }

  onPointerMove(x, y, rect) {
    if (!this.dragState || this.dragState.hardDropped) return;
    const dx = x - this.dragState.lastX;
    const dy = y - this.dragState.lastY;
    this.dragState.lastX = x;
    this.dragState.lastY = y;
    this.dragState.accX += dx;
    this.dragState.accY += dy;
    if (Math.hypot(x - this.dragState.startX, y - this.dragState.startY) > 12) this.dragState.moved = true;

    const cell = Math.max(24, rect.height / 20);
    if (dy > 38 && Math.abs(dy) > Math.abs(dx) * 1.8) {
      this.hardDrop();
      this.dragState.hardDropped = true;
      return;
    }
    if (this.dragState.accY < -cell * 2.4 && Math.abs(this.dragState.accY) > Math.abs(this.dragState.accX) * 1.6) {
      this.hold();
      this.dragState.hardDropped = true;
      return;
    }
    while (this.dragState.accX >= cell * 0.85) { this.moveHorizontal(1); this.dragState.accX -= cell * 0.85; }
    while (this.dragState.accX <= -cell * 0.85) { this.moveHorizontal(-1); this.dragState.accX += cell * 0.85; }
    while (this.dragState.accY >= cell * 0.9) { this.softDrop(); this.dragState.accY -= cell * 0.9; }
  }

  onPointerUp() {
    if (this.dragState && !this.dragState.moved) this.rotate(true);
    this.dragState = null;
  }

  getHud() {
    const best = Math.max(this.host.store.getHighScore(PrismStackGame.meta.id), this.score);
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.accent },
        { label: 'BEST', value: String(best), color: XColors.accentBright },
        { label: 'LVL', value: String(this.level), color: XColors.neonCyan },
        { label: 'LINES', value: String(this.lines), color: XColors.neonEmerald },
      ],
    };
  }

  render(ctx, width, height, elapsed) {
    // Layout: HOLD pod (left) | 10x20 Chamber (center) | NEXT 3 pod (right)
    const sideSpace = Math.min(110, width * 0.19);
    const availW = width - sideSpace * 2 - 20;
    const cell = Math.min(availW / this.COLS, (height - 16) / this.VISIBLE_ROWS);
    const boardW = cell * this.COLS;
    const boardH = cell * this.VISIBLE_ROWS;
    const [sx, sy] = this.fx.getShakeOffset(cell);
    const ox = (width - boardW) * 0.5 + sx;
    const oy = (height - boardH) * 0.5 + sy;
    const cr = cell * 0.4;

    const accentTint = this.activePiece ? TETROMINOES[this.activePiece.type].color : XColors.accent;

    // Chamber background
    ctx.fillStyle = XColors.bgDeep;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.fill();

    const amb = ctx.createRadialGradient(ox + boardW * 0.5, oy + boardH * 0.22, 0, ox + boardW * 0.5, oy + boardH * 0.22, boardW * 0.95);
    amb.addColorStop(0, hexToRgba(accentTint, 0.09));
    amb.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = amb;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.fill();

    // Vertical alignment rails under active piece
    if (this.activePiece && this.clearingRows.length === 0) {
      const cells = this.#cellsOf(this.activePiece);
      const minC = Math.max(0, Math.min(...cells.map(([c]) => c)));
      const maxC = Math.min(this.COLS - 1, Math.max(...cells.map(([c]) => c)));
      const railGrad = ctx.createLinearGradient(0, oy, 0, oy + boardH);
      railGrad.addColorStop(0, hexToRgba(accentTint, 0.03));
      railGrad.addColorStop(0.5, hexToRgba(accentTint, 0.075));
      railGrad.addColorStop(1, hexToRgba(accentTint, 0.02));
      ctx.fillStyle = railGrad;
      ctx.fillRect(ox + minC * cell, oy, (maxC - minC + 1) * cell, boardH);
    }

    // Micro-dot grid
    ctx.fillStyle = hexToRgba(XColors.border, 0.55);
    const dotR = Math.max(1.1, cell * 0.045);
    for (let r = 1; r < this.VISIBLE_ROWS; r++) {
      for (let c = 1; c < this.COLS; c++) {
        ctx.beginPath();
        ctx.arc(ox + c * cell, oy + r * cell, dotR, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Drop beams
    for (const b of this.fx.dropBeams) {
      const alpha = Math.max(0, b.life / b.maxLife);
      const topY = oy + Math.max(0, b.fromY) * cell;
      const botY = oy + Math.min(this.VISIBLE_ROWS, b.toY + 1) * cell;
      if (botY > topY) {
        const g = ctx.createLinearGradient(0, topY, 0, botY);
        g.addColorStop(0, 'rgba(0,0,0,0)');
        g.addColorStop(0.6, hexToRgba(b.color, 0.36 * alpha));
        g.addColorStop(1, `rgba(255,255,255,${0.42 * alpha})`);
        ctx.fillStyle = g;
        for (const cx of b.cellsX) {
          ctx.fillRect(ox + cx * cell + cell * 0.08, topY, cell * 0.84, botY - topY);
        }
      }
    }

    // Locked blocks
    const clearSet = new Set(this.clearingRows);
    for (let r = this.BUFFER_ROWS; r < this.TOTAL_ROWS; r++) {
      const vr = r - this.BUFFER_ROWS;
      const isClearing = clearSet.has(r);
      for (let c = 0; c < this.COLS; c++) {
        const t = this.board[r][c];
        if (!t) continue;
        if (isClearing) {
          const fp = Math.max(0, this.clearFlashTimer / 0.14);
          ctx.fillStyle = `rgba(255,255,255,${0.85 * fp + 0.15})`;
          ctx.beginPath();
          ctx.roundRect(ox + c * cell + 1, oy + vr * cell + 1, cell - 2, cell - 2, cell * 0.2);
          ctx.fill();
        } else {
          drawCrystalBlock(ctx, ox + c * cell, oy + vr * cell, cell, t, 0, false);
        }
      }
    }

    // Ghost & Active piece
    if (this.activePiece && this.clearingRows.length === 0) {
      const gy = this.#ghostY();
      if (gy !== null && gy > this.activePiece.y) {
        const gCells = this.#cellsOf({ ...this.activePiece, y: gy });
        const gCol = TETROMINOES[this.activePiece.type].color;
        for (const [cx, cy] of gCells) {
          const vr = cy - this.BUFFER_ROWS;
          if (vr >= 0 && vr < this.VISIBLE_ROWS) {
            const pad = cell * 0.08;
            ctx.fillStyle = hexToRgba(gCol, 0.12);
            ctx.strokeStyle = hexToRgba(gCol, 0.6);
            ctx.lineWidth = Math.max(1.4, cell * 0.06);
            ctx.beginPath();
            ctx.roundRect(ox + cx * cell + pad, oy + vr * cell + pad, cell - pad * 2, cell - pad * 2, cell * 0.2);
            ctx.fill();
            ctx.stroke();
          }
        }
      }
      const lockProg = this.#isOnGround(this.activePiece) ? this.lockTimer / this.#lockDelaySeconds() : 0;
      const pulse = lockProg > 0 ? Math.max(0, 0.25 + 0.35 * Math.sin(lockProg * Math.PI * 4)) : 0;
      for (const [cx, cy] of this.#cellsOf(this.activePiece)) {
        const vr = cy - this.BUFFER_ROWS;
        if (vr >= 0 && vr < this.VISIBLE_ROWS) {
          drawCrystalBlock(ctx, ox + cx * cell, oy + vr * cell, cell, this.activePiece.type, pulse, true);
        }
      }
    }

    // Side Pods (HOLD left, NEXT 3 right)
    const podW = Math.min(92, ox - 14);
    if (podW >= 46) {
      this.#drawPod(ctx, ox - podW - 10, oy, podW, 88, 'HOLD', this.canHold ? XColors.accent : XColors.textSubtle, this.holdPiece ? [this.holdPiece] : []);
      this.#drawPod(ctx, ox + boardW + 10, oy, podW, 200, 'NEXT', XColors.neonCyan, this.queue.slice(0, 3));
    }

    // Frame border
    ctx.strokeStyle = this.combo >= 1 ? hexToRgba(XColors.accent, 0.85) : XColors.border;
    ctx.lineWidth = 2.4;
    ctx.beginPath();
    ctx.roundRect(ox, oy, boardW, boardH, cr);
    ctx.stroke();

    this.fx.renderOverlays(ctx, ox, oy, cell, boardW, boardH, cr);
  }

  #drawPod(ctx, x, y, w, h, label, accent, types) {
    ctx.fillStyle = XColors.surface;
    ctx.strokeStyle = XColors.border;
    ctx.lineWidth = 1.2;
    ctx.beginPath();
    ctx.roundRect(x, y, w, h, 12);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = accent;
    ctx.font = '800 10px system-ui, sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(label, x + w * 0.5, y + 18);

    const slotH = (h - 28) / Math.max(1, types.length);
    types.forEach((typeKey, idx) => {
      const cells = TETROMINOES[typeKey].states[0];
      const minX = Math.min(...cells.map(([c]) => c));
      const maxX = Math.max(...cells.map(([c]) => c));
      const minY = Math.min(...cells.map(([, r]) => r));
      const maxY = Math.max(...cells.map(([, r]) => r));
      const mini = Math.min((w - 16) / 4.2, (slotH - 8) / 2.4);
      const tw = (maxX - minX + 1) * mini;
      const th = (maxY - minY + 1) * mini;
      const px = x + (w - tw) * 0.5;
      const py = y + 24 + idx * slotH + (slotH - th) * 0.5;
      for (const [cx, cy] of cells) {
        drawCrystalBlock(ctx, px + (cx - minX) * mini, py + (cy - minY) * mini, mini, typeKey, 0, true);
      }
    });
  }
}
