# Pookie

client-side fabric mod for minecraft 26.1.x. mark people as pookies (your friends) and you stop hitting them by accident. good for pvp and anarchy where you're fighting next to people you don't want to kill.

all client-side, nothing needed on the server.

## what it does

- **attack protection**: your melee hits on a pookie get cancelled, unless you're holding something with no attack damage (empty hand, food, pearls, snowballs, eggs) so you can still boost them around.
- **pet protection** (on by default): same deal for tamed mobs owned by a pookie (wolves, cats, horses, and so on).
- **mark by looking**: point your crosshair at someone and hit the keybind (default `;`) to add or remove them. optional hold-to-confirm with a preview glow.
- **glow**: pookies can get a glowing outline around their hitbox so you can pick them out in a fight. it's depth-tested, so walls and terrain block it. not an x-ray.
- **name marker**: a little peace sign in front of a pookie's nametag.
- **commands**: `/pookie add|remove|list|clear|gui|help` with tab completion. `/pookie list` shows player heads, click a name to remove.
- **gui**: open it with `/pookie gui`, the keybind, or mod menu. tabs for your pookies, an add tab with search + mojang lookup, and settings (toggles, sliders, color pickers).
- **last-seen**: remembers people you've run into (pruned after a week) so the add search has something to go on.

## install

this branch is the 26.1.x version. there is no release for it yet, so build it (below) and drop the jar in your `mods/` folder next to [fabric api](https://modrinth.com/mod/fabric-api). mod menu is optional, just for the settings screen.

## build

needs jdk 25. the wrapper pulls everything else.

```
gradlew.bat build     # windows
./gradlew build       # mac/linux
```

jar lands in `build/libs/`.
