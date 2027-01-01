# Smart Presence Assistant: setup, testing and limits

Status: NOTHING below has been compiled or tested yet.

## Build
Push to a feature/** branch; GitHub Actions builds a debug APK. Supabase project is unchanged; no new SQL.

## Permissions
Contacts (screen saved callers), SMS send/receive (auto-replies), microphone (your announcement),
phone + default phone app (voice answer only), notifications, exact alarms (schedules).

## Components added
PresenceInCallService, CallActivity, SmsReplyReceiver (next to the existing screening service and receivers).

## Test on a phone (mark pass/fail)
- [ ] Sign in, profile, avatar
- [ ] Task add/edit/delete/search/complete, reminder fires, survives restart
- [ ] Focus start/pause/resume/background/finish, both sounds
- [ ] Mode schedule starts and ends with the app closed
- [ ] Calls: saved, unsaved, allowed number; silence, reject, voice answer
- [ ] SMS: reply per mode, once per hour, history entry
- [ ] Permission denied, then revoked

## Known limits
- Voice answer plays through the speaker; some phones may cancel it.
- Call screen is basic: no keypad tones, call waiting or Bluetooth control.
- Allowed numbers and mode messages are saved on the phone only, not in Supabase.
- Not done: light theme, persona suggestions, payment verification review, signed release APK.
