/**
 * Zero-asset Web Audio API procedural arcade synthesizer + mobile vibration helper.
 * Automatically unlocks AudioContext on the first user interaction (HTTPS / Game Jolt safe).
 */
export class SynthAudioEngine {
  constructor(store) {
    this.store = store;
    this.ctx = null;
  }

  unlock() {
    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return;
      if (!this.ctx) {
        this.ctx = new AudioCtx();
      }
      if (this.ctx.state === 'suspended') {
        this.ctx.resume().catch(() => {});
      }
    } catch {
      // Ignore if audio unavailable
    }
  }

  vibrate(pattern) {
    if (!this.store.hapticsEnabled) return;
    try {
      if (navigator.vibrate) navigator.vibrate(pattern);
    } catch {
      // Desktop browsers ignore
    }
  }

  playMove() {
    this.#tone(320, 380, 0.028, 0.08, 'sine');
  }

  playRotate() {
    this.#tone(520, 740, 0.048, 0.11, 'triangle');
  }

  playHold() {
    this.#tone(420, 620, 0.055, 0.10, 'sine');
  }

  playSoftLock() {
    this.#tone(180, 110, 0.052, 0.12, 'triangle');
  }

  playHardDrop() {
    this.#tone(155, 52, 0.095, 0.18, 'triangle');
    this.vibrate(22);
  }

  playLineClear(lines = 1, combo = 0) {
    const semitone = Math.min(combo, 8) * 1.5;
    const mult = Math.pow(2, semitone / 12);
    const notes =
      lines >= 4
        ? [523.25, 659.25, 783.99, 1046.5, 1318.51]
        : lines === 3
          ? [440, 554.37, 659.25, 880]
          : lines === 2
            ? [440, 554.37, 659.25]
            : [440, 587.33];
    this.#arpeggio(
      notes.map((n) => n * mult),
      lines >= 4 ? 0.046 : 0.04,
      lines >= 4 ? 0.15 : 0.11
    );
    if (lines >= 4) this.vibrate([24, 30, 40]);
  }

  playLevelUp() {
    this.#arpeggio([523.25, 659.25, 783.99, 1046.5], 0.06, 0.13);
    this.vibrate([20, 25, 30]);
  }

  playGameOver() {
    this.#arpeggio([392, 349.23, 311.13, 233.08], 0.105, 0.14);
    this.vibrate([40, 40, 65]);
  }

  #tone(freqStart, freqEnd, durationSec, volume, type = 'sine') {
    if (!this.store.soundEnabled) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      const now = this.ctx.currentTime;
      const osc = this.ctx.createOscillator();
      const gain = this.ctx.createGain();
      osc.type = type;
      osc.frequency.setValueAtTime(freqStart, now);
      osc.frequency.exponentialRampToValueAtTime(Math.max(30, freqEnd), now + durationSec);

      gain.gain.setValueAtTime(0.0001, now);
      gain.gain.linearRampToValueAtTime(volume, now + 0.006);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + durationSec);

      osc.connect(gain);
      gain.connect(this.ctx.destination);
      osc.start(now);
      osc.stop(now + durationSec + 0.01);
    } catch {
      // Ignore audio glitches
    }
  }

  #arpeggio(freqs, stepSec, volume) {
    if (!this.store.soundEnabled) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      const base = this.ctx.currentTime;
      freqs.forEach((freq, idx) => {
        const start = base + idx * stepSec;
        const dur = stepSec + 0.14;
        const osc = this.ctx.createOscillator();
        const gain = this.ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(freq, start);

        gain.gain.setValueAtTime(0.0001, start);
        gain.gain.linearRampToValueAtTime(volume, start + 0.008);
        gain.gain.exponentialRampToValueAtTime(0.0001, start + dur);

        osc.connect(gain);
        gain.connect(this.ctx.destination);
        osc.start(start);
        osc.stop(start + dur + 0.01);
      });
    } catch {
      // Ignore
    }
  }
}
