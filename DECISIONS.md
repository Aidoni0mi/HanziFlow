# 0.11.0 decisions

Form A retains each original preference key and item ID. Form B uses an independent key. The follow-up drill is built from the submitted attempt and keeps transient answers outside the timed score. Restarting a timed form replaces only that form's latest result.

# 0.10.0 decisions

- Use the existing monotonic practice clock with one saved short attempt per band. Keep archived CTI forms distinct from current HSK 3.0 resources and show raw section scores.
- Use on-device recognition to compare text. For an isolated syllable provide a directional acoustic cue only. Reject weak and interrupted samples. Connected speech remains an unaligned pitch graph.
- Preserve English lookup and licences. The primary display and study language is Russian. The Russian entries are independent definitions for each Chinese headword, without attempting to translate every English synonym.

# 0.9.0 decisions

- Join each complete glossary by serial and exact syllabus label within a single band. Reject duplicate IDs and missing translations before use. Keep the original word IDs, examples and local review records.
- Normalize NFC, case and ё for the Russian lookup index only. The visible entry retains its spelling. A lesson filter changes the list locally and leaves the learner's target level alone.
- Resolve joined pinyin using the smallest number of syllables and then the fewest internal a/o/e starts. Explicit apostrophes take priority. This spelling rule cannot infer all missing apostrophes or assess spoken tones.

# 0.8.0 decisions

- Each listening question has a short Chinese answer and pinyin. The correct Russian option supplies its matching translation. V2 validates these together, while the parser still understands V1. The complete source transcript is a separate study aid.
- The timed exercise uses the installed bank for one band, with shuffled passage and option order. It reports raw practice counts. Official CTI tests have different section lengths and include additional skills.
- The attempt uses passage and question IDs together. Original option indices survive shuffling. A saved bank signature guards against silently regrading changed content. History keeps the original summary if the detailed material changes.
- Android elapsed time includes deep sleep. Saved wall time and boot count support restoration after reboot. The submission path checks the deadline independently of the displayed countdown. Expiry is evaluated while the screen is active and on the next opening after exit.
- The private preference store holds answer indices and timer state. The existing journal database schema is unchanged. Android updates require a compatible signing key and package name.
