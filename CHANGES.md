# Cozy Chat – fix round

## New UI (matches the reference images)
- `Glass.kt` – shared "glass" kit: lavender→peach background, frosted fields/cards, yellow→coral buttons, 4-step progress bar, OTP boxes, Apple/Google buttons.
- `AuthScreens.kt` – rebuilt: splash, login (E2E pill, Apple/Google), register (strength bar + 2x2 rules + terms checkbox),
  verify-email (link check, Demo chip), forgot password → **6-digit OTP** → new password, username, profile setup, "You're all set".
- `CallUi.kt` – rebuilt call screens: calling, ringing, user busy, call failed (offline), connected (+ "Poor connection"), video, call ended, not answered, incoming.
  Sign-in and call screens stay light even in dark theme and force dark status-bar icons.

## Bugs fixed
- Calls: calls from a chat were logged under the wrong contact (chat id was used as contact id).
- Calls: no end-of-call screens existed (busy / failed / no answer / ended); added, with real offline detection.
- Calls: demo incoming call popped up while chatting (hidden tabs stay composed) → only after 14 s on the Calls tab.
- Calls: "Reply with a message" on an incoming call only showed a toast; now it sends the message.
- Chat: an incoming message wiped the draft you were typing.
- Chat: every sent message spawned its own fake reply + typing flicker; now one pending reply per chat, typing always resets.
- Chat: "sending" status never showed (status started at 1); message list is snapshotted so Clear chat can't crash the lazy list.
- Chat: simulated messages could arrive from blocked chats.
- Chat list: long names were cut at half the row; "Show message preview" setting did nothing.
- Settings: sliders could use a stale callback; "Clear all chats" only showed a toast.
- Profile: tapping an emoji in the avatar sheet deleted the uploaded photo even if you cancelled.
- Auth: the confetti after profile setup could be cancelled by the screen change; Back on username/done no longer jumps to login;
  logging out skips the splash; password fields use the password keyboard.
- System bars: grey navigation-bar scrim removed; status-bar icon colour fixed on light screens.

## Not verified
No Android SDK in the sandbox, so this was not compiled here. Syntax of every file was parsed; semantics were reviewed by hand.
