# Architecture

## State

HomeActivity owns the screen, query, active focus key and immutable Home snapshot. A resume starts package discovery on Dispatchers.IO. The first result joins with Preferences DataStore. Later identical lists preserve the existing views and focus. Package IDs are stable across label changes. Update timestamps invalidate stale artwork.

Library operations return new ordered lists and a hidden set. Hiding removes both memberships. Pinning or favoriting restores visibility. The UI applies edits immediately and writes a snapshot in one DataStore transaction. An empty saved pin list is distinct from first use. Disk errors surface in a toast. No account, service or server is involved.

## Remote input

Each screen registers nonempty rows of focusable views. Horizontal presses stay within a row. Vertical movement preserves the column where possible and clamps at short rows. Scroll containers reveal focused children. Stable tags restore focus after reordering or settings changes. Back handles secondary pages, while system dialogs and the input method handle their own dismissal. Media key events go to the platform.

## Rendering

Native views use fixed tile bounds. A damped SpringAnimation drives both scale axes, with a separate short title alpha transition. The border remains visible when scale is zero. Reduced motion uses immediate scale and a shorter fade. Off and performance mode remove transitions. Performance mode also removes elevation.

Artwork reads dimensions before decoding raster sources, renders banners or centered icons into tile-sized bitmaps, and uses a 6 MiB allocation-counted LRU. Two workers may decode concurrently. Visibility changes release offscreen image references and cancel pending jobs. The cache limit excludes visible bitmaps that have been evicted and temporary decode buffers. A network callback updates the status label and TextClock handles minute boundaries. There is no polling loop.
