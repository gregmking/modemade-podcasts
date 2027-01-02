# Source and notices

The podcast application is adapted from Greg King's MIT-licensed Earnest v1.4.4 (commit `912af6a6726570c2b9c0cd25814bc62f30ea5088`). Copyright (c) 2026 Greg King. The MIT notice is retained in LICENSE. The original repository has since been deleted. The original app's private storage is not used.

The exact Earnest source baseline includes Google Sans Flex (OFL 1.1; now in the Pixel version only, from Modemade UI), Material Symbols (Apache 2.0), MaterialKolor (MIT), and Silero VAD (MIT; `app/src/main/assets/silero_vad.onnx`). See the bundled license texts and Settings / About / Open-source licenses. The original app-owned generated baseline profile rules, schemas, and test suite are retained with namespace adaptation; dependency profile rules are supplied by libraries and can be regenerated with the included profiling module. Third-party runtime dependencies use upstream public artifacts; Moonshine models are downloaded on demand with the original integrity checks.

The shared Modemade UI gitlink records its exact reviewed commit and carries separately documented licenses for design assets. The category icons in `app/src/main/res/drawable/ic_category_*.xml` are Material Symbols (Apache 2.0). So is `ic_transcribe.xml` in `app/src/nothing/res/drawable`. The category icons of the Nothing and One UI versions, in `app/src/plain/res/drawable`, are from [Lucide](https://lucide.dev) (ISC; copyright (c) Lucide Contributors, with parts from Feather, MIT, copyright (c) Cole Bemis).

No old Play Store metadata, private credentials, proprietary OEM assets or release signing files were imported.
