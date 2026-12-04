# Frontend Design Checklist

Work through one item at a time on the `frontend/design-checklist` branch. Check an item off when the change is implemented and reviewed in the browser.

## Foundation

- [ ] Centralized color palette — **Very easy** · **Essential**
- [ ] Pixel typography — **Very easy** · **Essential**
- [ ] Pixelated buttons and cards — **Easy** · **High**
- [ ] CRT overlay — **Easy** · **High**

## Game interface and feedback

- [ ] Score and progress HUD — **Easy** · **Essential**
  - [ ] Show current drilling depth and progress through all seven rounds.
- [ ] Answer rarity feedback — **Easy** · **Essential**
- [ ] Question transitions — **Easy** · **High**
- [ ] Branching path visualization — **Moderate** · **Essential**
  - [ ] Make the drill move to reflect progress through the underground view.
- [ ] Answer history and restart controls — **Easy** · **Essential**
- [ ] Final results screen — **Easy** · **Essential**

## Extra polish

- [ ] Animated title — **Easy** · **High**
- [ ] Animated background particles — **Moderate** · **Optional**
- [ ] Procedural environment — **Harder** · **Optional**
- [ ] Sound effects — **Moderate** · **Optional**

## Future feature

- [ ] Unlockable characters — **Moderate** · **Future feature**

## Branch safety

- The design work is isolated on `frontend/design-checklist`.
- The branch you started from, `feature/experiments`, remains available as the fallback.
- Save a checkpoint with `git add` and `git commit` as you finish meaningful chunks.
- If you want to discard the design branch and return to the starting branch, run `git switch feature/experiments`. The design branch and its commits will still be there unless you explicitly delete it.
