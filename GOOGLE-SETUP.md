# Google connection setup

Journeys uses Google Identity Services `AuthorizationClient` on Android. It requests **read-only** Gmail and Calendar scopes only when Connect Google or Sync now is tapped. Access tokens stay in memory and are never written into the travel database or backups. No client secret or password belongs in this app.

## Register this build

1. Use a Google Cloud project you control. Enable the Gmail API and Google Calendar API.
2. Configure the Google Auth Platform consent screen with your app information and a privacy policy. While testing, add the Google account you will connect as a test user.
3. Create an **Android OAuth client** with package `app.journeys` and this build's signing certificate SHA-1:

```text
7A:E0:EA:4D:77:69:4E:BE:60:CB:AD:C2:3B:E1:48:41:81:4A:18:34
```

4. Configure the requested data access scopes:

```text
https://www.googleapis.com/auth/gmail.readonly
https://www.googleapis.com/auth/calendar.readonly
```

5. Open Journeys → Profile, select your sources and tap **Connect Google**. Complete Google's account selection and consent yourself. No secret needs to be pasted into this chat or the app.

The Android client is identified by package and certificate; this on-device authorization flow does not use a backend or an embedded web-client secret. If you sign a fresh source build with a different key, register that certificate too. Keep the original signing key private for compatible updates.

## Behaviour and limits

- Manual trips and the offline map/city search work without Google setup.
- The first Gmail scan searches matching travel messages from the past two years. Later scans use the last successful sync with a seven-day overlap. Calendar reads the **primary calendar only**, from two years before to two years after the sync date. Shared calendars are not scanned.
- Sync runs when requested. Optional sync-on-open checks every 12 hours when previously authorized; it does not run a continuous background service or silently launch a consent prompt.
- Pagination is handled. If more than 1,000 matching emails or 5,000 calendar events are encountered, the run stops with a visible error and does not advance the successful-sync time. Authentication/network/rate-limit failures preserve saved trips.
- Supported recognition is heuristic: common flight/train/bus/hotel confirmation text, PNR/reference labels, common dates, MIME text/HTML, and structured travel calendar events. PDFs, images, unsupported email formats and ambiguous dates require manual entry or correction. This is not a claim to support every booking provider.
- Imported candidates wait for review. Repeated source IDs update the same candidate. Reference + type + date + route/property matches combine sources. A reference by itself, a matching date alone, or separate legs on one PNR do not automatically collapse. Unambiguous cancellations/reschedules are flagged for review; trip notes/photos are kept.
- Booking dates overlapping a trip are highlighted. Creating another trip in that date range requires an explicit separate-trip choice. Users can link bookings to existing manual trips without replacing their dates, stops or notes.
- Choosing a destination city during review can build proposed stops and a transport leg. Coordinates and country are visible for review. Origin transit stops do not count as visited. Only trips marked Past count toward visited-place and completed-trip statistics.
- Disconnect revokes authorization where supported, disables sync-on-open, and retains imported local travel history. On a revoke failure the app disconnects locally and explains how to revoke in Google account settings.

Gmail read-only is a restricted scope. Wider public distribution may require Google OAuth verification and additional compliance steps. A private test configuration is not a verified public Google integration.

## Official references

- [Android authorization and Cloud setup](https://developer.android.com/identity/authorization)
- [Gmail message listing](https://developers.google.com/workspace/gmail/api/guides/list-messages)
- [Calendar event listing](https://developers.google.com/workspace/calendar/api/v3/reference/events/list)

Live end-to-end account testing requires this Cloud configuration and your interaction with Google's secure consent screen. Fixture tests do not establish that a real account has been connected.
