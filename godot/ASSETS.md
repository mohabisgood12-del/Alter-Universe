# External game assets

The Godot client downloads the following external model pack during CI:

- **Low Poly City Kit** by kkyqr / kayquer: https://github.com/kayquer/kit-cidade-lowpoly
- Format: glTF Binary (.glb)
- License: CC0 1.0 Universal (public-domain dedication)
- The pack README states that commercial use, modification and redistribution are permitted; attribution is optional.
- Models used: city buildings, vegetation, and vehicles.

These are original community-made assets, not Rockstar / GTA assets.

The CI workflow checks out the source repository and copies the model pack into `godot/assets/models` before importing and exporting the Android game. The full source pack is not duplicated in this repository.
