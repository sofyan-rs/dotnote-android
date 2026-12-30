# Google Play Console: what to fill in

Package name (application ID): **`org.kurodev.dotnote`**. It can never change after the first upload. The `play` flavor is the one for Play; the `github` flavor (self-updater, Ko-fi link) must never be uploaded. Check each answer against Google's current forms; they change often.

## Store listing

Texts and images are in `fastlane/metadata/android/`, in the layout fastlane `supply` uses. Upload by hand or with `fastlane supply`.

| | English (en-US) |
|---|---|
| Title (30) | `title.txt` |
| Short description (80) | `short_description.txt` |
| Full description (4000) | `full_description.txt` |
| What's new (500) | `changelogs/<versionCode>.txt` |
| App icon 512 × 512 | `images/icon.png` |
| Feature graphic 1024 × 500 | `images/featureGraphic.png` |
| Phone screenshots 1080 × 1920 | `images/phoneScreenshots/1–6` |
| Tablet screenshots (10-inch, 2560 × 1440) | `images/tenInchScreenshots/1–6` |

- English only; the app itself is translated into nine languages.
- **Category:** Productivity. **Tags:** Note-taking, Markdown.
- **Contact:** email, plus website https://kurodev.org/ . Both are shown publicly.
- **Privacy policy URL:** https://kurodev.org/app/dotnote/privacy-policy (page lives in the `kurodev` site project: `app/components/apps/DotnotePrivacyPolicy.vue`; it must be deployed before you submit). Landing page for the listing website field: https://kurodev.org/app/dotnote .
- **Screenshots** come from `store_assets/` (`python store_assets/template/build.py`, needs Pillow; then copy to `fastlane/`). The status bar is drawn over the captures by `statusbar.py`.

## App content

- **Ads:** No, the app contains no ads.
- **App access:** everything works without an account or login.
- **Content rating (IARC):** utility/productivity app, no user-generated content shared with others, no violence, gambling or purchases. Expect "Everyone".
- **Target audience:** 13+ or 18+; not designed for children; not in the Families programme.
- **News app / government / financial features / health app:** no.
- **Permissions in the `play` build:** `INTERNET` (Git sync) and `POST_NOTIFICATIONS` (task reminders). No `REQUEST_INSTALL_PACKAGES`, no all-files access: vaults use the Storage Access Framework, so no "All files access" or photo/video declaration is needed.
- **Advertising ID:** the app does not use it (answer "No").

## Data safety

- **Data collected:** none. Nothing is sent to the developer.
- **Data shared:** none. With Git sync on, notes go to the repository the user types in, by the user's own action; the token is stored encrypted on the device.
- **Encrypted in transit:** yes (HTTPS for Git sync).
- **Data deletion:** no account; uninstalling removes all app data. Vault folders chosen by the user stay where they are.
- **Security practices:** locked notes are encrypted (age).

## Pricing

Free, no in-app products, no subscriptions.

## Signing and release

1. `keystore.properties` (git-ignored) holds the upload key. Back it up: without it no update can ever be published.
2. Raise `versionCode` (and `versionName`) in `app/build.gradle.kts` for every upload. Add `changelogs/<versionCode>.txt`.
3. Build the bundle:

   ```
   ./gradlew :app:bundlePlayRelease
   ```

   The upload file is `app/build/outputs/bundle/playRelease/app-play-release.aab`.
4. Play Console → Test and release → Production (or a testing track) → Create new release → upload the AAB → paste the notes → review → roll out.
5. New personal developer accounts need a closed test with 12+ testers for 14 days before production access.
6. Upload `app/build/outputs/mapping/playRelease/mapping.txt` and native debug symbols if Play asks (R8 mapping already travels inside the AAB).
