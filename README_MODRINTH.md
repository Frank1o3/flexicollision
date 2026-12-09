# FlexiCollision

FlexiCollision adds custom collision shapes that follow animated player models. It provides separate colliders for the head, torso, arms, and legs, plus a small support collider for downward ground contact. It leaves Minecraft's normal player dimensions unchanged.

## Player collisions

Install FlexiCollision on both the client and server. Run `/flexicollision on` to enable custom player movement colliders. Deformable mode uses captured model poses after animation; use `/flexicollision deformable on` to enable it or `/flexicollision deformable off` to compare against static reference shapes.

Use `/flexicollision status` to see which collision source is active and whether animated part poses have reached the server. Press **F3+B** to show the collision boxes. Run `/flexicollision root-scale 0.5` to set the support collider size (range: `0.05`–`1.0`), or `/flexicollision off` to turn custom colliders off.

Movement collides with the body-part shapes. The support collider only catches downward ground contact. Entity targeting checks the captured body meshes and falls back to vanilla targeting when needed.

## Anatomica integration

[Anatomica](https://modrinth.com/mod/anatomica) is an optional integration. When both mods are installed, Anatomica can provide animated body and breast-layer collision bounds to FlexiCollision.

## Install

FlexiCollision targets **Minecraft 26.3 on Fabric** and requires:

- Fabric Loader 0.20.1 or newer
- Fabric API 0.168.0 or newer
- Java 25 or newer

Install FlexiCollision on both the client and server so both sides can use its collision networking and API.

## Developer API

FlexiCollision also provides an API for mods that supply animated collision geometry. Add the Maven repository and dependency to a Loom project:

```gradle
repositories {
    maven { url = "https://frank1o3.github.io/flexicollision/" }
}

dependencies {
    compileOnly "com.frank1o3.flexicollision:flexicollision:0.1.6"
}
```

`FlexiCollisionApi` supports custom collider providers, animated player-part poses, named per-player integration requests, and supplemental local collision boxes. See the [source repository](https://github.com/Frank1o3/flexicollision) for API details and examples.

## Credits and license

FlexiCollision is licensed under the [BSD 3-Clause License](https://github.com/Frank1o3/flexicollision/blob/main/LICENSE).
