# Phase

A Paper plugin that adds **Phase**, a spear with a dark-gradient name. Every time you lunge you slip into
**astral form**: you can't be hurt, mobs lose track of you, you turn invisible, and dark particles trail you.

- **Server:** Paper 26.3 (or newer 26.x)
- **Java:** 25

## The spear

Mending 1, Unbreaking 8, Sharpness 8, Fire Aspect 8, and an adjustable Lunge level.

## Commands

| Command | What it does |
|---------|--------------|
| `/phase give` | Gives you Phase |
| `/phase lunge <0-10>` | Sets Lunge on the Phase spear you're holding (0 removes it) |
| `/phase reload` | Reloads `config.yml` |

Permission: `phase.use` (ops by default).

## Install

1. Download `Phase.jar` from the latest GitHub Actions run (Artifacts) or a Release.
2. Put **only the jar** in your server's `plugins/` folder.
3. Restart the server and run `/phase give`.

## Build

```bash
gradle build   # needs JDK 25
```

Output: `build/libs/Phase.jar`. Push a tag like `v1.0.0` to publish it as a GitHub Release.

## License

MIT
