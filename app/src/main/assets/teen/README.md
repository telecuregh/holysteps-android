# HolySteps Teen Mode content (ages 13 to 17)

Written Dec 9, 2026 for the Teen Mode plan (`/home/claude/audit/teen-features.md`, top 10) and the teen content profile (`/home/claude/audit/teen-13plus.md` §4A). The narrated scripts follow Grace's style guide (`/home/claude/audit/studies/GRACE-STYLE.md`).

Every pack is in **English (US)** and **Spanish (Latin American)**. There is one file per pack per language: `<pack>_en.json` and `<pack>_es.json`. Both files of a pack use the same ids, so an app can switch language by id.

## Files and word counts

| Pack | Feature | Files | Words EN / ES | Free | Locked plan | Health review |
|---|---|---|---|---|---|---|
| Ready: puberty and first-period guide (25 cards) | F1 | `ready_puberty_guide_*` | 2,696 / 2,970 | all | none | every card |
| Grace for Teens, 30-day devotional | F2 / P2 | `grace_for_teens_*` | 21,984 / 22,078 | days 1–7 | faith | days 6, 8, 13, 14, 23, 24 |
| Made on Purpose: body image (5) | §4A | `body_image_*` | 2,101 / 2,185 | session 1 | wellness | all |
| First Week of School (5) | F7 | `season_school_week_*` | 1,835 / 1,881 | 1–3 | faith | none |
| Finals Week (5) | F7 | `season_finals_week_*` | 1,931 / 1,987 | 1–2 | faith | sessions 3, 4 |
| Game Day (5) | F7 / P6 | `season_game_day_*` | 1,895 / 1,986 | 1–3 | fitness | all |
| Tryouts (5) | F7 / P6 | `season_tryouts_*` | 1,801 / 1,852 | 1–3 | fitness | all |
| When the Team Loses (5) | F7 / P6 | `season_team_losses_*` | 1,748 / 1,766 | 1–3 | fitness | none |
| Exam Week Calm (5) | P5 | `exam_week_calm_*` | 1,916 / 2,003 | session 1 (sample) | wellness | all |
| Teen Sleep (5) | P5 | `teen_sleep_*` | 1,951 / 2,042 | session 1 (sample) | wellness | all |
| Phone Fast, 7 days | F9 | `phone_fast_*` | 1,173 / 1,225 | days 1–3 | wellness | pack, plus day 4 |
| Walk & Pray, 14 days | F4 | `walk_and_pray_*` | 1,740 / 1,848 | all 14 | none | pack |
| Teen sermon topics (20) | P2 | `teen_sermon_topics_*` | 2,231 / 2,508 | n/a | n/a | topics 02, 06, 09, 15 |
| **Total** | | 26 files | **45,002 / 46,331** | | | |

The free/locked split follows the plan (F2: days 1–7 free; F7: first days free; F9: 3 days free; P5: one sample free). The owner can change it with the `free` and `plan` fields. The copy never says "trial".

## Shapes

### 1. Narrated scripts: `format: "narrated_script_v2"`
Used by Grace for Teens, body image, the five season series, Exam Week Calm and Teen Sleep. Same item shape as `studies/v2/bible_studies_v2.json`, so the recorder (`out/regenerate_bible_studies.py`) and the apps' line cutters (`narrationItems`, `GraceSessionReader.items`) can read them unchanged.

```json
{
  "pack": "grace_for_teens", "lang": "en", "audience": "teen",
  "title": "Grace for Teens", "about": "...",
  "format": "narrated_script_v2", "plan_when_locked": "faith", "kind": "devotional",
  "review": "awaiting_medical_review",            // pack level, only on health packs
  "studies": [
    {
      "id": "teen_dev_01", "title": "...", "group": "Who I Am", "subtitle": "...",
      "day": 1,                                    // devotionals only
      "series": "Game Day",                        // season sessions only
      "minutes": 5, "audience": "teen",
      "free": true, "plan": null,                  // plan = "faith" | "fitness" | "wellness" when free is false
      "verses": ["Psalm 139:13-14"],
      "review": "awaiting_medical_review",         // only on items that touch health
      "expression": {"soft": ["..."]},             // optional, as in GRACE-STYLE.md
      "script": "Today's devotional is on ... \n\n[PAUSE 5]\n\n... This is the end of today's devotional."
    }
  ]
}
```

Script rules (all checked):
- Devotionals open with **"Today's devotional ..."** / **"El devocional de hoy ..."** and end with **"This is the end of today's devotional."** / **"Este es el final del devocional de hoy."** Day 7 and day 30 add a one-line "you finished" before the closing line.
- Sessions open with "Today's session" or "Tonight's session" ("La sesión de hoy", "La sesión de esta noche") and end with "This is the end of today's/tonight's session." ("Este es el final de la sesión de hoy/de esta noche.").
- Scripture is quoted word for word: **KJV** in English and **Reina-Valera 1909** in Spanish (as `studies-es/rv.py` prints it). Each quote is followed by "That's ..."/"Eso es ..." and then **"In other words, ..."**/**"En otras palabras, ..."**.
- Pause tags: `[PAUSE 5]` after each reflection question (devotionals 2, sessions 1), `[PAUSE 3]` before "Let's pray.", `[PAUSE 2]` after "amen". Each tag sits on its own line.
- Devotionals keep Grace's teaching moves: a set-up ("So here's what I want us to see today"), a check-in, "So here's the big idea", and three takeaways with one piece of advice at the end, as in the owner's sermon style.

Length: devotionals play **4.2 to 4.9 minutes** (690 to 800 words plus 15 s of pauses, at Grace's measured English pace of 172 words a minute and the assumed Spanish pace of 177). Sessions play 2 to 2.7 minutes. Re-measure after the first recording.

### 2. Cards: `format: "cards_v1"` (Ready guide)
```json
{
  "pack": "ready_puberty_guide", "lang": "en", "format": "cards_v1",
  "review": "awaiting_medical_review", "reviewed_by": null, "reviewed_on": null,
  "sections": ["whats_normal", "cycle_basics", "products", "pms_and_cramps", "school_and_sports", "first_years", "when_to_talk"],
  "cards": [
    {"id": "ready_talk_02", "section": "when_to_talk", "title": "Very heavy bleeding",
     "for": "girls", "audience": "teen", "free": true, "review": "awaiting_medical_review",
     "sources": ["ACOG-CO651", "AAP-HC-MD", "KH-PROBLEMS", "AAFP-HMB"], "body": "..."}
  ]
}
```
`for` is `girls`, `boys` or `all`. Per §4A, boys see the `boys` and `all` cards ("Teen Body & Mind"); girls see `girls` and `all`. Fill `reviewed_by` and `reviewed_on` when the clinician signs off ("Reviewed by ... on ..."). The `sources` keys are listed below.

### 3. Daily prompts: `format: "daily_prompts_v1"` (Phone Fast, Walk & Pray)
```json
{
  "pack": "walk_and_pray", "format": "daily_prompts_v1", "free_days": 14, "plan_when_locked": "none",
  "review": "awaiting_medical_review",
  "faith_in_fitness_off": "With Faith in Fitness Off, show the walk only: ...",
  "days": [
    {"id": "walk_01", "day": 1, "title": "Lift Your Eyes", "free": true, "plan": null,
     "verse": "Psalm 121:1-2", "theme": "Getting started", "walk": "15 minutes",
     "prompts": [{"kind": "start", "text": "..."}, {"kind": "verse", "text": "..."},
                 {"kind": "middle", "text": "..."}, {"kind": "end", "text": "..."}]}
  ]
}
```
Phone Fast days also carry `challenge`. Their prompts use `kind: "text"`, plus one `kind: "prayer"` (with `label` "Instead prayer" / "Oración en lugar del celular") for the 2-minute prayer that replaces reaching for the phone. Walk & Pray has no map, route or time on its share card. When Faith in Fitness is Off, show the walk timer only and drop the `verse` and `prayer` prompts. The **Game Day, Tryouts and When the Team Loses** packs are faith content, so hide them too and show only a neutral routine.

### 4. Sermon topics: `format: "sermon_topics_v1"`
```json
{"pack": "teen_sermon_topics", "format": "sermon_topics_v1", "sermon_style": "...",
 "topics": [{"id": "teen_sermon_01", "title": "...", "audience": "teen", "status": "topic_only",
   "summary": ["line 1", "line 2"], "bible_stories": ["..."], "key_verses": ["Psalm 139:14"],
   "real_life": ["..."], "takeaways": ["..."]}]}
```
These are topics only. The sermon pipeline writes each sermon later in the owner's style: Bible verses quoted directly, Bible stories told as scenes, real-life examples, and then takeaways, life lessons and advice at the end. Every topic is `audience: teen`. None are dating or marriage topics (§4A). Topic 13, "Purity Without Shame", is written to be age-appropriate and free of shame, as §4A asks.

## Rules applied everywhere
- No church or denomination names. No hotline or emergency phone numbers. Danger lines say "contact local emergency services" and may give findahelpline.com, as the plan allows. Health lines say "talk to a parent, a trusted adult, a school nurse, a school counselor or your doctor".
- No "trial", no "hi" or "hello", no husband/wife wording (Spanish: no esposo/esposa/marido).
- Body image, sleep and fitness copy has no weight, calorie, kcal or food-rule talk, no fasting, and no weight goals (§4A, AAP).
- No fertile window, ovulation day, sex, contraception or pregnancy content in the Ready guide (§4A).
- Medicine: only "with a parent's OK, and follow the label exactly".
- Spanish is everyday Latin American Spanish (celular, almuerzo, mamá/papá) with ¡! and ¿? paired.

## Build and check
Sources are plain text in `/home/claude/audit/teen/src/*.txt`. The tools are in `/home/claude/audit/teen/tools/`:
```
python3 -I /home/claude/audit/teen/tools/teen_build.py                                   # writes content/*.json
python3 -I /home/claude/audit/teen/tools/teen_check.py /home/claude/audit/teen/content/*.json
```
`teen_check.py` adapts `studies/check.py` and `studies-es/check_es.py`. It checks length (devotionals 255–345 s, sessions 120–240 s), the opening and closing lines, KJV/RV1909 word for word, "In other words" after quotes, pause tags, question count, sentence length, reading level (Flesch-Kincaid ≤ 8, Fernández-Huerta ≥ 70), exclamations, forbidden words and numbers, and church names. All 26 files pass. The original `studies/check.py` also finds **0 KJV errors** in every English narrated file. It still reports length and opening errors because it expects 15-minute Bible studies.

## Sources for the Ready guide (checked by web search, Dec 9, 2026)
| Key | Source | Used for |
|---|---|---|
| ACOG-CO651 | ACOG Committee Opinion No. 651, *Menstruation in Girls and Adolescents: Using the Menstrual Cycle as a Vital Sign* (2015). [PubMed abstract](https://pubmed.ncbi.nlm.nih.gov/26595586/). Figures as reported by [Contemporary Pediatrics](https://www.contemporarypediatrics.com/view/menstruation-sixth-vital-sign) | Median first period 12–13; 98% by 15; early cycles 21–45 days; first periods 2–7 days; evaluate if no period by 15 or 3 years after breast budding, no breast growth by 13, bleeding over 7 days, product changes every 1–2 hours |
| AAP-HC-MD | AAP, HealthyChildren.org, [Menstrual Disorders](https://www.healthychildren.org/English/health-issues/conditions/genitourinary-tract/Pages/Menstrual-Disorders.aspx) | First period 10–15; irregular for 2–3 years; call the doctor for no period by 15, more than 3 months between periods, changing every 1–2 hours, over 7 days, quarter-size clots, cramps that limit activities; NSAIDs for cramps |
| AAP-HC-TSS | AAP, HealthyChildren.org, [Tampon Safety and Toxic Shock Syndrome](https://www.healthychildren.org/English/ages-stages/teen/Pages/Tampon-Safety-and-Toxic-Shock-Syndrome.aspx) | Change tampons every 4–8 hours; pads overnight; lowest absorbency; cups at least every 12 hours, cleaned and boiled |
| FDA-TAMPON | FDA, [The Facts on Tampons and How to Use Them Safely](https://www.fda.gov/consumers/consumer-updates/facts-tampons-and-tampon-safety) | Never more than 8 hours; lowest absorbency; TSS signs (sudden fever, vomiting, diarrhea, fainting or dizziness, sunburn-like rash): remove and get care right away |
| KH-PERIODS | Nemours KidsHealth (teens), [All About Periods](https://kidshealth.org/en/teens/menstruation.html) | First period around 12; breast growth about 2 years before; discharge 6–12 months before; about 5 days; a few tablespoons of blood; product types; changes 3–6 times a day; heat or ibuprofen/naproxen for cramps |
| KH-PROBLEMS | Nemours KidsHealth (teens), [Menstrual Problems](https://kidshealth.org/en/teens/menstrual-problems.html) | Irregular for the first 2 years; heavy bleeding signs; when to see a doctor; PMS with hopelessness or thoughts of self-harm: get help right away |
| KH-PUBERTY | Nemours KidsHealth, [Understanding Puberty](https://kidshealth.org/RadyChildrens/en/parents/understanding-puberty.html) | Puberty starts at 8–13 for girls and 9–14 for boys; boys' changes; temporary breast swelling in boys (6–18 months) |
| NICHD | NIH/NICHD, [About Menstruation](https://www.nichd.nih.gov/health/topics/menstruation/conditioninfo) | What a cycle is; most US girls get a first period shortly after 12; adult cycles of 21–35 days |
| OWH-PMS | HHS Office on Women's Health, [Premenstrual syndrome](https://www.womenshealth.gov/menstrual-cycle/premenstrual-syndrome) | PMS self-care (activity, sleep, coping with stress); see a doctor if it affects daily life; track symptoms |
| AAFP-DYS | AAFP, [Dysmenorrhea: Diagnosis and Treatment](https://www.aafp.org/pubs/afp/issues/2021/0800/p164.html) (2021) | Exercise and heat help period pain |
| AAFP-HMB | AAFP, [Heavy Menstrual Bleeding in Adolescents: ACOG Management Recommendations](https://www.aafp.org/pubs/afp/issues/2020/0515/p633.html) (summary of ACOG CO 785) | Bleeding through clothes or sheets, flooding, soaking in 2 hours or less, 7+ days, fatigue and headaches from low iron |
| AASM-SLEEP | AASM, [Teen Sleep Duration Health Advisory](https://aasm.org/advocacy/position-statements/teen-sleep-duration-health-advisory/) | Teens 13–18 need 8–10 hours (used in Finals Week, Exam Week Calm, Teen Sleep and Phone Fast) |

## For the clinician reviewer and the owner
1. **ACOG CO 651 dates from 2015.** I could read only its PubMed abstract and a trade summary, not the full text. Please confirm it is still current, or point to the replacement.
2. **The cycle-gap card** says "more than 3 months apart, or less than 3 weeks apart". AAP says more than 3 months. The ACOG summary calls cycles under about 20 days or over 45 days unexpected. Please confirm the wording.
3. **Pain relievers**: the copy names ibuprofen or naproxen "with a parent's OK, and follow the label exactly". §4A marks this **[Verify]**.
4. **The boys' puberty card** covers growth, voice, hair, skin, hygiene and temporary breast swelling. It leaves out wet dreams and erections, because §4A lists only those first topics. Please decide whether to add a sentence.
5. **The Spanish pace** (177 words a minute) is assumed, not measured, so Spanish lengths are estimates.
6. Health flags are on every Ready card; the body image, Exam Week Calm, Teen Sleep, Game Day and Tryouts packs; Finals sessions 3–4; Phone Fast; Walk & Pray; devotional days 6 (anxiety), 8 (fear and safety), 13 (vaping), 14 (loneliness and self-harm), 23 (hard homes and safety) and 24 (anger); and sermon topics 02, 06, 09 and 15.
