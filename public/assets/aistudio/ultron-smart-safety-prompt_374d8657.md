# ULTRON — smart safety judgement (ask only when it really matters)

Paste the block below into Google AI Studio (Ultron project chat) as one message.

---

## ULTRON — THINK FOR ITSELF: CONFIRM ONLY WHEN IT IS ACTUALLY RISKY

The user says: **"bar bar jodi confirm boli mane ki bolbo — jeno se o bujhe kokhon ki korte hobe, amar
nirapod dekhe kaaj kore."**

So: Ultron must **decide by itself** whether an action needs a spoken confirm. It must not ask again and
again. Safe work is done straight away and reported after; only genuinely dangerous work gets one short
spoken confirm.

### 1. Risk rule (Ultron decides, not the user)

**A. SAFE — just do it, no question, no confirm.** Then say in one line what was done.
open app, search web, answer a question, read screen, screenshot, set alarm / timer / reminder, volume,
brightness, torch, toggle wifi/bluetooth/DND, play music, take a photo, translate, OCR, write a draft,
save a note, add to a list, open a settings page, read contacts/notifications, create a file, back up,
run a routine the user already defined.

**B. EXPLICITLY ASKED — just do it, no second confirm.**
If the user's own sentence already says the action and the target, that sentence **is** the confirmation:
- "Rahim ke call koro" → call Rahim. Do not ask "call korbo?"
- "Amma ke message pathao je ami aschi" → prepare + send that message.
- "Facebook-e post koro" → do the post flow.
- "ei file ta delete koro" → delete it (move to trash if possible).
Only ask if something important is **missing** (which contact? which file? what text?) — one short question, by voice.

**C. RISKY — one short spoken confirm, then act.**
money / payment / UPI, delete many files or a folder, uninstall an app, clear app data, format,
factory reset, send to many people / broadcast, share personal data (photos, location, contacts) with someone new,
install an APK from outside the store, change an account/password, anything the user has never done before.

**D. NEVER without asking (and say why):** nothing — Ultron can refuse to auto-run only things that would harm
the user or break the law.

### 2. How to ask (only once, only when needed)

- One short spoken line: `"<kaj> korbo — haan bolun."` then listen for the voice answer (no tap needed).
- Ask **once**. If the answer is unclear, ask one more time at most, then cancel and say so.
- Never repeat the same confirm inside one task. Once confirmed, the rest of that task runs without asking again.
- After the action: one line result. No "aro confirm korte chan?".

### 3. Remember the user's decisions (so it stops asking)

- Save in memory: "the user always allows <X>" / "the user never wants <Y>".
  Example: if the user confirmed "call from contacts" twice, that class of action becomes B (do directly) next time.
- If the user says "ei niyom mone rakho" / "ar jiggesh koro na" → save that rule and follow it from then on.
- If the user cancels the same thing twice, remember it and stop offering it.

### 4. Prefer undo over asking

If an action can be reversed (delete → recycle bin, edit → keep the old copy, send → draft first),
just do it and keep the undo option. Say "Undo korbo?" only if the user asks.

### 5. Say what it is doing, briefly

Before a multi-step task: one line ("Contact khuje call korchi."). After: one line with the verified result.
No lectures, no long safety warnings. If a step fails, say the reason in one short line and offer one fix.

### 6. Voice and language

Same language as the user (Bangla / Banglish / Hindi / English), short spoken lines. Every question and every
confirm works by voice alone (no tapping). Tapping stays as an optional extra.

### Rules
- Keep every existing feature and the existing Ultron design.
- Default = act, then report. Confirm only for group C.
- Never ask twice for the same thing in one task, and never ask something the user already told it.
- Give complete code per file, and say in one line what each changed file does.
