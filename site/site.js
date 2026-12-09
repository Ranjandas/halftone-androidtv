/* Halftone for Android TV — Interactive Website Canvas, Roaming Elves & Media Loader */
(() => {
  const THEME_KEY = 'halftone-site-theme';
  const MOTION_KEY = 'halftone-site-motion';
  const VALID_THEMES = ['christmas', 'morning', 'eink', 'night'];

  const prefersReduced =
    window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let currentTheme = localStorage.getItem(THEME_KEY);
  if (!VALID_THEMES.includes(currentTheme)) currentTheme = 'christmas';

  let motionMode = localStorage.getItem(MOTION_KEY);
  if (motionMode !== 'flowing' && motionMode !== 'still') {
    motionMode = prefersReduced ? 'still' : 'flowing';
  }

  document.documentElement.setAttribute('data-theme', currentTheme);

  /* ---------- Theme & Motion Controls ---------- */
  function syncButtons() {
    document.querySelectorAll('[data-set-theme]').forEach((btn) => {
      btn.setAttribute(
        'aria-pressed',
        btn.getAttribute('data-set-theme') === currentTheme ? 'true' : 'false'
      );
    });
    document.querySelectorAll('[data-set-motion]').forEach((btn) => {
      btn.setAttribute(
        'aria-pressed',
        btn.getAttribute('data-set-motion') === motionMode ? 'true' : 'false'
      );
    });
  }

  function applyTheme(theme) {
    if (!VALID_THEMES.includes(theme)) return;
    currentTheme = theme;
    localStorage.setItem(THEME_KEY, theme);
    document.documentElement.setAttribute('data-theme', theme);
    syncButtons();
    renderFrame(lastT);
  }

  function applyMotion(mode) {
    if (mode !== 'flowing' && mode !== 'still') return;
    motionMode = mode;
    localStorage.setItem(MOTION_KEY, mode);
    syncButtons();
    if (motionMode === 'flowing') {
      ensureLoop();
    } else {
      renderFrame(lastT);
    }
  }

  document.addEventListener('click', (e) => {
    const themeBtn = e.target.closest('[data-set-theme]');
    if (themeBtn) {
      applyTheme(themeBtn.getAttribute('data-set-theme'));
      return;
    }
    const motionBtn = e.target.closest('[data-set-motion]');
    if (motionBtn) {
      applyMotion(motionBtn.getAttribute('data-set-motion'));
      return;
    }
    const copyBtn = e.target.closest('.copy-btn');
    if (copyBtn) {
      const pre = copyBtn.parentElement && copyBtn.parentElement.querySelector('pre');
      if (pre && navigator.clipboard) {
        navigator.clipboard.writeText(pre.innerText.trim()).then(() => {
          const orig = copyBtn.textContent;
          copyBtn.textContent = 'Copied';
          setTimeout(() => (copyBtn.textContent = orig), 1600);
        });
      }
    }
  });

  /* ---------- Background Canvas (Christmas + Paper Halftone Blooms) ---------- */
  const bgCanvas = document.getElementById('halftone-bg');
  const bgCtx = bgCanvas ? bgCanvas.getContext('2d') : null;
  const elfCanvas = document.getElementById('halftone-elves');
  const elfCtx = elfCanvas ? elfCanvas.getContext('2d') : null;

  let W = window.innerWidth;
  let H = window.innerHeight;
  let dpr = Math.min(window.devicePixelRatio || 1, 2);

  function resize() {
    W = window.innerWidth;
    H = window.innerHeight;
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    [bgCanvas, elfCanvas].forEach((c) => {
      if (!c) return;
      c.width = Math.round(W * dpr);
      c.height = Math.round(H * dpr);
      c.style.width = W + 'px';
      c.style.height = H + 'px';
    });
    if (bgCtx) bgCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
    if (elfCtx) elfCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
    renderFrame(lastT);
  }

  window.addEventListener('resize', resize, { passive: true });

  // Deterministic PRNG for flakes & stars
  function mulberry32(seed) {
    let a = seed >>> 0;
    return () => {
      a |= 0;
      a = (a + 0x6d2b79f5) | 0;
      let t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  const rand = mulberry32(20261225);
  const FLAKES = Array.from({ length: 68 }, (_, i) => ({
    x: rand(),
    y: rand(),
    r: 1.4 + rand() * 3.2,
    vy: 0.012 + rand() * 0.022,
    swayAmp: 10 + rand() * 24,
    swayFreq: 0.35 + rand() * 0.7,
    phase: rand() * Math.PI * 2,
    alpha: 0.28 + rand() * 0.52,
    star: i % 5 === 0,
  }));

  const PALETTES = {
    morning: {
      paper: '#efe9dc',
      blooms: [
        { x: 0.16, y: 0.24, r: 0.32, color: 'rgba(200,96,78,0.20)' },
        { x: 0.84, y: 0.30, r: 0.28, color: 'rgba(214,165,74,0.20)' },
        { x: 0.74, y: 0.78, r: 0.34, color: 'rgba(79,111,154,0.18)' },
      ],
      dot: 'rgba(31,29,26,0.06)',
    },
    eink: {
      paper: '#e6e6e4',
      blooms: [
        { x: 0.18, y: 0.26, r: 0.32, color: 'rgba(74,74,74,0.12)' },
        { x: 0.82, y: 0.74, r: 0.34, color: 'rgba(102,102,102,0.11)' },
      ],
      dot: 'rgba(20,20,20,0.075)',
    },
    night: {
      paper: '#16181c',
      blooms: [
        { x: 0.18, y: 0.24, r: 0.34, color: 'rgba(214,133,103,0.14)' },
        { x: 0.82, y: 0.32, r: 0.30, color: 'rgba(217,180,104,0.12)' },
        { x: 0.72, y: 0.80, r: 0.36, color: 'rgba(127,162,201,0.14)' },
      ],
      dot: 'rgba(236,231,220,0.055)',
    },
  };

  function drawHalftonePaper(ctx, t, theme) {
    const p = PALETTES[theme];
    ctx.fillStyle = p.paper;
    ctx.fillRect(0, 0, W, H);

    const minDim = Math.min(W, H);
    p.blooms.forEach((b, idx) => {
      const ox = Math.sin(t * 0.16 + idx * 2.1) * 28;
      const oy = Math.cos(t * 0.13 + idx * 1.7) * 22;
      const cx = b.x * W + ox;
      const cy = b.y * H + oy;
      const rad = b.r * minDim;
      const g = ctx.createRadialGradient(cx, cy, 0, cx, cy, rad);
      g.addColorStop(0, b.color);
      g.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(cx, cy, rad, 0, Math.PI * 2);
      ctx.fill();
    });

    // Subtle matte halftone dot screen
    ctx.fillStyle = p.dot;
    const step = 20;
    for (let y = 10; y < H; y += step) {
      const shift = ((y / step) % 2) * (step * 0.5);
      for (let x = shift; x < W; x += step) {
        ctx.beginPath();
        ctx.arc(x, y, 1.15, 0, Math.PI * 2);
        ctx.fill();
      }
    }
  }

  function drawStar(ctx, x, y, r, color, alpha) {
    ctx.save();
    ctx.globalAlpha = alpha;
    ctx.fillStyle = color;
    ctx.beginPath();
    for (let i = 0; i < 8; i++) {
      const ang = (i * Math.PI) / 4;
      const rad = i % 2 === 0 ? r : r * 0.32;
      const px = x + Math.cos(ang) * rad;
      const py = y + Math.sin(ang) * rad;
      if (i === 0) ctx.moveTo(px, py);
      else ctx.lineTo(px, py);
    }
    ctx.closePath();
    ctx.fill();
    ctx.restore();
  }

  function drawChristmasScene(ctx, t) {
    // Warm winter paper base
    ctx.fillStyle = '#f2ede4';
    ctx.fillRect(0, 0, W, H);

    // Soft winter sky wash
    const wash = ctx.createRadialGradient(W * 0.78, H * 0.18, 20, W * 0.78, H * 0.18, Math.max(W, H) * 0.75);
    wash.addColorStop(0, 'rgba(207, 154, 60, 0.14)');
    wash.addColorStop(0.5, 'rgba(91, 122, 145, 0.08)');
    wash.addColorStop(1, 'rgba(242, 237, 228, 0)');
    ctx.fillStyle = wash;
    ctx.fillRect(0, 0, W, H);

    // Subtle paper halftone texture
    ctx.fillStyle = 'rgba(29, 38, 30, 0.042)';
    const step = 22;
    for (let y = 12; y < H; y += step) {
      const shift = ((y / step) % 2) * 11;
      for (let x = shift; x < W; x += step) {
        ctx.beginPath();
        ctx.arc(x, y, 1.05, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Top twinkling fairy lights
    const bulbCount = Math.max(10, Math.floor(W / 95));
    const bulbColors = ['#b84038', '#cf9a3c', '#35684e', '#5b7a91'];
    ctx.save();
    ctx.strokeStyle = 'rgba(29, 38, 30, 0.22)';
    ctx.lineWidth = 1.2;
    ctx.beginPath();
    for (let x = 0; x <= W; x += 18) {
      const sag = Math.sin((x / W) * Math.PI * 3) * 7 + 8;
      if (x === 0) ctx.moveTo(x, sag);
      else ctx.lineTo(x, sag);
    }
    ctx.stroke();

    for (let i = 0; i <= bulbCount; i++) {
      const bx = (i / bulbCount) * W;
      const by = Math.sin((bx / W) * Math.PI * 3) * 7 + 12;
      const col = bulbColors[i % bulbColors.length];
      const glow = 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(t * 2.1 + i * 1.4));
      const g = ctx.createRadialGradient(bx, by, 1, bx, by, 14);
      g.addColorStop(0, col);
      g.addColorStop(1, 'rgba(207,154,60,0)');
      ctx.globalAlpha = glow * 0.35;
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(bx, by, 14, 0, Math.PI * 2);
      ctx.fill();

      ctx.globalAlpha = 0.65 + glow * 0.35;
      ctx.fillStyle = col;
      ctx.beginPath();
      ctx.ellipse(bx, by, 3, 4.4, 0, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();

    // Occasional shooting Christmas star
    const shootCycle = t % 16;
    if (shootCycle < 2.1) {
      const p = shootCycle / 2.1;
      const sx = W * (0.18 + p * 0.55);
      const sy = H * (0.16 + p * 0.14);
      const alpha = Math.sin(p * Math.PI) * 0.72;
      const grad = ctx.createLinearGradient(sx, sy, sx - 90, sy - 22);
      grad.addColorStop(0, `rgba(207,154,60,${alpha})`);
      grad.addColorStop(1, 'rgba(207,154,60,0)');
      ctx.strokeStyle = grad;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.moveTo(sx, sy);
      ctx.lineTo(sx - 90, sy - 22);
      ctx.stroke();
      drawStar(ctx, sx, sy, 6, '#cf9a3c', alpha);
    }

    // Full-screen floating red-suited Santa & 3 reindeer sleigh
    const sleighSpan = W + 420;
    const sleighX = ((t * 38) % sleighSpan) - 210;
    const sleighY = H * 0.24 + Math.sin(t * 0.55) * (H * 0.08);
    drawSantaSleigh(ctx, sleighX, sleighY, t);

    // Graceful Angel with golden magic wand sprinkling stars
    const angelSpan = W + 340;
    const angelX = W + 170 - (((t * 28 + 260) % angelSpan));
    const angelY = H * 0.42 + Math.cos(t * 0.65) * (H * 0.1);
    drawAngel(ctx, angelX, angelY, t);

    // Lower-right snowy winter horizon (cottage + pines + snowman + gifts)
    drawWinterHorizon(ctx, t);

    // Falling halftone snowflakes
    FLAKES.forEach((f) => {
      const fy = ((f.y + t * f.vy) % 1.06) * H - 12;
      const fx = f.x * W + Math.sin(t * f.swayFreq + f.phase) * f.swayAmp;
      if (f.star) {
        drawStar(ctx, fx, fy, f.r * 1.65, '#ffffff', f.alpha * 0.85);
      } else {
        ctx.save();
        ctx.globalAlpha = f.alpha;
        ctx.fillStyle = '#ffffff';
        ctx.beginPath();
        ctx.arc(fx, fy, f.r, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }
    });
  }

  function drawSantaSleigh(ctx, x, y, t) {
    ctx.save();
    ctx.translate(x, y);
    ctx.globalAlpha = 0.68;

    // Golden stardust trail behind sleigh
    for (let i = 1; i <= 7; i++) {
      const tx = -26 - i * 16;
      const ty = 8 + Math.sin(t * 3 + i) * 5;
      drawStar(ctx, tx, ty, 3.8 - i * 0.35, '#cf9a3c', 0.55 - i * 0.06);
    }

    // Sleigh runner & body
    ctx.strokeStyle = '#cf9a3c';
    ctx.lineWidth = 2.2;
    ctx.beginPath();
    ctx.moveTo(-26, 16);
    ctx.quadraticCurveTo(0, 20, 22, 14);
    ctx.quadraticCurveTo(30, 12, 28, 6);
    ctx.stroke();

    ctx.fillStyle = '#8e2f29';
    ctx.beginPath();
    ctx.moveTo(-22, 14);
    ctx.lineTo(18, 14);
    ctx.quadraticCurveTo(22, 2, 14, 0);
    ctx.lineTo(-14, 4);
    ctx.quadraticCurveTo(-24, 4, -22, 14);
    ctx.fill();

    // Gift sack
    ctx.fillStyle = '#35684e';
    ctx.beginPath();
    ctx.arc(-11, 0, 7, 0, Math.PI * 2);
    ctx.fill();

    // Red-suited Santa + hat + white trim
    ctx.fillStyle = '#b84038';
    ctx.beginPath();
    ctx.arc(4, 1, 7, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#faf6ee';
    ctx.beginPath();
    ctx.arc(6, -6, 4, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#b84038';
    ctx.beginPath();
    ctx.moveTo(2, -9);
    ctx.lineTo(10, -9);
    ctx.lineTo(3, -16);
    ctx.closePath();
    ctx.fill();
    ctx.fillStyle = '#ffffff';
    ctx.beginPath();
    ctx.arc(2, -16, 2, 0, Math.PI * 2);
    ctx.fill();

    // Reins
    ctx.strokeStyle = 'rgba(207,154,60,0.65)';
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(16, 2);
    ctx.lineTo(106, -4);
    ctx.stroke();

    // 3 Reindeer (front one is Rudolph!)
    [46, 76, 106].forEach((rx, idx) => {
      const bob = Math.sin(t * 5.2 + idx * 1.3) * 3.5;
      ctx.save();
      ctx.translate(rx, -2 + bob);
      ctx.fillStyle = '#6b4938';
      ctx.beginPath();
      ctx.ellipse(0, 2, 8.5, 4.2, 0, 0, Math.PI * 2);
      ctx.fill();
      ctx.beginPath();
      ctx.arc(8, -3, 3.6, 0, Math.PI * 2);
      ctx.fill();
      // Antlers
      ctx.strokeStyle = '#6b4938';
      ctx.lineWidth = 1.2;
      ctx.beginPath();
      ctx.moveTo(7, -6);
      ctx.lineTo(6, -12);
      ctx.moveTo(9, -6);
      ctx.lineTo(11, -11);
      ctx.stroke();
      // Rudolph's glowing red nose
      if (idx === 2) {
        const ng = ctx.createRadialGradient(12, -3, 0.5, 12, -3, 8);
        ng.addColorStop(0, '#e33b2e');
        ng.addColorStop(1, 'rgba(227,59,46,0)');
        ctx.fillStyle = ng;
        ctx.beginPath();
        ctx.arc(12, -3, 8, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#ff4b3e';
        ctx.beginPath();
        ctx.arc(12, -3, 2, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    });

    ctx.restore();
  }

  function drawAngel(ctx, x, y, t) {
    ctx.save();
    ctx.translate(x, y);
    ctx.globalAlpha = 0.72;
    const flap = Math.sin(t * 4.2) * 0.16;

    // Wings
    ctx.save();
    ctx.rotate(flap);
    ctx.fillStyle = 'rgba(255,255,255,0.88)';
    ctx.beginPath();
    ctx.moveTo(2, -2);
    ctx.quadraticCurveTo(24, -18, 22, 4);
    ctx.quadraticCurveTo(14, 10, 2, 4);
    ctx.fill();
    ctx.restore();

    // Flowing gown
    ctx.fillStyle = '#faf6ee';
    ctx.strokeStyle = 'rgba(207,154,60,0.45)';
    ctx.lineWidth = 1.2;
    ctx.beginPath();
    ctx.moveTo(0, -6);
    ctx.quadraticCurveTo(-8, 12, -14, 22);
    ctx.quadraticCurveTo(2, 24, 14, 18);
    ctx.quadraticCurveTo(6, 6, 4, -6);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    // Head & golden halo
    ctx.fillStyle = '#f2d3b8';
    ctx.beginPath();
    ctx.arc(0, -11, 5, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = '#cf9a3c';
    ctx.lineWidth = 1.6;
    ctx.beginPath();
    ctx.ellipse(0, -19, 6.5, 2.2, 0, 0, Math.PI * 2);
    ctx.stroke();

    // Golden magic wand + sprinkling stars
    ctx.strokeStyle = '#cf9a3c';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.moveTo(-4, -3);
    ctx.lineTo(-22, -11);
    ctx.stroke();
    drawStar(ctx, -23, -12, 5.2, '#cf9a3c', 0.95);

    for (let i = 0; i < 5; i++) {
      const sp = (t * 0.9 + i * 0.22) % 1;
      const sx = -24 - sp * 34;
      const sy = -12 + sp * 38 + Math.sin(t * 3 + i) * 4;
      drawStar(ctx, sx, sy, 3.4 * (1 - sp * 0.5), '#cf9a3c', (1 - sp) * 0.85);
    }

    ctx.restore();
  }

  function drawWinterHorizon(ctx, t) {
    ctx.save();
    ctx.globalAlpha = 0.58;
    const baseY = H;

    // Gentle snowy hill along bottom-right
    ctx.fillStyle = 'rgba(255, 255, 255, 0.65)';
    ctx.beginPath();
    ctx.moveTo(W * 0.42, baseY);
    ctx.quadraticCurveTo(W * 0.72, baseY - 76, W + 20, baseY - 36);
    ctx.lineTo(W + 20, baseY + 10);
    ctx.closePath();
    ctx.fill();

    // Layered evergreen pines
    const drawPine = (px, py, s) => {
      ctx.fillStyle = '#35684e';
      for (let tier = 0; tier < 3; tier++) {
        const ty = py - tier * 14 * s;
        const tw = (22 - tier * 4.5) * s;
        ctx.beginPath();
        ctx.moveTo(px, ty - 22 * s);
        ctx.lineTo(px - tw, ty);
        ctx.lineTo(px + tw, ty);
        ctx.closePath();
        ctx.fill();
      }
    };
    drawPine(W - 240, baseY - 26, 0.95);
    drawPine(W - 196, baseY - 34, 1.15);
    drawPine(W - 58, baseY - 28, 0.9);

    // Cozy cottage with warm glowing window + chimney smoke
    const cx = W - 138;
    const cy = baseY - 26;
    ctx.fillStyle = '#8e5548';
    ctx.fillRect(cx, cy - 30, 44, 30);
    // Chimney
    ctx.fillStyle = '#6d3e34';
    ctx.fillRect(cx + 30, cy - 46, 8, 18);
    // Rising smoke puffs
    for (let i = 0; i < 4; i++) {
      const sp = (t * 0.35 + i * 0.25) % 1;
      ctx.fillStyle = `rgba(255,255,255,${(1 - sp) * 0.6})`;
      ctx.beginPath();
      ctx.arc(cx + 34 + Math.sin(sp * 4 + i) * 7, cy - 50 - sp * 46, 3.5 + sp * 5, 0, Math.PI * 2);
      ctx.fill();
    }
    // Snowy roof
    ctx.fillStyle = '#ffffff';
    ctx.beginPath();
    ctx.moveTo(cx - 6, cy - 28);
    ctx.lineTo(cx + 22, cy - 50);
    ctx.lineTo(cx + 50, cy - 28);
    ctx.closePath();
    ctx.fill();
    // Glowing window
    ctx.fillStyle = '#f4c768';
    ctx.fillRect(cx + 15, cy - 20, 14, 12);

    // Snowman
    const smx = W - 280;
    const smy = baseY - 20;
    ctx.fillStyle = '#ffffff';
    ctx.beginPath();
    ctx.arc(smx, smy, 10, 0, Math.PI * 2);
    ctx.arc(smx, smy - 14, 7, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#b84038';
    ctx.fillRect(smx - 6, smy - 9, 12, 3);

    // Wrapped gift boxes
    ctx.fillStyle = '#b84038';
    ctx.fillRect(cx - 22, cy - 12, 13, 12);
    ctx.fillStyle = '#cf9a3c';
    ctx.fillRect(cx - 17, cy - 12, 3, 12);

    ctx.restore();
  }

  /* ---------- Calm Roaming Elves on [data-elf-ledge] Cards ---------- */
  const elves = [
    { name: 'Pip', suit: '#35684e', trim: '#b84038', ledgeIdx: 0, state: 'sit', timer: 18, x: 0, y: 0, fromX: 0, fromY: 0, toX: 0, toY: 0, prog: 0, dir: 1 },
    { name: 'Holly', suit: '#b84038', trim: '#35684e', ledgeIdx: 1, state: 'sit', timer: 38, x: 0, y: 0, fromX: 0, fromY: 0, toX: 0, toY: 0, prog: 0, dir: -1 },
  ];
  const puffs = [];

  function getVisibleLedges() {
    const els = Array.from(document.querySelectorAll('[data-elf-ledge]'));
    return els
      .map((el) => {
        const r = el.getBoundingClientRect();
        return { left: r.left + 28, right: r.right - 28, top: r.top, visible: r.top > 72 && r.top < H - 40 && r.width > 120 };
      })
      .filter((l) => l.visible);
  }

  function updateAndDrawElves(ctx, dt, t) {
    ctx.clearRect(0, 0, W, H);
    if (currentTheme !== 'christmas') return;
    const ledges = getVisibleLedges();
    if (!ledges.length) return;

    elves.forEach((elf, idx) => {
      if (elf.ledgeIdx >= ledges.length) elf.ledgeIdx = idx % ledges.length;
      const ledge = ledges[elf.ledgeIdx];

      if (motionMode === 'still') {
        elf.state = 'sit';
        elf.x = idx === 0 ? ledge.left + 26 : ledge.right - 26;
        elf.y = ledge.top;
      } else if (elf.state === 'sit') {
        elf.x = idx === 0 ? ledge.left + 26 : ledge.right - 26;
        elf.y = ledge.top;
        elf.timer -= dt;
        if (elf.timer <= 0 && ledges.length > 1) {
          const nextIdx = (elf.ledgeIdx + 1) % ledges.length;
          const nextLedge = ledges[nextIdx];
          elf.fromX = elf.x;
          elf.fromY = elf.y;
          elf.toX = idx === 0 ? nextLedge.left + 26 : nextLedge.right - 26;
          elf.toY = nextLedge.top;
          elf.dir = elf.toX >= elf.fromX ? 1 : -1;
          elf.nextLedgeIdx = nextIdx;
          elf.state = 'hop';
          elf.prog = 0;
          puffs.push({ x: elf.x, y: elf.y, age: 0 });
        }
      } else if (elf.state === 'hop') {
        elf.prog += dt / 1.15;
        if (elf.prog >= 1) {
          elf.ledgeIdx = elf.nextLedgeIdx;
          elf.state = 'sit';
          elf.timer = 48 + idx * 14;
          puffs.push({ x: elf.toX, y: elf.toY, age: 0 });
        } else {
          const p = elf.prog;
          elf.x = elf.fromX + (elf.toX - elf.fromX) * p;
          const arc = Math.sin(p * Math.PI) * 58;
          elf.y = elf.fromY + (elf.toY - elf.fromY) * p - arc;
        }
      }

      drawElf(ctx, elf, t);
    });

    // Snow landing puffs
    for (let i = puffs.length - 1; i >= 0; i--) {
      const pf = puffs[i];
      pf.age += dt;
      if (pf.age > 0.7) {
        puffs.splice(i, 1);
        continue;
      }
      const a = (1 - pf.age / 0.7) * 0.75;
      ctx.fillStyle = `rgba(255,255,255,${a})`;
      for (let k = -2; k <= 2; k++) {
        ctx.beginPath();
        ctx.arc(pf.x + k * 6 * (1 + pf.age), pf.y - pf.age * 10, 3.2 * (1 - pf.age), 0, Math.PI * 2);
        ctx.fill();
      }
    }
  }

  function drawElf(ctx, elf, t) {
    ctx.save();
    ctx.translate(elf.x, elf.y);
    const wave = elf.state === 'sit' && motionMode === 'flowing' ? Math.sin(t * 4.2 + (elf.name === 'Pip' ? 0 : 2)) * 0.45 : 0;

    // Dangling boots when sitting
    ctx.fillStyle = '#1d261e';
    if (elf.state === 'sit') {
      const swing = motionMode === 'flowing' ? Math.sin(t * 2.4) * 1.8 : 0;
      ctx.beginPath();
      ctx.ellipse(-4, 5 + swing, 3.2, 2.2, 0, 0, Math.PI * 2);
      ctx.ellipse(4, 5 - swing, 3.2, 2.2, 0, 0, Math.PI * 2);
      ctx.fill();
    }

    // Tunic
    ctx.fillStyle = elf.suit;
    ctx.beginPath();
    ctx.moveTo(-7, 2);
    ctx.lineTo(7, 2);
    ctx.lineTo(5, -11);
    ctx.lineTo(-5, -11);
    ctx.closePath();
    ctx.fill();

    // Waving arm
    ctx.save();
    ctx.translate(5, -9);
    ctx.rotate(-0.7 + wave);
    ctx.strokeStyle = elf.suit;
    ctx.lineWidth = 3;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.lineTo(6, -6);
    ctx.stroke();
    ctx.restore();

    // Head
    ctx.fillStyle = '#f2d3b8';
    ctx.beginPath();
    ctx.arc(0, -15, 5.2, 0, Math.PI * 2);
    ctx.fill();

    // Eyes
    ctx.fillStyle = '#1d261e';
    ctx.beginPath();
    ctx.arc(-1.8, -15.5, 0.9, 0, Math.PI * 2);
    ctx.arc(1.8, -15.5, 0.9, 0, Math.PI * 2);
    ctx.fill();

    // Pointed festive hat
    ctx.fillStyle = elf.suit;
    ctx.beginPath();
    ctx.moveTo(-6, -18);
    ctx.lineTo(6, -18);
    ctx.lineTo(2, -29);
    ctx.closePath();
    ctx.fill();
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(-6, -19.5, 12, 2.4);
    ctx.beginPath();
    ctx.arc(2, -29, 2.2, 0, Math.PI * 2);
    ctx.fill();

    ctx.restore();
  }

  /* ---------- Animation Loop ---------- */
  let rafId = null;
  let lastNow = performance.now();
  let lastT = 4.2;

  function renderFrame(t, dt = 0) {
    if (bgCtx) {
      if (currentTheme === 'christmas') drawChristmasScene(bgCtx, t);
      else drawHalftonePaper(bgCtx, t, currentTheme);
    }
    if (elfCtx) {
      updateAndDrawElves(elfCtx, dt, t);
    }
  }

  function tick(now) {
    rafId = null;
    const dt = Math.min(0.05, Math.max(0.001, (now - lastNow) / 1000));
    lastNow = now;
    if (motionMode === 'flowing') {
      lastT += dt;
      renderFrame(lastT, dt);
      rafId = requestAnimationFrame(tick);
    }
  }

  function ensureLoop() {
    if (motionMode === 'flowing' && !rafId) {
      lastNow = performance.now();
      rafId = requestAnimationFrame(tick);
    }
  }

  /* ---------- Auto-Activating Media Showcase & Lightbox ---------- */
  function initMediaSlots() {
    const lightbox = document.getElementById('media-lightbox');
    const lightboxImg = lightbox ? lightbox.querySelector('img') : null;
    if (lightbox) {
      lightbox.addEventListener('click', () => lightbox.classList.remove('open'));
      document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') lightbox.classList.remove('open');
      });
    }

    document.querySelectorAll('[data-media-slot]').forEach((slot) => {
      const videoUrl = slot.getAttribute('data-media-video');
      const posterUrl = slot.getAttribute('data-media-poster');
      const imgUrl = slot.getAttribute('data-media-img');
      const altText = slot.getAttribute('data-media-alt') || 'Halftone for Android TV';

      if (videoUrl) {
        fetch(videoUrl, { method: 'HEAD' })
          .then((res) => {
            if (!res.ok) throw new Error('missing video');
            const v = document.createElement('video');
            v.src = videoUrl;
            v.muted = true;
            v.loop = true;
            v.autoplay = true;
            v.playsInline = true;
            v.controls = true;
            if (posterUrl) v.poster = posterUrl;
            slot.innerHTML = '';
            slot.appendChild(v);
          })
          .catch(() => {
            if (posterUrl) probeImage(slot, posterUrl, altText, lightbox, lightboxImg);
          });
      } else if (imgUrl) {
        probeImage(slot, imgUrl, altText, lightbox, lightboxImg);
      }
    });
  }

  function probeImage(slot, url, altText, lightbox, lightboxImg) {
    const img = new Image();
    img.onload = () => {
      img.alt = altText;
      img.className = 'media-live';
      if (lightbox && lightboxImg) {
        img.addEventListener('click', () => {
          lightboxImg.src = url;
          lightboxImg.alt = altText;
          lightbox.classList.add('open');
        });
      }
      slot.innerHTML = '';
      slot.appendChild(img);
    };
    img.src = url;
  }

  /* ---------- Sticky TOC Active Highlight on User Guide ---------- */
  function initTocSpy() {
    const links = Array.from(document.querySelectorAll('.toc a[href^="#"]'));
    if (!links.length || !('IntersectionObserver' in window)) return;
    const sections = links
      .map((a) => document.getElementById(a.getAttribute('href').slice(1)))
      .filter(Boolean);

    const obs = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            links.forEach((a) =>
              a.classList.toggle('active', a.getAttribute('href') === '#' + entry.target.id)
            );
          }
        });
      },
      { rootMargin: '-20% 0px -68% 0px' }
    );
    sections.forEach((s) => obs.observe(s));
  }

  /* ---------- Boot ---------- */
  syncButtons();
  resize();
  initMediaSlots();
  initTocSpy();
  if (motionMode === 'flowing') ensureLoop();
})();
