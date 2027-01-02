# ULTRON — Google AI Studio Upgrade Prompt

Paste everything below the line into Google AI Studio (Ultron project chat) as ONE message.

---

## ULTRON UPGRADE BRIEF — VOICE UI, VOICE QUALITY, AND FIXES

You are upgrading the **Ultron** app (JARVIS/Ultron-style AI assistant, dark holographic HUD theme, Kotlin + Jetpack Compose Android app). Keep the existing design language (cyan / arc-reactor glow, glass panels, dark background). Do not remove existing features. Do all of the following:

### 1. LIVE VOICE ANIMATION (Google Search Live style) — with glowing arc reactors

Replace the plain static orb on the voice screen with a **live voice animation** like Google Search Live:

- Center of the screen: a cluster of **4–6 soft glowing blobs / pill shapes** (blue → violet gradient, soft blur, rounded), arranged in a small horizontal group in the middle of the screen. They **move and stretch with the mic input level** (RMS) and with the assistant's speaking volume — bigger and brighter while the user or Ultron is talking, gentle idle breathing when silent.
- **Inside / behind each blob, draw a small arc reactor that glows**: bright white-cyan core, concentric rings, thin energy spokes; the glow intensity pulses with the audio level (idle = dim slow pulse, listening/speaking = strong bright glow). The reactors must be clearly visible glowing through the blobs, not hidden.
- Background: near-black with a soft blue/violet radial glow at the bottom edge of the screen (like the Search Live screen).
- Center text above the blobs: `Hi <name> Ji, let's talk` (use the user's saved name / preferred address).
- Bottom of the screen: round buttons — camera-off toggle, microphone button, and a white `X` close button on the right. Small disclaimer line above the buttons: "Ultron uses AI voice. AI can make mistakes, so double-check responses."
- Bottom of the screen: the input bar `Ask anything...` with `+`, mic icon and a stop button, same as the existing layout.
- Animate at 60–120 fps using Compose `Canvas` + `rememberInfiniteTransition` / `animateFloatAsState`, driven by the real mic RMS and TTS amplitude. Respect the app's reduced-motion / animation-off setting (show a calm static version then).

### 2. "CHOOSE A VOICE" SCREEN (like Gemini's voice picker)

Add a full-screen **Choose a voice** page, opened from Voice settings and from the voice screen:

- Title top-left: `Choose a voice`, round close/camera-off style icon top-right.
- A horizontal **carousel of voice names** in large thin white text, one voice centered and the neighbours half-visible and blurred at the edges (e.g. `Flare`, `Puck`, `Charon`, `Kore`, `Fenrir`, `Aoede`, `Leda`, `Orus`, `Zephyr`). Swiping left/right changes the selected voice; a **row of dots** under the name shows the position.
- Under the carousel: `Speed` label + a slider with the current value in a pill on the right (e.g. `1x`), range 0.5x – 2.0x, step 0.05.
- Bottom row: `Cancel` (text button) and `Confirm` (filled blue pill button).
- Pressing Confirm saves the chosen voice + speed to preferences and speaks a short sample line with the new voice. Cancel restores the previous choice.
- Tapping a voice in the carousel plays a short preview line immediately.

### 3. NATURAL VOICE — NOT ROBOTIC / NOT CARTOON

Right now Ultron's spoken replies sound robotic and cartoon-like. Fix the TTS:

- Do **not** use the raw Android system TextToSpeech default voice for replies. Use **Gemini TTS** (`gemini-2.5-flash-preview-tts`) with the **prebuilt voice names** listed above (Flare, Puck, Charon, Kore, Fenrir, Aoede, Leda, Orus, Zephyr), or the Gemini Live native-audio model if the app already uses Live API.
- Request the audio with a natural-language style prompt in front of the text, e.g. `Say this in a calm, warm, clear assistant voice, natural human tone, no robotic effect:` followed by the reply text. Keep the language the same as the reply (Bangla text → Bangla voice, English → English).
- Play the returned PCM audio (24 kHz 16-bit mono, base64) with `AudioTrack` / ExoPlayer; keep it in sync with the existing lip-sync / mouth-open animation.
- Only if Gemini TTS fails or there is no internet, fall back to the best available system TTS voice (never the default robotic one) — and pick the highest-quality voice, not the default.
- Keep the chosen voice + speed applied everywhere (chat auto-speak, wake reply, voice screen).

### 4. FIXES FROM THE EARLIER LIST (keep all of these)

1. **Floating window cannot be dragged to the right** — window drag bounds must use the full screen size (not the smaller inner content area), so the window can be dragged all the way to the right edge.
2. **Resize does not work properly** — make all 4 edges + 4 corners easy to grab (larger hit areas, ~20 dp), keep the resize handles outside the window content so the WebView/content cannot swallow the touch, and make the resize smooth and clamped to the screen.
3. **Browser window shows nothing usable** — open the internal browser window bigger by default (about 640 × 430 dp, min 320 × 260), make the tab strip and address bar compact, and make the web page fill the remaining space.
4. **Mic starts listening on its own (hears itself)** — do not re-arm the mic while Ultron is speaking: add a longer echo guard on barge-in (about 1500 ms + more voiced frames before interrupting) and wait about 1.2 s after TTS ends before continuous listening restarts.
5. **Portrait mode by default + auto-rotate option** — default the app to **Portrait**; add a setting with three options: Portrait (default), Auto-rotate, Landscape. Remove the hard-coded landscape lock.
6. **All-in-one** — keep every existing feature and add the remaining ones (home screen widget, quick actions tile, screen recording, location reminders, news briefing) where the platform allows.

### OUTPUT RULES

- Keep the existing file structure and naming style of the project.
- Give complete, working code for every changed file (no placeholders, no "...").
- Explain in one short line what each changed file does.
- Build must succeed; do not add new third-party libraries unless needed, and if you do, add them to the build file.
