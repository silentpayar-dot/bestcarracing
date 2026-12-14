# Ultimate Racing 3D — Complete Setup, AdMob, Billing & Play Publishing Guide

## 1. Architecture Summary

- **Android App (Kotlin + Jetpack Compose + OpenGL ES 3.0/2.0):** Native Android project (`app/`) with portrait/adaptive menus, automatic landscape 3D racing gameplay, multi-environment tracks (City Highway, Desert Road, Mountain Track, Night City), Day/Night/Rain/Sunset weather, procedural AudioTrack engine SFX, touch/wheel/tilt steering, and device-tier Graphics Quality optimization.
- **Firebase Auth & Firestore:** Google Sign-In via Jetpack Credential Manager + named Firestore database (`R.string.firestore_database_id`) with zero-trust `firestore.rules` for user profiles, garage inventory, global leaderboards, real-time 2–8 player rooms, and owner analytics.
- **Dedicated Multiplayer Server (`server/`):** Node.js + TypeScript + Colyseus WebSocket server supporting 2–8 player rooms, server-side telemetry validation, and 20-second disconnect reconnection.
- **Official Monetization:** Google Mobile Ads SDK (`play-services-ads:23.6.0`) + Google User Messaging Platform (UMP `3.1.0`) + Google Play Billing Library (`billing-ktx:7.1.1`).

---

## 2. Google AdMob Monetization Setup (Test -> Production)

During development, the app strictly uses **Official Google Test Ad IDs** configured in `app/build.gradle.kts` (`BuildConfig` + `AndroidManifest.xml` `${ADMOB_APP_ID}`):
- Test App ID: `ca-app-pub-3940256099942544~3347511713`
- Test Banner Unit: `ca-app-pub-3940256099942544/6300978111`
- Test Interstitial Unit: `ca-app-pub-3940256099942544/1033173712`
- Test Rewarded Unit: `ca-app-pub-3940256099942544/5224354917`

**Never use production ads while testing on your own device** (violates AdMob invalid traffic policy).

### Steps to Switch to Real AdMob Revenue:
1. Sign in to [Google AdMob](https://apps.admob.com) with your approved AdMob account.
2. Click **Apps -> Add App**, choose **Android**, and register **Ultimate Racing 3D** (`com.aistudio.ultimateracing.xkpzqm`). Copy your **AdMob App ID** (`ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY`).
3. Inside the app in AdMob, create three Ad Units:
   - **Banner** (used on menu screens; never overlaps controls) -> copy Banner Unit ID
   - **Interstitial** (shown between completed races with frequency cap) -> copy Interstitial Unit ID
   - **Rewarded** (voluntary +250 / +500 coin rewards on completion) -> copy Rewarded Unit ID
4. Set up **Privacy & Messaging (GDPR / US States)** in AdMob so the integrated UMP Consent SDK serves your published consent message automatically.
5. In the **AI Studio Secrets panel** (or CI/CD environment variables before building the release `.aab`), set:
   - `ADMOB_APP_ID`
   - `ADMOB_BANNER_UNIT_ID`
   - `ADMOB_INTERSTITIAL_UNIT_ID`
   - `ADMOB_REWARDED_UNIT_ID`
6. Check impressions, clicks, match rate, eCPM, and estimated earnings directly in the **AdMob Dashboard**. No synthetic earnings are invented inside the app.

---

## 3. Google Play Billing (In-App Purchases) Setup

The Shop screen (`PlayBillingManager.kt`) uses the official Play Billing Library (`com.android.billingclient:billing-ktx`). Create these Managed One-Time Products in **Google Play Console -> Monetize -> Products -> In-app products**:
- `vip_membership` — VIP Championship Pass (unlocks Titan Nitro X + removes interstitial ads)
- `coins_pack_25k` — 25,000 Racing Coins (consumable)
- `phantom_r_unlock` — Phantom R Supercar unlock
- `neon_skin_bundle` — Ad-Free + 5,000 Bonus Coins

---

## 4. Running the Colyseus Multiplayer Server

```bash
cd server
npm install
npm run build
npm start
```
Deploy `server/` to Cloud Run, Railway, Render, or Fly.io with HTTPS/WSS enabled, then set `COLYSEUS_SERVER_URL=wss://your-domain.example.com` in Secrets (or in the in-app **Settings** screen).

---

## 5. Building APK & AAB and Publishing to Google Play

1. **Generate APK (testing):**
   `./gradlew :app:assembleRelease` -> `app/build/outputs/apk/release/app-release.apk`
2. **Generate Signed AAB (Google Play Store upload):**
   `./gradlew :app:bundleRelease` -> `app/build/outputs/bundle/release/app-release.aab`
3. Upload the `.aab` to **Google Play Console** (Internal Testing first to test real Play Billing & AdMob ads), add your `app-ads.txt` file on your developer website, complete the Data Safety form (Firebase Auth, Firestore, AdMob, Play Billing), and submit for review.
