# Device Sound Sources (#326)

## Shipped Recordings

`validator_success.ogg` and `validator_fail.ogg` are exact, unedited copies of
Nemo Shu's own recordings of standalone validators from
`UK Ticketing Mod v1/src/main/resources/assets/uk-ticketing-mod/sounds/`.
The developer offered these recordings in [issue #326](https://github.com/nemoshu/UKTicketingModV2/issues/326).
The inspected v1 `LICENSE` is CC0 1.0 Universal:
<https://creativecommons.org/publicdomain/zero/1.0/>.
Recording provenance is the developer's statement, not an IS field recording
or a claim that every validator/bus model has identical audio. Bus readers
retain the validator event family; no separate bus recording is claimed.

Exact SHA-256 values and authenticity labels for every shipped cue are in
[`sound-provenance.json`](sound-provenance.json). All four implemented adapters
(1.20.1, 1.21.1, 1.21.11, 26.3) ship the same cue bytes. Success is `7e75ae0a...` and
failure is `f6b33b45...`; the filenames, not an assumed ordering of abbreviated
hashes in earlier discussion, establish that mapping.

## Interim Cues

Entry and exit barriers now have their own `barrier_success`, `barrier_fail`
and `barrier_emergency_fare` sound events. Their current assets are the previous
synthetic one/two/three-tone cues, NOT authentic barrier recordings. Existing
validator emergency-fare audio is also a synthetic interim. No source establishes
that the operator uses a distinct third emergency-fare cue; it remains separate
presentation behaviour, not a real-device authenticity claim.

The original synthetic files and offline pulse-count provenance remain recorded
in `working/device-geometry-308/sound-analysis.json`; those immutable historical
files have not been rewritten. That report does NOT describe the restored v1
recordings. `tools/generate_device_sounds.py` now requires an explicit output
directory and refuses to overwrite non-matching audio, protecting recordings.

## Barrier Recording Research (13 November 2026)

Searches covered Freesound's Oyster/ticket-gate/turnstile London results and
[Commons' Oyster reader category](https://commons.wikimedia.org/wiki/Category:Oyster_card_readers).
No third-party recording is included in this change. A new, promising source is:

- [London Underground - ticket gates opening (2).wav](https://freesound.org/people/kwahmah_02/sounds/266918/)
  by [kwahmah_02](https://freesound.org/people/kwahmah_02/), published 14 March
  2015. The author describes validated-ticket beeps and opening gates recorded
  at Wembley Park on 18 February 2015, edited with Audacity; 3.863 seconds,
  mono 44.1 kHz WAV. Its page explicitly links
  [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).
- [Wembley Park station concourse.wav](https://freesound.org/people/kwahmah_02/sounds/266926/)
  by the same author is labelled CC BY 3.0 but includes general conversation,
  ticket machines and gates; it is not an isolated reader cue.

These pages were read, but no original audio was downloaded (the pages offer
login to download), decoded, cropped or listened to. Metadata/licence discovery
is NOT actual-content verification or native listening acceptance. The short
266918 recording is a candidate for a follow-up content/attribution check, not
proof that no licensed recording exists and not yet a shipped authentic cue.
If adapted, credit the author/title/Freesound source and CC BY 3.0, describe
edits, and retain the source hash and sample boundaries. Do not imply TfL or
the recorder endorses this mod. No account access or purchase was attempted.

Earlier Freesound leads 252288/265281/252289/267701 remain unverified, not approved
sources. No video/news audio was ripped. Offline byte/route tests are not a
native listen check; a later live listen needs fresh exclusive operator
coordination and current safety prerequisites. Closed #331 native handovers
provide no permission to restart or reuse fixtures for this issue.
