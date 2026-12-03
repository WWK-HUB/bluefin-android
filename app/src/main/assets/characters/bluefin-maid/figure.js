/** Coopanion API 2 body with authored Bluefin maid frames. */
const NS = 'http://www.w3.org/2000/svg';
const seq = (names) => names.split(' ');
const cycle = (prefix, time, fps) => `${prefix}_${Math.floor(time * fps) % 4}`;
const ordered = (frames, progress) => frames[Math.min(frames.length - 1, Math.floor(Math.max(0, progress) * frames.length))];

const gestures = {
  spin: seq('neutral look_left side rear_left back rear_right look_right neutral'),
  nod: seq('neutral nod_1 nod_2 nod_1 neutral nod_1 nod_2 neutral'),
  shake: seq('neutral look_left neutral look_right neutral look_left look_right neutral'),
  bow: seq('neutral bow_1 bow_2 bow_2 bow_2 bow_1 neutral'),
  wave: seq('talk wave_1 wave_2 wave_3 wave_2 wave_3 wave_2 wave_1 talk'),
  hug: seq('talk embrace crouch land love love love sit'),
  prone: seq('neutral crouch land prone prone prone prone sit'),
  stretch: seq('sit sleepy_sit stretch stretch stretch sit'),
  shiver: seq('shy worried scared worried shy worried scared shy'),
  flap: seq('embrace jump air jump embrace'),
};
const wake = seq('sleep prone_sleep prone land stretch crouch neutral');
const startledWake = seq('prone_sleep prone jump air crouch neutral');
const recovery = seq('dizzy_3 sleepy_sit sit crouch neutral');
const faces = {
  neutral: 'neutral', happy: 'talk', wink: 'wink', love: 'love',
  shy: 'shy', surprised: 'surprised', angry: 'angry', sad: 'sad',
  sleepy: 'sleepy', thinking: 'thinking', smug: 'smug', pout: 'pout',
  worried: 'worried', determined: 'smug', flustered: 'shy', scared: 'scared',
  excited: 'dance_seed', cry: 'cry', confused: 'thinking',
  listening: 'neutral', content: 'sit', bowing: 'bow_2', waking: 'stretch',
  squeeze: 'closed', run: 'run_0', dragged: 'lift_0', dizzy: 'dizzy_0', sleep: 'sleep',
};
export const ASSETS = [...new Set([
  ...Object.values(faces), ...Object.values(gestures).flat(),
  ...wake, ...startledWake, ...recovery, 'downcast', 'fall', 'prone',
  ...seq('walk run lift dizzy dance').flatMap(prefix => [0, 1, 2, 3].map(i => `${prefix}_${i}`)),
])];

export function selectFrame(fr) {
  const t = fr.t || 0;
  const mt = fr.modeT || 0;
  const g = fr.gesture;
  let pose = faces[fr.face] || 'neutral';
  let mirror = false;

  if (fr.mode === 'drag') {
    pose = cycle('lift', mt, 7);
  } else if (fr.mode === 'dizzy') {
    pose = mt < .14 ? 'fall' : mt < 2.4 ? cycle('dizzy', mt, 7) : ordered(recovery, (mt - 2.4) / .6);
  } else if (fr.mode === 'air') {
    pose = fr.thrown ? (mt < .11 ? 'air' : 'fall') : g?.kind === 'flap'
      ? ordered(gestures.flap, g.k) : mt < .12 ? 'jump' : 'air';
  } else if (fr.mode === 'crouch') {
    pose = 'crouch';
  } else if (fr.mode === 'land') {
    pose = mt < .09 ? 'land' : mt < .22 ? 'crouch' : 'neutral';
  } else if (g && gestures[g.kind]) {
    pose = ordered(gestures[g.kind], g.k);
  } else if (fr.mode === 'walk' || fr.mode === 'run') {
    pose = cycle(fr.mode, mt, fr.mode === 'run' ? 13 : 9);
    mirror = true; // Painted strip faces left. The kit applies facing after the canvas blit.
  } else if (fr.mode === 'dance') {
    pose = cycle('dance', mt, 6);
  } else if (fr.mode === 'sleep') {
    pose = ordered(['sit', 'prone_sleep', 'sleep'], mt / .66);
  } else if (fr.mode === 'wake') {
    pose = ordered(fr.face === 'surprised' ? startledWake : wake, mt / 1.1);
  } else if (fr.mode === 'sit') {
    pose = mt < .12 ? 'crouch' : fr.face === 'love' ? 'love' : 'sit';
  } else if (fr.mode === 'look') {
    pose = mt < .85 ? 'look_left' : mt < 1.75 ? 'look_right' : 'neutral';
  } else if (Math.abs(fr.facing ?? 1) < .8 && fr.face === 'neutral') {
    pose = 'side';
  } else if (fr.face === 'neutral') {
    if ((fr.blink || 0) > .63) pose = 'closed';
    else if (fr.talk > .12 && Math.floor(t * 11) % 3) pose = 'talk';
  } else if (fr.face === 'happy') {
    pose = Math.floor(t * 4) % 5 ? 'talk' : 'closed';
  } else if (fr.face === 'wink') {
    const age = fr.winkAge ?? 0;
    pose = age < .52 || (age > 1.35 && age < 1.77) ? 'wink' : 'talk';
  } else if (fr.face === 'shy' || fr.face === 'flustered') {
    pose = Math.floor(t * 4) % 5 < 2 ? 'downcast' : 'shy';
  } else if (fr.face === 'sleepy') {
    pose = Math.floor(t * 2) % 3 ? 'sleepy' : 'closed';
  }
  return {pose, mirror};
}

export function paint(ctx, images, fr) {
  const {pose, mirror} = selectFrame(fr);
  const sprite = images[pose];
  if (!sprite) throw new Error(`Missing painted frame: ${pose}`);
  ctx.clearRect(0, 0, 512, 512);
  ctx.save();
  if (mirror) {
    ctx.translate(512, 0);
    ctx.scale(-1, 1);
  }
  ctx.drawImage(sprite, 0, 0);
  ctx.restore();
  return pose;
}

export async function createBluefinMaid(base, {kit, host, loadImage, asset}) {
  const images = Object.fromEntries(await Promise.all(ASSETS.map(async name => [
    name, await loadImage(asset(`assets/${name}.png`)),
  ])));
  const doc = host.root.ownerDocument;
  const group = doc.createElementNS(NS, 'g');
  const holder = doc.createElementNS(NS, 'foreignObject');
  holder.setAttribute('y', '12');
  holder.setAttribute('width', '256');
  holder.setAttribute('height', '256');
  const canvas = doc.createElementNS('http://www.w3.org/1999/xhtml', 'canvas');
  canvas.width = canvas.height = 512;
  canvas.style.cssText = 'display:block;width:256px;height:256px;pointer-events:none';
  holder.appendChild(canvas);
  group.appendChild(holder);
  const ctx = canvas.getContext('2d');

  let previousMode = 'idle';
  let previousFace;
  let winkStart = 0;
  let thrown = false;
  let currentPose = 'neutral';
  let currentMirror;
  const lying = () => ['sleep', 'prone', 'prone_sleep'].includes(currentPose);
  const sitting = () => ['sit', 'stretch', 'love', 'crouch', 'land', 'sleepy_sit'].includes(currentPose) || currentPose.startsWith('dizzy_');
  const topOfHead = () => lying() ? 83 : sitting() ? 41 : 44;
  const figure = {
    draw(parent, face, fr) {
      if (fr.mode === 'air' && previousMode !== 'air') thrown = previousMode === 'drag';
      if (fr.mode !== 'air') thrown = false;
      previousMode = fr.mode;
      if (fr.face === 'wink' && previousFace !== 'wink') winkStart = fr.t;
      previousFace = fr.face;

      if (group.parentNode !== parent) {
        parent.textContent = '';
        parent.appendChild(group);
      }
      const frame = {...fr, thrown, winkAge: fr.t - winkStart};
      const {pose, mirror} = selectFrame(frame);
      if (currentMirror !== mirror || currentPose !== pose) {
        currentPose = paint(ctx, images, frame);
        currentMirror = mirror;
        canvas.dataset.pose = pose;
      }
      canvas.dataset.mode = fr.mode;
    },
    gestures: ['nod', 'shake', 'spin', 'wave', 'bow', 'flap', 'shiver'],
    groupTilt(mode, tilt, lean) {
      return ['dizzy', 'sleep', 'sit', 'dance'].includes(mode) ? 0 : mode === 'drag' ? tilt * .4 : tilt + lean;
    },
    get anchors() {
      const top = topOfHead();
      return {gaze: [128, top+94], tear: [110, top+110], tears: [[106, top+110], [148, top+110]],
        z: [199, top+8], hearts: [92, 170, top], bubble: [128, top-14]};
    },
    get extent() { return [29, topOfHead()-8, 240, 256]; },
    get hits() {
      return lying()
        ? [[104, 188, 69], [174, 214, 45]]
        : [[128, topOfHead()+72, 65], [128, 209, 47]];
    },
    colors: {z: '#79a9e9'},
  };
  return kit.createBody(host, {
    figure,
    css: ':root{--skin-eye:#79a9e9;--heart:#ff739a;--tear:#79c9fa}',
    words: {
      hug: {motion: {seconds: 2.8, face: 'love'}},
      prone: {motion: {seconds: 3, face: 'happy'}},
      stretch: {motion: {seconds: 2.4, face: 'happy'}},
    },
  });
}
