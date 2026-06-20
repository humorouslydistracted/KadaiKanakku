# KadaiKanakku

KadaiKanakku is an offline-first Android point-of-sale app for small eateries and tea shops. It is built with Kotlin, Jetpack Compose, Room, and Hilt, and is designed to run fully on-device without requiring an internet connection.

<p align="center">
  <a href="screenshots/makulu_preview_order_popup.jpg"><img src="screenshots/makulu_preview_order_popup.jpg" height="360" alt="Order preview popup"/></a>
  <a href="screenshots/makulu_todays_order.jpg"><img src="screenshots/makulu_todays_order.jpg" height="360" alt="Today's orders screen"/></a>
  <a href="screenshots/makulu_menu_items_1.jpg"><img src="screenshots/makulu_menu_items_1.jpg" height="360" alt="Menu items management"/></a>
  <a href="screenshots/makulu_analysis.jpg"><img src="screenshots/makulu_analysis.jpg" height="360" alt="Sales analysis screen"/></a>
</p>

## Highlights

- Table-based ordering flow for dine-in operations
- Bluetooth thermal printer support using ESC/POS
- Separate customer receipt and kitchen print configuration
- GST, discount, inclusions, and payment mode handling
- Admin tools for tables, menu items, categories, and receipt fields
- Ledger, spending tracker, and sales analysis views
- CSV backup export for orders and spending data
- PIN and biometric protection for admin access
- Offline-first architecture using Room

## Tech Stack

- Kotlin 2.0.0
- Jetpack Compose + Material 3
- Android Gradle Plugin 8.5.2
- Room 2.6.1
- Hilt 2.51.1
- Min SDK 31
- Target SDK 35

## Project Structure

```text
app/src/main/java/com/kadaikanakku/app/
app/src/main/res/
gradle/libs.versions.toml
privacy_policy/
screenshots/
```

## Build From Source

Prerequisites:

- Android Studio with JDK 17
- Android SDK for API 35

Build:

```bash
git clone https://github.com/humorouslydistracted/KadaiKanakku.git
cd KadaiKanakku
./gradlew assembleDebug
```

Debug APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install with ADB:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Printer Support

KadaiKanakku supports Bluetooth thermal printers that speak ESC/POS. The app includes paper width options for 58mm and 80mm printers and provides print settings for receipt formatting.

## Backups

The app exports CSV backups for orders and spending data so records can be retained outside the device database.

## Releases

Each release is intended to include:

- A source code zip for the tagged version
- The debug APK built from `app/build/outputs/apk/debug/app-debug.apk`

## Privacy Policy

The privacy policy site is included under [`privacy_policy/`](privacy_policy/).

## License

This project is proprietary. All rights reserved unless explicitly stated otherwise by the repository owner.
