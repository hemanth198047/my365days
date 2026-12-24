/** Background noise made in the browser, so there is nothing to license or download. */
export type Sound = 'white' | 'pink' | 'brown';
let ctx: AudioContext | undefined;

export function stopSound() {
  void ctx?.close();
  ctx = undefined;
}

export function playSound(kind: Sound) {
  stopSound();
  ctx = new AudioContext();
  const buffer = ctx.createBuffer(1, ctx.sampleRate * 8, ctx.sampleRate);
  const out = buffer.getChannelData(0);
  let low = 0, a = 0, b = 0, c = 0;
  for (let i = 0; i < out.length; i++) {
    const white = Math.random() * 2 - 1;
    if (kind === 'brown') { low = (low + 0.02 * white) / 1.02; out[i] = low * 3.5; }
    else if (kind === 'pink') { a = 0.99765 * a + white * 0.099046; b = 0.963 * b + white * 0.2965164; c = 0.57 * c + white * 1.0526913; out[i] = (a + b + c + white * 0.1848) * 0.12; }
    else out[i] = white * 0.4;
  }
  const source = ctx.createBufferSource();
  const gain = ctx.createGain();
  gain.gain.value = 0.25;
  source.buffer = buffer;
  source.loop = true;
  source.connect(gain).connect(ctx.destination);
  source.start();
}
