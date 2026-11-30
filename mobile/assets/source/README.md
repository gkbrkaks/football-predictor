NinetyDuel icon sources ("9" + football, green / gold).

- `generate_icons.py icon|foreground|splash` writes the SVGs (Inter Display Black for the "9").
- The PNGs in `assets/` are these SVGs rendered at 1024×1024:
  `icon.png` (iOS / store, opaque), `adaptive-icon.png` (Android foreground, transparent, inside the 66% safe zone),
  `splash-icon.png` (splash, transparent).
