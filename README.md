# Reels Counter & Blocker (Android App)

Ye Android app Instagram Reels aur YouTube Shorts ko count karta hai, live floating screen par aaj ka count + timer dikhata hai, aur timer khatam hone par **Reels / Shorts Blocked** screen dikha kar unhe band kar deta hai.

## GitHub se Bina Laptop Kotlin/Android Studio ke APK Kaise Banayein

1. Is ZIP ko extract karein.
2. Apne naye GitHub repo mein sabhi files aur folders (`.github` folder samet) upload/commit kar dein.
3. Repo ke upar **Actions** tab par click karein.
4. **Build Android APK** workflow automatically start ho jayega (ya manually **Run workflow** dabayein).
5. 2-3 minute mein build green tick ke sath complete hoga.
6. Build par click karein -> niche **Artifacts** section mein **ReelsCounter-APK** download karein, unzip karein aur `app-debug.apk` apne Android phone mein install kar lein.

## Phone Mein Setup (First Time)
1. App open karein aur **Daily Timer Limit** (minutes) set karein.
2. **Allow Floating Screen Permission** (Display over other apps) ON karein.
3. **Enable Reels Counter Service** (Accessibility -> Installed Apps -> Reels & Shorts Counter) ON karein.
