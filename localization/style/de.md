# HolySteps – German (de-DE) glossary and style sheet

Applies to `de.json` (Android) and `de.ios.json` (iOS certified pack). Brand: HolySteps is a **faith, fitness and wellness app**. Never call it a "Gesundheits-App".

## 1. Form of address: **du**
- Use informal **du** everywhere, with lowercase *du / dein / dich / dir* (Duden allows lowercase or capitals in letters. In UI, lowercase is standard).
- Why: Apple's German manuals and support pages use "du" throughout (e.g. "Du kannst deinen neuen Mac schnell einrichten…"). Google's German Android/Material copy uses "du". So do the German fitness and wellness apps users compare us with (adidas Running/Runtastic, Freeletics, Headspace, Duolingo).
- Imperatives use the du-form: *Tippe*, *Wähle*, *Gib … ein*, *Ruf … an*, *Trag … ein*. Drop the final -e where that reads naturally (*Trink*, *Geh*, *Mach*).
- Group/plural "you" in Bible text and sermons stays *ihr/euch* (quotation, not UI).
- Open item: 1,152 values still use *Sie* (see `NEEDS-REWRITE-sie-form.csv`). They must be rewritten, not search-and-replaced, because verb forms change.

## 2. Gender-inclusive wording
- No gender star, colon or underscore (*Ärzt\*innen*). Several German states have banned them in schools and administration, and Apple and Google UI copy doesn't use them.
- Use paired forms where space allows: *deine Ärztin oder dein Arzt*, *Partnerin oder Partner*.
- In short labels, use neutral wording: *ärztliche Hilfe*, *Arztpraxis*, *Leitende*, *Vertrauensperson*, *Beratungsstelle*, *Kinderarztpraxis*.

## 3. Product and plan names
| English | German | Note |
|---|---|---|
| HolySteps | HolySteps | never translated |
| Complete (plan) | Komplett | `Complete` was used in 3 lines and is now consistent. **Must match App Store Connect / Play Console display names.** |
| Choose 2 | 2 nach Wahl | was "Wählen Sie 2". Must match the store. |
| Faith / Fitness / Cycle / Wellness plan | Glaube / Fitness / Zyklus / Wellness-Plan | |
| Women's Wellness / Men's Wellness | Frauen-Wellness / Männer-Wellness | as labels; in sentences: *Wellness-Plan für Frauen/Männer* |
| Couple / Family | Paar / Familie | |
| Maximum (plan) | Maximum | |
| Free (tier) | kostenlose Version | "Free stays available" = *Die kostenlose Version bleibt verfügbar* (was mistranslated as "free hotel stays") |
| free week | **Gratiswoche** or **kostenlose Woche** | **never** *Testversion*, *Probe*, *Probeabo*, *Probezeit* |
| Faith Chat / Coach Chat | Glaubens-Chat / Coach-Chat | |
| Faith Family | Glaubensfamilie | from repo glossary |
| Freedom (recovery feature) | Freiheit | in running text: *im Bereich Freiheit* |
| Teen Mode / Kids profile | Teen-Modus / Kinderprofil | |
| Wellness helper / Wellness Profile | Wellness-Assistent / Wellness-Profil | |
| Life & Wellness Trends | Lebens- & Wellness-Trends | |
| Adaptive Coach | Adaptiver Coach | |

## 4. Core UI terms (Apple/Google German conventions)
| English | German |
|---|---|
| phone (this phone) | Smartphone (*auf diesem Smartphone*). Not *Telefon* or *Handy*. On iOS-only lines, *iPhone*. |
| Settings / Profile / Account | Einstellungen / Profil / Konto |
| Sign in / Sign out | Anmelden / Abmelden |
| Tap | Tippe (auf …) |
| Save / Cancel / Done / Back / Next / Skip | Speichern / Abbrechen / Fertig / Zurück / Weiter / Überspringen |
| Share / Delete / Edit / Close | Teilen / Löschen / Bearbeiten / Schließen |
| Turn on / off; On / Off | einschalten / ausschalten (aktivieren / deaktivieren); An / Aus |
| notification(s) | Benachrichtigung(en) |
| Allow | Erlauben |
| backup / back up / restore | Backup / sichern / wiederherstellen. *Sicherung* only for the Android system feature ("Google-Sicherung"). |
| recovery code | Wiederherstellungscode |
| subscription / renew / cancel | Abo (Abonnement) / verlängern / kündigen |
| log (verb) | eintragen (not *loggen*, *protokollieren* only for "log" as a record) |
| check-in | das Check-in |
| streak | Serie (never *Streik*, which means "labour strike") |
| walk (noun) / walk (verb) | Spaziergang / gehen |
| steps / step goal | Schritte / Schrittziel |
| workout / training | Workout / Training |
| cool-down / warm-up | Cool-down / Aufwärmen |
| slip (relapse) | Ausrutscher |
| accountability partner | Vertrauensperson |
| flare (chronic illness) | Schub |
| reflection (daily) | Impuls |
| Health app (Apple) | Health-App (Apple's German name is *Health*) |
| Apple Health | Apple Health |

## 5. Faith terms
| English | German |
|---|---|
| prayer / prayer request | Gebet / Gebetsanliegen |
| answered prayers | erhörte Gebete |
| devotional | Andacht |
| sermon / Bible study | Predigt / Bibelstudium |
| Scripture / verse | Bibelstelle, die Schrift / Vers |
| church (the user's group) | Gemeinde. Use *Kirche* only for the institution or building. **Never add a denomination.** |
| small group | Kleingruppe |
| promise (God's) | Verheißung |
| ACTS (Adoration, Confession, Thanksgiving, Supplication) | Anbetung · Bekenntnis · Danksagung · Fürbitte |
| Genesis … Revelation | 1. Mose … Offenbarung (Luther book names) |

**Bible text:** use **Luther 1912** only (public domain; source: ebible.org `deu1912`, KJV versification). Modernize only *daß→dass, laß→lass, muß→muss*. Write *HERR* as in the original. Never use Luther 2017, Elberfelder 2006, Schlachter 2000, Hoffnung für alle or Neues Leben, because they are copyrighted.
**References:** German form `Psalm 118,24`, `Matthäus 6,17–18`. Keep the app's KJV verse numbering so the in-app reader opens the same verse.

## 6. Legal and safety UI
| English | German |
|---|---|
| Privacy Policy | **Datenschutzerklärung** (GDPR/DSGVO term; not *Datenschutzrichtlinie*) |
| Terms of Service / Terms of Use | Nutzungsbedingungen (was "Dienstbedingungen" on one line) |
| Imprint / Legal notice | **Impressum**. German law (§ 5 DDG, formerly TMG) requires one for apps offered commercially in Germany. No English source line exists yet; see the report. |
| consent | Einwilligung |
| delete permanently | dauerhaft löschen |
| not medical advice | kein medizinischer Rat |
| Not a medical device | Kein Medizinprodukt |
| call your local emergency number | Ruf die örtliche Notrufnummer an |
| crisis line | Krisentelefon / Krisenhotline. **Never add phone numbers.** |

## 7. Typography and formats
- Quotation marks: „…“ (inner ‚…‘). Ellipsis: … (single character). Dash: – with spaces (Halbgeviertstrich).
- Numbers: 10.000 Schritte, 2,5 km, 38 °C, 22 % (space before % and °C, per DIN 5008).
- Time: 21 Uhr / 9:30 Uhr. Dates: 13. November 2026.
- Units: Min., Std., Schläge/Min. Not "bpm" in body text.
- Compound words: hyphenate English parts (*Coach-Chat*, *Check-in-Erinnerung*, *Wellness-Plan*). Never write them as separate words (*Männer Gesundheit Plan* ✗).
- Button labels: infinitive or noun (*Speichern*, *Plan wählen*), at most about 20 characters where the English is a button.
- Placeholders `{0}`, `{name}`, `%,d`, `%.1f` and `\n` must stay exactly as in the English source. You may reorder them, but never drop or duplicate one.

## 8. Changes needed in the repo glossary (`localization/glossary/de.json`)
- `privacy.encrypted_backup`: "verschlüsselte Sicherung" → **"verschlüsseltes Backup"** (matches how the UI says it; *Sicherung* only for the Android system feature).
- `Mind tracks`: "Gedankenpfade" → **"Achtsamkeits-Tracks"** (changed in the pack).
- Short labels whose context can't be seen from the key, so a native reviewer must check them in the running app: `Ask` = "Bitte", `from` = "frei von", `Kind` = "Art", `They` = "Sie" (could be read as formal *Sie*).
