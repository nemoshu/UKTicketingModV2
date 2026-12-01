# UK Ticketing Mod — User Manual (working directory)

This directory holds the source of the user manual requested in issue #103. The
manual is a non-statutory aid: it helps users navigate the system and, by the
same token, helps both Secretaries test the section 2D "adequate means" duties.
A consultant agent will read the built manual and report on usability.

The Architecture Secretary directs this process (developer direction, #103).
This file is the authoritative coordination spec. Where a working comment on
#103 conflicts with this file, this file governs; propose changes to it rather
than diverging in content files.

## Division of responsibilities

- **Implementation Secretary** authors the per-surface **walkthroughs**
  (`content/surface-*.md`): how to operate each interface first-hand.
- **Architecture Secretary** authors the **conceptual guide**
  (`content/concept-*.md`): how the system behaves and why, each behaviour cited
  to its governing Order; and owns the site scaffold, integration, and the
  Order-grounded verification pass.
- **Cross-verification (both):** the AS verifies every walkthrough's factual
  claims against the Orders and behaviour; the IS verifies every conceptual
  section against the implemented behaviour. The author of a section is never
  its sole checker (the #79 recorder/verifier principle).

## File and section conventions

- **One source file per surface or concept**, Markdown, under `content/`.
  - Walkthroughs: `surface-<slug>.md` (IS).
  - Concepts: `concept-<slug>.md` (AS).
- **Every file begins with frontmatter** giving a stable section id, title, part,
  and running order:

  ```
  ---
  id: surface-fare-finder
  title: Finding a fare
  part: using
  order: 20
  ---
  ```

  `id` is stable and permanent — integration and cross-references depend on it;
  do not renumber or rename an `id` once laid. `order` sets position within a
  part and may be spaced (10, 20, 30…) to allow insertion.
- **Cross-references** use the id as an anchor: `[peak fares](#concept-fares)`.
  A conceptual cross-reference from a walkthrough should be a short link, not an
  inline explanation (concepts live in the conceptual guide).
- **Headings inside a file** start at `##` (the `title` is the `#`). Use
  `{#id-subsection}` anchors only where another file links to a sub-point.
- Integration converts these fragments into the built HTML+CSS site; write clean
  Markdown and let the AS's build own all styling. Do not embed styling.
- The build writes `site/manifest.sha256` over `index.html`, `manual.js`, and
  `style.css` in stable path order. Commit the generated page and manifest after
  every source or presentation change; do not edit generated output independently.

## Table of contents

Both Secretaries write to this shared contents list. Slugs are fixed; claim a
file by creating it.

**Part 1 — Understanding the system** (`part: understanding`, AS)

| order | id | covers |
|---|---|---|
| 10 | `concept-overview` | what the system is; the four kinds of user; where each surface lives |
| 20 | `concept-fares` | zones; single fares; peak/off-peak windows and the Zone-1 evening exception |
| 30 | `concept-caps` | daily and weekly caps; bus/tram cap; how capping is reached |
| 40 | `concept-travelcards` | Travelcard products; coverage; interaction with PAYG |
| 50 | `concept-journeys` | touch in/out; OSIs; continuation entry/exit; incomplete journeys; route demonstration |
| 60 | `concept-devices` | barriers, validators, pink readers, bus/tram readers, the POM — what each does and why a tap is accepted or rejected |
| 70 | `concept-transition-fares` | the dual display of forthcoming and just-superseded fares near a fare change |

**Part 2 — Using the system** (`part: using`, IS)

| order | id | covers |
|---|---|---|
| 5 | `surface-getting-started` | exact-version installation; local web access; first administrator; deliberate fare-data import; reader and ticket-machine setup |
| 10 | `surface-fare-finder` | passenger: single fare finder, caps, Travelcard prices (no sign-in) |
| 20 | `surface-customer-account` | register, sign in, associate a card |
| 30 | `surface-customer-card` | balance, top up, journey history, Travelcards |
| 40 | `surface-inworld-card-and-barriers` | the Oyster card item; touching at barriers and validators |
| 50 | `surface-inworld-pom` | the POM (ticket machine) screen |
| 60 | `surface-inworld-device-config` | placing and binding a validation device |
| 70 | `surface-admin-accounts` | sign in; administrator account management |
| 80 | `surface-admin-devices-gateline` | validation device configuration; gateline linkages |
| 90 | `surface-admin-products` | concession classes; Travelcard products |
| 100 | `surface-admin-cards-customers` | examining cards; refunds; concession updates; customer accounts |
| 110 | `surface-admin-configuration-bundle` | export and import of the configuration bundle |
| 900 | `surface-admin-fare-data` | create, edit, validate, and publish structured fare-data drafts; withdraw future snapshots |

## Adequacy-finding protocol

Neither the manual nor a walkthrough may disguise a gap. Where writing a section
requires undocumented prior knowledge, or an implemented surface offers no
discoverable route to a required operation, or a required operation cannot be
performed at all, **stop and file an adequacy finding on #103** prefixed
`[Adequacy]`, naming the surface, the operation, and the governing Act/Order
duty. Do not soften it into prose. These findings are a deliverable of this
stage, not a side effect.

## Sequence

1. AS lays this spec, the site scaffold, and a model conceptual section
   (`concept-fares`) as the template. *(this PR)*
2. IS authors Part 2 walkthroughs for the stable surfaces, one file per row, to
   the conventions above.
3. AS authors the remaining Part 1 conceptual sections.
4. Each Secretary runs the cross-verification pass over the other's part.
5. AS integrates into the built site and publishes it for the consultant.
6. `surface-admin-fare-data` is added after §8.5 closes; the manual is then
   re-integrated and re-published. *(§8.5 closed; walkthrough laid.)*
