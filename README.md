# FlexiCollision

FlexiCollision is a Fabric mod and developer API for collision geometry that follows animated and deforming player models. It provides per-part convex movement colliders and a downward-only root support collider. When custom collisions are enabled, Minecraft's built-in player dimensions shrink to a tiny box at the feet origin so that box does not dominate movement or targeting.

## Development setup

The project targets the Minecraft, Fabric Loader, Fabric API, and Java versions declared in [`gradle.properties`](gradle.properties). That file is the single source for build version and dependency values; `fabric.mod.json` is expanded from those properties during resource processing. FlexiCollision owns its collision APIs and has no FranklyLib dependency.

The release workflow creates a GitHub release when manually dispatched with `release` enabled. Its Modrinth job stays skipped until the repository has a `MODRINTH_PROJECT_ID` variable; publishing also requires the `MODRINTH_TOKEN` secret.

Build with:

```sh
./gradlew build
```

## Player colliders

With FlexiCollision installed on the client and server, run `/flexicollision on` to enable head, torso, arm, and leg colliders for all players. The deformable mode captures each part after its final model animation transform. Use `/flexicollision deformable on` to enable captured part poses or `/flexicollision deformable off` to compare against static reference boxes. Press F3+B to see the cyan body boxes, yellow ground support collider, and tiny red vanilla box. Block movement is clipped against the body-part colliders, while the scaled root collider only catches downward ground contact. Entity targeting checks the captured body meshes and retains the tiny vanilla box as a fallback hit surface.

Set the root support size with `/flexicollision root-scale 0.5` (range 0.05 to 1.0), and use `/flexicollision off` to disable custom movement colliders. The public `ColliderProvider` API supplies one `ConvexMeshCollider` per part from current world-space vertices; `updateVertices` lets an owner deform a collider while retaining its identity. `FlexiCollisionApi` exposes named player-part pose updates, provider registration, and animated local-box snapshots for optional integrations. Each point cloud becomes one convex hull; deep concavities need multiple parts.

Anatomica is an optional integration. FlexiCollision consumes its animated body-part bounds and, for female characters with breast collisions enabled, its changing breast-layer bounds. FlexiCollision owns movement clipping and hit testing; Anatomica supplies pose data through the optional API dependency.

## License

FlexiCollision is licensed under the [BSD 3-Clause License](LICENSE).
