# Unbothered

A private Android app that keeps spam calls out of earshot without losing the calls that
matter. Spam gets declined, strangers ring silently (on screen, no sound, nothing sent to
voicemail), and anyone the phone has reason to trust rings as usual. Decisions happen on the
phone; the only download is the FTC's public complaint list, once a day.

## Install on the phone

1. Open the latest release on the repository's **Releases** page on the phone and download the `.apk`.
2. Open it. Allow your browser to install unknown apps when Android asks.
3. In Unbothered, tap through the three setup steps. If Android greys out notification access,
   tap **Open App info**, then the menu (three dots) > **Allow restricted settings**, and try again.
4. Optional but recommended: in the Phone app, set Call Screen's **protection level to Basic** so
   Google also declines numbers it already knows are spam.

## How a call is decided

The first rule that applies wins (`core/Decision.kt`, tested in `RulesTest`):

| Rule | Result |
|---|---|
| You called 911 in the last 48 hours | Rings |
| In your contacts (personal or work) | Rings |
| You blocked the number | Declined |
| Caller ID failed the carrier's STIR/SHAKEN check | Declined |
| You marked it "Let it ring" | Rings |
| You've called it, or talked to it for 30 s or more | Rings |
| Reported to the FTC for debt/loan calls, or reported twice, in 30 days | Declined |
| Second call within 5 minutes | Rings |
| Delivery day ("Out for delivery", "Driver on the way" alert) | Rings |
| Reported to the FTC once for something else | Silent |
| Private number | Silent (or Declined, in Settings) |
| The carrier sent a real name (a business or person) | Rings |
| Anything else | Silent, and it rings if Pixel's incoming-call screen shows a real name |

Every call from a number you haven't saved is listed in Activity. Tap one to see why it was
handled that way and what the phone knew: the carrier's caller name, the name Pixel showed, the
caller ID check, and FTC reports. "Let it ring" and "Block" are there if you want them, but the
app learns on its own when you call back or talk.

## Check on your phone

- **Caller names**: open a few screened calls in Activity. "Name from carrier" and "Name Pixel
  showed" tell you which source has names on your carrier.
- **FTC list**: Settings > Spam list shows how many numbers are loaded and when it last updated.
- **Voicemail**: declined calls and unanswered silent calls can still leave voicemails. To keep
  spam out of the mailbox completely you need carrier-level blocking.

## Build

Every push to `main` runs `.github/workflows/android.yml`: rule and FTC parser tests, a release APK, and a GitHub Release.

Without signing secrets, CI signs with a throwaway debug key, so each new APK needs the old one
uninstalled first. To make updates install in place, run the **Create signing key** workflow
once and copy its two files into repository secrets `UNBOTHERED_KEYSTORE_BASE64` and
`UNBOTHERED_KEYSTORE_PASSWORD`. Then delete the run.

Locally: `./gradlew :app:assembleRelease` with the Android SDK.

## Layout

- `app/`: call screening (`ScreeningService`), Pixel names and delivery alerts (`NotificationWatcher`),
  the FTC list (`FtcList`), pure rules in `core/`, and the Jetpack Compose UI in `ui/`. Android 10+.
- `tools/icons/`: app icon candidates. `python3 tools/icons/icons.py` writes an SVG and Android
  vector drawables for each; `python3 tools/icons/icons.py --use <key>` makes one the app icon
  (currently `shades`).

Font: Inter, SIL Open Font License (`licenses/`).
