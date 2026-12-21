# HELPDESK-ROSTER-NOTIFIER

IT Helpdesk roster for the MyT team: a light web page plus an Android app that sets
an evening-before reminder and an alarm one hour before each shift, with a duty bot
that speaks the next duty. The roster can be uploaded as an `.xlsx` or followed live
from a shared link (Google Sheets / Drive, OneDrive, Dropbox) in the Android app.

## Layout
- `web/template.html` - the whole app UI (placeholders `__DATA__`, `__LOGO__`)
- `web/build.py` - fills the template and writes `index.html` and the Android asset
- `android/` - WebView app (package `mu.myt.helpdeskroster`), alarms, text-to-speech, online sync

## Build
1. Put the parsed roster JSON in `web/roster.json` (not committed: it holds names and phone numbers).
2. `python3 web/build.py`
3. The spreadsheet reader (SheetJS 0.18.5) is already bundled in `android/app/src/main/assets/`.
4. `cd android && gradle assembleDebug` (needs Android SDK; set `sdk.dir` in `local.properties`).

Roster data, calendars and APKs are git-ignored on purpose.
