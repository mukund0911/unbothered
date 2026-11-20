# Unbothered

A private Android app that keeps spam calls out of earshot. Callers saved in Contacts ring as
normal. Everyone else goes straight to voicemail, and voicemails that read like loan offers
are hidden, so only real messages reach you. Everything runs on the phone; nothing is recorded
or sent anywhere.

## Install on the phone

1. Open the latest release on the repository's **Releases** page on the phone and download the `.apk`.
2. Open it. Allow your browser to install unknown apps when Android asks.
3. In Unbothered, tap through the four setup steps. If Android greys out voicemail alerts
   (notification access), tap **Open App info**, then the menu (three dots) > **Allow restricted
   settings**, and try again.

## How it works

- **Calls** (`ScreeningService`): unknown and private numbers are rejected, which most carriers
  send to voicemail. A second call from the same number within 5 minutes rings through.
- **Voicemails** (`VoicemailListenerService`): reads the transcript in the phone app's "new
  voicemail" notification. Loan offers are dismissed (the voicemail stays in your dialer's
  inbox); anything else is replaced by Unbothered's own alert showing the transcript.
- **Filter** (`LoanClassifier`): a keyword scorer. In the app, Settings > Filter phrases lets you
  add your own phrases (any one of them hides a voicemail) or switch built-in ones off.
- **Fail-open**: if contacts can't be read or there's no transcript, the call or voicemail goes
  through untouched. The Activity tab lists everything that was screened or hidden.

## Check on your phone

- **Transcripts**: leave a test voicemail from an unsaved number. If the Activity entry says
  "No transcript", your phone doesn't put transcripts in the notification, and every voicemail
  will be delivered.
- **Busy tone**: a few carriers play a busy tone for rejected calls. If so, set Settings >
  What happens to **Ring silently** so unknown calls roll to voicemail on their own.
- **Quiet spam**: the dialer's own voicemail alert can buzz once before Unbothered removes it.
  Long-press a voicemail notification and turn off sound for that channel; Unbothered's alerts
  for real voicemails keep theirs.

## Build

Every push to `main` runs `.github/workflows/android.yml`: filter tests, a release APK, and a GitHub Release.

Without signing secrets, CI signs with a throwaway debug key, so each new APK needs the old one
uninstalled first. To make updates install in place, run the **Create signing key** workflow
once and copy its two files into repository secrets `UNBOTHERED_KEYSTORE_BASE64` and
`UNBOTHERED_KEYSTORE_PASSWORD`. Then delete the run.

Locally: `./gradlew :app:assembleRelease` with the Android SDK.

## Layout

- `app/`: call screening, voicemail filter, classifier, and the Jetpack Compose UI (`ui/`). Android 10+.
- `tools/icons/`: app icon candidates. `python3 tools/icons/icons.py` writes an SVG and Android
  vector drawables for each; `python3 tools/icons/icons.py --use <key>` makes one the app icon
  (currently `shades`).

Font: Inter, SIL Open Font License (`licenses/`).
