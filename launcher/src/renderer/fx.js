// Stellar FX: synth sounds, click ripples and spark bursts, cursor trail, the 3D voxel logo,
// the boot splash and the launch (loading) screen. Loaded before app.js; exposes window.StellarFx.
(() => {
  // ---------- UI preferences (kept in localStorage, applied live) ----------

  const PREF_KEY = 'stellar.ui';
  const DEFAULT_PREFS = { v: 2, sound: true, soundPack: 'soft', volume: 0.6, animations: true, clickFx: true, trail: false, background: 'nebula', bootSplash: true, socialPane: true };
  let prefs = { ...DEFAULT_PREFS };
  try {
    const saved = JSON.parse(localStorage.getItem(PREF_KEY) || '{}');
    // 0.9.1 had the cursor trail on and the old beeps; start everyone on the new defaults once.
    if (saved.v !== 2) Object.assign(saved, { v: 2, trail: false, soundPack: 'soft' });
    prefs = { ...DEFAULT_PREFS, ...saved };
  } catch {
    // keep defaults
  }
  const osReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const listeners = new Set();

  function motionOn() {
    return prefs.animations && !osReduced;
  }

  function applyPrefs() {
    document.documentElement.classList.toggle('no-motion', !motionOn());
    document.documentElement.dataset.bg = prefs.background;
    listeners.forEach((fn) => fn(prefs));
  }

  function setPref(key, value) {
    prefs[key] = value;
    localStorage.setItem(PREF_KEY, JSON.stringify(prefs));
    applyPrefs();
  }

  // ---------- Sounds: synthesized in code (no audio files) ----------
  // Every sound is built from a few soft voices (a glassy bell, a pluck, a felt tap, breathy noise)
  // in one key (A major pentatonic), through a gentle compressor and a short room reverb,
  // so they sit together like one sound set instead of random beeps.

  let ctx = null;
  let master = null;
  let dry = null;
  let wet = null;

  function impulse(c, seconds, decay) {
    const len = Math.floor(c.sampleRate * seconds);
    const buf = c.createBuffer(2, len, c.sampleRate);
    for (let ch = 0; ch < 2; ch++) {
      const d = buf.getChannelData(ch);
      for (let i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / len, decay);
    }
    return buf;
  }

  function audio() {
    if (!ctx) {
      const A = window.AudioContext || window.webkitAudioContext;
      if (!A) return null;
      ctx = new A();
      master = ctx.createGain();
      const comp = ctx.createDynamicsCompressor();
      comp.threshold.value = -18;
      comp.knee.value = 12;
      comp.ratio.value = 3;
      // Take the harsh top off everything: a warm shelf at the end of the chain.
      const warm = ctx.createBiquadFilter();
      warm.type = 'highshelf';
      warm.frequency.value = 6500;
      warm.gain.value = -6;
      master.connect(comp);
      comp.connect(warm);
      warm.connect(ctx.destination);
      dry = ctx.createGain();
      dry.connect(master);
      const verb = ctx.createConvolver();
      verb.buffer = impulse(ctx, 2.2, 3.2);
      wet = ctx.createGain();
      wet.gain.value = 0.32;
      const pre = ctx.createBiquadFilter();
      pre.type = 'lowpass';
      pre.frequency.value = 5000;
      wet.connect(pre);
      pre.connect(verb);
      verb.connect(master);
    }
    if (ctx.state === 'suspended') ctx.resume();
    master.gain.value = prefs.volume * 2.6; // the voices are mixed quiet; this is the make-up gain
    return ctx;
  }

  /** Routes a voice to the dry bus and, by `space` (0..1), to the reverb. */
  function out(c, node, space = 0.2, pan = 0) {
    let n = node;
    if (pan) {
      const p = c.createStereoPanner();
      p.pan.value = pan;
      n.connect(p);
      n = p;
    }
    n.connect(dry);
    if (space > 0) {
      const s = c.createGain();
      s.gain.value = space;
      n.connect(s);
      s.connect(wet);
    }
  }

  function env(g, t, peak, attack, decay) {
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(peak, t + attack);
    g.gain.exponentialRampToValueAtTime(0.0001, t + attack + decay);
  }

  // Glassy bell: a sine plus two inharmonic partials that die away faster (marimba/glass feel).
  function bell(f, { at = 0, vol = 0.1, decay = 0.6, space = 0.35, pan = 0, bright = 1 } = {}) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + at;
    const bus = c.createGain();
    out(c, bus, space, pan);
    [[1, 1, decay], [2.76, 0.32 * bright, decay * 0.35], [5.4, 0.12 * bright, decay * 0.18]].forEach(([mul, amp, d]) => {
      const o = c.createOscillator();
      const g = c.createGain();
      o.frequency.value = f * mul;
      env(g, t, vol * amp, 0.004, d);
      o.connect(g);
      g.connect(bus);
      o.start(t);
      o.stop(t + d + 0.05);
    });
  }

  // Soft pluck: a sine whose pitch drops a touch as it starts, like a muted string.
  function pluck(f, { at = 0, vol = 0.12, decay = 0.16, space = 0.12, pan = 0, bend = 1.5 } = {}) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + at;
    const o = c.createOscillator();
    const g = c.createGain();
    o.type = 'sine';
    o.frequency.setValueAtTime(f * bend, t);
    o.frequency.exponentialRampToValueAtTime(f, t + 0.025);
    env(g, t, vol, 0.003, decay);
    o.connect(g);
    out(c, g, space, pan);
    o.start(t);
    o.stop(t + decay + 0.05);
  }

  // Breathy noise: filtered white noise with a sweep, for taps, whooshes and risers.
  function air({ at = 0, dur = 0.2, vol = 0.05, f0 = 1200, f1 = 1200, q = 0.8, type = 'bandpass', attack = 0.3, space = 0.2, pan = 0 } = {}) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + at;
    const buf = c.createBuffer(1, Math.ceil(c.sampleRate * (dur + 0.05)), c.sampleRate);
    const d = buf.getChannelData(0);
    for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
    const src = c.createBufferSource();
    src.buffer = buf;
    const f = c.createBiquadFilter();
    f.type = type;
    f.Q.value = q;
    f.frequency.setValueAtTime(f0, t);
    f.frequency.exponentialRampToValueAtTime(f1, t + dur);
    const g = c.createGain();
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(vol, t + Math.max(0.002, dur * attack));
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    src.connect(f);
    f.connect(g);
    out(c, g, space, pan);
    src.start(t);
    src.stop(t + dur + 0.05);
  }

  // Warm pad: detuned saws through a lowpass that opens up, for the launch swell and startup.
  function pad(freqs, { at = 0, dur = 1.4, vol = 0.05, lp0 = 300, lp1 = 2400, space = 0.6 } = {}) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + at;
    const f = c.createBiquadFilter();
    f.type = 'lowpass';
    f.Q.value = 0.7;
    f.frequency.setValueAtTime(lp0, t);
    f.frequency.exponentialRampToValueAtTime(lp1, t + dur * 0.7);
    const g = c.createGain();
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(vol, t + dur * 0.55);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    f.connect(g);
    out(c, g, space);
    freqs.forEach((fr, i) => {
      for (const det of [-7, 7]) {
        const o = c.createOscillator();
        o.type = 'sawtooth';
        o.frequency.value = fr;
        o.detune.value = det + i;
        o.connect(f);
        o.start(t);
        o.stop(t + dur + 0.05);
      }
    });
  }

  // Sub thump: a sine that drops in pitch, felt more than heard.
  function thump(f0, f1, { at = 0, vol = 0.2, dur = 0.25 } = {}) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + at;
    const o = c.createOscillator();
    const g = c.createGain();
    o.frequency.setValueAtTime(f0, t);
    o.frequency.exponentialRampToValueAtTime(f1, t + dur);
    env(g, t, vol, 0.005, dur);
    o.connect(g);
    out(c, g, 0.1);
    o.start(t);
    o.stop(t + dur + 0.05);
  }

  // A major pentatonic, so any combination stays in tune.
  const N = { A3: 220, E4: 329.6, Fs4: 370, A4: 440, B4: 493.9, Cs5: 554.4, E5: 659.3, Fs5: 740, A5: 880, B5: 987.8, Cs6: 1108.7, E6: 1318.5, A6: 1760 };

  const SOUNDS = {
    hover: () => air({ dur: 0.03, vol: 0.03, f0: 5200, f1: 4200, q: 2, attack: 0.1, space: 0 }),
    click: () => {
      air({ dur: 0.025, vol: 0.09, f0: 3200, f1: 1800, q: 1.2, attack: 0.05, space: 0 });
      pluck(N.E5, { vol: 0.14, decay: 0.07, space: 0.05, bend: 1.3 });
    },
    nav: () => {
      air({ dur: 0.02, vol: 0.06, f0: 2800, f1: 2000, q: 1, attack: 0.05, space: 0 });
      pluck(N.A5, { vol: 0.12, decay: 0.09, space: 0.12 });
      pluck(N.E6, { vol: 0.06, decay: 0.12, space: 0.2, at: 0.035 });
    },
    on: () => {
      pluck(N.Cs6, { vol: 0.1, decay: 0.08, space: 0.1 });
      pluck(N.E6, { vol: 0.1, decay: 0.12, space: 0.15, at: 0.045 });
    },
    off: () => {
      pluck(N.E5, { vol: 0.1, decay: 0.08, space: 0.1 });
      pluck(N.Cs5, { vol: 0.09, decay: 0.12, space: 0.12, at: 0.045 });
    },
    open: () => {
      air({ dur: 0.16, vol: 0.05, f0: 700, f1: 3200, q: 0.7, attack: 0.6, space: 0.2 });
      bell(N.E6, { vol: 0.035, decay: 0.3, at: 0.05, space: 0.3 });
    },
    close: () => air({ dur: 0.14, vol: 0.07, f0: 2800, f1: 600, q: 0.7, attack: 0.2, space: 0.15 }),
    launch: () => {
      thump(110, 40, { vol: 0.28, dur: 0.45 });
      pad([N.A3, N.E4, N.B4, N.Cs5], { dur: 1.6, vol: 0.045, lp0: 220, lp1: 3200 });
      air({ dur: 1.2, vol: 0.05, f0: 300, f1: 7000, q: 0.6, attack: 0.85, space: 0.5 });
      [N.A5, N.Cs6, N.E6, N.A6].forEach((f, i) => bell(f, { at: 1.0 + i * 0.06, vol: 0.05, decay: 1.1, space: 0.6, pan: (i - 1.5) * 0.3 }));
    },
    ready: () => [N.E5, N.A5, N.B5, N.E6].forEach((f, i) => bell(f, { at: i * 0.085, vol: 0.06, decay: 0.9, space: 0.5, pan: (i - 1.5) * 0.25 })),
    notify: () => {
      bell(N.A5, { vol: 0.07, decay: 0.7, space: 0.4 });
      bell(N.E6, { vol: 0.05, decay: 0.9, space: 0.45, at: 0.09 });
    },
    friend: () => [N.Cs6, N.E6, N.A6].forEach((f, i) => bell(f, { at: i * 0.07, vol: 0.05, decay: 0.6, space: 0.45, pan: (i - 1) * 0.3 })),
    startup: () => {
      pad([N.A3, N.E4, N.Cs5, N.Fs5], { dur: 2.6, vol: 0.04, lp0: 180, lp1: 2600, space: 0.7 });
      air({ dur: 1.4, vol: 0.03, f0: 400, f1: 6000, q: 0.5, attack: 0.9, space: 0.6 });
      [N.E5, N.A5, N.B5, N.Cs6, N.E6].forEach((f, i) => bell(f, { at: 0.55 + i * 0.11, vol: 0.05, decay: 1.4, space: 0.7, pan: (i - 2) * 0.25 }));
    },
    voxel: () => pluck([N.A5, N.B5, N.Cs6, N.E6, N.Fs5][(Math.random() * 5) | 0], { vol: 0.05, decay: 0.06, space: 0.25 }),
    whoosh: () => air({ dur: 0.45, vol: 0.05, f0: 3000, f1: 300, q: 0.6, attack: 0.3, space: 0.4 }),
    error: () => {
      thump(180, 120, { vol: 0.09, dur: 0.14 });
      thump(140, 90, { vol: 0.09, dur: 0.2, at: 0.13 });
      pluck(N.Fs4, { vol: 0.04, decay: 0.25, space: 0.2, at: 0.13, bend: 1 });
    },
    // Pointing at the big Launch button: a short breath that rises into a faint bell.
    charge: () => {
      air({ dur: 0.24, vol: 0.03, f0: 900, f1: 3800, q: 0.9, attack: 0.75, space: 0.3 });
      bell(N.A5, { at: 0.07, vol: 0.022, decay: 0.4, space: 0.45 });
    },
    // The launch moves on to its next step; climbs the scale step by step.
    stage: () => {
      const f = STAGE_NOTES[Math.min(stageNote, STAGE_NOTES.length - 1)];
      pluck(f, { vol: 0.07, decay: 0.1, space: 0.25 });
      bell(f * 2, { at: 0.04, vol: 0.018, decay: 0.35, space: 0.4 });
    },
    // The game is ready: a riser that lands in a soft sub drop and a sparkle of air.
    jump: () => {
      air({ dur: 0.62, vol: 0.055, f0: 260, f1: 8000, q: 0.55, attack: 0.94, space: 0.5 });
      thump(96, 36, { at: 0.58, vol: 0.24, dur: 0.5 });
      air({ at: 0.58, dur: 0.7, vol: 0.04, f0: 7000, f1: 500, q: 0.6, attack: 0.04, space: 0.65 });
    },
    // Social: a rising "bloop" for a message in, a short lift for one sent, an open arpeggio for requests.
    message: () => {
      pluck(N.A5, { vol: 0.1, decay: 0.1, space: 0.2, bend: 0.72 });
      pluck(N.E6, { vol: 0.07, decay: 0.18, space: 0.3, bend: 0.8, at: 0.075 });
    },
    send: () => {
      air({ dur: 0.12, vol: 0.035, f0: 900, f1: 4200, q: 0.8, attack: 0.5, space: 0.12 });
      pluck(N.B5, { vol: 0.07, decay: 0.08, space: 0.15, bend: 1.2, at: 0.05 });
    },
    request: () => {
      [N.E5, N.A5, N.Cs6].forEach((f, i) => bell(f, { at: i * 0.09, vol: 0.05, decay: 0.7, space: 0.45, pan: (i - 1) * 0.25 }));
      bell(N.E6, { vol: 0.03, decay: 1.0, space: 0.55, at: 0.3 });
    },
    // Settings + dialogs. `tick` follows StellarFx.tickLevel (0..1), stepping up the scale as a slider rises.
    tick: () => {
      const notes = [N.E5, N.Fs5, N.A5, N.B5, N.Cs6, N.E6];
      const lv = Math.min(1, Math.max(0, Number(window.StellarFx?.tickLevel ?? 0.5)));
      pluck(notes[Math.round(lv * (notes.length - 1))], { vol: 0.045, decay: 0.035, space: 0.03, bend: 1.12 });
      air({ dur: 0.012, vol: 0.025, f0: 4200, f1: 3600, q: 2, attack: 0.1, space: 0 });
    },
    dialog: () => {
      air({ dur: 0.22, vol: 0.04, f0: 500, f1: 2600, q: 0.7, attack: 0.7, space: 0.3 });
      bell(N.A5, { vol: 0.035, decay: 0.45, at: 0.06, space: 0.4, pan: -0.15 });
      bell(N.E6, { vol: 0.03, decay: 0.6, at: 0.12, space: 0.45, pan: 0.15 });
    },
    dismiss: () => {
      air({ dur: 0.16, vol: 0.05, f0: 2400, f1: 500, q: 0.7, attack: 0.15, space: 0.2 });
      pluck(N.E5, { vol: 0.05, decay: 0.1, space: 0.15, at: 0.02, bend: 1.05 });
    },
    // Something finished installing: two rising plucks land on a soft bell chord with a little shimmer.
    installed: () => {
      pluck(N.A5, { vol: 0.1, decay: 0.09, space: 0.15 });
      pluck(N.Cs6, { vol: 0.09, decay: 0.1, space: 0.18, at: 0.06 });
      bell(N.E6, { vol: 0.055, decay: 0.9, space: 0.5, at: 0.12, pan: 0.15 });
      bell(N.A6, { vol: 0.028, decay: 1.1, space: 0.55, at: 0.16, pan: -0.15 });
      air({ dur: 0.35, vol: 0.018, f0: 4000, f1: 8500, q: 0.8, attack: 0.3, space: 0.4, at: 0.1 });
    },
    copy: () => {
      pluck(N.B5, { vol: 0.09, decay: 0.07, space: 0.1 });
      pluck(N.Fs5, { vol: 0.06, decay: 0.1, space: 0.14, at: 0.045 });
    },
  };
  const STAGE_NOTES = [N.E5, N.A5, N.B5, N.Cs6, N.E6];
  let stageNote = 0;

  // ---------- Retro pack: the 0.9.1 synth tones ----------
  function tone(o) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + (o.at || 0);
    const d = o.dur || 0.1;
    const osc = c.createOscillator();
    const g = c.createGain();
    osc.type = o.type || 'sine';
    osc.frequency.setValueAtTime(o.f0, t);
    if (o.f1) osc.frequency.exponentialRampToValueAtTime(o.f1, t + d);
    env(g, t, (o.vol || 0.15), Math.min(0.015, d / 3), d);
    osc.connect(g);
    out(c, g, 0.05);
    osc.start(t);
    osc.stop(t + d + 0.05);
  }
  const RETRO = {
    hover: () => tone({ f0: 2200, dur: 0.035, vol: 0.02 }),
    click: () => tone({ type: 'triangle', f0: 700, f1: 320, dur: 0.07, vol: 0.16 }),
    nav: () => tone({ type: 'triangle', f0: 520, f1: 780, dur: 0.08, vol: 0.12 }),
    on: () => { tone({ type: 'square', f0: 660, dur: 0.06, vol: 0.05 }); tone({ type: 'square', f0: 990, dur: 0.08, vol: 0.05, at: 0.06 }); },
    off: () => { tone({ type: 'square', f0: 990, dur: 0.06, vol: 0.05 }); tone({ type: 'square', f0: 560, dur: 0.09, vol: 0.05, at: 0.06 }); },
    open: () => tone({ f0: 880, f1: 1320, dur: 0.14, vol: 0.08 }),
    close: () => tone({ f0: 1320, f1: 660, dur: 0.12, vol: 0.07 }),
    launch: () => [262, 330, 392, 523, 659, 784].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.1, vol: 0.05, at: i * 0.07 })),
    ready: () => [784, 988, 1175, 1568].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.12, vol: 0.05, at: i * 0.08 })),
    notify: () => { tone({ type: 'square', f0: 988, dur: 0.08, vol: 0.05 }); tone({ type: 'square', f0: 1319, dur: 0.16, vol: 0.05, at: 0.08 }); },
    friend: () => [880, 1108, 1318].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.08, vol: 0.05, at: i * 0.08 })),
    startup: () => [523, 659, 784, 1046].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.15, vol: 0.05, at: i * 0.1 })),
    voxel: () => tone({ type: 'square', f0: 900 + Math.random() * 500, dur: 0.04, vol: 0.02 }),
    whoosh: () => tone({ f0: 1600, f1: 200, dur: 0.3, vol: 0.05 }),
    error: () => { tone({ type: 'square', f0: 220, dur: 0.12, vol: 0.06 }); tone({ type: 'square', f0: 165, dur: 0.18, vol: 0.06, at: 0.12 }); },
    charge: () => tone({ f0: 620, f1: 1240, dur: 0.12, vol: 0.03 }),
    stage: () => tone({ type: 'square', f0: [523, 587, 659, 784, 880][Math.min(stageNote, 4)], dur: 0.06, vol: 0.04 }),
    jump: () => { tone({ f0: 220, f1: 2600, dur: 0.5, vol: 0.05 }); tone({ type: 'square', f0: 1046, dur: 0.12, vol: 0.05, at: 0.5 }); },
    message: () => { tone({ type: 'triangle', f0: 880, f1: 1320, dur: 0.06, vol: 0.08 }); tone({ type: 'triangle', f0: 1320, dur: 0.08, vol: 0.06, at: 0.06 }); },
    send: () => tone({ f0: 600, f1: 1400, dur: 0.09, vol: 0.06 }),
    request: () => [660, 880, 1108, 1320].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.07, vol: 0.045, at: i * 0.07 })),
    tick: () => tone({ type: 'square', f0: 600 + Math.min(1, Math.max(0, Number(window.StellarFx?.tickLevel ?? 0.5))) * 900, dur: 0.02, vol: 0.025 }),
    dialog: () => { tone({ type: 'triangle', f0: 660, f1: 990, dur: 0.1, vol: 0.08 }); tone({ type: 'square', f0: 1320, dur: 0.08, vol: 0.035, at: 0.09 }); },
    dismiss: () => tone({ type: 'triangle', f0: 990, f1: 440, dur: 0.12, vol: 0.07 }),
    installed: () => [659, 880, 1108, 1318].forEach((f, i) => tone({ type: 'square', f0: f, dur: 0.09, vol: 0.045, at: i * 0.06 })),
    copy: () => tone({ type: 'triangle', f0: 988, f1: 1318, dur: 0.07, vol: 0.1 }),
  };

  let lastPlayed = {};
  function play(name, force = false) {
    if (!prefs.sound && !force) return;
    // Rapid repeats of the same short sound (hovering across a row) get thinned out.
    const now = performance.now();
    if (!force && (name === 'hover' || name === 'click') && now - (lastPlayed[name] || 0) < 45) return;
    lastPlayed[name] = now;
    const pack = prefs.soundPack === 'retro' ? RETRO : SOUNDS;
    try {
      (pack[name] || pack.click)();
    } catch {
      // audio unavailable
    }
  }

  // ---------- FX canvas: spark bursts, shockwave rings and the cursor trail ----------

  const fx = document.createElement('canvas');
  fx.id = 'fx';
  fx.setAttribute('aria-hidden', 'true');
  const fctx = fx.getContext('2d');
  let parts = [];
  let rings = [];
  let fw = 0;
  let fh = 0;
  let running = false;
  const SPARK_COLORS = ['#ffffff', '#c4b5fd', '#8b5cf6', '#38bdf8', '#22d3ee', '#a5f3fc'];

  function sizeFx() {
    const dpr = window.devicePixelRatio || 1;
    fw = window.innerWidth;
    fh = window.innerHeight;
    fx.width = fw * dpr;
    fx.height = fh * dpr;
    fctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function star(c, x, y, r) {
    // 4-point sparkle
    c.beginPath();
    c.moveTo(x, y - r);
    c.quadraticCurveTo(x, y, x + r, y);
    c.quadraticCurveTo(x, y, x, y + r);
    c.quadraticCurveTo(x, y, x - r, y);
    c.quadraticCurveTo(x, y, x, y - r);
    c.fill();
  }

  function loop() {
    fctx.clearRect(0, 0, fw, fh);
    rings = rings.filter((r) => r.life > 0);
    for (const r of rings) {
      r.life -= r.decay;
      r.radius += (r.max - r.radius) * 0.16;
      fctx.strokeStyle = `rgba(${r.rgb},${Math.max(0, r.life) * 0.8})`;
      fctx.lineWidth = 2 * r.life + 0.5;
      fctx.beginPath();
      fctx.arc(r.x, r.y, r.radius, 0, Math.PI * 2);
      fctx.stroke();
    }
    parts = parts.filter((p) => p.life > 0);
    for (const p of parts) {
      p.life -= p.decay;
      p.vx *= p.drag;
      p.vy = p.vy * p.drag + p.grav;
      p.x += p.vx;
      p.y += p.vy;
      p.rot += p.spin;
      const a = Math.max(0, p.life);
      fctx.globalAlpha = a;
      fctx.fillStyle = p.color;
      if (p.kind === 'star') {
        fctx.shadowColor = p.color;
        fctx.shadowBlur = 8;
        star(fctx, p.x, p.y, p.size * (0.6 + a * 0.6));
        fctx.shadowBlur = 0;
      } else {
        fctx.beginPath();
        fctx.arc(p.x, p.y, p.size * a, 0, Math.PI * 2);
        fctx.fill();
      }
    }
    fctx.globalAlpha = 1;
    if (parts.length || rings.length) requestAnimationFrame(loop);
    else running = false;
  }

  function kick() {
    if (!running) {
      running = true;
      requestAnimationFrame(loop);
    }
  }

  function burst(x, y, opts = {}) {
    if (!prefs.clickFx || !motionOn()) return;
    const count = opts.count || 14;
    const power = opts.power || 1;
    for (let i = 0; i < count; i++) {
      const ang = (Math.PI * 2 * i) / count + Math.random() * 0.5;
      const sp = (1.6 + Math.random() * 3.2) * power;
      parts.push({
        x,
        y,
        vx: Math.cos(ang) * sp,
        vy: Math.sin(ang) * sp - 0.6,
        drag: 0.92,
        grav: 0.06,
        life: 1,
        decay: 0.022 + Math.random() * 0.02,
        size: 2 + Math.random() * 3 * power,
        color: SPARK_COLORS[(Math.random() * SPARK_COLORS.length) | 0],
        kind: Math.random() < 0.55 ? 'star' : 'dot',
        rot: 0,
        spin: 0,
      });
    }
    rings.push({ x, y, radius: 4, max: 34 * power, life: 1, decay: 0.05, rgb: opts.rgb || '167,139,250' });
    if (power > 1.4) rings.push({ x, y, radius: 2, max: 70 * power, life: 1, decay: 0.03, rgb: '34,211,238' });
    kick();
  }

  let lastTrail = 0;
  function trail(x, y) {
    if (!prefs.trail || !motionOn()) return;
    const now = performance.now();
    if (now - lastTrail < 28) return;
    lastTrail = now;
    parts.push({
      x: x + (Math.random() - 0.5) * 6,
      y: y + (Math.random() - 0.5) * 6,
      vx: (Math.random() - 0.5) * 0.4,
      vy: 0.2 + Math.random() * 0.3,
      drag: 0.98,
      grav: 0.004,
      life: 0.8,
      decay: 0.025,
      size: 1.2 + Math.random() * 1.8,
      color: SPARK_COLORS[(Math.random() * SPARK_COLORS.length) | 0],
      kind: Math.random() < 0.4 ? 'star' : 'dot',
      rot: 0,
      spin: 0,
    });
    kick();
  }

  // ---------- Ripple inside the pressed element ----------

  const RIPPLE_SEL = '.btn, .btn-play, .play-fab, .seg button, .bg-pick, .hdr-btn, .update-pill.ready, .version-pick';

  function ripple(el, x, y) {
    if (!prefs.clickFx || !motionOn()) return;
    const rect = el.getBoundingClientRect();
    const size = Math.max(rect.width, rect.height) * 2.2;
    const r = document.createElement('span');
    r.className = 'ripple';
    r.style.width = r.style.height = `${size}px`;
    r.style.left = `${x - rect.left - size / 2}px`;
    r.style.top = `${y - rect.top - size / 2}px`;
    el.append(r);
    setTimeout(() => r.remove(), 650);
  }

  // ---------- Global wiring: every button gets hover ticks, click sounds and effects ----------

  let hovered = null;
  document.addEventListener('pointerover', (e) => {
    // Only the big targets tick on hover; ticking on every button gets tiring fast.
    const el = e.target.closest?.('.nav-item, .card, .news-card, .btn-play, .bg-pick, .recent-card, .rail-btn');
    if (el && el !== hovered && !el.disabled) play(el.dataset.hoverSound || 'hover');
    hovered = el;
  });

  document.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    const el = e.target.closest?.(RIPPLE_SEL + ', button, [role="button"], select, input[type="checkbox"], input[type="range"]');
    if (!el || el.disabled) return;
    let sound = el.dataset.sound;
    if (!sound) {
      if (el.matches('.switch')) sound = el.classList.contains('on') ? 'off' : 'on';
      else if (el.matches('input[type="checkbox"]')) sound = el.checked ? 'off' : 'on';
      else if (el.matches('[data-play], [data-practice], [data-action="play-stellar"]')) sound = 'launch';
      else if (el.matches('[role="button"][data-open]')) sound = 'nav';
      else if (el.matches('[data-nav]')) sound = 'nav';
      else if (el.matches('[data-kill], .btn-danger')) sound = 'off';
      else if (el.matches('input[type="range"]')) sound = 'hover';
      else sound = 'click';
    }
    play(sound);
    if (el.matches(RIPPLE_SEL)) ripple(el, e.clientX, e.clientY);
    // Sparks are saved for the moments that matter: launching the game.
    if (el.matches('.btn-play, [data-action="play-stellar"]')) burst(e.clientX, e.clientY, { count: 22, power: 1.5 });
  });

  document.addEventListener('pointermove', (e) => trail(e.clientX, e.clientY), { passive: true });

  // Magnetic tilt on the big Play button and instance cards.
  document.addEventListener('pointermove', (e) => {
    if (!motionOn()) return;
    const el = e.target.closest?.('.btn-play, .card');
    if (!el) return;
    const r = el.getBoundingClientRect();
    const dx = (e.clientX - r.left) / r.width - 0.5;
    const dy = (e.clientY - r.top) / r.height - 0.5;
    el.style.setProperty('--mx', `${(dx + 0.5) * 100}%`);
    el.style.setProperty('--my', `${(dy + 0.5) * 100}%`);
    el.style.setProperty('--tilt-x', `${(-dy * 6).toFixed(2)}deg`);
    el.style.setProperty('--tilt-y', `${(dx * 8).toFixed(2)}deg`);
  }, { passive: true });
  document.addEventListener('pointerout', (e) => {
    const el = e.target.closest?.('.btn-play, .card');
    if (el && !el.contains(e.relatedTarget)) {
      el.style.setProperty('--tilt-x', '0deg');
      el.style.setProperty('--tilt-y', '0deg');
    }
  });

  // ---------- 3D voxel logo (CSS 3D, like the brand mark) ----------

  const S_SHAPE = ['#####', '##...', '#####', '...##', '#####'];
  const FRONT = ['#26e6f7', '#2cb8f8', '#3b82f6', '#5b5ef4', '#8b3ff0'];
  const TOP = ['#8ff5ff', '#7fd8ff', '#7aa8ff', '#9294ff', '#b585ff'];
  const SIDE = ['#1a5fc4', '#1d4fb8', '#2440a8', '#2f2f98', '#3b1f88'];

  /**
   * Builds the voxel "S". size = one cube's edge in px. fly = cubes fly in one by one.
   * Returns a wrapper element: hover tilts it toward the cursor, click spins it.
   */
  function voxelLogo(size = 34, { fly = false, sparkle = true, interactive = true, ring = true, onVoxel = null } = {}) {
    const wrap = document.createElement('div');
    wrap.className = 'vx-wrap';
    wrap.style.setProperty('--vx', `${size}px`);
    wrap.setAttribute('aria-hidden', 'true');
    const span = size * 5;
    wrap.style.width = `${span * 1.9}px`;
    wrap.style.height = `${span * 1.9}px`;
    wrap.innerHTML = `
      ${ring ? `<div class="vx-ring"></div><div class="vx-ring vx-ring2"><i></i></div><div class="vx-shadow"></div>` : ''}
      <div class="vx-glow"></div>
      <div class="vx-tilt"><div class="vx-spin"></div></div>`;
    const spin = wrap.querySelector('.vx-spin');
    spin.style.width = spin.style.height = `${span}px`;
    let n = 0;
    S_SHAPE.forEach((row, r) =>
      row.split('').forEach((ch, c) => {
        if (ch !== '#') return;
        const v = document.createElement('div');
        v.className = `vx${fly ? ' vx-fly' : ''}`;
        v.style.left = `${c * size}px`;
        v.style.top = `${r * size}px`;
        v.style.animationDelay = `${(n * 0.07).toFixed(2)}s`;
        v.innerHTML = `
          <i style="background:${FRONT[r]}" class="vf f-front"></i>
          <i style="background:${SIDE[r]}" class="vf f-back"></i>
          <i style="background:${SIDE[r]}" class="vf f-right"></i>
          <i style="background:${SIDE[r]}" class="vf f-left"></i>
          <i style="background:${TOP[r]}" class="vf f-top"></i>
          <i style="background:#140c45" class="vf f-bottom"></i>`;
        if (fly && onVoxel) setTimeout(onVoxel, n * 70 + 500);
        spin.append(v);
        n++;
      })
    );
    if (sparkle) {
      const s = document.createElement('div');
      s.className = 'vx-sparkle';
      s.style.left = `${span + size * 0.2}px`;
      s.style.top = `${-size}px`;
      spin.append(s);
    }
    if (interactive) {
      const tilt = wrap.querySelector('.vx-tilt');
      wrap.addEventListener('pointermove', (e) => {
        if (!motionOn()) return;
        const r = wrap.getBoundingClientRect();
        const dx = (e.clientX - r.left) / r.width - 0.5;
        const dy = (e.clientY - r.top) / r.height - 0.5;
        tilt.style.transform = `rotateX(${(-dy * 30).toFixed(1)}deg) rotateY(${(dx * 40).toFixed(1)}deg)`;
      });
      wrap.addEventListener('pointerleave', () => {
        tilt.style.transform = '';
      });
      wrap.addEventListener('click', (e) => {
        play('whoosh');
        play('notify');
        burst(e.clientX, e.clientY, { count: 30, power: 1.8 });
        wrap.classList.remove('vx-barrel');
        void wrap.offsetWidth;
        wrap.classList.add('vx-barrel');
      });
    }
    return wrap;
  }

  // ---------- Boot splash ----------

  // [ms after start, text, how full the meter is]
  const BOOT_STEPS = [[0, 'Starting up', 0.2], [650, 'Checking for updates', 0.5], [1300, 'Loading your library', 0.76]];

  function bootSplash(ready) {
    const enterHome = () => enterView(document.getElementById('view'));
    if (!prefs.bootSplash) {
      ready.then(() => {
        play('startup');
        enterHome();
      });
      return;
    }
    const el = document.createElement('div');
    el.id = 'boot';
    el.innerHTML = `
      <div class="boot-stars art-stars"></div>
      <div class="boot-shoot"></div><div class="boot-shoot" style="top:30%;left:70%;animation-delay:1.6s"></div>
      <div class="boot-logo"></div>
      <img src="wordmark.png" alt="Stellar" class="boot-wordmark">
      <div class="boot-status" role="status"><span class="boot-step">Starting up</span></div>
      <div class="boot-meter" aria-hidden="true"><i></i></div>
      <div class="boot-ver">LAUNCHER<span></span></div>`;
    el.querySelector('.boot-logo').append(voxelLogo(26, { fly: motionOn(), interactive: false, ring: true, onVoxel: () => play('voxel') }));
    document.body.append(el);
    window.stellar?.version?.().then((v) => {
      if (v) el.querySelector('.boot-ver span').textContent = ` v${v}`;
    }).catch(() => {});
    const started = performance.now();
    const meter = el.querySelector('.boot-meter i');
    let stepEl = el.querySelector('.boot-step');
    let ended = false;
    let loaded = false;
    const setStep = (text, fill) => {
      meter.style.transform = `scaleX(${fill})`;
      if (stepEl.textContent === text) return;
      const next = document.createElement('span');
      next.className = 'boot-step boot-step-in';
      next.textContent = text;
      stepEl.replaceWith(next);
      stepEl = next;
    };
    // One frame at 0 first so the meter eases in instead of starting part-full.
    requestAnimationFrame(() => requestAnimationFrame(() => !loaded && setStep(BOOT_STEPS[0][1], BOOT_STEPS[0][2])));
    const timers = BOOT_STEPS.slice(1).map(([at, text, fill]) => setTimeout(() => !loaded && setStep(text, fill), at));
    const exit = () => {
      if (ended) return;
      ended = true;
      document.removeEventListener('keydown', onKey);
      play('startup');
      el.classList.add('boot-out');
      // The home page rises in underneath while the splash zooms away.
      enterHome();
      setTimeout(() => el.remove(), 700);
    };
    // Once everything is loaded, any of these keys skips the rest of the intro.
    const onKey = (e) => {
      if (loaded && (e.key === 'Escape' || e.key === 'Enter' || e.key === ' ')) exit();
    };
    document.addEventListener('keydown', onKey);
    ready.then(() => {
      loaded = true;
      timers.forEach(clearTimeout);
      setStep('Ready', 1);
      el.classList.add('boot-ready');
      const elapsed = performance.now() - started;
      const wait = motionOn() ? Math.max(420, 2100 - elapsed) : Math.max(0, 500 - elapsed);
      setTimeout(exit, wait);
    });
  }

  // ---------- Launch / loading screen ----------

  const TIPS = [
    'Press Right Shift in game to open Stellar mods.',
    'Hold C to zoom, then scroll to zoom further.',
    'Hold Left Alt to look around with Freelook.',
    'Drag HUD elements anywhere from Edit HUD.',
    'Your friends see your cosmetics on any server.',
    'Turn on the Hunger overlay to see saturation at a glance.',
    'Death waypoints mark where you died, so you can get your stuff back.',
    'Profiles let you keep separate HUD layouts for each server.',
  ];

  // A launch runs through these steps; the stage names the main process sends map onto them.
  const LAUNCH_STEPS = ['Prepare', 'Java', 'Game files', 'Assets', 'Start'];
  const STEP_SPAN = [[0, 8], [8, 18], [18, 50], [50, 94], [94, 99]];
  const STALL_MS = 15000;
  const CHECK_SVG = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>';

  function launchStep(stage) {
    const s = String(stage || '');
    if (/starting/i.test(s)) return 4;
    if (/assets/i.test(s)) return 3;
    if (/game files|native|librar/i.test(s)) return 2;
    if (/java|version info/i.test(s)) return 1;
    return 0;
  }

  /** One percentage for the whole launch (stages each restart at 0), from the stage and its own progress. */
  function launchPercent(stage, done, total) {
    const [a, b] = STEP_SPAN[launchStep(stage)];
    const frac = total ? Math.min(1, Math.max(0, done / total)) : 0;
    return Math.round(a + (b - a) * frac);
  }

  const launch = { el: null, id: null, tipTimer: null, clock: null, pct: 0, step: -1, hidden: false, ended: false, started: 0, heard: 0, stageSound: 0, onKey: null };

  function clockText(ms) {
    const s = Math.max(0, Math.floor(ms / 1000));
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  function markSteps(el, step, failed = false) {
    el.querySelectorAll('.launch-steps li').forEach((li, i) => {
      li.classList.toggle('done', i < step);
      li.classList.toggle('active', i === step && !failed);
      li.classList.toggle('failed', i === step && failed);
    });
  }

  function launchShow(id, name) {
    if (launch.el && (launch.id === id || launch.id === 'pending')) {
      launch.id = id;
      return;
    }
    launchHide(true);
    const now = performance.now();
    Object.assign(launch, { id, pct: 0, step: -1, hidden: false, ended: false, started: now, heard: now, stageSound: 0 });
    const el = document.createElement('div');
    el.id = 'launch';
    el.setAttribute('role', 'dialog');
    el.setAttribute('aria-label', `Launching ${name}`);
    el.innerHTML = `
      <canvas class="warp" aria-hidden="true"></canvas>
      <div class="launch-nebula"></div>
      <div class="launch-flash" aria-hidden="true"></div>
      <div class="launch-logo"></div>
      <img src="wordmark.png" alt="" class="launch-wordmark">
      <div class="launch-name">${String(name).replace(/[&<>"']/g, '')}</div>
      <div class="launch-progress">
        <div class="launch-row"><span class="launch-ok-icon">${CHECK_SVG}</span><span class="launch-stage" aria-live="polite">Preparing</span><span class="launch-pct">0%</span></div>
        <div class="launch-bar"><div></div></div>
        <ol class="launch-steps" aria-hidden="true">${LAUNCH_STEPS.map((s, i) => `<li style="--i:${i}"><i></i><span>${s}</span></li>`).join('')}</ol>
        <div class="launch-sub"><span class="launch-count"></span><span class="launch-time">0:00</span></div>
        <div class="launch-stall" hidden>Still working on it. The first launch after an update can take a minute.</div>
      </div>
      <div class="launch-tip"><b>TIP</b><span></span></div>
      <button class="btn launch-hide" data-sound="close" title="Hide (Esc). The game keeps launching.">Hide</button>
      <div class="launch-foot">STELLAR CLIENT</div>`;
    el.querySelector('.launch-logo').append(voxelLogo(38, { fly: motionOn(), interactive: true }));
    markSteps(el, 0);
    const hide = () => {
      if (launch.el !== el || launch.hidden) return;
      launch.hidden = true;
      el.classList.add('launch-out');
      setTimeout(() => {
        if (launch.el === el) {
          el.remove();
          stopWarp();
        }
      }, 400);
    };
    el.querySelector('.launch-hide').addEventListener('click', hide);
    document.removeEventListener('keydown', launch.onKey);
    launch.onKey = (e) => {
      if (e.key === 'Escape') hide();
    };
    document.addEventListener('keydown', launch.onKey);
    document.body.append(el);
    startWarp(el.querySelector('.warp'));
    launch.el = el;
    let tip = (Math.random() * TIPS.length) | 0;
    const tipEl = el.querySelector('.launch-tip span');
    tipEl.textContent = TIPS[tip];
    launch.tipTimer = setInterval(() => {
      tip = (tip + 1) % TIPS.length;
      tipEl.classList.remove('tip-in');
      void tipEl.offsetWidth;
      tipEl.textContent = TIPS[tip];
      tipEl.classList.add('tip-in');
    }, 4500);
    // The elapsed clock, and a calm note if nothing has moved for a while.
    const timeEl = el.querySelector('.launch-time');
    const stallEl = el.querySelector('.launch-stall');
    launch.clock = setInterval(() => {
      if (launch.el !== el || launch.ended) return;
      const t = performance.now();
      timeEl.textContent = clockText(t - launch.started);
      stallEl.hidden = t - launch.heard < STALL_MS;
    }, 1000);
  }

  function launchProgress(id, stage, done, total) {
    if (!launch.el || launch.id !== id || launch.hidden || launch.ended) return;
    const el = launch.el;
    launch.heard = performance.now();
    launch.pct = Math.max(launch.pct, launchPercent(stage, done, total));
    const step = launchStep(stage);
    if (step > launch.step) {
      // Skipped steps (already installed) light up together; one soft tick per real move.
      if (launch.step >= 0 && launch.heard - launch.stageSound > 220) {
        stageNote = step;
        play('stage');
        launch.stageSound = launch.heard;
      }
      launch.step = step;
      markSteps(el, step);
    }
    warp.target = 0.01 + 0.014 * (launch.pct / 100);
    el.querySelector('.launch-stage').textContent = stage;
    el.querySelector('.launch-pct').textContent = `${launch.pct}%`;
    el.querySelector('.launch-bar > div').style.width = `${launch.pct}%`;
    el.querySelector('.launch-count').textContent = total > 1 ? `${done.toLocaleString()} / ${total.toLocaleString()}` : '';
    el.querySelector('.launch-stall').hidden = true;
  }

  function launchDone(id, ok, message) {
    if (!launch.el || launch.id !== id) return;
    const el = launch.el;
    launch.ended = true;
    el.querySelector('.launch-stall').hidden = true;
    if (ok) {
      markSteps(el, LAUNCH_STEPS.length);
      el.querySelector('.launch-stage').textContent = 'Launched! Have fun out there.';
      el.querySelector('.launch-pct').textContent = '100%';
      el.querySelector('.launch-bar > div').style.width = '100%';
      el.querySelector('.launch-count').textContent = '';
      el.classList.add('launch-ok');
      // The stars rush past, then a flash and the ready chime land together.
      warp.target = 0.09;
      if (!launch.hidden) play('jump');
      setTimeout(() => {
        if (launch.el !== el) return;
        el.classList.add('launch-flare');
        if (!launch.hidden) play('ready');
      }, 560);
      setTimeout(() => {
        if (launch.el === el) launchHide();
      }, motionOn() ? 1900 : 1500);
    } else {
      if (!launch.hidden) play('error');
      markSteps(el, Math.max(0, launch.step), true);
      warp.target = 0.004;
      el.classList.add('launch-err');
      el.querySelector('.launch-stage').textContent = message || 'Launch failed';
      setTimeout(() => {
        if (launch.el === el) launchHide();
      }, 2600);
    }
  }

  function launchHide(now = false) {
    clearInterval(launch.tipTimer);
    clearInterval(launch.clock);
    document.removeEventListener('keydown', launch.onKey);
    launch.onKey = null;
    const el = launch.el;
    launch.el = null;
    launch.id = null;
    if (!el) return;
    if (now) {
      el.remove();
      stopWarp();
      return;
    }
    el.classList.add('launch-out');
    setTimeout(() => {
      el.remove();
      if (!launch.el) stopWarp();
    }, 500);
  }

  // Warp speed: stars streaking out from the centre, drawn on the launch screen canvas.
  // Speed follows the launch progress and surges when the game is ready. With animations off
  // it draws one still frame of stars and stops.
  const warp = { raf: 0, target: 0.012 };
  function startWarp(canvas) {
    stopWarp();
    const c = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    let w = 0;
    let h = 0;
    const size = () => {
      w = canvas.clientWidth;
      h = canvas.clientHeight;
      canvas.width = w * dpr;
      canvas.height = h * dpr;
      c.setTransform(dpr, 0, 0, dpr, 0, 0);
      c.lineCap = 'round';
    };
    size();
    const N = 420;
    const stars = Array.from({ length: N }, () => ({ x: (Math.random() - 0.5) * 2, y: (Math.random() - 0.5) * 2, z: 0.05 + Math.random() * 0.95 }));
    let speed = 0.002;
    warp.target = 0.012;
    const draw = (fade) => {
      c.fillStyle = `rgba(4,3,10,${fade})`;
      c.fillRect(0, 0, w, h);
      const cx = w / 2;
      const cy = h * 0.42;
      const k = 0.25 * Math.max(w, h);
      for (const s of stars) {
        const pz = s.z;
        s.z -= speed;
        if (s.z <= 0.02) {
          s.x = (Math.random() - 0.5) * 2;
          s.y = (Math.random() - 0.5) * 2;
          s.z = 1;
          continue;
        }
        const a = Math.min(1, (1 - s.z) * 1.4);
        c.strokeStyle = `rgba(${s.x > 0 ? '165,243,252' : '196,181,253'},${a})`;
        c.lineWidth = (1 - s.z) * 2.4 + 0.3;
        c.beginPath();
        c.moveTo(cx + (s.x / pz) * k, cy + (s.y / pz) * k);
        c.lineTo(cx + (s.x / s.z) * k, cy + (s.y / s.z) * k);
        c.stroke();
      }
    };
    if (!motionOn()) {
      // One still frame: a field of stars, brighter and larger toward the viewer.
      c.fillStyle = '#04030a';
      c.fillRect(0, 0, w, h);
      const k = 0.25 * Math.max(w, h);
      for (const s of stars) {
        const r = (1 - s.z) * 1.3 + 0.35;
        c.fillStyle = `rgba(${s.x > 0 ? '165,243,252' : '196,181,253'},${Math.min(1, (1 - s.z) * 1.4 + 0.15)})`;
        c.beginPath();
        c.arc(w / 2 + (s.x / s.z) * k, h * 0.42 + (s.y / s.z) * k, r, 0, Math.PI * 2);
        c.fill();
      }
      return;
    }
    const frame = () => {
      if (canvas.clientWidth !== w) size();
      speed += (warp.target - speed) * (warp.target > speed ? 0.035 : 0.06);
      draw(0.35);
      warp.raf = requestAnimationFrame(frame);
    };
    warp.raf = requestAnimationFrame(frame);
  }
  function stopWarp() {
    cancelAnimationFrame(warp.raf);
    warp.raf = 0;
  }

  // ---------- Page transitions ----------

  function enterView(el) {
    if (!motionOn() || !el) return;
    el.classList.remove('view-enter');
    void el.offsetWidth;
    el.classList.add('view-enter');
  }

  // ---------- start ----------

  function mount() {
    document.body.append(fx);
    sizeFx();
    window.addEventListener('resize', sizeFx);
    applyPrefs();
  }
  if (document.body) mount();
  else document.addEventListener('DOMContentLoaded', mount);

  window.StellarFx = {
    prefs: () => ({ ...prefs }),
    setPref,
    onPrefs: (fn) => listeners.add(fn),
    motionOn,
    play,
    burst,
    voxelLogo,
    bootSplash,
    launchShow,
    launchProgress,
    launchDone,
    launchHide,
    launchPercent,
    enterView,
    SOUND_LIST: [
      ['startup', 'Startup chime', 'Launcher opens'],
      ['launch', 'Launch whoosh', 'Play pressed'],
      ['ready', 'Ready', 'Game started'],
      ['click', 'Click', 'Any button'],
      ['hover', 'Hover', 'Pointing at a big button'],
      ['nav', 'Navigate', 'Changing pages'],
      ['on', 'Toggle on', 'Mod or option enabled'],
      ['off', 'Toggle off', 'Mod or option disabled'],
      ['notify', 'Notification', 'News or update ready'],
      ['open', 'Open', 'A window or menu opens'],
      ['friend', 'Friend online', 'A friend comes online'],
      ['error', 'Error', 'Something failed'],
      ['charge', 'Launch hover', 'Pointing at the Launch button'],
      ['stage', 'Launch step', 'A launch moves to its next step'],
      ['jump', 'Hyperjump', 'The game is ready to open'],
      ['message', 'Message', 'A friend messages you'],
      ['send', 'Send', 'You send a message'],
      ['request', 'Request', 'Friend request or party invite'],
      ['dialog', 'Dialog open', 'A window pops up'],
      ['dismiss', 'Dialog close', 'A window closes'],
      ['tick', 'Slider tick', 'Dragging a slider'],
      ['installed', 'Installed', 'A mod or pack finished installing'],
      ['copy', 'Copied', 'Game output copied'],
    ],
  };
})();
