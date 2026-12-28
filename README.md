# Nox Garage

Offline-first vehicle garage for Android (Kotlin, Compose, Room).

## Get the APK
Actions tab → latest **Build APK** run → download **NoxGarage-apk**, unzip, install.

## Signing (do this before entering real data)
Add these under Settings → Secrets and variables → Actions:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Without them the build is debug-signed with a throwaway key, so a new APK cannot update the old one.

## Phases
1. Garage, fuel and charging log, mileage engine, FuelRate and OpenFuel prices, weather
2. Service, PUC, insurance, notebook, mods, glovebox
3. Alarms (opt-in per reminder), calendar, app lock, backup and restore (current)
4. PDF dossier, units, polish
5. 3D viewer

## Credits
Fuel prices: [fuelrate.in](https://fuelrate.in) and [OpenFuel](https://github.com/SHN2004/OpenFuel) (MIT). Weather: [Open-Meteo](https://open-meteo.com) (CC BY 4.0).
Font: Saira (OFL, see `licenses/`).
