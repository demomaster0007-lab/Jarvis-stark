# ULTRON — Social Media Manager prompt (Facebook / Instagram / YouTube / X)

Paste the block below into Google AI Studio (Ultron project chat) as one message.

---

## ULTRON — SOCIAL MEDIA MANAGER MODE (research + write + post flow)

**The bug now:** when the user says "Facebook-e giye ekta bhalo viral post koro jate amar reach bare",
Ultron opens Facebook and then does nothing — it sits on the feed with no next step.

**What it must do instead:** understand the user's own social presence, research what works in that
niche, write a ready post, and drive the posting flow step by step until the post is published.

### 1. Detect the intent

Add a `SOCIAL_MANAGER` intent in the command parser (`JarvisTools`) with Bangla / Hindi / English keywords:
`facebook post`, `viral post`, `post koro`, `reach baro`, `instagram e dao`, `caption likho`, `reel banao`,
`youtube title`, `twitter/x post`, `hashtag`, `bio likho`. Capture: platform, goal (reach / likes / followers /
sales / engagement), topic (optional), language (match the user's language).

### 2. Build a "Brand Profile" (first time, then reuse)

On the first social command, ask 5 short questions in the chat (one message, numbered, skippable) and save the
answers in `JarvisPreferences` as `socialProfile`:
- Page / account name and link (Facebook page, Instagram handle, YouTube channel, X handle)
- Niche / topic (what the page is about)
- Target audience (who you want to reach: e.g. Bangla phone users, students, small business)
- Tone (funny / serious / motivational / informative) and language (Bangla / Banglish / English / Hindi)
- Posting goal and frequency

After that, never ask again — read the profile from settings. Show a small "Profile: <name> · <niche>" chip.

### 3. Research before writing (this is the part that is missing now)

When the user asks for a post, do this before writing anything:
1. Search the web for what is currently working in that niche and platform: `"<niche> viral facebook post 2027"`,
   `<niche> trending hashtags`, `<niche> best time to post`. Use the existing web-search engine.
2. Use the user's own saved history: last posts, their topics, the engagement numbers the user entered.
3. Read the page/account if the user gave a link (public info only).
4. Summarise the research in 3 short bullets in the chat: **what is trending · what worked for you before ·
   what to avoid**. Then write the post.

If there is no internet, say so in one line and write from the profile alone.

### 4. Write the post (always give 3 options)

For every request give **3 post options** as cards (reuse `UltronScaleCard`):
- **Hook** (first line — must stop the scroll)
- **Caption / body** (short, 3–5 lines, with line breaks for readability)
- **Call to action** ("comment koro", "share koro", "follow koro")
- **Hashtags** (8–12, mixed big + niche tags)
- **Image / video idea** (one line description)
- **Best time to post** (from the research)
- **Language**: match the Brand Profile language.
- **Viral score** 0–100 with one line why (hook strength, emotion, shareability).

Buttons on each card: `Use this`, `Regenerate`, `Translate` (Bangla ↔ English), `Copy`.

### 5. Posting flow — never just open the app and stop

After the user taps **Use this**, run this step-by-step flow and show the current step in the chat:
1. Copy the final caption to the clipboard and show a toast "Caption copied".
2. Open the platform with the right deep link / share intent:
   - Facebook: `Intent.ACTION_SEND` with `com.facebook.katana` (text → composer), fallback
     `https://www.facebook.com/` → the page's composer if the user is on a page.
   - Instagram: `com.instagram.android` share intent for the caption, or the Instagram feed composer.
   - YouTube / X: the corresponding share intent or web composer.
3. Show a floating checklist card over the app: `1. Caption copied ✓  2. Facebook opened ✓
   3. Paste the caption  4. Pick the image  5. Tap Post`.
4. Keep a floating Ultron bubble visible with a **Next step** button; tapping it says the next step out loud
   (Bangla/Hindi/English).
5. Ask the user to tap Post themselves — **do not auto-tap, auto-login or auto-submit** (Play policy + Meta rules).
6. When the user says "post kore diyechi", mark it done and ask for the post link (optional).

### 6. Performance tracking and learning

- After posting, save the post in a local list: date, platform, hook, hashtags, topic, and later
  **reach / likes / comments / shares** (the user can type them or paste the numbers).
- Add a **Social** page in the app: list of posts, a small bar chart of reach per post, best performing
  hashtag, best posting time, and a "what to post next" suggestion.
- Next time the user asks for a post, use the best-performing past topics and hooks first.
- Remind the user once a day (if enabled) to enter yesterday's numbers.

### 7. Extra commands

`"amar page er stats bolo"` → read the saved numbers and summarise.
`"next post er idea dao"` → 5 idea chips from the research + history.
`"purono post abar likho"` → rewrite an old post with a new hook.
`"hashtag banao <topic>"` → 15 hashtags.
`"bio likho"` → 3 bio options for the chosen platform.
`"best time bolo"` → best posting times for the niche.

### Rules

- Keep every existing feature and the existing Ultron design.
- Settings: add `socialProfile`, `socialAutoReminder`, `socialLastPlatform` to `JarvisPreferences`.
- Never ask for the user's Facebook/Instagram password and never auto-login.
- Never buy, fake or auto-generate likes/followers.
- Give complete code per file, and say in one line what each changed file does.
