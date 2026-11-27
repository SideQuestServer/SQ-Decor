# Changelog

## 0.9.2

Hello and welcome to SQ Decor!

This is the first public release of the mod for Minecraft 1.21.1 (NeoForge). It brings LEDs and over 100 colorable lamps with a soft 3D glow, switches and remotes to control them, and the blocks and props to build workshops, bunkers, clinics and sci-fi rooms around them.

This is a beta, so expect bugs and changes. Please report problems on GitHub or on our Discord.

Detailed changes will be listed here from the next version on.

### New

- Digital sign: four lines of text, color picker with 16 swatches or a hex code (right-click with an empty hand), dye only changes the color
- 22 connecting floor blocks (`floor_*`) in the Industrial tab, crafted at the stonecutter from checker plate
- Texture copy: Shift + right-click with a block copies its texture, Shift + right-click with an empty hand resets it
- `/sqdecor schauwand [rows]` builds a showcase wall of all blocks

### Changed

- Checker plate recipe: 1 stone + 1 cobblestone makes 4 blocks
- Industrial blocks are full blocks only (same IDs); slabs, stairs and half blocks come through Copycats+ or Framed Blocks
- Style full blocks removed (the models stay)
- Flat cables 1 to 3 and cable anchors are colorable per wire again
- Shelf items render up to 32 blocks away (client config), `/sqdecorperf` shows milliseconds per effect
- Network version 11: server and client need the same build
