# FlexiCollision

FlexiCollision is a Fabric mod and developer API for collision geometry that follows animated and deforming player models. It provides per-part convex movement colliders and a downward-only root support collider. It keeps Minecraft's built-in player dimensions unchanged and replaces the movement collision result for entities with a registered custom collider provider.

## Development setup

The project targets the Minecraft, Fabric Loader, Fabric API, and Java versions declared in [`gradle.properties`](gradle.properties). That file is the single source for build version and dependency values; `fabric.mod.json` is expanded from those properties during resource processing. FlexiCollision owns its collision APIs and has no FranklyLib dependency.

The release workflow creates a GitHub release when manually dispatched with `release` enabled. Its Modrinth job stays skipped until the repository has a `MODRINTH_PROJECT_ID` variable; publishing also requires the `MODRINTH_TOKEN` secret.

Build with:

```sh
./gradlew build
```

## Player colliders

With FlexiCollision installed on the client and server, run `/flexicollision on` to enable head, torso, arm, and leg colliders for all players. The deformable mode captures each part after its final model animation transform. Use `/flexicollision deformable on` to enable captured poses or `/flexicollision deformable off` to compare against static reference shapes. Run `/flexicollision status` to see which collider source is active, native AABB and mesh counts, and how many animated parts have reached the server. Press F3+B to see Minecraft's white vanilla player box alongside Flexi's cyan native body AABBs, magenta deformable meshes, and yellow ground support collider. The white box remains visible because FlexiCollision does not change Minecraft's player dimensions; when a provider is registered, block movement is clipped against its supplied AABBs and meshes instead of the vanilla player box. Entity targeting checks both supplied shapes and keeps vanilla targeting available as a fallback.

Set the flat feet-support probe width with `/flexicollision root-scale half`, `/flexicollision root-scale full`, or `/flexicollision root-scale reset`, and use `/flexicollision off` to disable custom movement colliders. The yellow debug box shows this support probe; it only determines grounding and step eligibility, and does not clip movement against walls. Deformable pose capture defaults off and is controlled only by FlexiCollision's global setting. Integrations can supply native AABBs and deformable meshes together without changing that setting. The public `ColliderProvider` API supplies one `ConvexMeshCollider` per part from current world-space vertices; `updateVertices` lets an owner deform a collider while retaining its identity. `FlexiCollisionApi` exposes named player-part pose updates, provider registration, animated local-box snapshots, and independently supplied deformable point clouds. Each point cloud becomes one convex hull; deep concavities need multiple parts.

### Using a custom provider

Register a provider for each entity on the logical server to affect authoritative movement. Register it on clients too when client-side movement or hit testing should use the same geometry. Providers are ordinary Java objects and are not synchronized by FlexiCollision; an integration must supply its animated geometry on each side itself.

```java
FlexiCollisionApi.registerProvider(entity, currentEntity -> {
    Vec3 origin = currentEntity.position();
    return List.of(new ConvexMeshCollider(List.of(
        origin.add(-0.3, 0.0, -0.3), origin.add(0.3, 0.0, -0.3),
        origin.add(-0.3, 1.8, -0.3), origin.add(0.3, 1.8, -0.3),
        origin.add(-0.3, 0.0, 0.3), origin.add(0.3, 0.0, 0.3),
        origin.add(-0.3, 1.8, 0.3), origin.add(0.3, 1.8, 0.3))));
});
```

The provider runs during movement and targeting queries, so return the entity's current world-space points and keep the shape convex. `ColliderProvider.aabbColliders` can supply native AABB parts alongside convex meshes; use `aabbsForMovement` when a support box should participate only while moving downward. Provider registration is per entity; enable collision processing with `/flexicollision on` or `FlexiCollisionApi.setEnabled(server, true)`. Call `unregisterProvider(entity)` when the integration no longer owns that entity. `/flexicollision status` reports the current player's shape counts; it does not identify arbitrary custom providers by name.

Disable the custom path for just one player with `FlexiCollisionApi.setPlayerCollisionEnabled(server, playerId, false)`. The movement and targeting mixins then leave that player's vanilla collision paths alone, even while FlexiCollision remains enabled for other players. Pass `true` to restore that player's provider.

For a soft-body attachment, use `FlexiCollisionApi.updateDeformableColliders(playerId, leftVertices, rightVertices)`. Each array is a player-relative xyz point cloud in blocks; an empty array clears that side. FlexiCollision constructs one convex mesh collider from each point cloud, sends the owner's update to the server, and relays it to tracking clients. This keeps ordinary player parts on Minecraft's native AABB clipping path while the deforming attachments use convex-mesh collision.

Anatomica is an optional integration. FlexiCollision consumes its animated body-part AABBs and, for female characters with breast collisions enabled, one changing convex mesh per breast. FlexiCollision owns movement clipping and hit testing; Anatomica supplies pose data through the optional API dependency.

## License

FlexiCollision is licensed under the [BSD 3-Clause License](LICENSE).
