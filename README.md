# NineOneOneApp: Smart Emergency Triage

> ⚠️ **CRITICAL SETUP WARNING**
> **DO NOT RUN THIS APPLICATION WITHOUT VERIFYING THE `local.properties` FILE.**
> 
> For safety reasons and to prevent accidental emergency dispatch contact, the repository includes a `local.properties` file pre-configured with a dummy number (`1234567890`). 
> 
> **To test the application safely:**
> 1. Open `local.properties` in the project root directory.
> 2. Replace the dummy number with your own safe testing number:
>    `test.phone.number=YOUR_SAFE_TEST_NUMBER`
> 3. Never enter "911" or actual emergency services numbers unless you are performing authorized live environment validation.

**NineOneOneApp** is a mission-critical Android application designed to modernize emergency reporting via the existing "Text-to-911" infrastructure. It empowers users to provide first responders with high-quality visual evidence and precise situational data without requiring any software adoption by local dispatch centers.

## 🛡️ The "Safety & Security First" Mission
The core philosophy of this app is **User Safety**. In many emergency scenarios, having a record of a 911 report on the device can put the user at further risk.

- **Biometric Security**: Locked behind biometric authentication (Fingerprint, Face, or PIN) upon startup to prevent unauthorized use.
- **"Safety Switch" Release Mechanism**: A unique safety mechanism requires the user to **lift their finger** after authentication before the emergency buttons become visible. This prevents accidental triggers from "pass-through" taps on in-display sensors.
- **Stealth Capture**: Records high-quality video clips capped at 10 seconds.
- **Active Cache Management**: Files are automatically deleted 60 seconds after sharing. This maintains a "zero-trail" local footprint for user protection, prevents storage buildup, and ensures the video persists long enough for transmission.
- **Battery & Resource Preservation**: The application implements an automated **5-minute idle timeout**. Preservation of system resources—especially battery life—is a critical safety feature. In an emergency, a charged phone is the user's most vital tool; therefore, the app proactively closes itself during periods of inactivity to ensure maximum power availability.
- **"Dual-Strike" Immediate Release Trigger**: Designed for extreme high-stress environments where a phone may be snatched, dropped, or the user is coerced:
    1. **Instant Location Strike (Zero-Tap)**: Upon button release, the app silently transmits the user's location and emergency type in the background. If the user is compromised and cannot finish the report, help is already on the way.
    2. **Evidence Strike (One-Tap)**: Simultaneously, the app bypasses the system chooser and pre-loads the video evidence into the default messaging app for a single-tap send, providing responders with critical visual context.

## 📡 Transmission Philosophy & Technical Constraints
The "Dual-Strike" mechanism was specifically designed to balance the app's mission with the security architecture of the Android OS.

### The "Zero-Tap" Goal
The ideal operation for this application is a "Pure Release and Send" (Zero-Tap) model, where both the data and video are transmitted instantly upon releasing the triage button. This is intended to mitigate risks associated with adrenaline-induced cognitive overload, coercion, or physical assault.

### Current OS & Carrier Limitations
In the current implementation, background transmission is restricted to SMS (text) only. Pure background MMS (video) transmission is restricted by Android OS and carrier security policies. These safeguards are in place to prevent malicious applications from silently generating high network traffic, incurring excessive texting fees, or transmitting private data without user visibility. 

### Future Architectural Vision
To achieve a pure Zero-Tap experience in future production releases, the roadmap includes:
- **OS Collaboration**: Working with mobile OS developers to establish "Emergency App" status, allowing verified life-safety applications specialized background transmission permissions.
- **Backend Infrastructure**: Implementing a secure backend server to ingest and route encrypted evidence. However, to avoid a "Single Point of Failure," the application will always maintain a local SMS/MMS failover mechanism (the current Dual-Strike) to ensure help is requested even if server handshakes fail.

## 🏫 Beyond 911: A Configurable Emergency & Reporting Platform
While NineOneOneApp was built around the "Text-to-911" use case, it is not limited to 911. At its core it is a general-purpose emergency and incident-reporting app whose destination and branding are configurable:

- **Configurable Destination Number**: The receiving number is set at build time (`test.phone.number` in `local.properties`, injected into `BuildConfig`). Pointing it at a campus security line, a base dispatch desk, or a private security operations center requires no code changes.
- **Rebrandable Name & Icon**: The app name (`app_name` in `res/values/strings.xml`) and launcher icon (`res/mipmap-anydpi-v26`) can be swapped so each institution can ship it under its own identity.
- **Campus & Institutional Reporting**: With a custom number and branding, the same triage, location, heading, and video-evidence workflow can serve as a reporting tool for:
    - **Military installations** with their own security forces and base dispatch.
    - **Universities and colleges** with campus police or public safety departments.
    - **Hospitals, corporate campuses, and other institutions** that operate private policing or security forces.

All of the app's safety features (biometric lock, finger-lift safety switch, Dual-Strike transmission, zero-trail cache, and idle timeout) carry over unchanged to these deployments.

## 🚀 Key Features

### 1. Three-Button Triage System
Specialized reporting for different emergency types with high-contrast UI and unique icons:
- **👮 POLICE**: Captures evidence and requests a "NOT SAFE TO CALL" 10-minute window.
- **🚑 EMS**: Captures medical incident visuals and requests an immediate callback.
- **🔥 FIRE**: Provides situational assessment of fire/hazards for incoming crews.

### 2. Automatic Situational Awareness
- **Fused Location Provider**: Blends GPS, Wi-Fi, and Cell signals for the fastest and most accurate location fix possible.
- **Long-Form Coordinates**: Explicit Latitude/Longitude text included for universal compatibility with 911 SMS systems.
- **Precise Heading**: Reports cardinal direction and exact degrees (e.g., "Facing: North West (315°)") using onboard sensors.
- **Modernized Geocoding (API 33+)**: Asynchronous, non-blocking geocoding for international emergency number detection.

## 🛠️ Tech Stack
- **Language**: Kotlin
- **Architecture**: **MVVM (Model-View-ViewModel)** – Ensures a clean separation of concerns and a testable, industry-standard codebase.
- **Testing**: Automated **JUnit 4** Unit Tests for business logic and **Espresso** Instrumented Tests.
- **Camera Engine**: Jetpack CameraX (Video Capture API) – Uses 16KB-aligned native libraries for **Android 15+** compatibility.
- **Security**: Android Biometric Library.
- **Location**: Google Play Services Location (FusedLocationProviderClient).

## 📊 Technical Specifications & Resource Footprint
For a mission-critical safety application, reliability and resource preservation are paramount.

### Storage & Memory
- **APK Size**: ~5.8 MB (Optimized via 16KB ELF alignment for Android 15+ compatibility).
- **Runtime RAM Usage**: Estimated 40MB - 80MB (Varies based on camera resolution and hardware acceleration).
- **Disk Footprint**: Minimal. The application uses a strictly managed internal cache with an automated 60-second video deletion policy to ensure zero long-term storage impact.

### Battery & Power Efficiency
- **Location Engine**: Uses `FusedLocationProviderClient`. This is significantly more power-efficient than legacy GPS providers as it batches requests and leverages low-power sensors (Wi-Fi/Cell) when a high-precision satellite lock is not required.
- **Proactive Closure**: The 5-minute idle timeout is a core safety feature, ensuring the application does not remain active in the background, which would otherwise continue to drain battery through active GPS and Camera preview binding.

---
*Created by Fredrick Kaup*
