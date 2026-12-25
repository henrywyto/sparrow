// Liquid Glass. The wallpaper is ours, so each panel can draw its own bent copy of it: one hidden WebGL canvas does the drawing and every
// panel keeps the result on a small canvas of its own, which scrolls with the panel. Only the bent edge is drawn here: phones scroll the page before
// any script runs, so whatever is drawn here is a frame or two late, and a whole panel visibly slid about on an iPhone (user's film, 25 Dec 2026). The
// middle is a CSS backdrop-filter, which the browser keeps in place, and the edge fades out while the page moves fast. The lens follows the maths of Kyant's
// AndroidLiquidGlass (Apache 2.0), which the Android app uses; this is our own code.
const wall = document.getElementById('wall'), root = document.documentElement;
let gl, loc = {}, off, soft, on = false, raf = 0, stamp = 0, tried = false;
const dpr = () => Math.min(window.devicePixelRatio || 1, 2);

function paintWall(c, w, h) { // the circles and sticks of mahjong tiles
  c.width = w; c.height = h; const x = c.getContext('2d'), g = x.createLinearGradient(0, 0, w, h);
  ['#0a4a40', '#0b3550', '#2a2456'].forEach((v, i) => g.addColorStop(i / 2, v)); x.fillStyle = g; x.fillRect(0, 0, w, h);
  const wide = w > h * .9, u = wide ? h * .95 : w;
  const dot = (a, b, r, o, ring, core) => { const f = (q, v) => { x.fillStyle = v; x.beginPath(); x.arc(a * w, b * h, q * u, 0, 7); x.fill(); }; f(r, o); f(r * .8, ring); f(r * .64, o); f(r * .34, core); };
  const J = ['#11694f', '#0a4a40'], I = ['#23509a', '#102f5e'], R = ['#8a2433', '#54152a'];
  dot(.92, .1, .4, ...J, I[0]); dot(.06, .43, .34, ...I, J[0]); dot(.88, .72, .36, ...R, I[0]); if (wide) dot(.47, .78, .27, ...J, R[0]);
  x.save(); x.translate(w * (wide ? .1 : .16), h * .86); x.rotate(-.42);
  for (let i = 0; i < 3; i++) for (let j = 0; j < 2; j++) { const a = (i - 1) * u * .15, b = (j - .6) * u * .27; const rr = (l, t, ww, hh, q) => { x.beginPath(); x.roundRect ? x.roundRect(l, t, ww, hh, q) : x.rect(l, t, ww, hh); x.fill(); }; x.fillStyle = '#178f6a'; rr(a, b, u * .085, u * .23, u * .043); x.fillStyle = J[1]; rr(a + u * .036, b + u * .03, u * .013, u * .17, u * .007); }
  x.restore();
}
const FS = `precision highp float;uniform vec2 V,O,Z;uniform float K,R,E,M,F;uniform sampler2D S;
vec3 t(vec2 p){return texture2D(S,(p+O)/V).rgb;}
vec3 at(vec2 p){vec3 c=t(p)*.2;for(int i=0;i<8;i++){float a=float(i)*.7854;c+=t(p+vec2(cos(a),sin(a))*(mod(float(i),2.)>.5?3.2:1.7))*.1;}return c;}
void main(){vec2 p=vec2(gl_FragCoord.x,Z.y*K-gl_FragCoord.y)/K,B=Z*.5,q=p-B,a=abs(q)-B+R,m=max(a,0.);
float s=length(m)+min(max(a.x,a.y),0.)-R,v=clamp(.5-s*K,0.,1.),d=max(-s,0.),w=1.-d/E;vec2 b=vec2(0.);if(w<=0.)discard;v*=smoothstep(0.,.3,w)*F;
{float g=min(R*1.5,min(B.x,B.y));vec2 e=abs(q)-B+g,f=max(e,0.);float h=length(f);vec2 n=h>0.?f/h*sign(q):(e.x>e.y?vec2(sign(q.x),0.):vec2(0.,sign(q.y)));float u=1.-d/E;b=n*M*(1.-sqrt(max(1.-u*u,0.)));}
vec3 c=at(p-b);float l=dot(c,vec3(.213,.715,.072));c=clamp(mix(vec3(l),c,1.5),0.,1.);c=mix(c,vec3(.02,.149,.141),.36);gl_FragColor=vec4(c*v,v);}`;
function setup() {
  tried = true; off = document.createElement('canvas');
  try {
    gl = off.getContext('webgl', { alpha: true, antialias: false, depth: false }); if (!gl) return;
    const pr = gl.createProgram();
    [[gl.VERTEX_SHADER, 'attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}'], [gl.FRAGMENT_SHADER, FS]].forEach(([t, src]) => { const o = gl.createShader(t); gl.shaderSource(o, src); gl.compileShader(o); gl.attachShader(pr, o); });
    gl.linkProgram(pr); if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw gl.getProgramInfoLog(pr); gl.useProgram(pr);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW); gl.enableVertexAttribArray(0); gl.bindAttribLocation(pr, 0, 'a');
    const a = gl.getAttribLocation(pr, 'a'); gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
    'V O Z K R E M F'.split(' ').forEach(k => { loc[k] = gl.getUniformLocation(pr, k); });
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture()); for (const [k, v] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    off.addEventListener('webglcontextlost', () => { gl = null; tried = false; root.removeAttribute('data-gl'); setTimeout(() => { if (on) { resize(); refresh(); } }, 500); });
  } catch (e) { console.warn('glass:', e); gl = null; }
}
let vw = 0, vh = 0, lastY = 0, lastT = 0, edge = 1;
function resize() {
  vw = wall.clientWidth; vh = wall.clientHeight; if (!vw || !vh) return; const k = dpr(); paintWall(wall, Math.round(vw * k), Math.round(vh * k)); stamp++;
  if (!tried) setup(); root.toggleAttribute('data-gl', !!gl); if (!gl) return;
  soft = soft || document.createElement('canvas'); soft.width = vw; soft.height = Math.round(vh); // the shader blurs it lightly
  const x = soft.getContext('2d'); x.imageSmoothingQuality = 'high'; x.drawImage(wall, 0, 0, soft.width, soft.height);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, soft);
}
function draw() {
  raf = 0; if (!on || !gl) return; const k = dpr(), top = wall.getBoundingClientRect().top;
  const now = performance.now(), dt = now - lastT, speed = dt > 0 && dt < 120 ? Math.abs(scrollY - lastY) / dt * 16.7 : 0, goal = Math.max(0, Math.min(1, 1.15 - speed / 6)); // speed in px a frame
  lastT = now; lastY = scrollY; edge += (goal - edge) * (goal < edge ? .6 : .2); if (Math.abs(goal - edge) < .02) edge = goal; if (edge < 1) raf = requestAnimationFrame(draw); // on until the edge is back
  for (const c of document.querySelectorAll('canvas.gl')) {
    const r = c.getBoundingClientRect(); if (r.bottom < -200 || r.top > innerHeight + 200 || r.width < 4) continue;
    const w = Math.round(r.width * k), h = Math.min(4096, Math.round(r.height * k)), key = [r.left, r.top, w, h, stamp, edge.toFixed(2)].join(); if (c.key === key) continue; c.key = key;
    if (c.width !== w || c.height !== h) { c.width = w; c.height = h; }
    if (off.width < w) off.width = w; if (off.height < h) off.height = h;
    gl.viewport(0, 0, w, h); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform2f(loc.V, vw, vh); gl.uniform2f(loc.O, r.left, r.top - top); gl.uniform2f(loc.Z, r.width, r.height); gl.uniform1f(loc.K, h / r.height); gl.uniform1f(loc.R, 18); gl.uniform1f(loc.E, 16); gl.uniform1f(loc.M, 30); gl.uniform1f(loc.F, edge);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); const x = c.getContext('2d'); x.clearRect(0, 0, w, h); x.drawImage(off, 0, off.height - h, w, h, 0, 0, w, h);
  }
}
export function refresh() { if (on && !raf) raf = requestAnimationFrame(draw); }
export function setGlass(v) { if (v === on) { refresh(); return; } on = v; if (on) { resize(); refresh(); } else root.removeAttribute('data-gl'); }
addEventListener('scroll', refresh, { passive: true });
addEventListener('resize', () => { if (on && (wall.clientWidth !== vw || wall.clientHeight !== vh)) resize(); refresh(); });
