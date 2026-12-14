# Third-party notices

Weft ships no icon library and depends on none. The vectors in
`weft-core/src/commonMain/kotlin/run/thespot/weft/core/designsystem/icons/WeftIcons.kt` are paths
derived from the Lucide icon set and redistributed under the ISC licence below.

## Lucide 1.2.163

Source: `@iconify-json/lucide` 1.2.163 (the Iconify distribution of Lucide, 24×24 grid, stroke
geometry). The Weft vectors convert each glyph to Compose `PathBuilder` calls, reduce the stroke from
`2` to `1.8f`, and rename the glyphs semantically. The geometry is unchanged: circles and rectangles
are expressed as arcs because `ImageVector.Builder` has no primitive for them.

Glyph ids used, by Weft name:

| Weft name | Lucide id |
| --- | --- |
| `Home` | `house` |
| `Search` | `search` |
| `Settings` | `settings` |
| `Menu` | `menu` |
| `Back` | `chevron-left` |
| `ChevronRight` | `chevron-right` |
| `ChevronDown` | `chevron-down` |
| `Close` | `x` |
| `More` | `ellipsis` |
| `Add` | `plus` |
| `Remove` | `minus` |
| `Check` | `check` |
| `Edit` | `pencil` |
| `Delete` | `trash` |
| `Share` | `share-2` |
| `Download` | `download` |
| `Upload` | `upload` |
| `Refresh` | `refresh-cw` |
| `Filter` | `filter` |
| `Person` | `user` |
| `People` | `users` |
| `Heart` | `heart` |
| `Star` | `star` |
| `Bookmark` | `bookmark` |
| `Bell` | `bell` |
| `Calendar` | `calendar` |
| `Clock` | `clock` |
| `Camera` | `camera` |
| `Image` | `image` |
| `Play` | `play` |
| `Pause` | `pause` |
| `Mic` | `mic` |
| `Info` | `info` |
| `Warning` | `triangle-exclamation-point` |
| `Error` | `circle-x` |
| `Success` | `circle-check` |
| `Loading` | `loader-circle` |

### Licence

```text
ISC License

Copyright (c) 2026 Lucide Icons and Contributors

Permission to use, copy, modify, and/or distribute this software for any
purpose with or without fee is hereby granted, provided that the above
copyright notice and this permission notice appear in all copies.

THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
```
