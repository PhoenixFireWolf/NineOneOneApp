# NineOneOneApp: Smart Emergency Triage

**NineOneOneApp** is a mission-critical Android application designed to modernize emergency reporting via the existing "Text-to-911" infrastructure. It empowers users to provide first responders with high-quality visual evidence and precise situational data without requiring any software adoption by local dispatch centers.

## 🛡️ The "No Evidence" Mission
The core philosophy of this app is **User Safety**. In many emergency scenarios (such as domestic violence or active threats), having a record of a 911 report on the device can put the user at further risk.
- **Stealth Capture**: Records a high-quality 10-second video clip.
- **Private Storage**: Files are saved to the app's internal cache, bypassing the public Photos/Gallery apps.
- **Auto-Deletion**: Designed to wipe evidence from the device immediately after the report is transmitted.

## 🚀 Key Features

### 1. Three-Button Triage System
Different emergencies require different tactical responses. The app provides specialized reporting for:
- **👮 POLICE**: Captures evidence and appends a "DO NOT CALL FOR 10 MIN" request, allowing the user to reach safety before a dispatcher attempts a callback.
- **🚑 EMS**: Captures visual triage of injuries and requests an immediate callback for life-saving medical instructions.
- **🔥 FIRE**: Provides situational awareness (structure type, nearby hazards like propane tanks) before crews arrive on the scene.

### 2. Situational Data Integration
Every report automatically includes:
- **Live GPS Coordinates**: A direct Google Maps link to the user's location.
- **Compass Heading**: Integrated sensors (Magnetometer/Accelerometer) identify which direction the camera was facing (e.g., "Facing: North West") to help responders locate targets or hazards.

### 3. Global Portability
The application architecture separates logic from configuration. By utilizing `local.properties` and Gradle `buildConfigField`, the emergency destination number can be easily swapped to support international emergency standards (e.g., 999, 112) without changing the source code.

## 🛠️ Tech Stack
- **Language**: Kotlin
- **Camera Engine**: Jetpack CameraX (Video Capture API)
- **Sensors**: SensorManager (Orientation/Compass)
- **Location**: LocationManager (GPS/Network)
- **Architecture**: Modern Android Best Practices (Lifecycle-aware components, FileProvider sharing)

## 💼 Portfolio Project
This project represents a modernized version of a capstone concept originally started 5-6 years ago. It has been completely refactored to use the latest Android SDKs (API 34) and modern libraries to demonstrate:
- Hardware/Sensor integration.
- Thinking from a "Product Security" and "Safety First" perspective.
- Clean, modular code capable of scaling for international use.

---
*Created by Fredrick Kaup*
