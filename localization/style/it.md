# HolySteps: Italian (it-IT) glossary and style sheet

Applies to `it.json` (Android `app/src/main/assets/i18n/it.json`, iOS `Resources/it.json.gz` + `ios_it.json`).
HolySteps is a **faith, fitness and wellness app**. Never call it an "app per la salute".

## 1. Register and voice
| Rule | Decision | Source |
|---|---|---|
| Form of address | **tu**, every string. No *Lei*, no *voi* (except inside Bible quotes and prayers addressed to a group). | Android AOSP it strings use *tu* ("Tocca per…", 47 instances, 0 *Lei*); Microsoft Italian Style Guide uses 2nd person singular ("Vuoi continuare?", "Se riavvii adesso…") |
| Buttons and instructions | 2nd-person-singular **imperative** (Scegli, Tocca, Salva). Not infinitive (Scegliere) and not *voi* (Scegliete). | AOSP: Annulla, Fine, Avanti, Salta, Condividi |
| God / Jesus pronouns | lower case (tu, lui, suo, sue) as in Riveduta 1927. Do not use upper-case *Lui/Sua*: in Italian UI it reads as formal *Lei*. | Riveduta |
| Gender | Masculine generic where unavoidable (*Sei solo*, *Sei pronto*). Use feminine in women-only contexts (pregnancy, postpartum mother). Prefer neutral phrasing when it is easy. | |
| Ellipsis | Use the single character `…`. Progress messages: "… in corso…" (Backup in corso…). | MS Italian Style Guide §Ellipsis |
| Ranges | en dash with no spaces: `10–15 min`, `6.000–8.000`. The machine pack had turned ranges into dates ("15/01/201230"); all short ones were fixed. | |
| Numbers | Thousands separator `.` (10.000), decimal `,` (2,5 km). Runtime `%,d` stays: Android formats it for the locale. | |
| Apostrophes | Use `è`, `più`, `può`, `perché`. Never `e'`, `piu'`. | Treccani / Crusca |
| Quotes | Follow the source quotes (straight or curly). Punctuation outside the quotes. | MS Italian Style Guide |

## 2. Platform UI terms (Android AOSP it / iOS)
| English | Italian |
|---|---|
| Done | **Fine** |
| Cancel | Annulla |
| Undo | Annulla |
| Back | Indietro |
| Next | Avanti |
| Skip | Salta |
| Save | Salva |
| Delete | Elimina |
| Remove | Rimuovi |
| Edit | Modifica |
| Share | Condividi |
| Settings | Impostazioni |
| Close | Chiudi |
| Try again / Retry | Riprova |
| Allow / Always allow | Consenti / Consenti sempre |
| Sign in / Sign out | Accedi / Esci |
| Turn on / Turn off | Attiva / Disattiva |
| On / Off (status) | Attivo / Disattivato |
| Tap | Tocca |
| Loading… | Caricamento… |
| Restore purchases | Ripristina acquisti |
| Subscribe | Abbonati |
| Notifications | Notifiche |
| Snooze | Posticipa |
| Stop (button) | Interrompi |
| End (exit dialog) | Termina (do not use "Fine", which means Done) |
| Report (content) | Segnala |
| Play (media) | Riproduci (never "Gioca") |
| Apple Health | app Salute (Apple product name) |
| Health Connect | Connessione Salute |
| Physical activity (Android permission) | Attività fisica |
| Home screen | schermata Home |

## 3. Product and plan names
| English | Italian |
|---|---|
| Complete (plan) | **Completo** (il piano Completo) |
| Choose 2 | Scegli 2 |
| Faith / Fitness / Cycle / Wellness (plans) | Fede / Fitness / Ciclo / Benessere |
| Women's Wellness / Men's Wellness | Benessere femminile / Benessere maschile |
| Couple / Family / Church (plans) | Coppia / Famiglia / Chiesa |
| free week | **settimana gratuita**. Never *prova*, *trial* or *settimana libera*. |
| free (price) | gratis / gratuito |
| Premium | Premium |
| Teen Mode / Kids profile | Modalità Teen / profilo per bambini |
| Freedom (recovery feature) | Libertà (capital letter, feature name) |
| Faith Chat / Coach Chat | Chat di fede / Chat del coach |
| AI | **IA** |
| coach | coach (m.). Not *allenatore*. Trainer (exercise video) = trainer |
| Form Coach | Form Coach |
| Wellness helper / Wellness profile | Assistente per il benessere / Profilo di benessere |
| Sanctuary / Audio Sanctuary | Santuario / Santuario sonoro |
| Scripture Duel | Duello della Scrittura |
| Two by Two | Due a due |
| Family Faith Relay | Staffetta di fede in famiglia |
| Prayer Wall | Muro di preghiera |
| Prayer garden / bed | Giardino della preghiera / **aiuola** (garden bed, not a bed for sleep) |
| Live room / host / co-host / speaker | Stanza dal vivo / conduttore / co-conduttore / relatore |

## 4. Faith terms
| English | Italian |
|---|---|
| verse | **versetto** (never *verso*) |
| Scripture | la Scrittura / Sacra Scrittura |
| devotional | riflessione devozionale |
| prayer request / answered prayer | richiesta di preghiera / preghiera **esaudita** (not "ha risposto") |
| prayer focus | intenzione di preghiera |
| sermon / sermon notes | sermone / appunti del sermone |
| worship (music) | lode / musica di lode |
| journey (Bible/walking) | **percorso** (percorsi biblici, percorsi a piedi) |
| testimony | testimonianza |
| Lord's Prayer | Padre Nostro |
| Bible book names | Riveduta 1927 forms: Genesi, Esodo, Rut, Giosuè, Ester, Esdra, Neemia, Salmo (single reference) / Salmi (book), Cantico dei Cantici, Isaia, Geremia, Ezechiele, Daniele, Abdia, Giona, Michea, Abacuc, Sofonia, Aggeo, Zaccaria, Malachia, Matteo, Marco, Luca, Giovanni, Atti, Galati, Filippesi, 1/2 Timoteo, Tito, Giacomo, Giuda, Apocalisse |
| Reference format | `Giovanni 3:16` (colon, as Riveduta) |
| Bible text | **Riveduta 1927 (Luzzi), public domain**, from getBible API `riveduta.json`. Diodati is the fallback. CEI 2008 is copyrighted: do not quote it. "LORD" = *l'Eterno* inside Riveduta quotes and *il Signore* elsewhere. |
| Denominations | Never add a church or denomination name that is not in the English. |

## 5. Wellness, cycle, body
| English | Italian |
|---|---|
| wellness | benessere |
| period (menstrual) | **mestruazioni** (plural); "Log period" = Registra le mestruazioni |
| cycle / cycle day | ciclo / giorno del ciclo |
| fertile window / ovulation | finestra fertile / ovulazione |
| spotting | spotting |
| flow light/medium/heavy | flusso leggero / medio / abbondante |
| due date | data presunta del parto |
| hot flashes / night sweats | vampate di calore / sudorazioni notturne |
| feed / bottle / pumping | poppata / biberon / tiralatte |
| check-in | check-in (m.); "Check in" (verb) = Fai il check-in |
| mood / worry | umore / preoccupazione |
| step goal | obiettivo di passi |
| walk (noun) | **camminata** (not *passeggiata*); route = itinerario |
| streak | **serie** (giorni di fila); streak shield = scudo per la serie |
| set / rep | serie / ripetizione (rip.) |
| pace | ritmo |
| cool-down / warm-up | defaticamento / riscaldamento |
| pacing (energy) | dosare le energie |
| circle (people) | **cerchia** (f.) (safety circle = cerchia di sicurezza) |
| league | lega |
| slip / relapse | ricaduta |
| urge | impulso |
| resting heart rate / HRV | frequenza cardiaca a riposo / HRV |
| sleep story / sleep sounds | storia per dormire / suoni per dormire |
| journal / journal entry | diario / pagina di diario |

## 6. Safety
| English | Italian |
|---|---|
| your local emergency number | il numero di emergenza locale |
| emergency services | i servizi di emergenza (locali) |
| crisis line where you live | una linea di supporto per le crisi nel tuo paese |
| Rule | **No hotline numbers** (no 112, 118, 1522, Telefono Amico etc.) in strings. The app supplies the number at run time (`{0}`/`{2}`). |
| not medical advice | non è un parere medico |

## 7. Units (US settings, Italian locale)
The source uses US units in places (lb, ft, °F, oz, mi). Keep them where the app shows the user's chosen unit. Where English hard-codes a US measure in prose, give the metric value in brackets: "circa 1,4 kg (3 libbre)", "843 acri (341 ettari)", "240 ml" for 8 oz.
