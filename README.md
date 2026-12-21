# HELPDESK-ROSTER-NOTIFIER

IT Helpdesk roster for the MyT team: a light web page plus an Android app that sets
an evening-before reminder and an alarm one hour before each shift, with a duty bot
that speaks the next duty. The roster can be uploaded as an `.xlsx` or followed live
from a shared link (Google Sheets / Drive, OneDrive, Dropbox) in the Android app.

## Layout
- `web/template.html` - the whole app UI (placeholders `__DATA__`, `__LOGO__`)
- `web/build.py` - fills the template and writes `index.html` and the Android asset
- `android/` - WebView app (package `mu.myt.helpdeskroster`), alarms, text-to-speech, online sync

## Read-aloud
Reminders are spoken by the phone's text-to-speech engine after the notification sound.
The Reminders section has a **Read reminders aloud** switch (on by default), a **Test voice**
button that plays a reminder through the same alarm path, and a status line that says whether
the phone has a voice and English installed, with a button to its voice settings.

## Build
1. Put the parsed roster JSON in `web/roster.json` (not committed: it holds names and phone numbers).
2. `python3 web/build.py`
3. The spreadsheet reader (SheetJS 0.18.5) is already bundled in `android/app/src/main/assets/`.
4. `cd android && gradle assembleDebug` (needs Android SDK; set `sdk.dir` in `local.properties`).

Set `ROSTER_REV` when running `build.py` to choose the roster revision: phones keep their own saved
roster while the revision matches. `web/make_sample.py` writes a made-up roster for test builds.

The GitHub workflow builds the app with that made-up roster and runs it on an Android 14 emulator
to check the voice switch and Test voice. Real builds put the private roster in locally and are
signed with a key that is not in this repository.

Roster data, calendars and APKs are git-ignored on purpose.
