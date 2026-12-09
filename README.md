# Container Glow (Fabric, Minecraft 26.2)

Kliens oldali mod: a chestek (sima, trapped, ender, dupla chest egy dobozként) és a furnace-ek
(furnace, blast furnace, smoker) köré keretet és áttetsző kitöltést rajzol, falakon át is.

## Használat
- **M** gomb: menü megnyitása / bezárása (a gomb átállítható: Beállítások > Irányítás > Container Glow)
- A menüben: mod ki/be, falon át ki/be, chest ki/be + szín, furnace ki/be + szín,
  kitöltés átlátszósága (0% = csak keret), vonalvastagság, maximális távolság
- A beállítások a `config/containerglow.json` fájlba mentődnek

## Fordítás
Szükséges: JDK 25 és Gradle 9.x (vagy a Fabric sablon wrapperje).

    gradle build

A kész mod: `build/libs/containerglow2-2.0.0.jar` (a `-sources` jar nem kell).
Be kell tenni a mods mappába a Fabric Loader 0.19.x és a Fabric API 26.2 mellé.

## Ha nem fordul le
Az 1.15.5-ös Loom és a Fabric API verzió a `gradle.properties`-ben van, a naprakész értékek:
https://fabricmc.net/develop/template/ (válaszd a 26.2-t).
A kirajzolás a vanilla Gizmos rendszert használja (`GlowRenderer.java`), ez a legvalószínűbb hely,
ahol egy névváltozás miatt módosítani kell.

## Jar fordítás GitHubon (telepítés nélkül)
1. Hozz létre egy új GitHub repót, és töltsd fel ennek a mappának a tartalmát (a `.github` mappával együtt).
2. Repo > Actions > Build > a legutóbbi futás > Artifacts > `containerglow-jar` letöltése.
3. A zipben lévő `containerglow2-2.0.0.jar` az, amit a Dawn Clientbe / mods mappába kell tenni.
