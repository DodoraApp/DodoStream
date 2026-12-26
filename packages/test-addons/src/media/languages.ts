/** Languages of sound and subtitles. Sound has no speech: the number of beeps names the language. */
export interface Language {
  code: string;
  short: string;
  name: string;
  /** Beeps at the start of every second, and their pitch. */
  beeps: number;
  pitch: number;
  lines: string[];
}

export const languages: Language[] = [
  {
    code: 'eng',
    short: 'en',
    name: 'English',
    beeps: 1,
    pitch: 880,
    lines: [
      'Can anybody hear this?',
      'The line on the map was wrong.',
      'It has rained for forty nights.',
      'Keep the light on.',
      'We should not have come back.',
      '– Is that you?\n– It depends on the day.',
    ],
  },
  {
    code: 'deu',
    short: 'de',
    name: 'Deutsch',
    beeps: 2,
    pitch: 660,
    lines: [
      'Kann mich jemand hören?',
      'Die Linie auf der Karte war falsch.',
      'Es regnet seit vierzig Nächten.',
      'Lass das Licht an.',
      'Wir hätten nicht zurückkommen dürfen.',
      '– Bist du das?\n– Kommt auf den Tag an.',
    ],
  },
  {
    code: 'spa',
    short: 'es',
    name: 'Español',
    beeps: 3,
    pitch: 740,
    lines: [
      '¿Alguien me oye?',
      'La línea del mapa estaba mal.',
      'Llueve desde hace cuarenta noches.',
      'Deja la luz encendida.',
      'No deberíamos haber vuelto.',
      '– ¿Eres tú?\n– Depende del día.',
    ],
  },
  {
    code: 'jpn',
    short: 'ja',
    name: '日本語',
    beeps: 4,
    pitch: 990,
    lines: [
      '誰か聞こえますか。',
      '地図の線は間違っていた。',
      'もう四十日も雨が続いている。',
      '明かりを消さないで。',
      '戻ってくるべきではなかった。',
      '「君なのか？」\n「日によるね。」',
    ],
  },
  {
    code: 'fra',
    short: 'fr',
    name: 'Français',
    beeps: 5,
    pitch: 587,
    lines: [
      'Est-ce que quelqu’un m’entend ?',
      'La ligne sur la carte était fausse.',
      'Il pleut depuis quarante nuits.',
      'Laisse la lumière allumée.',
      'Nous n’aurions pas dû revenir.',
      '– C’est toi ?\n– Ça dépend des jours.',
    ],
  },
  {
    code: 'por',
    short: 'pt',
    name: 'Português',
    beeps: 6,
    pitch: 784,
    lines: [
      'Alguém me ouve?',
      'A linha no mapa estava errada.',
      'Chove há quarenta noites.',
      'Deixa a luz acesa.',
      'Não devíamos ter voltado.',
      '– És tu?\n– Depende do dia.',
    ],
  },
  {
    code: 'ara',
    short: 'ar',
    name: 'العربية',
    beeps: 7,
    pitch: 523,
    lines: [
      'هل يسمعني أحد؟',
      'كان الخط على الخريطة خاطئًا.',
      'تمطر منذ أربعين ليلة.',
      'اترك الضوء مضاءً.',
      'ما كان علينا أن نعود.',
      '– هل هذا أنت؟\n– حسب اليوم.',
    ],
  },
];

export const languageOf = (code: string): Language | undefined =>
  languages.find((one) => one.code === code);

const stamp = (seconds: number, comma: string): string => {
  const part = (value: number, length = 2) => String(Math.floor(value)).padStart(length, '0');
  return `${part(seconds / 3600)}:${part((seconds / 60) % 60)}:${part(seconds % 60)}${comma}${part((seconds % 1) * 1000, 3)}`;
};

/** One line every five seconds; it begins with its own time, so a wrong offset shows at once. */
export const subtitleText = (
  language: Language,
  seconds: number,
  format: 'srt' | 'vtt'
): string => {
  const cues: string[] = [];
  const comma = format === 'srt' ? ',' : '.';
  for (let at = 1; at + 4 < seconds; at += 5) {
    const i = (at - 1) / 5;
    const clock = stamp(at, '.').slice(1, 8);
    cues.push(
      `${i + 1}\n${stamp(at, comma)} --> ${stamp(at + 3.8, comma)}\n[${language.short} ${clock}] ${language.lines[i % language.lines.length]}\n`
    );
  }
  return cues.join('\n');
};
