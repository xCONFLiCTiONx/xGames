export const GameDifficulty = Object.freeze({
  PROGRESSIVE: {
    key: 'progressive',
    label: 'Progressive',
    shortLabel: 'PROG',
    description: 'Starts easy & adapts smoothly to your skill per game (Default).',
  },
  EASY: {
    key: 'easy',
    label: 'Easy',
    shortLabel: 'EASY',
    description: 'Relaxed pace, generous timers, and forgiving speed caps.',
  },
  NORMAL: {
    key: 'normal',
    label: 'Normal',
    shortLabel: 'NORM',
    description: 'Classic balanced arcade speed from the start.',
  },
  HARD: {
    key: 'hard',
    label: 'Hard',
    shortLabel: 'HARD',
    description: 'Fast, relentless arcade challenge right out of the gate.',
  },
});

export const DIFFICULTY_LIST = [
  GameDifficulty.PROGRESSIVE,
  GameDifficulty.EASY,
  GameDifficulty.NORMAL,
  GameDifficulty.HARD,
];

export function difficultyFromKey(key) {
  return DIFFICULTY_LIST.find((d) => d.key === key) || GameDifficulty.PROGRESSIVE;
}
