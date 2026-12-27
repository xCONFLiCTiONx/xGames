import { hexToRgba, XColors } from './palette.js';

/**
 * Reusable 2D particle, shockwave, drop-beam, flash, shake, and floating callout engine.
 */
export class VisualFxEngine {
  constructor() {
    this.particles = [];
    this.shockwaves = [];
    this.dropBeams = [];
    this.callouts = [];
    this.shakeMagnitude = 0;
    this.flashAlpha = 0;
    this.flashColor = '#FFFFFF';
  }

  triggerShake(amount) {
    this.shakeMagnitude = Math.max(this.shakeMagnitude, amount);
  }

  triggerFlash(color, alpha) {
    this.flashColor = color;
    this.flashAlpha = Math.max(this.flashAlpha, alpha);
  }

  emitBurst(x, y, color, count = 14, speed = 7.5, minSize = 0.08, maxSize = 0.22, gravity = 14) {
    for (let i = 0; i < count; i++) {
      const angle = Math.random() * Math.PI * 2;
      const spd = speed * (0.35 + Math.random() * 0.85);
      const life = 0.32 + Math.random() * 0.42;
      this.particles.push({
        x: x + (Math.random() - 0.5) * 0.35,
        y: y + (Math.random() - 0.5) * 0.35,
        vx: Math.cos(angle) * spd,
        vy: Math.sin(angle) * spd - 1.8,
        size: minSize + Math.random() * (maxSize - minSize),
        life,
        maxLife: life,
        color,
        gravity,
        isSpark: Math.random() > 0.35,
      });
    }
    if (this.particles.length > 300) {
      this.particles.splice(0, this.particles.length - 300);
    }
  }

  emitShockwave(x, y, maxRadius, color, duration = 0.42) {
    this.shockwaves.push({
      x,
      y,
      radius: 0.25,
      maxRadius,
      life: duration,
      maxLife: duration,
      color,
    });
  }

  emitDropBeam(cellsX, fromY, toY, color) {
    if (toY - fromY < 0.8) return;
    this.dropBeams.push({
      cellsX,
      fromY,
      toY,
      life: 0.24,
      maxLife: 0.24,
      color,
    });
  }

  emitCallout(text, subtext, x, y, color) {
    this.callouts.push({
      text,
      subtext: subtext || null,
      x,
      y,
      life: 1.15,
      maxLife: 1.15,
      color,
    });
  }

  update(dt) {
    const cdt = Math.min(0.05, Math.max(0, dt));

    for (let i = this.particles.length - 1; i >= 0; i--) {
      const p = this.particles[i];
      p.life -= cdt;
      if (p.life <= 0) {
        this.particles.splice(i, 1);
      } else {
        p.vy += p.gravity * cdt;
        p.x += p.vx * cdt;
        p.y += p.vy * cdt;
        p.vx *= Math.max(0.85, 1 - 1.5 * cdt);
      }
    }

    for (let i = this.shockwaves.length - 1; i >= 0; i--) {
      const s = this.shockwaves[i];
      s.life -= cdt;
      if (s.life <= 0) {
        this.shockwaves.splice(i, 1);
      } else {
        const prog = 1 - s.life / s.maxLife;
        s.radius = 0.3 + (s.maxRadius - 0.3) * (1 - (1 - prog) * (1 - prog));
      }
    }

    for (let i = this.dropBeams.length - 1; i >= 0; i--) {
      this.dropBeams[i].life -= cdt;
      if (this.dropBeams[i].life <= 0) this.dropBeams.splice(i, 1);
    }

    for (let i = this.callouts.length - 1; i >= 0; i--) {
      const c = this.callouts[i];
      c.life -= cdt;
      if (c.life <= 0) {
        this.callouts.splice(i, 1);
      } else {
        c.y -= 1.5 * cdt;
      }
    }

    this.shakeMagnitude = Math.max(0, this.shakeMagnitude - cdt * 2.8);
    this.flashAlpha = Math.max(0, this.flashAlpha - cdt * 2.2);
  }

  clear() {
    this.particles.length = 0;
    this.shockwaves.length = 0;
    this.dropBeams.length = 0;
    this.callouts.length = 0;
    this.shakeMagnitude = 0;
    this.flashAlpha = 0;
  }

  getShakeOffset(unit) {
    const px = this.shakeMagnitude * unit * 0.28;
    if (px <= 0.2) return [0, 0];
    return [(Math.random() * 2 - 1) * px, (Math.random() * 2 - 1) * px];
  }

  renderOverlays(ctx, ox, oy, unit, boardW, boardH, cornerR = 10) {
    // Shockwave rings
    for (const s of this.shockwaves) {
      const alpha = Math.max(0, Math.min(1, s.life / s.maxLife));
      ctx.save();
      ctx.beginPath();
      ctx.arc(ox + s.x * unit, oy + s.y * unit, s.radius * unit, 0, Math.PI * 2);
      ctx.strokeStyle = hexToRgba(s.color, alpha * 0.75);
      ctx.lineWidth = Math.max(1.5, unit * 0.14 * alpha);
      ctx.stroke();
      ctx.restore();
    }

    // Particles
    for (const p of this.particles) {
      const alpha = Math.max(0, Math.min(1, p.life / p.maxLife));
      const px = ox + p.x * unit;
      const py = oy + p.y * unit;
      const rad = Math.max(1.4, p.size * unit * (0.4 + 0.6 * alpha));
      ctx.fillStyle = hexToRgba(p.color, alpha * 0.92);
      if (p.isSpark) {
        ctx.beginPath();
        ctx.arc(px, py, rad, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = `rgba(255,255,255,${alpha * 0.6})`;
        ctx.beginPath();
        ctx.arc(px, py, rad * 0.42, 0, Math.PI * 2);
        ctx.fill();
      } else {
        ctx.fillRect(px - rad, py - rad, rad * 2, rad * 2);
      }
    }

    // Flash overlay
    if (this.flashAlpha > 0.01) {
      ctx.save();
      ctx.beginPath();
      ctx.roundRect(ox, oy, boardW, boardH, cornerR);
      ctx.fillStyle = hexToRgba(this.flashColor, Math.min(0.3, this.flashAlpha));
      ctx.fill();
      ctx.restore();
    }

    // Floating callouts
    for (const c of this.callouts) {
      const alpha = Math.max(0, Math.min(1, c.life / c.maxLife));
      const cx = ox + c.x * unit;
      const cy = oy + c.y * unit;
      ctx.save();
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.font = `900 ${Math.round(unit * 0.85)}px system-ui, -apple-system, sans-serif`;
      ctx.shadowColor = hexToRgba(c.color, alpha * 0.85);
      ctx.shadowBlur = unit * 0.45;
      ctx.fillStyle = hexToRgba(c.color, alpha);
      ctx.fillText(c.text, cx, cy);
      if (c.subtext) {
        ctx.shadowBlur = 0;
        ctx.font = `700 ${Math.round(unit * 0.44)}px ui-monospace, SFMono-Regular, monospace`;
        ctx.fillStyle = hexToRgba(XColors.textPrimary, alpha);
        ctx.fillText(c.subtext, cx, cy + unit * 0.58);
      }
      ctx.restore();
    }
  }
}
