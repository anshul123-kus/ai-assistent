# Jarvis Personal AI Assistant (Android APK)

A personal, modular, always-on AI voice assistant for Android — built with **Gemini Live API** (real-time voice + barge-in) and a **plug-and-play Skill Registry** so you can add new phone features in 1 file without touching core code.

---

## Features

- **Creator Identity Lock**: Remembers **your name** as its creator. Whenever asked *"Tumhe kisne banaya?"*, it always takes your name.
- **Background Wake-Word Standby**: Say **"Hey Jarvis"** (or your custom wake word) anytime to wake up Live Mode.
- **Background Live Mode (Even Minimized or Screen Off)**: Runs in a persistent `ForegroundService` (`microphone`) with optional `PARTIAL_WAKE_LOCK` and a draggable **Floating Mini-Orb** over other apps.
- **Incoming Call Assistant**: Announces who is calling (*"Rahul ka call aa raha hai, uthaun kya?"*) and lets you answer (`answer_call`) or reject (`reject_call`) by voice.
- **22 Built-in Plug-and-Play Skills**:
  - **Phone**: `make_call`, `answer_call`, `reject_call`, `set_speakerphone`
  - **Messaging**: `send_sms`, `send_whatsapp` (auto-sends if Accessibility Helper is enabled)
  - **Camera**: `open_camera`, `take_photo`
  - **Personal Memory**: `save_memory`, `recall_memories`, `delete_memory` (including contact aliases like `"maa"` -> `"Sunita Sharma"`)
  - **System & Device**: `toggle_flashlight`, `open_app`, `set_volume`, `get_device_status`, `take_screenshot`, `stop_live_mode`
  - **Alarms & Media**: `set_alarm`, `set_timer`, `play_youtube`, `search_google`, `navigate_to`

---

## GitHub Par Upload Karke APK Kaise Banayein (Bina Android Studio Ke)

1. GitHub par ek **Private** (recommended for personal use) ya Public repository banayein.
2. Is poore `JarvisAssistant` folder ki saari files (`.github` folder ke saath!) repository mein upload / push karein.
3. GitHub repo ke **Actions** tab mein jayein → **"Build Android APK"** workflow automatically run hoga (2–4 minutes).
4. Run complete hone par neeche **Artifacts** section mein **`JarvisAssistant-debug-apk`** milega → use download karke unzip karein aur `app-debug.apk` apne Android phone mein install karein!

---

## Phone Setup (Install Ke Baad)

1. App open karein → Onboarding popup mein apna **Naam (Creator Name)**, **Assistant Name**, **Wake Word**, aur apni **Gemini API Key** (Google AI Studio se) daalein.
2. **Permissions** allow karein (Microphone, Phone, Contacts, SMS, Camera, Notifications).
3. **Settings** mein jaakar yeh 3 optional cheezein ON karein for best background experience:
   - **Allow Floating Orb Over Apps**
   - **Disable Battery Optimization** (taaki phone background mein Jarvis ko band na kare)
   - **Enable Accessibility Helper** (WhatsApp auto-send aur voice screenshot ke liye)

---

## Future Mein Naya Feature (Skill) Kaise Add Karein? (Sirf 1 File!)

Core code ko bina touch kiye naya feature add karne ke liye:
1. `app/src/main/java/com/personal/jarvis/core/skills/impl/` mein ek nayi Kotlin class banayein jo `AssistantSkill` implement kare.
2. `app/src/main/java/com/personal/jarvis/core/skills/SkillCatalog.kt` ki list mein bas **1 line** mein us class ko add kar dein.
3. GitHub par push karein — naya APK automatically build ho jayega!
