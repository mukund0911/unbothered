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

The first rule that applies wins (`core/Decision.kt`, tested in `RulesTest`). There are three tiers:
hard trust rings at once, spam evidence declines, and soft trust never rings on its own. A
soft-trust call starts silently and rings about 1.5 s later only if Pixel's incoming-call screen
hasn't labeled it as spam, so spam can't ride in on an Uber trip or a redial.

| Rule | Result |
|---|---|
| You called 911 in the last 48 hours | Rings |
| In your contacts (personal or work) | Rings |
| You blocked the number | Declined |
| Caller ID failed the carrier's STIR/SHAKEN check | Declined |
| You marked it "Let it ring" | Rings |
| You've called it (connected 10 s+), or talked to it for 30 s+ | Rings |
| Pixel labeled it as spam on an earlier call | Declined |
| Reported to the FTC for debt/loan calls, or reported twice, in 30 days | Declined |
| Second call within 5 minutes | Soft: rings unless Pixel flags it |
| A ride or delivery is in progress | Soft: rings unless Pixel flags it |
| Reported to the FTC once for something else | Silent |
| Private number | Silent (or Declined, in Settings) |
| The carrier sent a real name (a business or person) | Soft: rings unless Pixel flags it |
| Anything else | Silent; rings if Pixel shows a real name, stays silent if Pixel shows a spam label |

Whenever Pixel shows a spam label ("Scam Likely", "Potential Spam") on a screened call, Unbothered
hangs it up (never while you're on another call, and never for numbers you know) and declines that
number from then on. Hanging up needs the "Phone" permission, asked for in setup.

Each call's detail screen has a **Timeline**: when Unbothered decided and how long it took, every
change on Pixel's call screen with the phone's audio state, ringing, hang-ups, and how the call ended.

Rides and deliveries: "Out for delivery" or "arriving today" opens a window until midnight;
"Your driver is on the way", "Your Dasher is nearby" and similar open one for an hour. A
finished trip ("Thanks for riding", "You've arrived") or a delivered meal closes the hour window.

Ringing a silent call follows the phone's ringer mode and Do Not Disturb, never plays over a call
you're already on (a short buzz instead), and stops when you answer, decline or press power.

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
