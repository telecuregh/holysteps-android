## Faith Declarations (Android, 2026-12-04)
Short morning / afternoon / bedtime audio read by Grace (af_heart): the listener repeats each line. Data: data/DeclarationsData.kt
(generated; id, slot morning|midday|bedtime, mode FAITH|WELLNESS, title, premium, script), logic: data/Declarations.kt, data/DeclarationPlanner.kt.
- Each plays as a normal Sanctuary journey ("sanctuary/<id>", pack "j_<id>", sentence groups); moment/ambience/scene by slot:
  MORNING/STREAM/DAWN, MIDDAY/SANCTUARY/DAY, SLEEP/RAIN/NIGHT; always Grace, whatever narrator is picked.
- Listen screen, under the daily rhythm: "Faith Declarations" ("Declarations" in Wellness), one row per slot (on/off, time, play today's).
  Defaults 7:00 / 12:30 / 21:30, windows 5-11 / 11-17 / 19-23:59, all off at first; daily reminder, none once heard that day.
- Today's pick per slot rotates daily, never one heard lately, holds all day; without a plan only free ones (all if none is free).
- Home: shares the "session due now" card; the listening session wins when both are due.


## Header search button on tab screens (Android, 2026-12-01)
Same round glass search button as Home's header (38pt visible circle, 48pt touch target, label "Search"),
opens the global feature search (Android route "search"; no scope param). Android component: ui/components/HeaderSearchButton.kt.
- Faith tab, faith mode (FaithScreen): right end of the "Faith" badge row at the top of the header.
- Faith tab, non-faith mode (MindScreen): right end of the "Mind" badge row.
- Fitness (WalkScreen): top row, right of the "N-day goal streak" text.
- Women / Cycle (CycleScreen): top-right of the "Cycle" title block (mode chips below unchanged).
- Men (MensHealthScreen): top-right of the "Men" title block.
- Vitality (VitalityScreen): top-right corner of the 250pt hero photo.
