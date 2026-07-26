# Data Overlay — Setup Instructions (বাংলা)

## এটা কী
যেকোনো app এ ঢুকলে corner এ একটা floating counter দেখাবে, যেটা সেই app এ ঢোকার পর থেকে কত MB/KB data (mobile + wifi মিলিয়ে) খরচ হয়েছে তা লাইভ দেখাবে। App পাল্টালে counter reset হয়ে নতুন app এর জন্য গোনা শুরু করবে।

## দুটো build অপশন

### Option A — PC দিয়ে (Android Studio)
নিচে দেখুন "Build করার ধাপ (PC)"।

### Option B — শুধু ফোন দিয়ে (PC ছাড়া, Termux + GitHub Actions)
এই project এ GitHub Actions workflow (`.github/workflows/build.yml`) already যোগ করা আছে — GitHub এর সার্ভারে build হবে, আপনার ফোন শুধু কোড পাঠাবে + APK ডাউনলোড করবে।

**ধাপ:**
1. GitHub এ ফ্রি অ্যাকাউন্ট বানান (browser দিয়ে), একটা নতুন **empty repository** বানান (নাম যা খুশি, যেমন `data-overlay`)
2. Termux এ:
   ```
   pkg install git
   cd storage/downloads
   # zip টা extract করা থাকতে হবে এখানে (DataOverlay ফোল্ডার)
   cd DataOverlay
   git init
   git add .
   git commit -m "initial"
   git branch -M main
   git remote add origin https://github.com/<আপনার-username>/data-overlay.git
   git push -u origin main
   ```
   (push করার সময় GitHub username + Personal Access Token চাইবে — password না, token লাগবে, GitHub Settings > Developer settings > Personal access tokens থেকে বানাতে হবে)
3. Push হয়ে গেলে GitHub repo এর **Actions** ট্যাবে যান (browser এ) — build automatic শুরু হয়ে যাবে
4. ২-৪ মিনিট পর build শেষ হলে, ওই workflow run এ ঢুকে নিচে **Artifacts** এ `DataOverlay-debug-apk` পাবেন — ওটা ডাউনলোড করে ফোনে ইনস্টল করুন (unknown sources allow করতে হবে)

এটা পুরোটাই ফোন থেকে সম্ভব, PC লাগে না — শুধু GitHub অ্যাকাউন্ট আর internet লাগবে।

## Build করার ধাপ (PC)
1. Android Studio খুলুন → **Open** → এই `DataOverlay` ফোল্ডার সিলেক্ট করুন
2. Gradle sync হতে দিন (প্রথমবার একটু সময় লাগবে, internet লাগবে)
3. ফোন USB দিয়ে PC এর সাথে কানেক্ট করুন (USB debugging অন করে) — অথবা ফোনে APK পাঠান
4. **Run ▶** চাপুন

## App খোলার পর (ফোনে)
App-টা নিজে থেকে কোনো data track করতে পারবে না যতক্ষণ না দুইটা permission দেবেন — এগুলো Android নিরাপত্তার কারণে জোর করে manual approval চায়, কোনো app auto-enable করতে পারে না:

1. **"১. Overlay Permission দিন"** বাটনে চাপুন → "Display over other apps" এ toggle অন করুন
2. **"২. Usage Access দিন"** বাটনে চাপুন → লিস্টে "Data Overlay" খুঁজে toggle অন করুন
3. ফিরে এসে **"৩. Overlay চালু করুন"** চাপুন
4. এখন home এ যান, যেকোনো app খুলুন — corner এ counter দেখা যাবে

## সীমাবদ্ধতা (honestly বলে রাখা ভালো)
- `NetworkStatsManager` কিছু OEM (custom ROM) এ mobile data এর জন্য SIM subscriber ID চাইতে পারে — এই কোডে সেটা empty string দিয়ে try করা হয়েছে, যেটা বেশিরভাগ ফোনে/wifi তে কাজ করে। যদি কোনো ফোনে মোবাইল ডেটাতে কাজ না করে, জানাবেন — fix করা যাবে।
- Foreground app detect করতে ১ সেকেন্ড delay লাগে, তাই প্রথম ১ সেকেন্ড counter ভুল app এর জন্য দেখাতে পারে — এটা নরমাল, দ্রুত ঠিক হয়ে যায়।
- Battery optimization অন থাকলে background এ service বন্ধ হয়ে যেতে পারে — Settings এ app টাকে "Unrestricted" battery access দিলে সমস্যা হবে না।

## যা এখনো নেই (চাইলে যোগ করা যাবে)
- Drag করে overlay এর position পাল্টানো
- App icon সহ notification
- Data usage history/log সংরক্ষণ
