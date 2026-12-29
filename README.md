# Nox Garage

Offline-first vehicle garage for Android (Kotlin, Compose, Room).

## Get the APK
Actions tab → latest **Build APK** run → download **NoxGarage-apk**, unzip, install.

## Signing (do this before entering real data)
The first run without secrets makes a signing key and uploads it as `NoxGarage-keystore` (kept 7 days).
Add its two files under Settings → Secrets and variables → Actions as `KEYSTORE_B64` and `KS_PASS`,
then delete the artifact. Every later build is signed with that key, so it installs over the old app.
The key alias is fixed (`android`).

## Phases
1. Garage, fuel and charging log, mileage engine, FuelRate and OpenFuel prices, weather
2. Service, PUC, insurance, notebook, mods, glovebox
3. Alarms (opt-in per reminder), calendar, app lock, backup and restore
4. PDF dossier, units, polish
5. 3D viewer (current)

## Credits
Fuel prices: [fuelrate.in](https://fuelrate.in) and [OpenFuel](https://github.com/SHN2004/OpenFuel) (MIT). Weather: [Open-Meteo](https://open-meteo.com) (CC BY 4.0).
Font: Saira (OFL, see `licenses/`).
