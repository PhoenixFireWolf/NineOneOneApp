# NineOneOneApp: Smart Emergency Triage

**NineOneOneApp** is a mission-critical Android application designed to modernize emergency reporting via the existing "Text-to-911" infrastructure. It empowers users to provide first responders with high-quality visual evidence and precise situational data without requiring any software adoption by local dispatch centers.

## 🛡️ The "No Evidence" Mission
The core philosophy of this app is **User Safety**. In many emergency scenarios (such as domestic violence or active threats), having a record of a 911 report on the device can put the user at further risk.
- **Stealth Capture**: Records a high-quality video clip (capped at 10 seconds).
- **Private Storage**: Files are saved to the app's internal cache, bypassing the public Photos/Gallery apps.
- **Auto-Deletion**: Files are flagged for immediate deletion after the report is transmitted to prevent a local trail.

## 🚀 Key Features

### 1. Three-Button Triage System (Accessibility Focused)
Different emergencies require different tactical responses. The app provides specialized reporting with large, high-contrast buttons and **unique icons** to ensure usability for users with visual impairments or color-blindness:
- **👮 POLICE**: Captures evidence and appends a "DO NOT CALL FOR 10 MIN" request.
- **🚑 EMS**: Captures visual triage of injuries and requests an immediate callback for life-saving medical instructions.
- **🔥 FIRE**: Provides situational awareness (structure type, nearby hazards) before crews arrive.

### 2. Intelligent "Hold-to-Record" Interaction
To ensure speed and prevent accidental triggers, the app uses a **Hold-to-Record** gesture. Recording starts instantly on press and finalizes the moment the finger is lifted, ensuring every second counts.

### 3. Automatic Location-Aware Routing
Every report automatically includes:
- **Live GPS Coordinates**: A direct Google Maps link to the user's location.
- **Compass Heading**: Integrated sensors (Magnetometer/Accelerometer) identify which direction the camera was facing (e.g., "Facing: North West").
- **Dynamic Emergency Numbers**: Using **Reverse Geocoding**, the app automatically detects the user's current country and updates the recipient number (e.g., 911, 999, or 112) in real-time.

## 🛠️ Tech Stack
- **Language**: Kotlin
- **Camera Engine**: Jetpack CameraX (Video Capture API)
- **Sensors**: SensorManager (Orientation/Compass)
- **Location & Mapping**: LocationManager + Geocoder (Background-threaded)
- **Architecture**: Modern Android Best Practices (Lifecycle-aware, KDoc documented)

## 💼 Portfolio Project
This project represents a modernized version of a capstone concept originally started 5-6 years ago. It has been completely refactored to demonstrate:
- Hardware/Sensor integration and background threading.
- Product Security and "Safety First" design thinking.
- Comprehensive documentation and maintainable code structure.

---
*Created by Fredrick Kaup*
