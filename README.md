# Pookie

A client-side Fabric mod for **Minecraft 1.21.11** (Fabric Loader). Mark players
as *pookies* (protected friends) and the mod stops you from accidentally hurting
them in combat — handy for PvP / anarchy where you fight alongside friends.

Everything is client-only; nothing is required on the server.

## Features

- **Attack protection** — cancels your melee attacks against a pookie unless your
  held item has *no* attack-damage modifier (empty hand, blocks, food, pearls,
  snowballs, eggs… pass through, so you can still boost friends).
- **Pet protection** (toggle, default on) — same rule for tamed mobs whose owner
  is a pookie (wolves, cats, horses, llamas, …).
- **Look-at keybind** (default `;`) — toggle whoever is under your crosshair as a
  pookie. Optional hold-to-confirm windows (separate for add/remove) with a
  preview glow; a sound and a brief glow flash on commit.
- **Non-x-ray glow** — the look-at glow is drawn depth-tested, so terrain
  occludes it (unlike the vanilla glowing effect).
- **Commands** — `/pookie add|remove|list|clear|clear online|gui|help`, with tab
  completion. `/pookie list` shows inline player heads (1.21.9 player-sprite text
  component); click a name to remove.
- **GUI** (`/pookie gui`, keybind, or Mod Menu) — vanilla-style tabs: your
  pookies (with online dots), an Add tab with search + Mojang lookup, and
  settings (toggles, sliders, color pickers).
- **Last-seen cache** — remembers players you've seen (pruned after 1 week,
  configurable) to power the Add tab's search.

## Building

Requires JDK 21 (the Gradle daemon is pinned to it in `gradle.properties`).

```
./gradlew build
```

The mod jar lands in `build/libs/pookie-1.0.0.jar`.

## Running / testing

```
./gradlew runClient
```

> The project is verified to compile against 1.21.11 Yarn mappings and the
> attack-protection mixin is confirmed remapped correctly at the bytecode level.
> The in-world visuals (glow, GUI layout) and combat behavior are best confirmed
> live — join a world with a second player and try the keybind, `/pookie list`,
> and the GUI.

## Notable design decisions

- **"Counts as a weapon" = the held item has an `attack_damage` modifier.** In
  1.21.11, pickaxes and shovels also carry that modifier (just like swords, axes,
  hoes, tridents, maces), so they are blocked too. This is the general rule and
  also covers modded weapons; empty hand and non-weapon items are always allowed.
- **Glow technique:** depth-tested **model silhouette** — the entity is
  re-rendered through a private `OrderedRenderCommandQueueImpl` and dispatched
  with a custom `OutlineVertexConsumerProvider` that routes all model commands
  to a depth-tested clone of vanilla's `rendertype_outline` shader on the main
  framebuffer (`SilhouetteRenderer` + `PookieOutlineVCP` + `GlowPipeline`). The
  silhouette uses a 1×1 white texture for `Sampler0` (so the alpha-cutout pass
  always passes), so the visible silhouette is the model's full geometry — a
  bit chunkier than a per-skin cutout but unambiguously model-shaped. On any
  failure it falls back to a depth-tested hitbox box outline so the glow
  degrades gracefully rather than vanishing.

## Versions

Minecraft 1.21.11 · Yarn 1.21.11+build.6 · Fabric Loader 0.19.2 ·
Fabric API 0.141.4+1.21.11 · Loom 1.16.2 · Gradle 9.5.1 · Mod Menu 17.0.0
