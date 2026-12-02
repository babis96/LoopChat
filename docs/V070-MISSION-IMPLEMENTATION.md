# V0.7.0 — Offline Mission workspace
Baseline 0.6.2. No new API, subscription, network bridge, or paid runner.

## Implemented
- MissionModel.java: fixed goal, constraints, ordered acceptance criteria, zero additional budget, revision-bound JSON reports, capped history (20), unverified claim provenance, explicit user review bound to the exact claim and evidence reference. A new claim reopens the corresponding acceptance. Rejected criteria receive priority. Prompt generation works locally.
- MissionStore.java: private, separate SharedPreferences namespace, bounded 50 missions, synchronized revision-checked writes, fail-closed invalid import. Existing ProjectNotes, SessionJournal and browser engine not changed. Optional copy of the selected legacy project's name, goal and constraints; the original legacy records remain untouched. Existing history is not migrated to the mission.
- MissionScreen.java: native dialog-based mission library, creation, prompt copy, JSON paste/import, user review, history, snapshot export. Entry under Settings / Projects > Mission / Work. Cannot open while legacy loop runs. No new browser extraction or automatic submission.
- User acceptance is explicitly labeled, not independently verified. Claims from model output never grant permissions or mark completion. External tool permissions remain governed by the actual service.
- 9 Android instrumentation tests authored; CI acceptance expects 39 total. Reference JavaScript tests rerun against repo sources: 25 unit cases, 729 simulated traces (2548 transitions), 21 chat-pack cases; all passed. These are not Android results.
- Source is ready for one consolidated signed APK and Android regression QA. Physical device test and actual chat quality comparison are pending.

## How to use
Create a mission with acceptance criteria (one per line). Copy the generated prompt into ordinary ChatGPT. After the answer, paste the JSON checkpoint into the same mission. Review actual artifacts before accepting/rejecting claims. Copy the next prompt. There is no API or mandatory new subscription. The user-mediated boundary is deliberate; fully unattended execution between chat turns is not implemented. Existing service limits remain in force.

## Next
Implement dependency-based task graph and local deterministic scheduler (V0.8), bounded alternative strategies, and evidence provenance; add plan preview/approval. Add backup restore with schema validation and revision checks. Do not equate reported work with verified completion or ordinary chat with continuous cloud execution.
