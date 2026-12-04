# Travel Allowance Report — Offline Android App

Offline-first Android project for travel allowance entries. Records are stored locally on the device; no login, cloud sync, server, or internet permission is requested.

## Included
- 17 selected data-entry fields; Amount is manually entered.
- Add, edit, delete and search records.
- Local record count and amount total.
- Android Studio project (Kotlin).
- Excel import and export using the bundled KPL template (`app/src/main/assets/template.xlsx`), including the Total Amount.
- All columns B to AI are kept through import and export; columns not on the form are stored but not shown.
- Profile screen with photo, name and restorable copies of old data (stored on the device).

## Build
Open in Android Studio with JDK 17 and build the APK. Minimum Android 6.0 (API 23).

## Excel mapping
Branch Name C; District G; Contact Person H; Bike/Bus I; Product Type J; Make K; Model No. L; Problem Reported N; Travel KM O; Amount P; Call Attended Date Q; Call Closed Date S; IS PART REPLACED Y; Part Replaced/Consumed Z; PART CHARGEABLE/AMC AA; Call type AB; Status AC.

The source workbook has 35 columns on worksheet KPL. The app export must retain all original styles and layout, leaving unused columns blank.
