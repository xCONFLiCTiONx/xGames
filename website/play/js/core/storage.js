import { GameDifficulty, difficultyFromKey } from './difficulty.js';

const STORAGE_KEY = 'xgames_web_store_v1';

/**
 * Iframe-safe persistent store (gracefully falls back to in-memory storage
 * if a Game Jolt player blocks third-party iframe localStorage).
 */
export class GameScoreStore {
  constructor() {
    this.data = this.#load();
  }

  #load() {
    try {
      const raw = window.localStorage.getItem(STORAGE_KEY);
      if (raw) {
        return JSON.parse(raw);
      }
    } catch {
      // Blocked in sandboxed iframe — use memory fallback
    }
    return {
      soundEnabled: true,
      hapticsEnabled: true,
      difficulty: GameDifficulty.PROGRESSIVE.key,
      highScores: {},
      bestSecondary: {},
      playCounts: {},
      skillRatings: {},
    };
  }

  #save() {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(this.data));
    } catch {
      // Safe no-op in restricted iframe
    }
  }

  get soundEnabled() {
    return this.data.soundEnabled !== false;
  }
  set soundEnabled(val) {
    this.data.soundEnabled = Boolean(val);
    this.#save();
  }

  get hapticsEnabled() {
    return this.data.hapticsEnabled !== false;
  }
  set hapticsEnabled(val) {
    this.data.hapticsEnabled = Boolean(val);
    this.#save();
  }

  get difficulty() {
    return difficultyFromKey(this.data.difficulty);
  }
  set difficulty(diffObj) {
    this.data.difficulty = diffObj.key;
    this.#save();
  }

  getHighScore(gameId) {
    return Number(this.data.highScores?.[gameId] || 0);
  }

  recordScore(gameId, score) {
    if (!this.data.highScores) this.data.highScores = {};
    if (!this.data.playCounts) this.data.playCounts = {};
    const prev = this.getHighScore(gameId);
    this.data.playCounts[gameId] = (this.data.playCounts[gameId] || 0) + 1;
    const isNewRecord = score > prev;
    if (isNewRecord) {
      this.data.highScores[gameId] = score;
    }
    this.#save();
    return isNewRecord;
  }

  getPlayCount(gameId) {
    return Number(this.data.playCounts?.[gameId] || 0);
  }

  getTotalPlays(gameIds) {
    return gameIds.reduce((acc, id) => acc + this.getPlayCount(id), 0);
  }

  getBestSecondary(gameId) {
    return Number(this.data.bestSecondary?.[gameId] || 0);
  }

  recordBestSecondary(gameId, value) {
    if (!this.data.bestSecondary) this.data.bestSecondary = {};
    if (value > this.getBestSecondary(gameId)) {
      this.data.bestSecondary[gameId] = value;
      this.#save();
    }
  }

  getSkillRating(gameId) {
    return Math.max(0, Math.min(1, Number(this.data.skillRatings?.[gameId] || 0)));
  }

  recordSkillRun(gameId, normalizedPerformance) {
    if (!this.data.skillRatings) this.data.skillRatings = {};
    const perf = Math.max(0, Math.min(1, normalizedPerformance));
    const current = this.getSkillRating(gameId);
    const alpha = perf > current ? 0.22 : 0.08;
    this.data.skillRatings[gameId] = Math.max(0, Math.min(1, current + (perf - current) * alpha));
    this.#save();
  }

  resetAllSkillRatings(gameIds) {
    if (!this.data.skillRatings) this.data.skillRatings = {};
    for (const id of gameIds) {
      this.data.skillRatings[id] = 0;
    }
    this.#save();
  }
}
