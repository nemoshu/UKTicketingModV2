---
id: surface-admin-configuration-bundle
title: Exporting and importing configuration
part: using
order: 110
---

A configuration bundle is a JSON document that can reproduce the current
administrator-managed configuration. It includes administrator accounts, fare
data snapshots, Travelcard products, concession classes, bus routes, tram
stops, validation devices, and gateline settings, including future fare data.

## Export a bundle

1. From **Admin Back-office**, select **Fare data**.
2. Under **Configuration bundle**, select **Export bundle**.
3. Review the warning that the full bundle contains administrator password
   hashes and salts, then select **Export full bundle**.
4. Keep the downloaded `uk-ticketing-configuration-bundle.json` as the source
   document for review, backup, or import.

The export contains administrator password hashes and salts so that an import
can reproduce those accounts. Treat the document as sensitive configuration:
do not publish it or give it to an untrusted user.

A same-station interchange from alpha.1 may have no gateline device lists.
The confirmation page identifies each such link by id, station and snapshot.
The download leaves these links out. Exporting keeps the original world
unchanged, but restoring the download replaces the snapshots without those
links. Keep a separate backup of your world. See **Check interchanges when
upgrading from alpha.1** in [Fare data](#surface-admin-fare-data) to restore
the match. Review the list again if it changes before download.

## Preview an import

1. On **Fare data**, select **Import bundle**.
2. Paste the complete JSON document into **Configuration bundle JSON**.
3. Select **Preview import**.

The document is validated before any configuration changes. The validator
reports malformed JSON, unsupported or unknown fields, invalid records,
duplicate identifiers, and broken references it can detect. It also refuses an
administrator-account section that would remove or disable the account
currently in use.

Before importing an older bundle, repair or remove each same-station link
without both device lists. Use placed device ids in the lists. The importer
checks their format and rejects managed configuration numbers using the
device catalogue supplied in the bundle, or the current catalogue if omitted.
It repeats these checks when you confirm.

If validation fails, the import page lists all detected defects. Malformed JSON
stays in the open editor so you can correct it there. With browser scripts
disabled, the preview result appears below the editor and your input stays in
place. If the page shows a correction copy with credential fields replaced by
`[redacted]`, make the corrections in a secure copy of the original export
and preview that copy again.

## Review and apply the import

An accepted preview opens **Confirm Configuration Import**. For every supplied
section, the table shows the number of additions, replacements, removals, and
the final record count. Removed identifiers are listed where applicable.

Review every section carefully. A supplied section replaces the corresponding
current section; records shown as removals will be removed. A section omitted
from a deliberately partial bundle is left unchanged.

Select **Apply import** only when those changes are intended. This separate
confirmation applies the already-previewed document and returns to **Fare
data** with **Configuration import applied**. The confirmation belongs to the
administrator who previewed it, can be used once, and expires after 15 minutes;
if it expires, preview the document again.

If the configuration changes after your preview and the import is refused,
the import page shows the reason and a redacted correction copy. Correct the
original bundle if it contains credentials, then preview and confirm again.

To decline, leave the preview without applying it. When the preview appears
below the editor, you can return to the text above and preview it again.

Imported documents are validated like the individual input forms, and unknown
elements are rejected. Imported configuration that takes effect immediately
needs a separate confirmation.

## After an import

Reopen the affected administrator pages and verify their configured tables.
Managed in-world devices use their imported authoritative records on a later
interaction. Fare snapshots take effect according to their configured dates;
see [Fare data](#surface-admin-fare-data) for publishing and future snapshots.
