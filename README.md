# Whist pontozó

Android alkalmazás a Whist kártyajáték pontozásához 4–6 játékosra. Kezeli a tippeket és az ütéseket, a díjazást felfelé és lefelé, valamint a 0-ra menést. Van benne statisztika, JSON import/export (WhatsAppon is), és HTML-ben megosztható eredmény.

## Build

Követelmények: JDK 17+ (25-tel tesztelve), Android SDK `platforms;android-37.2`, `build-tools;37.0.0`.

```bash
./gradlew :app:testDebugUnitTest   # pontozási + Robolectric UI tesztek
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
```

A release APK a debug kulccsal van aláírva, így közvetlenül telepíthető (Play Store-hoz saját kulcs kell).

## Játékmenet az alkalmazásban

1. **Új játék:** a játékosok nevét ülésrendben kell megadni. Az első kezd, az utolsó oszt.
2. **Tippelés:** a soron következő játékos egy gombnyomással tippel. Az osztó tiltott tippje nem választható, és látszik a tippek összege, valamint a fölé/alá licit mértéke.
3. **Kör vége:** csak a bukókat kell bejelölni és az eltérést (−/+). Ha a hiányzó ütésekből egyértelmű az eltérés, kitöltődik magától. Az ütések összegét az alkalmazás ellenőrzi.
4. Minden lépés visszavonható és újra végrehajtható. A játék szüneteltethető, és az Előzményekből folytatható.

## Felépítés

- `model/` – tiszta Kotlin logika:
  - `Rules`: menetrend, legkisebb lap, osztó és kezdő, tipp-korlátok
  - `Scoring`: pontszámítás és díjazás
  - `GameEngine`: állapotátmenetek
  - `StatsCalculator`: haladás, becsült hátralevő idő, statisztikák
  - `HtmlReport`, `JsonCodec`
- `data/` – fájlalapú tárolás (játékonként egy JSON), megosztás (FileProvider, WhatsApp)
- `ui/` – Jetpack Compose képernyők

A `ScoringTest.paperSheetIsReproduced` a `whist-score-pelda.jpg` papírlap 12 körét játssza vissza, és minden köztes pontszámot ellenőriz.
