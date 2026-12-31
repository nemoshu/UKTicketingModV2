# Web Routes Specification (UK Ticketing Mod)

## Explanatory Note

**Area:** area 2 of the [specification programme](https://github.com/nemoshu/secretariat/blob/main/programmes/uk-ticketing-mod.md), designated by the developer on 15 December 2026: local server configuration, address and route map. **Edition:** ninth edition. It records in Appendix 2 that section 1(1A) to (1C) are met at `main` `80aedb9`, which ends for `main` the departure allowed by Appendix 1(2B); that departure continues for any other build until it is met there. It changes no requirement. The eighth edition inserted section 1(1A) to (1C), which give a second form of segment for an identifier that a segment could not otherwise name and protect a form issued before that form applied, changed the definition of "segment" in section 1(1) to refer to them, and added a departure to Appendix 1 and a row to Appendix 2. The seventh edition inserted section 3(8A), which states which route a POST request to `/admin/gateline-linkages/settings` is where a gateline linkage is named `settings`, recorded in Appendix 2 a departure from section 1(1) found at `main` `4c5dbf1`, in which the path parsers decoded a segment a second time and identifiers were trimmed, and a departure from section 3(4), (7) and (8), in which a card number or gateline linkage identifier that is also the last word of a longer route was read as that route, and their remedies, the last at `main` `838bee5`, and changed the Appendix 2 row for section 3 to rest on that check for the path parsers. The sixth edition recorded in Appendix 2 that section 1(3) to (5) and section 2(8A) to (8C) are met at `main` `cc61863`, which ends the departure allowed by Appendix 1(2A). The fifth edition inserted section 1(3) to (6), which bound the length of an identifier that a segment names, and section 2(8A) to (8C), which require the web server to accept a request for every route it generates for identifiers within those bounds, and added a departure to Appendix 1 and rows to Appendix 2. The fourth edition inserted section 3(1A), which lets a build serve a further route that another specification of the project, or an implementation plan that governs the work, requires of that build, changed sections 3(1) and 3(12) to refer to it, and added rows to Appendix 2. The third edition recast the opening words of section 2(10) and section 3(2) to (11), and paragraphs (a) and (b) of section 3(3), without changing any requirement. **Takes effect:** when laid. **Made by:** the Secretary of Programming, acting as the Infrastructure Secretary. **Verified against:** `main` at `5c0960a4e1f7efe906a950440cbd8c655b1e0801`; for the provisions the fourth edition inserted or changed, and the Appendix 2 rows it added, `main` at `1451a62`; for the provisions the fifth edition inserted, its Appendix 1 departure and its Appendix 2 rows, `main` at `9f390cf08839b47201b53359d4584ca60030c63a`; for the Appendix 2 row the sixth edition changed, `main` at `cc61863bcec0869d73837c09c91ad323f7ee8df3`; for section 3(8A) and the Appendix 2 rows the seventh edition inserted or changed, `main` at `838bee54f5404affa5d89fcfa170328ecf7d2324`; for the provisions the eighth edition inserted or changed and its Appendix 1 departure, `main` at `d6d85cd65b00b9a8d39065311bb4cb1c9318a8d3`; for the Appendix 2 row this edition changes, `main` at `80aedb945f1d1090dd9aac1c38be7135b4152014`.

This specification states where the web server listens, how its configuration file is read, and which routes it serves with which methods. It does not specify what a page shows or does: the Fare Finder, Back-office, Admin Back-office and Audience and Interaction Standards Orders specify that, with the configuration import specification (area 3) for the import workflow. Access to a route (sign-in, session and request checks) is governed by those Orders and is not specified here. The location of the world's ticketing directory and the stored formats are area 4. The content of the user manual is area 7.

Text in square brackets marked "Explanatory Note" explains and does not bind. A line beginning "Consumer:" names the code or check that uses or enforces the value before it, as section 3(4) of the Technical Specifications Act requires.

## Section 1 - Interpretation and application

(1) In this specification —

  "**route**" means the path of a request, from the leading `/`;

  "**segment**", written `{name}` in a route, means one non-empty part of the path between two `/` characters, or after the last, that still contains no `/` and is not blank after percent-decoding. Except as subsection (1A) provides, the decoded value is the identifier named;

  "**web configuration file**" means `web/config.json` in the world's ticketing directory. Consumer: `WorldTicketingDirectory.webConfigFile()`.

(1A) A segment whose decoded value begins with `~` names the identifier whose UTF-8 encoding, written in unpadded base64url (RFC 4648, section 5), is the rest of the decoded value. Such a segment meets subsection (1) only if the rest is that writing of a valid UTF-8 string that is not blank. It is never read as a literal part of a route: the route is identified from its literal parts and its number of segments first, and each segment is then read. This subsection does not apply to a segment that encodes several values, as subsection (4) describes. Consumers: the path parsers of `WebTicketingServlet`.

(1B) A route that the web server generates, in a link, a form or a redirect, must name an identifier in the form of subsection (1A) where the identifier contains `/`, is `.` or `..`, or begins with `~`. It may name any other identifier that is not blank in that form. This subsection does not apply to a segment that encodes several values. Consumer: `urlPart` in `WebTicketingServlet`.

(1C) A form that the web server generates for a route with one or more segments whose decoded values begin with `~` must include, for each such segment and in the order of the route, one field named `_segment` whose value is the decoded value of that segment. A POST request to a route with such a segment must be refused, with a message, and must change no stored data, unless its `_segment` fields are exactly those values, in that order, with none missing and none added.

  [Explanatory Note: without subsection (1A) no segment could name an identifier that contains `/`, or is `.` or `..`, although such identifiers can be stored. A segment in the form of subsection (1A) can carry any identifier that is not blank, in characters that a form submits unchanged, and once subsection (1B) applies no other segment begins with `~`. Before this edition took effect, a segment beginning with `~` named the identifier with the same text, so a link issued before then can name a different record, or none, after it. What a segment in that form names does not depend on the records stored. Subsection (1C) stops a form issued before then from changing data, because such a form has no `_segment` field, whether or not a record that it was issued for, or one with a similar identifier, still exists; a page reached by such a link shows the record that the segment now names. No stored identifier changes.]

(2) This specification applies to every target listed under `implemented` in `ci/targets.json`. The web server is in the shared module `common`; the start and stop of the server are in each target's `MinecraftWebServerLifecycle`.

(3) An identifier that a segment names must be no longer than —

  (a) 32,767 characters, where it is the configuration number of a device named by `{item}` in a `devices` route of section 3(6),

  (b) 250 characters, where it is the identifier of a fare data snapshot or of a fare data draft,

  (c) 187 bytes when encoded in UTF-8, where it is a card number, and

  (d) 256 UTF-16 code units, where it is any other identifier that the mod stores.

(4) Where a segment encodes several values, as `{item}` does for a fare data draft collection under section 3(10), subsection (3) applies to each value that is an identifier, and not to the segment.

(5) A submission of an administrator form that would store an identifier longer than its bound under subsection (3) must be refused, with a message to the administrator, and must change no stored data. The identifier must not be shortened or rewritten. Consumers: the creation and edit handlers of `WebTicketingServlet` and the services they call.

(6) For data used with `v0.1.0-alpha.1` (section 3(5) of the Technical Specifications Act), subsections (3) to (5) have these effects —

  (a) an identifier within its bound is unaffected,

  (b) no identifier is shortened or rewritten, and

  (c) a record whose identifier is longer than its bound stays stored and can be read, but a route that names it need not be served until the record is created again with an identifier within the bound.

  [Explanatory Note: the bound in subsection (3)(a) is the limit on configuration numbers entered in the game. Other identifiers are not entered in the game, and real operator identifiers are short. A snapshot or draft is stored in a file named by its identifier followed by `.json`, and a card in a file named by the Base64 encoding of its number followed by `.json`; the bounds in subsection (3)(b) and (c) are the longest identifiers whose file name fits the limit of 255 bytes that file systems commonly set. The mod only generates card numbers, of ten digits, when a card is issued; every other input of a card number refers to a card that is already stored, and is refused if there is none, so no other input can store a card number longer than its bound. A configuration number only contains characters that need no percent-encoding, so its route is no longer than the characters it holds. Other identifiers can contain any characters, and an identifier of 256 units is at most 2,304 bytes when percent-encoded. A fare data draft item is the Base64 encoding of its values. Import of identifiers is governed by the configuration import specification (area 3).]

## Section 2 - Web server configuration

(1) The web configuration file must be a JSON object with these fields —

| Field | JSON type | Permitted values |
|---|---|---|
| `schemaVersion` | number, whole | `1` |
| `enabled` | `true` or `false` | either |
| `host` | string | not blank |
| `port` | number, whole | 1 to 65535 |
| `basePath` | string | `/` |

  Consumers: `WebConfigRepository.load()`; the `WebConfig` constructor.

(2) Any other field in the file must be ignored.

(3) Where the web configuration file does not exist, the configuration must be `schemaVersion` 1, `enabled` true, `host` `127.0.0.1`, `port` 8765 and `basePath` `/`. Consumers: `WebConfig.defaults()`; the installed server smoke under section 6(3)(b) of the Infrastructure Specification.

  [Explanatory Note: the default binds the server to loopback only, so the pages are reachable only from the machine running the game server. Exposing them on another address is a choice for the server's operator, made in the web configuration file. The release notes state the default address.]

(4) Where the web configuration file exists but does not meet subsection (1), including where a field is missing or of another JSON type, it must be refused. The refusal must name the field. Consumer: `WebConfigRepository.load()`.

(5) The configuration must be read when the game server has started. A change to the file takes effect at the next start. Consumer: the `SERVER_STARTED` handler of `MinecraftWebServerLifecycle`.

(6) Where the configuration is refused, or the web server cannot listen on `host` and `port`, the web server must not start, the game server must continue, and the log must record that the web server did not start, with the reason. Consumer: `MinecraftWebServerLifecycle`.

(7) Where `enabled` is false, the web server must not start, and the log must record that it is disabled by configuration.

(8) Where `enabled` is true, the web server must listen on `host` and `port`, and on no other address or port, and serve the routes of section 3 from the root path. Consumer: `WebTicketingServer.start()`.

  [Explanatory Note: `basePath` is kept in the file so that a later edition can allow serving the pages below another path. The pages link to absolute routes, so no other value works at present.]

(8A) The web server must accept a request whose request line and header fields together are no more than 65,536 bytes. Consumer: `WebTicketingServer.start()`.

(8B) A route that the web server generates, in a link, a form or a redirect, for identifiers within their bounds under section 1(3) must be no more than 49,152 bytes after percent-encoding.

(8C) A request that the web server does not accept because of its size must change no stored data.

  [Explanatory Note: subsection (8B) leaves 16,384 bytes of the limit in subsection (8A) for the method, the protocol version and the header fields of an ordinary request. The longest route generated within the bounds is a device route of section 3(6), at about 32,800 bytes. The default limit of the server library, 8,192 bytes, does not meet subsection (8A).]

(9) The web server must stop when the game server stops. Consumer: the `SERVER_STOPPING` handler of `MinecraftWebServerLifecycle`.

(10) For a web configuration file used with `v0.1.0-alpha.1` (section 3(5) of the Technical Specifications Act), a file that meets subsection (1) can be used unchanged, and a file that `v0.1.0-alpha.1` read but that does not meet subsection (1) is refused under subsection (4) and must be corrected by the server's operator. No migration is provided, because the mod does not write the web configuration file.

  [Explanatory Note: `v0.1.0-alpha.1` read a missing or non-boolean `enabled` as false and silently left the server off, read a quoted `port` as a number, and truncated a fractional `port`; #22 replaced those readings with refusal. It also accepted any `basePath` beginning with `/`, but with any value other than `/` every page after the first linked outside it, so no such file gave a working site; #23 refuses it.]

## Section 3 - Route map

(1) The web server must serve each route in subsections (2) to (11) for the methods shown, and no other route except under subsection (1A). A route in the tables is exact unless it contains a segment.

(1A) A build must also serve a further route that another specification of the project requires of that build, or that an implementation plan requires of it while the plan governs the work concerned. It must serve that route only for the methods, and only during the period, that the specification or plan states. Subsections (12) to (14) apply to the routes of that build.

  [Explanatory Note: a feature that has not been released can add routes to its own build. The same game version can have another build that does not serve them, and for that build such a route is unlisted under subsection (12).]

(2) The public routes, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/` | yes | |
| `/fare-finder` | yes | |
| `/fare-finder/single` | yes | |
| `/fare-finder/caps-and-travelcards` | yes | |
| `/fare-finder/bus-and-tram` | yes | |
| `/fare-finder/caps` | redirect to `/fare-finder/caps-and-travelcards` | |
| `/fare-finder/travelcards` | redirect to `/fare-finder/caps-and-travelcards` | |

(2A) `/fare-finder/caps-and-travelcards` must serve the page of cap and Travelcard prices, and `/fare-finder/bus-and-tram` the page of bus and tram fares. A redirect from `/fare-finder/caps` or `/fare-finder/travelcards` must leave out the query of the request.

  [Explanatory Note: the first edition served cap prices and Travelcard prices as separate pages, at `/fare-finder/caps` and `/fare-finder/travelcards`. The redirects keep links to those pages working. A query is left out because the combined page asks for different choices. The Orders named in the introduction govern what the pages show.]

(3) The routes for the user manual and static resources, with the methods for which each is served, are those in the following table, and those routes must —

| Route | GET | POST |
|---|---|---|
| `/manual` | redirect to `/manual/` | |
| `/manual/` | yes | |
| `/manual/style.css` | yes | |
| `/manual/manual.js` | yes | |
| `/static/{name}` | yes | |

  (a) for `/manual/`, `/manual/style.css` and `/manual/manual.js`, return `index.html`, `style.css` and `manual.js` from the packaged resource root `/assets/uk-ticketing-mod/web/manual/` and serve no other file under that root, and

  (b) for `/static/{name}`, where `{name}` consists only of letters, digits, `_`, `.` and `-`, return the file `{name}` from the packaged resource root `/assets/uk-ticketing-mod/web/static/`, serving a name ending `.css` as `text/css; charset=UTF-8`, one ending `.js` as `application/javascript; charset=UTF-8` and any other as `application/octet-stream`.

  Consumers: for paragraph (a), `MANUAL_ROOT` in `WebTicketingServlet`; for paragraph (b), `STATIC_ROOT` and `staticResource` in `WebTicketingServlet`.

(4) The customer routes, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/customer` | yes | |
| `/customer/login` | yes | yes |
| `/customer/register` | yes | yes |
| `/customer/logout` | | yes |
| `/customer/cards` | yes | |
| `/customer/cards/associate` | | yes |
| `/customer/cards/{card}` | yes | |
| `/customer/cards/{card}/history` | yes | |
| `/customer/cards/{card}/top-up` | yes | yes |
| `/customer/cards/{card}/travelcards` | yes | yes |

(5) The routes for administrator sign-in, the administrator home and administrator accounts, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/admin` | yes | |
| `/admin/login` | yes | yes |
| `/admin/logout` | | yes |
| `/admin/accounts` | yes | yes |
| `/admin/accounts/new` | yes | |
| `/admin/accounts/{account}` | yes | |
| `/admin/accounts/{account}/credentials` | | yes |
| `/admin/accounts/{account}/disable` | yes | yes |
| `/admin/accounts/{account}/enable` | yes | yes |

(6) For each `{catalogue}` of `travelcards`, `concessions`, `bus-routes`, `tram-stops` and `devices`, the administrator catalogue routes, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/admin/{catalogue}` | yes | yes |
| `/admin/{catalogue}/{item}/delete` | yes | yes |

(7) The administrator routes for cards and customers, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/admin/cards` | yes | |
| `/admin/cards/{card}` | yes | |
| `/admin/cards/{card}/history` | yes | |
| `/admin/cards/{card}/disable` | yes | yes |
| `/admin/cards/{card}/refund` | | yes |
| `/admin/cards/{card}/concession` | | yes |
| `/admin/customers` | yes | |

(8) The administrator routes for configuration and gateline linkages, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/admin/configuration/export` | yes | yes |
| `/admin/configuration/export.json` | redirect to `/admin/configuration/export` | |
| `/admin/configuration/import` | yes | yes |
| `/admin/gateline-linkages` | yes | yes |
| `/admin/gateline-linkages/settings` | | yes |
| `/admin/gateline-linkages/{linkage}` | | yes |
| `/admin/gateline-linkages/{linkage}/edit` | yes | |
| `/admin/gateline-linkages/{linkage}/delete` | yes | yes |

  [Explanatory Note: the configuration import specification (area 3) gives the meaning of each request to `/admin/configuration/import`.]

(8A) A POST request to `/admin/gateline-linkages/settings` —

  (a) is a request to `/admin/gateline-linkages/{linkage}` for the linkage named `settings`, where it has one or more of the fields `railStationId`, `tramStopId` and `enabled` and does not have the field `absorptionWindowSeconds`,

  (b) must be refused with a message, and change nothing, where it has the field `absorptionWindowSeconds` and one or more of those fields, and

  (c) is otherwise a request to `/admin/gateline-linkages/settings`.

  Consumer: `WebTicketingServlet.postAdminGatelineSettings`.

  [Explanatory Note: a request has a field where it names the field, even with an empty value. The form for a linkage and the form for the exit absorption window have no field in common.]

(9) The fare data routes, with the methods for which each is served, are —

| Route | GET | POST |
|---|---|---|
| `/admin/fare-data` | yes | |
| `/admin/fare-data/drafts` | | yes |
| `/admin/fare-data/drafts/{draft}` | yes | |
| `/admin/fare-data/drafts/{draft}/publish` | | yes |
| `/admin/fare-data/drafts/{draft}/preview` | yes | |
| `/admin/fare-data/drafts/{draft}/mjt-policy` | yes | yes |
| `/admin/fare-data/drafts/{draft}/route-generation-policy` | yes | yes |
| `/admin/fare-data/drafts/{draft}/surface-fares/policy` | | yes |
| `/admin/fare-data/snapshots/{snapshot}/withdraw` | yes | yes |
| `/admin/fare-data/{snapshot}/route-catalogue.json` | yes | |

(10) For each fare data draft `{collection}` in the table, the routes `/admin/fare-data/drafts/{draft}/{collection}` (the collection), `…/{collection}/{item}` (an item) and `…/{collection}/{item}/delete` (deletion) must be served for the methods marked —

| `{collection}` | Collection GET | Collection POST | Item GET | Deletion GET | Deletion POST |
|---|---|---|---|---|---|
| `stations` | yes | yes | yes | yes | yes |
| `station-groups` | yes | yes | yes | yes | yes |
| `network-nodes` | yes | yes | yes | yes | yes |
| `network-links` | yes | yes | | | |
| `osi-links` | yes | yes | yes | yes | yes |
| `fare-scales` | yes | yes | yes | yes | yes |
| `fare-scale-rules` | | yes | yes | yes | yes |
| `fare-table` | yes | yes | yes | yes | yes |
| `station-pair-fares` | yes | yes | yes | yes | yes |
| `route-descriptions` | yes | yes | yes | yes | yes |
| `route-candidates` | yes | yes | yes | yes | yes |
| `route-pricing` | yes | yes | yes | yes | yes |
| `cap-identities` | yes | yes | | | |
| `cap-levels` | yes | yes | yes | yes | yes |
| `public-holidays` | yes | yes | | yes | yes |
| `entry-charges` | yes | yes | yes | yes | yes |
| `no-entry-exit-charges` | yes | yes | yes | yes | yes |
| `surface-fares` | yes | yes | yes | yes | yes |
| `mjt-overrides` | yes | yes | | yes | yes |
| `mjt-extra-chunks` | yes | yes | | yes | yes |

(11) Where `{g}` and `{r}` are segments that Java's `Integer.parseInt` reads as a whole number of 0 or more, the routes for the evidence of a route candidate, below the base `/admin/fare-data/drafts/{draft}/route-candidates/{candidate}/evidence`, must be served as follows —

| Route below the base | GET | POST |
|---|---|---|
| (the base itself) | yes | |
| `/groups` | | yes |
| `/requirements` | | yes |
| `/groups/{g}` | yes | |
| `/groups/{g}/delete` | yes | yes |
| `/groups/{g}/requirements/{r}` | yes | |
| `/groups/{g}/requirements/{r}/delete` | yes | yes |

(12) A GET or POST request for a route not served under subsections (2) to (11) or (1A), or for a route whose segment does not meet section 1(1), must change no stored data and must receive 404 Not Found, except as subsection (12A) permits.

(12A) Where such a route begins `/admin/` or `/customer/` and the request has no valid session, whether it receives 404 Not Found or a redirect to `/admin/login` or `/customer/login` respectively is left to the implementer (section 3(2) of the Technical Specifications Act). Either response must change no stored data.

  [Explanatory Note: some families check the session before reading the rest of the route, so an unknown route there is sent to sign in first.]

(13) A redirect must be a 303 See Other whose `Location` is the target route. Consumer: `redirect` in `WebTicketingServlet`.

(14) The response to a method other than GET, HEAD and POST is left to the implementer, provided that it changes no stored data.

  [Explanatory Note: a HEAD request is answered as a GET without a body by the servlet container.]

## Appendix 1 - Conformity of existing work

(1) Existing work must conform to section 3(2) and (2A) by the end of 8 January 2027, and to section 1(5), section 2(8A) and section 1(1A) to (1C) by the end of 14 January 2027. It must conform to every other requirement of this specification when the requirement takes effect.

(2) This departure is allowed for each of the four routes until a change that serves that route as section 3(2) requires is merged, and in any case no later than the end of 8 January 2027 (section 9(3) of the Technical Specifications Act) —

| Matter | Allowance |
|---|---|
| Provisions affected | Section 3(2) and (2A) |
| Revision | `main` at `05221a9eff278382b2ba68e993f9597dd7113d70`, and later revisions so far as they serve the same routes |
| Departure | `/fare-finder/caps` and `/fare-finder/travelcards` may each serve its own page instead of a redirect, and `/fare-finder/caps-and-travelcards` and `/fare-finder/bus-and-tram` may receive 404 Not Found |
| Who must remedy it | The Implementation Secretary |
| Work required | Serve the two new pages and the two redirects, and point the links of the Fare Finder at the new pages. The combined page and the redirects must be merged in the same change |
| Evidence required | A test that requests each of the four routes from a running web server and checks its status, and its `Location` where it is a redirect; and the assessment under section 7(4) of the Technical Specifications Act on the pull request |

(2A) This departure is allowed until a change that meets section 1(5) and section 2(8A) is merged, and in any case no later than the end of 14 January 2027 (section 9(3) of the Technical Specifications Act) —

| Matter | Allowance |
|---|---|
| Provisions affected | Section 1(5) and section 2(8A) |
| Revision | `main` at `9f390cf08839b47201b53359d4584ca60030c63a`, and later revisions so far as they keep the same connector and creation handlers |
| Departure | The web server keeps the server library's default limit of 8,192 bytes for the request line and header fields, and administrator forms store identifiers of any length that is not blank |
| Who must remedy it | The Implementation Secretary |
| Work required | Set the limit in section 2(8A) on the connector, and refuse an identifier over its bound in every administrator form that stores one, as section 1(5) requires |
| Evidence required | A test that requests a device route for a configuration number of 32,767 characters from a running web server and receives the page; a test of each refusal under section 1(5) that compares the stored data before and after; and the assessment under section 7(4) of the Technical Specifications Act on the pull request |

(2B) This departure is allowed for each build until a change that makes that build meet section 1(1A) to (1C), for every route it serves under section 3, including section 3(1A), is merged into the branch from which the build is made, and in any case no later than the end of 14 January 2027 (section 9(3) of the Technical Specifications Act) —

| Matter | Allowance |
|---|---|
| Provisions affected | Section 1(1A) to (1C) |
| Revision | `main` at `d6d85cd65b00b9a8d39065311bb4cb1c9318a8d3`, every other build to which this specification applies, and later revisions of each so far as they keep the same generation and reading of segments, or another generation that this edition does not provide for |
| Departure | The web server percent-encodes every identifier in a route it generates, and reads every segment as the identifier with the same text, so that a record whose identifier contains `/`, or is `.` or `..`, cannot be reached by its route |
| Who must remedy it | The Implementation Secretary |
| Work required | Generate and read segments as section 1(1A) and (1B) require, and include and check the identifier in forms as section 1(1C) requires |
| Evidence required | A test, through a running web server, that reaches by its generated routes a record whose identifier contains `/`, is `.`, is `..`, or begins with `~`, alongside a record whose identifier is the text of another's segment, including on a route with two such segments; that a segment in the form of section 1(1A) whose identifier is a literal part of a route, such as `delete`, names that identifier and not that operation; that receives 404 Not Found for a segment beginning with `~` whose rest is not the writing required by section 1(1A) or names a blank identifier; that refuses a POST request under section 1(1C), including a confirmation, with `_segment` fields missing, added, different or out of order, or from a form issued before the change, including where a record it named has since been removed, and compares the stored data before and after; and the assessment under section 7(4) of the Technical Specifications Act on the pull request |

(3) No other departure is allowed.

  [Explanatory Note: `v0.1.0-alpha.1` was released before this edition, so section 9(1) of the Technical Specifications Act applies to it.]

## Appendix 2 - Assessment status

| Provisions | Evidence at `00820785dbe66f9e966181a92e9c99e99b8fbf3e` |
|---|---|
| Section 2(1)–(4) and (10) | **Inspection** of `WebConfig` and `WebConfigRepository`. **Result of performing the check:** `WebConfigRepositoryTest`, eight cases, in build matrix run 50110807450 on #23, the tree merged as `0082078`. Each refused and accepted case of the table on #22 was also run directly against Gson 2.10.1 |
| Section 2(3) | **Result of performing the check:** the installed server smoke, first boot, in the same run, for each target |
| Section 2(5)–(9) | **Inspection** of `WebTicketingServer` and `MinecraftWebServerLifecycle` in each of the four targets, which are the same in the provisions concerned. The started case is also shown by the smoke's log line `UK Ticketing web server listening at http://127.0.0.1:8765/` |
| Section 1(1A)–(1C) | **Result of performing the check:** conforms at `main` `80aedb9`. At `d6d85cd` a gateline linkage `A/B` created by the administrator form was listed with a link to `/admin/gateline-linkages/A%2FB/edit`, which received 404 Not Found, and the generated links for linkages `.` and `..` received 404 Not Found once normalised as URIs. #88, merged as `80aedb9`, generates and reads segments through `RouteSegments`: `part` uses the form of section 1(1A) for an identifier that begins with `~`, contains `/`, or is `.` or `..`; `identifier` accepts a segment beginning with `~` only where it is the exact writing of a non-blank identifier, and is called only once the literal parts of the route are matched; `bindForms` adds the `_segment` fields to every generated form; and a POST request whose fields do not match is refused after the route, account and request token are checked and before any stored data, including the session, changes. `ManagedIdentifierRoutesTest` and `DraftIdentifierRoutesTest` follow the generated links for identifiers that include `A/B`, `.`, `..`, `~QS9C`, `~x`, the text `A%2FB`, `delete` and `settings` through each path parser, with an identifier equal to another's segment alongside; check that a segment in that form whose identifier is `delete` or `settings` names that linkage; receive 404 Not Found for malformed and blank segments in that form; and refuse, with every stored file including the session unchanged, an edit, a removal confirmation and a customer instruction from a form issued before the change, including after the record it was issued for has been removed, and a submission on a route with a draft and a station that each require a field where the fields are missing, added, substituted or out of order. They passed in build matrix run 52924017805 on the reviewed head `88243e9d`, whose tree is the merged tree. One or more of them failed in each of six changes made one at a time by the Infrastructure Secretary (`~`, `/`, or `.` and `..` not encoded; a segment that is not the exact writing accepted; the fields compared without order; the refusal removed), and in the same refusal change made by the Architecture Secretary. The Implementation Secretary also checked, on both packaged dependency sets at `88243e9d`, that the 34 generated edit and removal links for 17 linkages each reach their record, that device routes for configuration numbers `.`, `..` and one of 32,767 characters are reached and removed separately, and that 40 submissions of earlier forms, with the record now named present or absent, each changed no stored file |
| Section 3(2) and (2A) | **Not yet implemented.** Appendix 1 allows the departure. The rows for `/`, `/fare-finder` and `/fare-finder/single` are unchanged and were assessed with the rest of section 3 |
| Section 3, except as above | **Inspection** of `doGet`, `doPost` and the path parsers of `WebTicketingServlet`. The tables were compiled from the parsers' literal segments by a script and checked against each dispatch branch. **Result of performing the check:** for `/`, `/admin/login` and the manual routes, the smoke's first boot; for the identifiers that the path parsers read from segments, and for card numbers and gateline linkage identifiers that are also route words, the check recorded for section 1(1) |
| Section 1(1), section 3(4), (7) and (8) for card numbers and gateline linkage identifiers that are also route words, and section 3(8A) | **Result of performing the check:** conforms at `main` `838bee5`. At `4c5dbf1` the path parsers decoded each segment again with `URLDecoder` after the server library had decoded the path, so that `+` became a space and a literal `%` could not be read, and identifiers were trimmed, by the path parsers and by the services that find the record: a route for one record could select or change another, and a route for an identifier containing `+` or `%` could not reach its record. At `8315783` a card number or gateline linkage identifier that is also the last word of a longer route (`history`, `disable`, `top-up`, `travelcards`, `delete` or `settings`) was read as that route, so its own route could not be reached. The inspection recorded for section 3 had found neither. #83, merged as `48a869d`, decodes each segment once and keeps fare data identifiers as stored. `DraftIdentifierRoutesTest` follows the links the web server generates for 13 identifiers, among them pairs that differ only by spaces at either end, by `+` and a space, or by `%2C` and a comma, and identifiers containing `%`, a non-ASCII character, `;`, brackets and `|`, through each of the five path parsers (`pathId`, `draftStationPath`, `draftStationGroupPath`, `draftEditorItemPath` and `draftRouteEvidenceEditorPath`), and checks that each response shows the record named and not its neighbour; requests for missing and blank station identifiers leave every stored file, including the administrator session, unchanged. It passed in build matrix run 52907783837 on the reviewed head `e636d182`, whose tree is the merged tree, and failed when a second decode was put back in `pathId`, and when trimming was put back in `draftEditorItemPath`. #84, merged as `8315783`, keeps gateline linkage, Travelcard product and concession class identifiers as stored, and refuses a device, bus route or tram stop removal route whose identifier has spaces at either end. The first four cases of `ManagedIdentifierRoutesTest` check that a padded linkage route edits the padded linkage and not its neighbour, that padded device, bus route and tram stop removal routes receive 404 Not Found and remove nothing, and that padded concession class and Travelcard removal routes remove only the record named. They passed in build matrix run 52909075756 on the reviewed head `62077248`, whose tree is the merged tree. #86, merged as `838bee5`, keeps card numbers as stored in each card route and reads a whole card number or linkage identifier before any route word, and applies section 3(8A). The other four cases of `ManagedIdentifierRoutesTest` check that the summary, history, refund, concession and disablement routes and their retries act on the card named and not its neighbour, that customer links and forms encode the number once, that cards numbered `history`, `disable`, `top-up`, `travelcards` and `associate` reach their own summary and history, and that linkages named `delete` and `settings` can be edited, are removed only on separate confirmation, and are not confused with the exit absorption window; a request to `/admin/gateline-linkages/settings` with fields of both kinds is refused and changes nothing. They passed in build matrix run 52910630815 on the reviewed head `1cacac42`, whose tree is the merged tree. In each of three changes made one at a time, one of these cases failed: the card summary lookup trimmed again, route words were read before the whole card number, and the refusal of a request with fields of both kinds was removed. The Implementation Secretary also ran every combination of the four fields of section 3(8A), each absent, empty or valid, with and without a linkage named `settings`, on both packaged dependency sets at `1cacac42`: each of the 162 requests was treated as section 3(8A) states, and each refused request left every stored file unchanged. The negative controls were run by the Infrastructure Secretary |
| Section 1(3)–(5) and section 2(8A)–(8C) | **Result of performing the check:** conforms at `main` `cc61863`, which ends the departure allowed by Appendix 1(2A). #75, merged as `cc61863`, sets the request header size of the connector to 65,536 bytes in `WebTicketingServer.createServer`, which `WebTicketingServer.start()` calls, and refuses an identifier over its bound in each administrator submission that stores one. `WebTicketingServletSessionRouteTest` submits 34 over-bound fields on 25 administrator routes, checks that each receives 400 Bad Request with a message on the limit and that every stored file, including the administrator session, is unchanged, and checks that a corrected submission succeeds and renews the session. It passed in build matrix run 52880425438 on the reviewed head `7b378c4e`, whose change is the change merged. The Implementation Secretary also requested a device route with a configuration number of 32,767 characters (32,789 bytes) from a running web server: the deletion confirmation was served and a confirmed deletion removed that record. The Implementation Secretary also sent signed-in requests over loopback to the build at `7b378c4e`, with one padding header: each request of 65,535 to 65,540 bytes, counting the final empty line, received 200 OK, and a request of 66,000 bytes received 431 Request Header Fields Too Large with every stored file, including the administrator session, unchanged |
| Section 1(6) | **Result of performing the check:** the Implementation Secretary matched the four jars and the published example of `v0.1.0-alpha.1` against the release, and checked the migrated bundle and the dated example at `9f390cf`. Every identifier is 43 UTF-16 code units or fewer. The only strings longer than 256 units are two explanatory passages in the network report, which are not identifiers. The check makes no assumption about identifiers chosen in existing worlds, which subsection (6)(c) covers |
| Section 3(1A) | **Inspection** of `main` at `1451a62`: no further route is served, so nothing on `main` relies on it |
| Section 3(12), stored data | **Result of performing the check:** conforms at `main` `1451a62`. At `5aa6f9cd` a request with a valid administrator session for an unlisted route below an existing fare data draft received 404 Not Found but updated the session's stored `lastSeenAt`; a session record is stored data. #52, merged as `1451a62`, recognises the route and method before a session is renewed. `WebTicketingServletSessionRouteTest` compares the stored session bytes before and after unlisted requests and passed in build matrix run 51989565660 on the reviewed head, whose tree is the merged tree |

## Appendix 3 - Source map

Links are pinned to `00820785dbe66f9e966181a92e9c99e99b8fbf3e`.

| Provision | Source |
|---|---|
| Section 1 | [`WorldTicketingDirectory.java`](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/WorldTicketingDirectory.java) |
| Section 2 | [`WebConfig.java`](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebConfig.java), [`WebConfigRepository.java`](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebConfigRepository.java), [`WebTicketingServer.java`](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServer.java), [`MinecraftWebServerLifecycle.java` (mc-1.20.1)](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/mc-1.20.1/src/main/java/uk/co/nemoshu/uk_ticketing_mod/minecraft/web/MinecraftWebServerLifecycle.java); each other target has the same file under its own `mod/mc-<version>/` |
| Section 3 | [`WebTicketingServlet.java`](https://github.com/nemoshu/UKTicketingModV2/blob/00820785dbe66f9e966181a92e9c99e99b8fbf3e/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServlet.java) |
