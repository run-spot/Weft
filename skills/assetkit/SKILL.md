---
name: assetkit
description: "Fetch real CC0 game assets on demand for a Weft app - 3D .glb models, 2D sprites and tiles, particle and light FX, and sound effects - with the zero-AI run-spot/assetkit-cli, inspect a model's node names and metre bounding box before binding it, place files in the app shell that owns each platform's resources, and keep the licence trail. Use whenever a screen, demo, or game needs models, sprites, textures, particles, or sounds instead of placeholder art."
---

# assetkit

A Weft app that shows a game, a demo, or a 3D scene still needs files. `run-spot/assetkit-cli`
fetches them from a curated catalog of 84 CC0 packs by Kenney - 48 3D kits, 25 2D packs, 3 FX packs,
and 8 audio packs, about 280 MB upstream - on demand: one pack at a time into a local cache, only the
files you ask for into your project, and a `CREDITS.md` beside them. It is a developer and agent tool,
like `iconkit-cli`, never a dependency of the app.

Use this skill when a Weft app needs a model, a sprite, a tile set, a particle texture, or a sound
effect; when a game screen would otherwise invent "programmer art"; and when a Bevy, Unity, or
Compose screen has to bind to a model's nodes or size. Read [the general game skill](../weft-game/SKILL.md)
for the engine choice and [the Bevy skill](../weft-game-bevy/SKILL.md) for the runtime that reads the
files on Android. The CLI never appears in `gradle/libs.versions.toml`, `settings.gradle.kts`, a
module `build.gradle.kts`, or `harness/dependency-policy.json`: it is not a Gradle or Kotlin
dependency, it is not part of the required stack, and it is never an app dependency. An app build must
not need Python, Node.js, or the network.

## The rule that decides the shape of the work

Four steps, in this order, and every one is checkable:

1. **Search before downloading.** `assetkit search` matches pack titles, tags, keywords, and file
   names; a made-up pack slug fails. `--dry-run` shows the exact files a `fetch` would write.
2. **Fetch only what you name.** One pack, one `--out`, the requested patterns and format. The cache
   stays in `~/.cache/assetkit`; the project gets the selected files and the textures a model
   references, never a whole corpus.
3. **Inspect before binding.** `assetkit inspect` reads the file itself - node names, meshes,
   animations, materials, and a world-space bounding box in metres for a `.glb` - so a scene binds by
   name and scale instead of guessing indices or sizes.
4. **Place and credit.** Copy the files into the shell that owns the platform's resources, keep the
   model's relative folders intact, and keep `CREDITS.md` with them.

Two habits break this. Generating images or models "in the style of" the app is not a substitute for
a real CC0 asset: `assetkit` exists so that a screen ships art an artist signed off on, and if the
catalog has no match the honest answer is to say so and ask. Cloning Kenney dumps, unpacking every
pack, or committing ZIPs and the cache turns a 280 MB upstream into a repository problem;
`fetch` is the only download step.

## Run it

Python 3.11 or newer. The CLI has no runtime dependencies; the only network calls are to
`kenney.nl` when a pack is not cached yet.

```bash
# run without installing (needs uv)
uvx --from git+https://github.com/run-spot/assetkit-cli assetkit packs

# or install the command
pipx install git+https://github.com/run-spot/assetkit-cli

# or from a checkout
git clone https://github.com/run-spot/assetkit-cli && cd assetkit-cli
pip install -e .
```

Pin the source, not a PyPI name: the project is distributed from its GitHub repository today. Once
`assetkit` is on `PATH`, every command below is a normal shell call from the app repository or a
temporary directory.

## Commands and options

| Command | What it does |
| --- | --- |
| `assetkit packs [--kind 3d\|2d\|fx\|audio] [--json]` | List the curated packs with asset counts, sizes, and formats. |
| `assetkit search <query> [--kind …] [--pack <slug>] [--limit N] [--json]` | Rank packs and the asset names inside them; prints the `fetch` command to run. |
| `assetkit fetch <pack> [patterns…] --out <dir> [--format …] [--credits/--no-credits] [--manifest] [--dry-run] [--refresh] [--offline] [--cache-dir <dir>] [--quiet] [--json]` | Download the pack once, extract the selected files, write credits. |
| `assetkit inspect <path> [--json]` | Read `.glb`/`.gltf`, `.png`, `.ogg`, and `.wav` metadata. |
| `assetkit cache [--prune] [--cache-dir <dir>] [--json]` | Show or clear `~/.cache/assetkit`. |

Patterns are case-insensitive substrings (`rocket` matches `rocket_topA.glb`) or globs (`'*.glb'`,
`'wheel*'`, `'*_01'`) matched against the path and the basename. `--format` keeps one kind of file
(`glb`, `png`, `ogg`, `wav`, or a comma-separated list, or `all`); without it the pack's primary
format applies - `.glb`/`.gltf` for 3D, `.png` for 2D and FX, `.ogg`/`.wav` for audio. Textures a
selected `.glb`/`.gltf` references through `images[].uri` or `buffers[].uri` are added even when they
do not match the pattern, with their path relative to the model preserved.

```bash
assetkit search "race car" --kind 3d
assetkit search "impact metal" --kind audio
assetkit packs --kind fx

assetkit fetch car-kit ambulance --out assets --dry-run
assetkit fetch car-kit ambulance --out assets            # .glb + Textures/colormap.png
assetkit fetch ui-audio click --out assets/audio --format ogg
assetkit fetch particle-pack smoke --out assets/fx --format png --manifest

assetkit inspect assets/ambulance.glb --json
```

`fetch` writes `<out>/ambulance.glb`, `<out>/Textures/colormap.png`, and one idempotent `CREDITS.md`
block per pack; `--manifest` also writes `assetkit.manifest.json` for tooling. `--json` prints exactly
one JSON document on stdout (`files[]`, `outDir`, `pack`, `cache`) with progress and warnings on
stderr. Exit codes are `0` success, `1` a runtime or validation error, and `2` an argparse usage
error, which makes the CLI safe to call from a script or an agent.

## Bind a 3D model

`assetkit inspect model.glb --json` gives the facts an engine needs:

- `nodes[].name`, `nodes[].parent`, and `children` - bind a wheel, turret, muzzle, or camera anchor by
  name. `warnings` reports duplicate node names, which break name-based binding.
- `bbox.min`, `bbox.max`, and `bbox.size` in **metres** (glTF units) - place the model on the ground,
  scale it to the world, and size a collider. Kenney models are low-poly and typically 0.1-2 m; a car
  kit model is roughly 4 m long.
- `meshes[]`, `materials[]`, `animations[]` with `durationSec`, and `skins`.
- `externalTextures` lists the texture files that were fetched beside the model; the glTF resolves
  as-is only while those relative paths survive the copy.

For a Bevy scene, the runtime's `AndroidAssetReader` reads the APK's `assets/` directory, so a file at
`androidApp/src/main/assets/models/car.glb` is `models/car.glb` to Rust, and the glTF's own
`Textures/…` references must sit under `assets/models/Textures/…`. The bundled cube scene is
procedural and loads nothing; an app that adds a model also adds the system that spawns it.

## Place assets in a Weft app

Generate into a staging directory such as `/tmp/assetkit` or fetch with `--out` pointing at the final
shell, and copy only the targets the app selected. The shell names are the ones a Weft scaffold writes;
a hand-built project uses the module that owns the same resource root.

| Target | Destination | Notes |
| --- | --- | --- |
| Android app (Bevy, Unity, WebView content) | `androidApp/src/main/assets/` | Becomes the APK's `assets/`. Bevy reads it through `nativePrepare`; a Unity export that owns its own project keeps art in that project's `Assets/` instead. |
| iOS app | `iosApp/iosApp/Resources/` | The file must also belong to the app target in Xcode. The scaffold writes no Xcode project, so set target membership when the project is created and say so in the report. |
| Desktop JVM | `desktopApp/src/jvmMain/resources/` | Read it through the classpath, not an absolute path. |
| Web (wasmJs) | `webApp/src/wasmJsMain/resources/` | It is served beside `index.html`; reference it with a relative URL. |

- For 2D art drawn by Compose, keep the PNG in the app shell's resources. Weft generates no
  `composeResources` tree, so an app that wants Compose Multiplatform resources adds that source set
  as its own decision and follows the Compose resource API.
- Keep `CREDITS.md` in the repository beside the assets it credits (a staging file that is then copied
  with them is fine). CC0 does not require attribution, but the catalog's licence trail is the reason
  a reviewer can check provenance, so do not delete it. Never commit the cache, ZIPs, or a whole pack.
- Asset files are invisible to every Weft verifier: `./scripts/verify.sh`, `verifyWeftPlugins`,
  `verifyWeftDependencies`, and `verifyWeftAgents` read source and structure, not resource contents.
  A file in the wrong directory fails at runtime, so the check is the built artifact or a device.

## Cache and offline

ZIPs live in `~/.cache/assetkit` (`ASSETKIT_CACHE` or `--cache-dir` changes it). A second fetch of the
same pack is instant and offline:

```bash
assetkit fetch space-kit rocket --out assets --offline
assetkit cache                 # what is cached, how big
assetkit cache --prune         # reclaim space
```

The catalog is generated, never hand-edited: `scripts/build_catalog.py --write` downloads every pack
and records real sizes, format counts, and asset names, and `--verify` re-checks it against
`kenney.nl`. A `fetch` exchanges the recorded `download_id` for a fresh signed URL, so no stale hashed
URL is baked into the CLI. Two fetches of the same pack and pattern produce the same files, which is
why committing what ships and ignoring what does not is enough.

## Troubleshooting

- `unknown pack 'x'; did you mean: …` - use the slug from `assetkit packs`, not a pack title.
- `no files in <pack> matched 'y' (formats: glb)` - the default format filtered the pattern; add
  `--format all` or the format the pack actually has.
- `kenney.nl returned HTTP 403` / `cannot reach kenney.nl` - the CLI already sends a browser user
  agent; check the network, or use `--offline` with a warm cache.
- `cached ZIP … is corrupt` - rerun with `--refresh`.
- A model loads but its texture is missing - the `Textures/…` folder was not copied with it; re-fetch
  into the final `--out` and copy the whole relative tree.

## Verification

~~~bash
assetkit fetch <pack> <pattern> --out <dir> --dry-run   # the exact file list, written nothing
assetkit inspect <file>.glb --json                      # nodes, materials, bbox in metres
unzip -l androidApp/build/outputs/apk/debug/*.apk | grep 'assets/'   # what the APK actually carries
./scripts/verify.sh                                     # repository checks; does not read assets
./gradlew :androidApp:assembleDebug                     # the app compiles with the resource root
~~~

Report an asset as placed but unverified when no build or device loaded it, and name the shell you
placed it in. A file that only exists in the checkout proves nothing about the APK.

## Modules and landmarks

An asset adds no module, so it adds no `AGENTS.md` landmark: keep files under the shell that owns them
(`androidApp/src/main/assets/`, `iosApp/iosApp/Resources/`, `desktopApp/src/jvmMain/resources/`, or
`webApp/src/wasmJsMain/resources/`), never at the project root or in a `shared/`-style directory. A
stray asset directory is invisible to `verifyWeftAgents` and to the architecture rules, so the shell
that owns the platform is the only place a reviewer will look.
