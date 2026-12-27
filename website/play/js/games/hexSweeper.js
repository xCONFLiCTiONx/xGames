import { VisualFxEngine } from '../core/fx.js';
import { XColors, hexToRgba } from '../core/palette.js';

const NUM_COLORS = ['', XColors.neonCyan, XColors.neonEmerald, XColors.accent, XColors.neonViolet, XColors.neonRose, XColors.neonGold, '#F4F4F5', '#F4F4F5'];

export class HexSweeperGame {
  static meta = {
    id: 'hex_sweeper',
    title: 'HEX SWEEPER',
    classicInspiration: 'Classic Minesweeper',
    tagline: 'Exact Minesweeper logic with guaranteed safe first-tap pockets, sonar cascade reveals, chord-sweeping & laser flag beacons.',
    accent: XColors.neonRose,
    secondary: XColors.accentBright,
    badge: 'PLAYABLE · #06',
    secondaryLabel: 'BEST SECTOR',
    controlsHint: 'Left-Click / Tap to Sweep (or Chord) · Right-Click or Press F for Flag Mode · Space Next Sector',
  };

  constructor(host) {
    this.host = host;
    this.fx = new VisualFxEngine();
    this.difficulty = host.store.difficulty;
    this.skillRating = host.store.getSkillRating(HexSweeperGame.meta.id);
    this.flagMode = false;
    this.lastLayout = null;
    this.reset();
  }

  setDifficulty(diff) { this.difficulty = diff; }
  setPaused(p) { if (!this.isGameOver) this.isPaused = p; }

  reset() {
    this.score = 0;
    this.sector = 1;
    this.sectorsCleared = 0;
    this.totalTiles = 0;
    this.isGameOver = false;
    this.isPaused = false;
    this.fx.clear();
    this.#startSector(1);
  }

  #boardSpec(sec) {
    const k = this.difficulty.key;
    if (k === 'easy') return [8, 10, 10];
    if (k === 'normal') return [9, 12, 18];
    if (k === 'hard') return [10, 14, 30];
    const idx = (sec - 1) + Math.floor(this.skillRating * 3);
    if (idx <= 0) return [8, 10, 10];
    if (idx === 1) return [8, 11, 13];
    if (idx === 2) return [9, 12, 17];
    if (idx === 3) return [9, 13, 21];
    return [10, 14, Math.min(32, 24 + (idx - 4) * 2)];
  }

  #startSector(sec) {
    const [c, r, m] = this.#boardSpec(sec);
    this.cols = c;
    this.rows = r;
    this.totalMines = m;
    this.tiles = Array.from({ length: r }, (_, row) =>
      Array.from({ length: c }, (_, col) => ({ row, col, mine: false, adj: 0, state: 'COVERED', delay: 0, prog: 0, detonated: false }))
    );
    this.minesPlaced = false;
    this.elapsed = 0;
    this.isWon = false;
    this.isGameOver = false;
  }

  advanceSector() {
    if (!this.isWon) return;
    this.sector++;
    this.fx.clear();
    this.#startSector(this.sector);
  }

  #neighbors(col, row) {
    const res = [];
    for (let dr = -1; dr <= 1; dr++) {
      for (let dc = -1; dc <= 1; dc++) {
        if (dr === 0 && dc === 0) continue;
        const nr = row + dr, nc = col + dc;
        if (nr >= 0 && nr < this.rows && nc >= 0 && nc < this.cols) res.push(this.tiles[nr][nc]);
      }
    }
    return res;
  }

  #placeMines(safeCol, safeRow) {
    const cands = [];
    for (let r = 0; r < this.rows; r++) {
      for (let c = 0; c < this.cols; c++) {
        if (Math.abs(r - safeRow) <= 1 && Math.abs(c - safeCol) <= 1) continue;
        cands.push([r, c]);
      }
    }
    for (let i = cands.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [cands[i], cands[j]] = [cands[j], cands[i]];
    }
    const count = Math.min(this.totalMines, cands.length);
    for (let i = 0; i < count; i++) this.tiles[cands[i][0]][cands[i][1]].mine = true;
    this.totalMines = count;
    for (let r = 0; r < this.rows; r++) {
      for (let c = 0; c < this.cols; c++) {
        this.tiles[r][c].adj = this.#neighbors(c, r).filter((t) => t.mine).length;
      }
    }
  }

  toggleFlag(col, row) {
    if (this.isGameOver || this.isPaused || this.isWon) return;
    const t = this.tiles[row]?.[col];
    if (!t || t.state === 'REVEALED') return;
    t.state = t.state === 'FLAGGED' ? 'COVERED' : 'FLAGGED';
    this.host.audio.playHold();
    this.fx.emitBurst(col + 0.5, row + 0.5, XColors.accent, 6, 3.5, 0.05, 0.1, 3);
  }

  tapTile(col, row) {
    if (this.isGameOver || this.isPaused) return;
    if (this.isWon) { this.advanceSector(); return; }
    const t = this.tiles[row]?.[col];
    if (!t) return;
    if (this.flagMode && t.state !== 'REVEALED') { this.toggleFlag(col, row); return; }
    if (t.state === 'FLAGGED') return;
    if (t.state === 'REVEALED') {
      if (t.adj > 0) {
        const nbs = this.#neighbors(col, row);
        if (nbs.filter((n) => n.state === 'FLAGGED').length === t.adj) {
          for (const n of nbs) if (n.state === 'COVERED' && !this.isGameOver && !this.isWon) this.#revealFrom(n.col, n.row);
        }
      }
      return;
    }
    if (!this.minesPlaced) { this.#placeMines(col, row); this.minesPlaced = true; }
    this.#revealFrom(col, row);
  }

  #revealFrom(sc, sr) {
    const start = this.tiles[sr][sc];
    if (start.state !== 'COVERED') return;
    if (start.mine) {
      start.state = 'REVEALED'; start.prog = 1; start.detonated = true;
      for (let r = 0; r < this.rows; r++) for (let c = 0; c < this.cols; c++) {
        if (this.tiles[r][c].mine) { this.tiles[r][c].state = 'REVEALED'; this.tiles[r][c].prog = 1; }
      }
      this.isGameOver = true;
      this.host.audio.playGameOver();
      this.fx.triggerShake(1.4);
      this.fx.triggerFlash(XColors.danger, 0.3);
      this.fx.emitShockwave(sc + 0.5, sr + 0.5, 5.5, XColors.danger);
      this.fx.emitBurst(sc + 0.5, sr + 0.5, XColors.neonRose, 28, 10);
      const id = HexSweeperGame.meta.id;
      const isNewRecord = this.host.store.recordScore(id, this.score);
      this.host.store.recordBestSecondary(id, this.sectorsCleared);
      this.host.store.recordSkillRun(id, Math.min(1, this.sectorsCleared / 4 + this.totalTiles / 220));
      this.host.onGameOver({
        score: this.score,
        highScore: this.host.store.getHighScore(id),
        isNewRecord,
        stats: [
          ['SECTORS', String(this.sectorsCleared)],
          ['TILES', String(this.totalTiles)],
          ['MODE', this.difficulty.shortLabel],
        ],
      });
      return;
    }

    const q = [start];
    start.state = 'REVEALED'; start.delay = 0; start.prog = 0.05;
    let count = 0;
    while (q.length) {
      const cur = q.shift();
      count++;
      if (cur.adj === 0) {
        for (const n of this.#neighbors(cur.col, cur.row)) {
          if (n.state === 'COVERED' && !n.mine) {
            n.state = 'REVEALED';
            n.delay = Math.min(0.32, Math.hypot(n.col - sc, n.row - sr) * 0.028);
            n.prog = 0.01;
            q.push(n);
          }
        }
      }
    }
    this.totalTiles += count;
    this.score += count * 15;
    if (count >= 4) {
      this.host.audio.playLineClear(2, 1);
      this.fx.emitShockwave(sc + 0.5, sr + 0.5, 4.2, XColors.neonCyan);
    } else {
      this.host.audio.playMove();
    }

    // Check victory
    let remSafe = 0;
    for (let r = 0; r < this.rows; r++) for (let c = 0; c < this.cols; c++) {
      if (!this.tiles[r][c].mine && this.tiles[r][c].state !== 'REVEALED') remSafe++;
    }
    if (remSafe === 0) {
      for (let r = 0; r < this.rows; r++) for (let c = 0; c < this.cols; c++) {
        if (this.tiles[r][c].mine) this.tiles[r][c].state = 'FLAGGED';
      }
      this.isWon = true;
      this.sectorsCleared++;
      const bonus = 250 * this.sector + Math.max(50, 300 - Math.floor(this.elapsed * 3));
      this.score += bonus;
      this.host.audio.playLevelUp();
      this.fx.triggerFlash(XColors.neonEmerald, 0.24);
      this.fx.emitCallout(`SECTOR ${this.sector} CLEAR!`, `CLICK / SPACE FOR SECTOR ${this.sector + 1}`, this.cols * 0.5, this.rows * 0.5, XColors.neonEmerald);
      const id = HexSweeperGame.meta.id;
      this.host.store.recordScore(id, this.score);
      this.host.store.recordBestSecondary(id, this.sector);
      this.host.store.recordSkillRun(id, Math.min(1, this.sector / 4));
    }
  }

  update(dt) {
    this.fx.update(dt);
    if (this.isPaused) return;
    const cdt = Math.min(0.05, dt);
    if (this.minesPlaced && !this.isGameOver && !this.isWon) this.elapsed += cdt;
    for (let r = 0; r < this.rows; r++) {
      for (let c = 0; c < this.cols; c++) {
        const t = this.tiles[r][c];
        if (t.state === 'REVEALED' && t.prog < 1) {
          if (t.delay > 0) t.delay = Math.max(0, t.delay - cdt);
          else t.prog = Math.min(1, t.prog + cdt * 6.5);
        }
      }
    }
  }

  onKeyDown(code) {
    if (code === 'KeyF') this.flagMode = !this.flagMode;
    else if (code === 'Space' && this.isWon) this.advanceSector();
  }

  #cellAt(x, y) {
    if (!this.lastLayout) return null;
    const { ox, oy, cell } = this.lastLayout;
    const col = Math.floor((x - ox) / cell);
    const row = Math.floor((y - oy) / cell);
    if (col >= 0 && col < this.cols && row >= 0 && row < this.rows) return [col, row];
    return null;
  }

  onPointerDown(x, y, button) {
    const hit = this.#cellAt(x, y);
    if (!hit) return;
    if (button === 2) this.toggleFlag(hit[0], hit[1]);
    else this.tapTile(hit[0], hit[1]);
  }

  onContextMenu(x, y) {
    const hit = this.#cellAt(x, y);
    if (hit) this.toggleFlag(hit[0], hit[1]);
  }

  getHud() {
    let flagged = 0;
    for (let r = 0; r < this.rows; r++) for (let c = 0; c < this.cols; c++) if (this.tiles[r][c].state === 'FLAGGED') flagged++;
    return {
      pills: [
        { label: 'SCORE', value: String(this.score), color: XColors.neonRose },
        { label: 'MINES', value: String(this.totalMines - flagged), color: XColors.accent },
        { label: 'SECTOR', value: String(this.sector), color: XColors.neonCyan },
        { label: 'MODE', value: this.flagMode ? 'FLAG (F)' : 'SWEEP (F)', color: this.flagMode ? XColors.accent : XColors.neonEmerald },
      ],
    };
  }

  render(ctx, width, height, elapsed) {
    const cell = Math.min((width - 24) / this.cols, (height - 24) / this.rows);
    const boardW = cell * this.cols;
    const boardH = cell * this.rows;
    const [sx, sy] = this.fx.getShakeOffset(cell);
    const ox = (width - boardW) * 0.5 + sx;
    const oy = (height - boardH) * 0.5 + sy;
    this.lastLayout = { ox, oy, cell };

    ctx.fillStyle = XColors.bgDeep;
    ctx.strokeStyle = this.isWon ? XColors.neonEmerald : this.flagMode ? XColors.accent : XColors.border;
    ctx.lineWidth = 2.4;
    ctx.beginPath(); ctx.roundRect(ox - 6, oy - 6, boardW + 12, boardH + 12, 14); ctx.fill(); ctx.stroke();

    const pulse = 0.5 + 0.5 * Math.sin(elapsed * 5);
    const pad = cell * 0.065;
    const s = cell - pad * 2;
    const cr = cell * 0.2;

    for (let r = 0; r < this.rows; r++) {
      for (let c = 0; c < this.cols; c++) {
        const t = this.tiles[r][c];
        const x = ox + c * cell + pad;
        const y = oy + r * cell + pad;
        const cx = x + s * 0.5;
        const cy = y + s * 0.5;

        if (t.state === 'COVERED' || (t.state === 'REVEALED' && t.prog < 0.04)) {
          const g = ctx.createLinearGradient(0, y, 0, y + s);
          g.addColorStop(0, '#25252E'); g.addColorStop(1, '#1A1A22');
          ctx.fillStyle = g;
          ctx.strokeStyle = XColors.border;
          ctx.lineWidth = 1.2;
          ctx.beginPath(); ctx.roundRect(x, y, s, s, cr); ctx.fill(); ctx.stroke();
          ctx.fillStyle = hexToRgba(XColors.border, 0.65);
          ctx.beginPath(); ctx.arc(cx, cy, Math.max(1.2, cell * 0.045), 0, Math.PI * 2); ctx.fill();
        } else if (t.state === 'FLAGGED') {
          ctx.fillStyle = XColors.accentContainer;
          ctx.strokeStyle = hexToRgba(XColors.accent, 0.72 + pulse * 0.22);
          ctx.lineWidth = 1.6;
          ctx.beginPath(); ctx.roundRect(x, y, s, s, cr); ctx.fill(); ctx.stroke();
          const px = cx - s * 0.14;
          ctx.strokeStyle = XColors.accentBright;
          ctx.lineWidth = 2;
          ctx.beginPath(); ctx.moveTo(px, cy + s * 0.26); ctx.lineTo(px, cy - s * 0.26); ctx.stroke();
          ctx.fillStyle = XColors.accent;
          ctx.beginPath(); ctx.moveTo(px, cy - s * 0.26); ctx.lineTo(cx + s * 0.26, cy - s * 0.08); ctx.lineTo(px, cy + s * 0.08); ctx.closePath(); ctx.fill();
        } else {
          ctx.fillStyle = t.detonated ? '#3A1217' : '#0E0E13';
          ctx.strokeStyle = t.prog < 0.96 ? hexToRgba(XColors.neonCyan, (1 - t.prog) * 0.75) : '#1D1D24';
          ctx.lineWidth = t.prog < 0.96 ? 1.8 : 1;
          ctx.beginPath(); ctx.roundRect(x, y, s, s, cr); ctx.fill(); ctx.stroke();

          if (t.mine) {
            const mc = t.detonated ? XColors.danger : XColors.neonRose;
            ctx.fillStyle = mc;
            ctx.beginPath(); ctx.arc(cx, cy, s * 0.24, 0, Math.PI * 2); ctx.fill();
            ctx.fillStyle = '#FFFFFF';
            ctx.beginPath(); ctx.arc(cx, cy, s * 0.11, 0, Math.PI * 2); ctx.fill();
          } else if (t.adj > 0) {
            const nc = NUM_COLORS[t.adj] || '#F4F4F5';
            ctx.fillStyle = hexToRgba(nc, t.prog);
            ctx.font = `800 ${Math.round(cell * 0.54)}px ui-monospace, monospace`;
            ctx.textAlign = 'center';
            ctx.textBaseline = 'middle';
            ctx.fillText(String(t.adj), cx, cy + 1);
          }
        }
      }
    }

    this.fx.renderOverlays(ctx, ox, oy, cell, boardW, boardH, 12);
  }
}
