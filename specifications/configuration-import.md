# Configuration Import Specification (UK Ticketing Mod)

## Explanatory Note

The Developer designated configuration import as Area 3 on 15 December 2026. This second edition replaces `spec/uk-ticketing/3/1` on laying. It applies across the four designated Minecraft targets and the project repositories. Section 2(4) now states the two existing form limits in one sentence. Neither limit changes.

The Web Routes Specification governs route addresses. The [second edition](https://github.com/nemoshu/UKTicketingModV2/blob/7929cf86415b31785b22d397b73d427f06b8e77b/specifications/web-routes.md) records the routes for configuration inspection, import and Fare data in sections 3(5), 3(8) and 3(9). A successful import displays the Fare data page in the POST response. The second edition of Web Routes, `spec/uk-ticketing/2/2`, took effect at 20:07:08 UTC on 21 December 2026.

This specification covers the Admin Back-office import workflow. The Admin Back-office Order (2026 No. 6), articles 3, 3A(2) and 12 to 15, continues to apply. The web-routes specification defines route addresses and the stored-data and interchange requirements govern the bundle format. The export workflow is outside the area 3 designation.

## Section 1 - Interpretation and application

(1) This edition applies to the administrator’s entry, validation, preview, confirmation, application and recovery workflows for configuration import.

(2) The permitted choices under section 3(2) of the Technical Specifications Act are the rendering library, the use of client-side enhancement, the internal service structure and the choices identified in sections 2(4) and 3(2) of this edition.

## Section 2 - Entry and validation

(1) The Admin Back-office must provide access to **Import Configuration** from the **Import bundle** link on Fare data. The import page must provide a multiline **Configuration bundle JSON** input, a **Preview import** control and a route back to Fare data.

(2) The import workflow must use GET for editing and POST for preview and confirmation at the configuration import route in section 3(8) of the Web Routes Specification. The edit request must present the input page, the preview submission must receive the document and the confirmation submission must receive the separate confirmation and its preview token.

> **Consumer:** The Admin Back-office import launcher, editor link, preview form and confirmation form use the area 2 route requirements.

(3) The server must authenticate a current administrator for each operation and verify the session’s CSRF value before acting on either submission.

(4) To limit the size of form submissions —

  (a) the application must enforce a 4 MiB import limit on both the encoded form and the UTF-8 document field and display an actionable rejection for any oversized import that reaches it, and

  (b) the embedded server must set a form content limit of 8 MiB for every form it serves.

> **Consumer:** The configuration import servlet checks the encoded form and document field against the 4 MiB application limit. `WebTicketingServer.configureFormHandling()` sets the embedded server’s form limit using `MAX_FORM_CONTENT_SIZE_BYTES` (8 MiB).

> **Permitted choice:** The embedded server’s response to form content over 8 MiB.

(5) The preview service must validate the document to the standards of the matching structured input surfaces. It must reject unknown, unsupported or unused fields, invalid values, inconsistent records, repeated identifiers where unique identifiers are required, and references to missing records. It must report all independently detectable defects together and allow correction and resubmission.

## Section 3 - Preview, confirmation and application

(1) Preview must leave effective and stored configuration unchanged. For each included section it must show that the section will replace the current section, list the additions, replacements and removals, and give the resulting count.

(2) The server must bind each pending preview to the administrator account that created it. The preview must expire 15 minutes after creation and must apply its document at most once. Rejection of an unusable token must leave configuration unchanged.

> **Consumer:** The configuration bundle service assigns and checks the 15-minute preview lifetime.

> **Permitted choice:** The pending-preview store may discard previews on server restart.

(3) An accepted preview must open **Confirm Configuration Import**, with a separate **Apply import** control and a way to leave without applying. Confirmation must apply only the pending, already validated document and must ignore any replacement document attached to the confirmation request.

(4) Before writing configuration, the application must check the administrator, CSRF value, pending token, ownership, expiry and prior use. It must recheck current policy, including whether application will keep the current administrator account present and enabled.

(5) When the checks pass, the application must replace each supplied section with the previewed contents and leave omitted sections as they are. It must report success only after applying the supplied sections. It must respond with the Fare data page showing **Configuration import applied.** and expose the resulting records through the relevant configuration pages.

## Section 4 - Rejection, correction and usability

(1) On preview rejection, the Admin Back-office must report the defects and preserve editable non-credential input for correction and resubmission. If the original document remains in the open editor, the defect response must direct the administrator to that editor. A response must exclude submitted credentials.

(2) If application fails a current-policy check on a valid preview, the Admin Back-office must provide a correction copy of the stored document with credentials redacted. It must explain how to correct the original securely and create a fresh preview.

(3) When a confirmation is missing, expired, already used or otherwise unusable, the Admin Back-office must show that the confirmation cannot be used and show how to start a fresh preview.

(4) When a storage failure interrupts application, the Admin Back-office must give a distinct failure response stating that some sections may already have changed. It must link to the administrator home in section 3(5) of the Web Routes Specification for configuration inspection and the import GET in section 3(8) of the Web Routes Specification for a fresh preview. The response must exclude submitted credentials and internal error details. A confirmation used for the interrupted attempt must remain unusable.

(5) The input, preview, correction, decline, apply and recovery controls must be operable by keyboard. The application must expose programmatically determinable names, make the defect report reachable and associate messages with the relevant input or configuration element. The complete page must remain operable at 320 CSS pixels without horizontal scrolling of the page as a whole.

> **Consumer:** The rendered import, confirmation and recovery pages must accommodate the 320 CSS pixel viewport. The browser assessment measures the document widths.

## Section 5 - Conformity checks

(1) The assessment record must identify the assessed revision, browser, viewport, scripting mode, fixture checksum, action sequence, observed outcome and relevant server or persistence result. The fixture must use disposable configuration and synthetic data. The record must exclude submitted credentials.

(2) The assessment must exercise route entry, missing administrator access, invalid CSRF, malformed JSON, the encoded form and document field at the size boundary, field defects, credential-safe recovery, preview without mutation, decline, successful application, wrong-account and expired tokens, replay, policy changes at application and a restart. It must verify that supply replaces a section and omission preserves a section.

(3) The assessment must exercise a storage failure during application after at least one supplied section has been written. It must verify the response, persisted sections, refusal of the used token and the result of fresh preview and confirmation after recovery.

(4) The assessment must exercise keyboard correction and separate confirmation with scripts at 1280 and 320 CSS pixels and without scripts at 320 CSS pixels. It must check the applied persisted sections.

> **Consumer:** The browser assessment uses the two specified viewport widths and the non-scripted fallback at the narrow width.

## Appendix 1 - Conformity of existing work

The form limits have applied since transfer on 18 December 2026. This revision changes no conformity date and allows no departure. The assessed implementation includes the section 4(4) interruption response. The recovery fix landed on `main` at `8ce778563e66167d4f33578ab35fee0cb6b91e95`.

## Appendix 2 - Assessment status

| Provisions | Evidence and remaining assessment |
|---|---|
| Sections 1 and 2 | Existing service, servlet, codec and Order inspection. Browser entry and malformed-input recovery exercised. The first edition of Web Routes applied from 17:40:41 UTC on 17 December 2026. The second edition retains these routes. For section 2(4), the shared tests at `5c0960a4` covered receipt of a large configuration bundle, transport of an import between the limits and recovery from a submission over the application limit. |
| Section 3 | Production servlet/browser checks at `7789a6fd1df4a50459cbd96f8c4b139f1f7a688f` show unchanged fare files on preview and decline, and replacement on explicit apply. Service source and automated cases cover token lifetime, single use and validation. |
| Section 4 | Browser checks at the assessed revision cover malformed-input preservation, credential-safe response, explicit confirmation and equal page client and scroll widths. The recovery response landed at `8ce778563e66167d4f33578ab35fee0cb6b91e95` with the exact reviewed tree. A synthetic interruption at 320 CSS pixels with scripts enabled and disabled displayed the partial-change warning and fresh-preview link, preserved the observed partial persistence, refused the used token and recovered through a fresh preview and confirmation. |
| Section 5 | Test records use disposable data and separate the browser rehearsal from the Plan 014 demonstration. The wording change in section 2(4) leaves the tested limits unchanged. |

## Appendix 3 - Source map

Source map pinned to public merge `8ce778563e66167d4f33578ab35fee0cb6b91e95`. Browser assessment used `7789a6fd1df4a50459cbd96f8c4b139f1f7a688f`. The merge has identical product files and the corrected servlet regression from `bc0fffd00c9296fcd454610cf620786cf2c49185`. [Implementation and assessment](https://github.com/nemoshu/UKTicketingModV2/pull/21)

| Provisions | Source at the assessment revision |
|---|---|
| Sections 1 to 4 | [WebTicketingServlet](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServlet.java) and [WebTicketingServer](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServer.java). |
| Sections 2 to 4 | [Configuration bundle service](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleService.java) and [configuration bundle codec](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleCodec.java). |
| Sections 2 to 4 | [Import templates](https://github.com/nemoshu/UKTicketingModV2/tree/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/resources/assets/uk-ticketing-mod/web/templates) and [preview enhancement](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/main/resources/assets/uk-ticketing-mod/web/static/configuration-import.js). |
| Section 5 | [Servlet confirmation tests](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/test/java/uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServletConsequentialConfirmationTest.java), [bundle service tests](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/common/src/test/java/uk/co/nemoshu/uk_ticketing_mod/web/service/AdminConfigurationBundleServiceTest.java) and the [example fixture](https://github.com/nemoshu/UKTicketingModV2/blob/8ce778563e66167d4f33578ab35fee0cb6b91e95/mod/example-data/v1-migrated-configuration-bundle.json). |
