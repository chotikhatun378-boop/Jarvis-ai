# Jarvis AI – Mobile Se APK Download Karne Ki Guide

## Option 1: Seedha AI Studio Se APK Export Karein (Sabse Aasaan)
1. AI Studio ke **Settings / Export** menu ko kholen.
2. **Generate APK / Download APK** option par tap karein.
3. Download complete hone par phone mein `Jarvis-AI.apk` open karein.
4. Agar permission maange to **"Install unknown apps"** allow karke install karein.

---

## Option 2: GitHub Actions Se Free Cloud APK Build (Sirf Mobile Phone Se)
Is project mein `.github/workflows/build-apk.yml` file add kar di gayi hai:

1. AI Studio ke **GitHub** button se is project ko apne GitHub account mein push karein.
2. Apne mobile browser mein GitHub repo kholen aur **Actions** tab par tap karein.
3. **Build Jarvis AI APK** workflow par tap karein (agar auto-start na ho to **Run workflow** dabayein).
4. 3–5 minute mein build green tick (`✓`) ho jayega.
5. Build par tap karke neeche **Artifacts** section se **`Jarvis-AI-APK`** download karein.
6. Zip file extract karke **`Jarvis-AI.apk`** install karein.

> **Important (Google Sign-In ke liye):** Agar aap GitHub CI se naye `debug.keystore` ke saath APK banate hain, to Firebase Console mein apna naya SHA-1 fingerprint add karna pad sakta hai taaki Google Sign-In kaam kare. AI Studio se direct export kiye APK mein ye pehle se configured hai.
