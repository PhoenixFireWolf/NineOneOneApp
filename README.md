# NineOneOneApp: Smart Emergency Triage

**NineOneOneApp** is a mission-critical Android application designed to modernize emergency reporting via the existing "Text-to-911" infrastructure. It empowers users to provide first responders with high-quality visual evidence and precise situational data without requiring any software adoption by local dispatch centers.

## 🛡️ The "Safety & Security First" Mission
The core philosophy of this app is **User Safety**. In many emergency scenarios (such as domestic violence or active threats), having a record of a 911 report on the device can put the user at further risk.

- **Biometric Security**: To prevent unauthorized use (e.g., by children), the app is locked behind biometric authentication (Fingerprint, Face, or PIN) upon startup.
- **"Lift Finger" Safety**: A unique safety mechanism requires the user to lift their finger after authentication before the emergency buttons become visible, preventing accidental triggers from "carry-over" taps.
- **Stealth Capture**: Records a high-quality video clip (capped at 10 seconds).
- **Private Storage**: Files are saved to the app's internal cache, bypassing the public Photos/Gallery apps.
- **Active Cache Management**: To prevent storage buildup on devices where the app remains in the background indefinitely, the app automatically deletes recorded clips 10 seconds after the share intent is launched. It also performs a cleanup of orphaned files upon every startup.

## 🚀 Key Features

### 1. Three-Button Triage System (Accessibility Focused)
Different emergencies require different tactical responses. The app provides specialized reporting with large, high-contrast buttons and **unique icons** to ensure usability:
- **👮 POLICE**: Captures evidence and appends a "DO NOT CALL FOR 10 MIN - LEAVING AREA" request.
- **🚑 EMS**: Captures visual triage of injuries and requests an immediate callback for life-saving medical instructions.
- **🔥 FIRE**: Provides situational awareness (structure type, fire risk) before crews arrive.

### 2. Immediate Release Trigger (Safety Switch Principle)
To ensure speed and prevent interference during a crisis, the app operates on an **Immediate Release Trigger** mechanism:
- **Instant Activation**: Recording starts the moment a triage button is pressed.
- **Fail-Safe Transmission**: Once the application moves beyond the current testing phase, the report (including video and situational data) will be transmitted the **instant the button is released**.
- **The "No-Action" Advantage**: By removing the need for a secondary "Send" confirmation, the app mitigates several critical risks:
    - **Adrenaline Response**: Prevents report failure due to the "freeze" response or cognitive overload during high-stress encounters.
    - **Coercion & Assault**: Ensures that if a user is physically forced to drop their device or stop recording, the evidence and call for help are already on their way to emergency services.
    - **Interference**: Prevents an assailant from stopping a report by snatching the phone, as the act of removing the user's finger from the button triggers the transmission.

### 3. Automatic situational Awareness
Every report automatically includes:
- **Fused Location Provider**: Uses Google's modern Fused Location API to combine GPS, Wi-Fi, and Cell signals for the fastest and most accurate location fix possible. This modernized approach provides significant battery savings and faster time-to-first-fix compared to legacy GPS providers.
- **Long-Form Coordinates**: Explicit Latitude and Longitude values included as text (ensures compatibility with all 911 SMS systems).
- **Precise Heading**: Integrated sensors (Magnetometer/Accelerometer) identify which direction the camera was facing, reporting both cardinal direction and exact degrees (e.g., "Facing: North West (315°)").
- **Modernized Geocoding (API 33+)**: Uses non-blocking, asynchronous geocoding to detect the user's current country and set the appropriate emergency number (911, 999, 112) in real-time. This ensures the UI remains responsive and reliable even in spotty network conditions.

## 🛠️ Tech Stack
- **Language**: Kotlin
- **Architecture**: **MVVM (Model-View-ViewModel)** – Separates hardware/sensor logic and application state into a `MainViewModel`, ensuring a clean, testable, and maintainable codebase.
- **Camera Engine**: Jetpack CameraX (Video Capture API)
- **Security**: Android Biometric Library
- **Sensors**: SensorManager (Orientation/Compass)
- **Location & Mapping**: LocationManager + Geocoder (Background-threaded)

## 💼 Portfolio Project
This project represents a modernized version of a capstone concept originally started 5-6 years ago. It has been completely refactored to demonstrate:
- Hardware/Sensor integration and background threading.
- Product Security and "Safety First" design thinking.
- High-precision data reporting for emergency services.

---
*Created by Fredrick Kaup*
