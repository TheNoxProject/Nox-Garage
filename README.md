# Nox Garage

**Version 1.0.0 · Stable release**

A garage book for your car, bike or scooter, on your Android phone. It remembers what you filled, what you
spent and what is due next. Available in English and हिंदी.

## What it does

**Fuel and charging**
- Log petrol, diesel, CNG or electric charging in a few taps
- Mileage, cost per kilometre and estimated range from your own entries
- Daily fuel prices for your city or district

**Spending**
- This month's total on the home page
- Each vehicle's spending side by side, by month, with the date and what it was for

**Care and reminders**
- Service, PUC (pollution certificate) and insurance dates, with optional alarms
- Tyre and battery life estimates
- Notes to tell the mechanic, and a record of changes and parts

**Your vehicle**
- Photo with one-tap background removal, your own paint colour, and an optional 3D model (`.glb` file)
- Registration, chassis and engine numbers, tyre pressure and engine oil, kept in one place
- A PDF report to show a buyer

**Weather**
- Rain, fog, mist and heat, with advice for two-wheelers and cars

## Privacy
- Your records stay on your phone. There is no account.
- App lock with PIN, fingerprint or face
- Backup and restore as a single file. The backup is not encrypted, so keep it somewhere private.
- The internet is used for fuel prices, weather and city search. Offline Only Mode turns these off.
- Weather is requested using the location of the city you choose.
- Background removal runs on your phone. It is Google ML Kit, which downloads through Google Play services
  the first time and may send Google its own usage data.

## Requirements
Android 8.0 or newer. Background removal also needs Google Play services.

## Credits and data sources

| Used for | Source | Terms |
|---|---|---|
| Fuel prices | [fuelrate.in](https://fuelrate.in) | Free public data |
| District fuel prices | [OpenFuel](https://github.com/SHN2004/OpenFuel) by SHN2004 | MIT licence |
| Weather and city search | [Open-Meteo](https://open-meteo.com/) | CC BY 4.0 |
| 3D viewer | [model-viewer](https://modelviewer.dev/) by Google | Apache 2.0 |
| Background removal | [Google ML Kit](https://developers.google.com/ml-kit) | Google's ML Kit terms |
| Typeface | Saira | SIL Open Font License 1.1 |

Fuel prices and weather are for guidance only. Check the price at the pump.

Developed by **Priyam Rai** · The Nox Project
