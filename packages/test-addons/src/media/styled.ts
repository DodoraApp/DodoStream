import { fileURLToPath } from 'node:url';

/** A font of the app. No Android device has it, so the text shows whether the player takes it from the file. */
export const STYLED_FONT = fileURLToPath(
  new URL(
    '../../../../core/designsystem/src/commonMain/composeResources/font/outfit_bold.ttf',
    import.meta.url
  )
);

const stamp = (seconds: number): string => {
  const two = (value: number) => String(Math.floor(value)).padStart(2, '0');
  return `${Math.floor(seconds / 3600)}:${two((seconds / 60) % 60)}:${two(seconds % 60)}.00`;
};

/** What a round of ten seconds shows. Times count from its start. */
const ROUND: [from: number, to: number, style: string, text: string][] = [
  [0, 9, 'Sign', String.raw`{\pos(640,90)}HARBOUR STREET`],
  [0, 9, 'Sign', String.raw`{\an7\pos(60,150)\frz12\c&H7AD7FF&}to the ferry`],
  [0, 9, 'Sign', String.raw`{\an9\move(1240,200,1240,420)\c&H9CFF9C&}down`],
  [0, 9, 'Shape', String.raw`{\an7\pos(60,260)\p1}m 0 0 l 120 0 120 60 0 60{\p0}`],
  [1, 4, 'Default', 'The lamps are lit. Can you read this font?'],
  [
    5,
    9,
    'Song',
    String.raw`{\k50}Row {\k50}by {\k50}row {\k50}the {\k50}lan{\k50}terns {\k50}glow`,
  ],
];

/** Subtitles as anime has them: signs in the picture, a song that fills with colour, a shape and a font of their own. */
export const styledSubtitles = (seconds: number): string => {
  const lines: string[] = [];
  for (let round = 0; round + 10 <= seconds; round += 10) {
    for (const [from, to, style, text] of ROUND)
      lines.push(
        `Dialogue: 0,${stamp(round + from)},${stamp(round + to)},${style},,0,0,0,,${text}`
      );
  }
  return `[Script Info]
ScriptType: v4.00+
PlayResX: 1280
PlayResY: 720
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV
Style: Default,Outfit,46,&H00FFFFFF,&H00FFFFFF,&H00301A10,&H80000000,-1,0,1,3,1,2,40,40,36
Style: Song,Outfit,50,&H0040C8FF,&H00FFFFFF,&H00602040,&H80000000,-1,0,1,3,0,2,40,40,36
Style: Sign,Outfit,40,&H00FFD0A0,&H00FFFFFF,&H00201010,&H80000000,-1,0,1,2,0,8,20,20,20
Style: Shape,Outfit,40,&H004040E0,&H00FFFFFF,&H00FFFFFF,&H80000000,0,0,1,2,0,7,20,20,20

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
${lines.join('\n')}
`;
};
