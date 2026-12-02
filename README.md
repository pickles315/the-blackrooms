# The Blackrooms

A Fabric mod for Minecraft 26.2.

The Blackrooms is an unsettling, seemingly endless environment built from connected rooms. Its generation will be driven by room blueprints so neighboring rooms can influence wall placement, doorways, corridors, and larger structures.

## Development roadmap

1. **Project foundation** — Fabric setup, reproducible builds, and automated GitHub releases.
2. **Backrooms dimension** — A registered custom dimension with a black sky, fixed End-style clock, and temporary flat stone test floor.
3. **Blueprint room generation** — Generate and save room plans, then construct rooms as chunks are explored.
4. **Overworld transition illusion** — Rare floor-clipping events, the `/noclip` test command, and conditional concealment rendering.
5. **Tinhead** — Deferred until the environment and generation systems are established. The entity model will be supplied separately and integrated later.

## Generation regions

- **Cubicles** — Repetitive, glitch-like stretches of rooms.
- **Graveyard** — Large empty spaces with sparse walls.
- **The Halls** — The original balanced room layout.
- **Maze** — Dense walls, doorways, and connected corridors.

## Phase 2: entering the dimension

After creating or reloading a world with the mod installed, use:

    /execute in blackrooms:backrooms run tp @s 0 322 0

The temporary stone layer is at Y=320. The dimension's build-height range starts at Y=320, above the Overworld's normal build range. This is a separate Minecraft dimension, not literally the same physical space as the Overworld; Phase 4 will create the visual floor-clipping illusion between them.

To return, use:

    /execute in minecraft:overworld run tp @s 0 100 0

The current flat floor is only a safe Phase 2 test surface. Phase 3 will replace it with the blueprint-driven room generator.

## Development

- Minecraft: 26.2
- Mod loader: Fabric
- Java: 25
- Build system: Gradle with Fabric Loom

Build the mod with:

    gradle build

The compiled mod JAR is written to `build/libs/`.

## Releases

Use the **Release** workflow in the GitHub Actions tab to create a release. The workflow increments the version, builds the mod, tags the commit, and attaches the JAR to a GitHub Release.
