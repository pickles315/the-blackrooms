# The Blackrooms

A Fabric mod for Minecraft 26.2.

The Blackrooms is an unsettling, seemingly endless environment built from connected rooms. It occupies real vertical space **above the Overworld** in the same dimension and coordinate system. Players do not travel to a separate dimension.

## Development roadmap

1. **Project foundation** — Fabric setup, reproducible builds, and automated GitHub releases.
2. **Overworld vertical expansion** — Extend the Overworld build range so the Backrooms can exist above normal terrain, in the same world.
3. **Blueprint room generation** — Generate and save room plans, then construct rooms as chunks are explored.
4. **Floor-clipping transition** — Rare temporary floor glitches, the /noclip test command, and conditional concealment rendering.
5. **Tinhead** — Deferred until the environment and generation systems are established. The entity model will be supplied separately and integrated later.

## Generation regions

- **Cubicles** — Repetitive, glitch-like stretches of rooms.
- **Graveyard** — Large empty spaces with sparse walls.
- **The Halls** — The original balanced room layout.
- **Maze** — Dense walls, doorways, and connected corridors.

## Phase 2: Overworld vertical expansion

The mod overrides the Overworld dimension type to extend its build-height range from the vanilla range to Y=-64 through Y=959. Normal Overworld terrain generation remains at its usual height; the additional vertical space is available for Backrooms structures.

This is **not a separate dimension**. The Backrooms and the Overworld share coordinates, world time, and the same dimension. The Backrooms' room floor plan will be generated in the upper vertical region during Phase 3. The dark Backrooms-specific atmosphere and floor-clipping visuals are part of later rendering/gameplay work.

For a quick height test, enter the Overworld and teleport above its normal terrain:

    /execute in minecraft:overworld run tp @s 0 400 0

There is not a test floor at that height yet; Phase 3 adds the blueprint-driven rooms and floors.

## Development

- Minecraft: 26.2
- Mod loader: Fabric
- Java: 25
- Build system: Gradle with Fabric Loom

Build the mod with:

    gradle build

The compiled mod JAR is written to `build/libs/`.

## Releases

Releases are published automatically after a successful build on `main`. The release workflow increments the minor version, builds the versioned JAR, creates a Git tag, and attaches the JAR to a GitHub Release. Failed builds do not publish releases.
\n\nRelease pipeline: main builds compile the mod once, then the automatic release workflow publishes the same JAR artifact. Pull requests only run validation builds.\n