# NineOneOneApp: Smart Emergency Triage

**NineOneOneApp** is a mission-critical Android application designed to modernize emergency reporting via the existing "Text-to-911" infrastructure. It empowers users to provide first responders with high-quality visual evidence and precise situational data without requiring any software adoption by local dispatch centers.

## 🛡️ The "Safety & Security First" Mission
The core philosophy of this app is **User Safety**. In many emergency scenarios, having a record of a 911 report on the device can put the user at further risk.

- **Biometric Security**: Locked behind biometric authentication (Fingerprint, Face, or PIN) upon startup to prevent unauthorized use (e.g., by children).
- **"Safety Switch" Release Mechanism**: A unique safety mechanism requires the user to **lift their finger** after authentication before the emergency buttons become visible. This prevents accidental triggers from "pass-through" taps on in-display sensors.
- **Stealth Capture**: Records high-quality video clips capped at 10 seconds.
- **Active Cache Management**: Files are automatically deleted 10 seconds after sharing. This prevents storage buildup on backgrounded apps and ensures a "zero-trail" local footprint for user protection.
- **Immediate Release Trigger**: The report is transmitted the **instant** the user releases the hold button, ensuring help is sent even if the user is forced to drop the device or stop recording.

## 🚀 Key Features

### 1. Three-Button Triage System
Specialized reporting for different emergency types with high-contrast UI and unique icons:
- **👮 POLICE**: Captures evidence and requests a "DO NOT CALL" safety window.
- **🚑 EMS**: Captures medical incident visuals and requests an immediate callback.
- **🔥 FIRE**: Provides situational assessment of fire/hazards for incoming crews.

### 2. Automatic Situational Awareness
- **Fused Location Provider**: Replaces legacy GPS methods to blend GPS, Wi-Fi, and Cell signals.
    - *Benefit*: Faster time-to-first-fix and significantly better battery efficiency.
- **Modernized Geocoding (API 33+)**: Uses the latest non-blocking, asynchronous listener API.
    - *Benefit*: Ensures the UI remains responsive during network lookups and prevents "Application Not Responding" (ANR) errors.
- **Precise Heading**: Reports cardinal direction and exact degrees (e.g., "Facing: North West (315°)") using onboard sensors.

## 🛠️ Tech Stack
- **Language**: Kotlin
- **Architecture**: **MVVM (Model-View-ViewModel)** – Separates hardware/sensor logic and application state for a clean, professional, and testable codebase.
- **Testing**: Automated **JUnit 4** Unit Tests for business logic and **Espresso** Instrumented Tests for system integration verification.
- **Camera Engine**: Jetpack CameraX (Video Capture API) – Uses 16KB-aligned native libraries for **Android 15+** compatibility.
- **Security**: Android Biometric Library.
- **Location**: Google Play Services Location (FusedLocationProviderClient).

---
*Created by Fredrick Kaup*
