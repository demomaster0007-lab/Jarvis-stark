# ULTRON — 100 new features: Google AI Studio prompt

Paste the block below into Google AI Studio (Ultron project chat) as one message.

---

## ULTRON — ADD 100 NEW FEATURES

You are working on the **Ultron** Android app (Kotlin + Jetpack Compose, JARVIS/Ultron dark HUD theme,
Gemini AI brain, voice, floating windows, phone control). Keep every existing feature working and keep the
existing design language. Add the 100 features below.

Rules:
- Implement in **10 batches of 10 features**; after each batch the app must still build and run.
- Every new screen follows the existing Ultron screen style (UltronTopBar, UltronScaleCard, tokens, testTags).
- Every new setting is saved in `JarvisPreferences` (field + key + load + save) and is shown in Settings.
- Voice commands for a feature go through the existing command parser (`JarvisTools`), with the Bangla/Hindi/English keywords.
- Anything needing a runtime permission asks for it on first use with a one-line Bangla reason and lists it in "Missing".
- Do NOT add anything that breaks Play policy (no accessibility auto-clicking, no SMS auto-send, no call answering).
- Give complete code per file (no placeholders). Say in one line what each changed file does.

### The 100 features

1. Voice speed quick-preset chips (0.75x / 1x / 1.25x / 1.5x) on the voice screen
2. Wake-word custom list: 3 alternate wake phrases per language
3. Voice command history page with replay + reuse
4. Speak-on-lock-screen: read new messages aloud when the screen is locked
5. Whisper mode: quieter voice and lower volume when the phone is in a quiet place
6. Live translation voice mode: speak Bangla, hear English out loud (and reverse)
7. Voice note recorder that saves the transcript into Notes
8. Shazam-style 'what song is this' listening button
9. Speech-to-text offline fallback with the on-device recognizer
10. Custom TTS pitch/volume presets per profile (home, office, night)
11. Interrupt-word setting ('stop', 'chup', 'bas') that cancels speech instantly
12. Voice reply to a notification without opening the app
13. Silence timer: auto-stop listening after N seconds of silence
14. Chat folders/tags and a search inside all chats
15. Pin a message or a chat to the top
16. Export chat as PDF / TXT / Markdown
17. Share a single answer as an image card
18. Message edit and regenerate last answer button
19. Model picker per chat (fast / smart / offline)
20. Prompt library: 20 saved prompt templates with one tap insert
21. Multi-language reply switch: force reply in English / Bangla / Hindi
22. Long-answer summary button ('chhoto kore bolo')
23. Voice-note answer: reply as audio instead of text
24. Image upload from gallery for the AI to read
25. Answer follow-up chips (3 suggested next questions)
26. Answer rating (thumbs up/down) that is remembered
27. Character/roleplay presets (Ultron, Jarvis, coach, teacher)
28. Chat backup and restore to a local file
29. Alarm quick-set by voice ('set an alarm for 7 am')
30. Reminder with a spoken message at a set time
31. Battery saver on/off by voice
32. DND on/off by voice
33. Wi-Fi / Bluetooth / mobile data toggles by voice (with a settings page fallback)
34. Brightness and screen timeout by voice
35. App usage report for today and this week
36. App limit reminder ('you used Instagram for 2 hours')
37. Auto-reply when driving (detected by motion)
38. Quiet hours: mute notifications between set times
39. Repeating routine: one tap runs a chain of actions (open app, set volume, start music)
40. Screenshot and then OCR the text
41. Screen recorder with a 3-2-1 countdown
42. Call log summary ('who called me today')
43. Clipboard history page with search
44. Music player with queue, shuffle, repeat and playlist save
45. Video player with speed 0.5x-2x and resume from last position
46. Audio equalizer presets
47. Sleep timer for music
48. Media controls on the lock screen notification
49. Local media search by voice ('play the song X')
50. Photo gallery with date grouping and search by object
51. Image to text (OCR) from the gallery
52. Photo edit quick actions: crop, rotate, compress, save as PDF
53. Voice-controlled next / previous / pause / volume
54. Notes with folders, search and pin
55. To-do list with due dates and reminders
56. Calendar view with events from Google Calendar
57. PDF reader with search and page bookmark
58. Word/PDF export of notes and chat
59. Scan document to PDF (camera, multi-page)
60. Expense tracker with a monthly chart
61. Calculator with history
62. Unit converter (length, weight, temperature, currency)
63. QR and barcode scanner with open/copy action
64. Contacts search and quick dial by voice
65. Document summariser: paste a long text and get 5 bullets
66. Text expander / snippet manager
67. Focus timer (Pomodoro) with a session log
68. Daily journal page with mood pick
69. Home screen widget: 2x1 and 4x1 with the Ultron orb and a quick mic button
70. Quick settings tile: tap to talk
71. Floating bubble with a mini orb that opens the voice screen
72. Theme studio presets (arc cyan, midnight, amber, violet)
73. Light / dark / follow-system switch
74. Font size scale setting
75. Button feedback haptics toggle
76. Animated boot screen with the Ultron logo
77. Custom app icon pack (3 icons to choose)
78. Lock-screen shortcut to the voice screen
79. Notification: daily brief at a set time
80. Battery/CPU/RAM monitor card on the home screen
81. Storage cleaner suggestion page
82. App permissions dashboard with missing-permission list
83. Backup & restore settings to a file
84. Weather card with 5-day forecast and a rain alert
85. News briefing: 5 headlines read aloud
86. Currency and crypto rate card
87. Wikipedia quick answer card
88. Translation card with a language picker
89. Timer / stopwatch by voice
90. Password generator with length control
91. Wi-Fi speed test page
92. Network info page (IP, signal, carrier)
93. Flashlight with brightness steps
94. Find-my-phone: whistle or clap triggers a loud ring
95. Step counter for today
96. Water reminder every 2 hours
97. Breathing exercise timer
98. Recipe finder: say a dish and get the steps
99. Grocery list with tick-off and share
100. Home assistant link: turn on/off lights by voice (if a token is set)
