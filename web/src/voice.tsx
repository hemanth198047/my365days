import { useEffect, useRef, useState } from 'react';

const Recognition = (window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition;

/** Speech to text using the browser. Hidden where the browser has no support. */
export function Dictate({ onText }: { onText: (text: string) => void }) {
  const [listening, setListening] = useState(false);
  const active = useRef<any>(null);
  useEffect(() => () => active.current?.abort(), []);
  if (!Recognition) return null;
  const toggle = () => {
    if (listening) { active.current?.stop(); return; }
    const r = new Recognition();
    r.lang = navigator.language;
    r.onresult = (e: any) => onText(e.results[0][0].transcript);
    r.onend = () => setListening(false);
    r.onerror = () => setListening(false);
    active.current = r;
    setListening(true);
    r.start();
  };
  return <button type="button" onClick={toggle} aria-pressed={listening} title="Your browser may send the audio to its maker to transcribe it">{listening ? 'Stop' : 'Speak'}</button>;
}

export function ReadAloud({ text }: { text: string }) {
  if (!('speechSynthesis' in window)) return null;
  return <button type="button" className="link" onClick={() => { speechSynthesis.cancel(); speechSynthesis.speak(new SpeechSynthesisUtterance(text)); }}>Read aloud</button>;
}
