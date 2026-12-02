# The Blackrooms

A Fabric mod for Minecraft 26.2.

The Blackrooms is planned as an unsettling, seemingly endless environment built from connected rooms. Its generation is driven by room blueprints so neighboring rooms can influence wall placement, doorways, corridors, and larger structures.

## Planned development

1. **Project foundation** — Fabric setup, reproducible builds, and automated GitHub releases.
2. **Backrooms dimension** — Register the dimension and establish its basic environment.
3. **Blueprint room generation** — Generate and save room plans, then construct rooms as chunks are explored.
4. **Overworld transition illusion** — Rare floor-clipping events, the `/noclip` test command, and conditional concealment rendering.
5. **Tinhead** — Deferred until the environment and generation systems are established.

## Planned generation regions

- **Cubicles** — Repetitive, glitch-like stretches of rooms.
- **Graveyard** — Large empty spaces with sparse walls.
- **The Halls** — The original balanced room layout.
- **Maze** — Dense walls, doorways, and connected corridors.

## Development

- Minecraft: 26.2
- Mod loader: Fabric
- Java: 25
- Build system: Gradle with Fabric Loom

Build the mod with:

    gradle build

The compiled mod JAR is written to build/libs/.

## Releases

Use the **Release** workflow in the GitHub Actions tab to create a release. The workflow increments the version, builds the mod, tags the commit, and attaches the JAR to a GitHub Release.
