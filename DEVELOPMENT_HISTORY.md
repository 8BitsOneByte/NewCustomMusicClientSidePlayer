# Development History

## 1.3.5-beta1

### Namespace selection

- Optimized namespace selection with an expandable list, making navigation much faster when several namespaces are available.

| Screen | Selector | Filtered list | Maximum visible options |
| --- | --- | --- | --- |
| Single Track Mode | Header, opens downward | Tracks in the selected namespace | 6 |
| Playlist editor | Footer, opens upward | Available sounds | 6 |

| Interaction | Behavior |
| --- | --- |
| Namespace ordering | Alphabetical |
| Refresh priority | Previous namespace by name → first available namespace |
| Empty namespace list | `minecraft` |
| Keyboard | ↑ / ↓ (highlight), Enter / Space (select), Esc (close) |
| Longer lists | Mouse wheel and draggable scrollbar |
| Outside click | Close → underlying control |
| Truncated playlist editor headings | Full heading on hover |

### Static verification

| Check | Reference | Result |
| --- | --- | --- |
| Dropdown source files | 1.5.2 (`c0d8b6c`) | 4/4 identical |
| Widget, rendering, narration and input signatures | Minecraft 26.1.2 client classes | Verified |
| Expanded and collapsed narration | 1.5.2 (`en_us`, `zh_cn`) | 4/4 identical |

### Minecraft 26.1.2 backport

| Target | Version |
| --- | --- |
| Feature reference | [1.5.2](https://github.com/8BitsOneByte/NewCustomMusicClientSidePlayer/tree/c0d8b6c85ab4002661f7abc1d4786c7dc14521e3) |
| Minecraft | 26.1.2 |
| Fabric Loader / Fabric API | 0.19.2 / 0.146.1+26.1.2 |
| Java | 25 |

| Main menu and distribution | Contents |
| --- | --- |
| Mod menu | Single Track Mode, Playlist Mode, Mod Configs, Tips and Tricks, project links |
| Configuration import and export | UTF-8 text, compatible-field preview, draft import and export |
| Update checks | Applied preference, cached status, retry schedule, 100-character changelog preview |
| Fabric metadata | Description, author, project links, icon, Java 25 requirement |
| License | MIT. Archive entry configured as `LICENSE_NewCustomMusicClientSidePlayer.txt` |

### Configuration and playback volume

- Playback volume is now stored in the main `config.json` instead of the separate `playback_volume.json` file.
- The configuration screen provides a Minecraft-style playback-volume slider from 0% to 100% and permits one-percent precision.
- The slider edits only the configuration draft. Applying, importing, or resetting configuration values keeps the slider synchronized with that draft, and a successful Apply updates the active volume immediately.
- Playback-volume keyboard shortcuts continue to change the value in five-percentage-point steps. When a non-multiple such as 98% is increased, it first reaches the 100% boundary. Only a subsequent attempt reports that the maximum has already been reached.
- Playback-volume shortcuts are applied only while no screen is open, preventing configuration drafts and Minecraft's keyboard navigation from interfering with one another.
- Shortcut changes are saved to the unified configuration immediately. If that save fails, the in-memory value remains active and the client retries the pending configuration save during shutdown.
- Existing playback-volume data is migrated silently on startup. If `config.json` has no playback-volume field, the legacy value is used. A valid volume already owned by `config.json` takes priority.
- When migration succeeds, `playback_volume.json` is renamed to `playback_volume.json.migrated`. An existing migrated file is preserved. Retirement of the legacy source follows successful storage of the volume in the unified configuration.
- If saving a new unified configuration fails, the legacy file is kept, its value remains usable in memory, and migration can be attempted again on a later launch. An unreadable or structurally invalid main configuration also keeps the legacy source available.
- Migrated and loaded numeric volume values are constrained to the supported 0-100 range. A non-integer or otherwise unreadable stored volume falls back to the default of 100%.
- Missing fields in an otherwise valid configuration are restored from defaults and written back automatically, so installations created by older versions acquire newly introduced settings.
- Configuration import and export now include playback volume. Import accepts an integer from 0 to 100. Invalid values are skipped through the recoverable configuration-warning flow, preserving the draft value.
- Configuration-import warnings use labels from the active Minecraft language for known settings.
- An unknown skipped field uses its literal transfer-file field name as the warning label.

### Unapplied configuration changes

- Leaving a modified configuration screen through Back or Esc now opens an unapplied-changes warning.
- The warning lists the settings that would be discarded in the same order as the configuration screen. Each entry shows the applied value, a right arrow, and the draft value with distinct colors for easier comparison.
- Setting labels are aqua, applied values are gray, arrow punctuation is dark gray, and draft values are yellow. Boolean values reuse Minecraft's localized On/Off text, feedback modes reuse their existing translated labels, and volume values include a percent sign.
- **Keep Editing** returns to the exact draft screen and is the initially focused action. **Discard Changes** immediately confirms the discard choice, retains the applied configuration, and exits.
- Esc-based discard is guarded for three seconds. During the countdown, additional Esc presses are ignored. After it finishes, pressing Esc discards the changes and exits.
- The countdown is centered directly below the title and enclosed in gray parentheses. Remaining seconds are yellow, `Esc` is aqua and bold, and the ready-state instruction is yellow.

### Shared warning-screen presentation

- Warning content now uses a dynamically sized bordered panel for up to twelve wrapped lines.
- Longer warning content switches to a scrollable list while keeping the same overall screen structure.

### Custom single-track names

- Both dialogs filter for `.txt` files. Closing either dialog with an empty selection preserves the current data. Asynchronous results are discarded after the player leaves the single-track screen.
- The default export filename combines the mod name and mod version with `-track-names.txt`, replacing characters that are unsafe in filenames.
- A warning preview requires confirmation before applying compatible entries. A clean preview applies compatible entries directly.

### Playlist naming and transfer consistency

- A case-only rename is allowed when the target spelling is available. Exact duplicate names and renaming to the current name are rejected.
- Exact import collisions use automatic numeric-suffix renaming. Case-distinct names retain their imported spelling.
- Replaced the outdated graphical naming hint that implied playlist names were restricted to letters, numbers, and underscores, and removed the unused invalid-character translation. Graphical names are trimmed, must contain 1-50 characters, and may contain spaces, Unicode characters, punctuation, and underscores.

### Playback foundation

- Added per-instance filtering to the global resume path. It skips manually paused mod-owned channels and cancelled handles in the captured handle set, and resumes eligible vanilla channels when containers, inventory, chat, or configuration screens close.
- Pause and resume operations publish the instance's playback intent before queuing a native operation. The sound executor reads that intent when executing the task. Explicit manual pause queues the native pause operation.
- Added logical manual-pause state covering loading, prepared, playing, and paused channels. Audio prepared during manual pause attaches to its channel and waits for explicit continuation.
- Continuation resumes an already-started paused channel from its current position, starts a prepared initial channel, or permits a loading channel to start after preparation. Repeated resume requests continue the current position.
- Cancelled instances enter a terminal state. Late static-buffer results are discarded. Late streamed results are closed on the sound executor before attachment. Channel release owns cleanup of attached streams, while shared static buffers retain their shared lifecycle.
- Starting a replacement track or a new single-track or playlist session clears manual pause. Stopping a session clears the controller's pause state immediately.
- Recover ended instances before the paused-session early return. If a paused session loses its current channel after a sound-engine or output-device reload, clear the session and its vanilla-music suppression instead of advancing the paused playlist.
- Replaced the world-change shortcut that skipped global sound cleanup. Retain the exact current music instance and its active, uncancelled channel handle, then clean up the other sounds. Use the original full-stop operation when the retained pair is unavailable.
- Publish cancellation before removing discarded handles from engine indexes. Clear their instance mappings, source entries, delayed playback, deletion deadlines, tickable queues, and cached source gains.
- Sweep the actual handle set on the sound executor, retaining the selected handle and releasing every other handle, including handles absent from engine indexes. Remove a handle from the set before releasing it to share cleanup ownership with queued cancellation.
- Apply selective cleanup to departing-world sounds such as elytra wind, ambience, minecart loops, and entity-bound sounds, including their scheduled restarts. Playing, paused, and loading mod music keeps its channel, position, and pause intent.
- Stop local jukebox sounds on world departure and follow vanilla jukebox playback events on re-entry.
- Added **Keep Playing in Game Menu**, defaulting to OFF. ON retains the current music instance, playback position, pause intent, and playlist queue when leaving a world. OFF stops owned sounds and clears the session.
- Apply the disconnect decision synchronously at teardown, covering pause-menu exits, low-level connection closure, kicks, and connection loss. Reconfiguration and server-directed transfer retain the session while moving to the destination.
- Scope temporary server-transfer disconnect handling around the screen display operation and release it in a `finally` block. Distinguish destination preparation with an empty world from an ended connection.
- Address-resolution failures, login failures, and explicit connection cancellation apply the menu setting. Transition paths where vanilla skips sound stopping still perform selective cleanup.
- In menus, recover retired sounds and release finished instances. A retained playlist waits for world entry before advancing. Finishing the last track of a non-looping playlist clears that session on the next client tick. Valid paused instances retain their pause intent.
- Replaced the MUSIC-category volume lock with suppression of the vanilla music manager's scheduled tick and direct start operation. A current managed track or active playlist session keeps suppression active during playback, manual pause, and menu waiting.
- Publish the new managed instance before stopping vanilla music and submitting audio loading. Cancel the vanilla manager's current channel before stopping it so late audio preparation cannot restart it, then request release of the cancelled handle.
- Use vanilla stopping to clear its tracked instance, dismiss its music toast, and reset its scheduling delay. Once the custom session ends, ordinary scheduling resumes with the configured MUSIC volume intact.
- Managed playback uses MASTER combined with the mod's independent playback-volume percentage. The Java runtime dependency now explicitly requires Java 25 or newer.

### Storage, resource sources, and commands

- Playlist, configuration, and custom-name saves write complete UTF-8 JSON to a unique temporary file in the destination directory and publish it with an atomic move.
- Unsupported atomic replacement or a failed move reports a save failure and preserves the previous destination. Attempt to remove the temporary file after a failed save. Configuration saves attach cleanup failures to the primary exception.
- Configuration Apply retains the draft and latest applied baseline when persistence fails. Custom-name edits publish their in-memory result after successful storage.
- Added an in-memory catalog of effective `sounds/**/*.ogg` resources from vanilla assets and enabled resource packs, including files without a registered sound event. Each entry retains its complete resource ID, namespace, and supplying pack ID.
- Resource-manager priority resolves identical IDs before indexing. Reload publishes a complete new directory during apply, with metadata initially pending. Resource collections belong to one generation.
- Parse metadata on one daemon worker, retaining at most one active job and the latest pending job. Replace superseded pending work rather than accumulating requests.
- Read Ogg pages incrementally, checking capture patterns, version, flags, sequence, continuation, checksums, and granule progression. Identify Vorbis headers, sample rate, and channel count, and derive duration from final sample count without PCM decoding.
- Explicit parser buffers total 328,505 bytes under a 1 MiB working-buffer limit. Record `PENDING`, `READY`, `INVALID`, `UNSUPPORTED`, or `IO_ERROR` per resource. Unsupported chained or multiplexed layouts and individual file failures do not stop the remaining scan.
- Reparse metadata after reload, reuse immutable identifiers where possible, and cancel obsolete generations. Close resource streams after success, failure, or cancellation, and discard results from obsolete jobs.
- Failed reload and client shutdown cancel their metadata work. Shutdown also closes the catalog and worker. Playback opens separate streams, and catalog storage remains in memory.
- Local playlist storage and exports use **format version 3**, grouping playlists by `SOUND_EVENT` and `OGG_RESOURCE`. Names and ordering are independent and case-sensitive within each source. Each list retains its source, ordered tracks, and modification time.
- Accept legacy version 1 and version 2 playlists and migrate them into source groups. Legacy arrays and objects become sound-event lists. Version 2 entries use their explicit source. Missing local times fall back to the nonnegative source-file modification time.
- Preserve original bytes before migration. Version 1 uses `playlists.json.migrated`, and version 2 uses `playlists.json.v2.migrated`. Reuse an identical archive. A conflicting archive rejects migration before replacing the stored document.
- Preserve unknown root members, unknown source groups, unreadable entries, and unedited object members. Legacy entries with unknown sources remain in `UNKNOWN_LEGACY`. Exports carry retained raw data.
- Keep readable lists usable when other entries cannot be interpreted. Unreadable names remain occupied and cannot be edited through the typed API. Whole-document read failures block ordinary storage operations instead of exposing empty replaceable data.
- Rename preserves list order and checks the destination name in one storage operation. Import rechecks all destination names and publishes one merged batch, protecting names created after the preview.
- Compare the source file with the originally read bytes before replacement. External edits or deletion reject the save. Migration repeats this comparison after archiving and before publication.
- Playlist import accepts legacy, version 2, and version 3 transfers. Unsupported future versions, invalid version values, and repeated `formatVersion` declarations reject the file.
- Skip lists with unusable names or unknown sources while retaining compatible lists. Trim names, enforce the 50-character limit, and resolve exact collisions within each source with `(2)`, `(3)`, and later available suffixes, shortening the base when required.
- Validate track identifiers and their source-specific shape. OGG IDs include `sounds/` and `.ogg`. Valid IDs remain importable when their resource pack or event is currently absent. Invalid tracks are removed with preview details while valid order is retained.
- Empty playlists remain importable. Missing `tracks` gives an empty list. A non-array value adds the unreadable-track-list warning. Filtering all invalid tracks still leaves an importable empty list.
- Missing or invalid imported modification times use zero and retain the warning. Nonnegative future timestamps remain supported. An import with no compatible lists opens the existing no-compatible-playlists error.
- For repeated top-level `playlists` and `modId`, the streaming reader takes the last readable value and skips values of the wrong type. Repeated list names enter source-specific collision handling.
- Group recoverable warnings with Ogg Files before Sound Events, using gold and green source labels. Display only source sections with warnings. Compatible clean-source lists remain part of the same import.
- Keep skipped-list counts above source sections and preserve unreadable-track, invalid-ID, empty-ID, invalid-time, and renamed-list details. Short warnings use the compact panel and long warnings use the scrollable presentation.
- Unsupported future or repeated versions use the version-specific error body under the existing invalid-file title. Resource availability and metadata readiness do not add import warning categories.
- Custom-name storage and exports use **format version 2**, with separate `SOUND_EVENT` and `OGG_RESOURCE` maps in `track_names.json`. The same resource ID can have independent names in both sources.
- Migrate valid unversioned and version 1 local names into the event group, preserving root data and archiving original bytes in `track_names.json.migrated` before atomic publication.
- Invalid legacy names, conflicting migration archives, unsupported local versions, and load failures protect the existing file from replacement. A readable source group remains editable when another known group is unreadable. Writes carry other raw data forward.
- Name lookup, rename, restoration, and batch import use the selected source. Older external flat exports become sound-event mappings without modifying the selected external file.
- Retain name validation for non-text, empty, overlong, redundant-default, duplicate-ID, same-namespace conflicts, and replacements. Trim imported names. IDs repeated within one source are all skipped, while the same ID in different sources remains independent.
- Import known name groups as one batch. A validation or save failure prevents partial publication, identical mappings avoid another save, and comparison with original bytes rejects detected external changes.
- Skip unknown groups in external name imports while preserving unknown groups already stored locally. A malformed known group, repeated group declaration, or unsupported version rejects the external file.
- Group name warnings by OGG then sound events, list unknown groups above those sections, and retain the existing no-compatible-names flow. Cancel and Esc leave stored mappings unchanged.
- Added the preferred track-source setting. New installations default to OGG. Existing configurations with a missing or invalid choice retain sound events. A valid stored choice takes priority.
- Before initialization, inspect playlist, name, legacy volume, and corresponding migration files for existing-data evidence. Existing or not-confirmed-absent paths select sound events. Unreadable or non-object configuration also uses compatible sound-event defaults.
- Include source and menu-continuation settings in persistence, missing-field repair, draft comparison, import, export, Apply, reset, discard details, and widget synchronization. Missing or invalid imported fields retain their draft values.
- Added `/tracksource` query and `sound_events` / `ogg_files` selection with completion. Save a changed preference before applying it. Selecting the current value reports that it is already active.
- Adapted single-track and playlist commands to source-specific identifiers, playlist lookup, and completion. Direct OGG playback resolves the exact file and streams it through the managed instance.
- Each playback session captures its source. Later preference changes affect subsequent sessions. Pause, resume, stop, looping, relative skips, random skips, and shuffle use the captured queue and source.

### Browsing, editing, and playback presentation

- Single-track and playlist screens capture the applied source on opening. Carry it through selection, renaming, restoration, viewing, editing, playback preview, and playback confirmation.
- Sound-event mode lists registered events. OGG mode lists effective catalog resources. Both use the existing namespace selector, sorted namespace options, search field, and controls.
- Display a two-line source indicator at the upper left with a white heading followed by Sound Events in green or Ogg Files in gold. Row descriptions identify a sound event or music file and retain the namespace argument.
- Generate OGG default names from the final filename without `.ogg`. Detect filename conflicts within a namespace using the complete effective catalog, independently of search and custom names.
- Ambiguous filenames display their full path including `sounds/` and `.ogg`. Identical resource IDs overridden by packs contribute one effective entry. Different namespaces do not expand each other's names.
- Sort OGG resources by filename, then nearest parent directory and successive parents. Shorter matching suffix paths come first, with namespace as the final comparison.
- After catalog replacement, refresh open browsers and available editor resources. Preserve the selected namespace when available and otherwise select the first. Retain saved playlist order.
- Renaming changes the source-specific display-name mapping. **Restore Default Name** removes that mapping and regenerates the current catalog label without saving it as a custom name or applying custom-name length and conflict validation.
- Display custom track names in yellow in the single-track browser, editor, playback preview, and View Playlist Tracks. The single-track row number also remains yellow. Default names use white.
- Highlight visible search matches in green, including overlapping occurrences. Searches are case-insensitive, Unicode-aware, and literal, so punctuation does not become a regular-expression operator.
- Search original resource paths and current source-specific names. Hidden-path-only matches keep the displayed custom name and its ordinary color. No hidden path is added to the row. Row numbers remain outside highlighted text.
- Apply the same matching to playlist names and the editor's available tracks. Green takes precedence inside custom names, and empty or whitespace-only queries show the ordinary list.
- Clip overflowing names at the row's visible boundary in the playlist browser, single-track browser, track view, playback preview, and both editor columns. Intersect the row with the list viewport and screen, and stop at an overlapping visible scrollbar.
- Display a complete-name tooltip only over clipped visible text. Preserve search and custom-name styling. On the name line, the full-name tooltip takes precedence over unavailable-track warnings.
- Use the same bounded 32-by-32 icon regions for playlist-editor hover and click handling, including half-icon controls. Clicking track names or descriptions no longer activates add, remove, or reorder actions.
- Replace the toast toggle with ON, ON++, and OFF. ON shows the temporary song-start toast. ON++ additionally displays the current track at the upper right of the pause menu, with the existing English and Chinese mode tooltips.
- Read the title from the active instance and captured source. Update it when tracks change, hide it during custom pause, and clear it after stopping, finishing, or channel invalidation. Resume restores the pause-menu display without a new temporary toast.
- Reuse the temporary toast on track changes, refreshing its title and duration. The pause-menu card appears immediately and replaces the temporary card while ON++ is shown there. Both retain the 200-pixel width limit and ellipsis.
- Store `nowPlayingToastMode`. Migrate the old boolean and old configuration imports to ON or OFF. Export the selected mode and retain the draft on invalid imported values.
- All six settings participate in draft editing, dirty detection, applied-to-draft discard details, defaults, imports, and widget synchronization. Keep Editing preserves the draft. Successful Apply establishes the baseline restored by later discard.

### Minecraft 26.1.2 integration

| Feature | Target implementation |
| --- | --- |
| Screen changes and disconnect policy | `Minecraft.setScreen`, with transfer-scoped menu handling |
| Widget rebuilds | New header and footer layout on initialization |
| Playback-volume draft | 26.1.2 option callback and resettable slider |
| Direct OGG playback | `SoundInstance.resolve(SoundManager)` |
| Toasts | `Minecraft.getToastManager()` and the 26.1.2 render pipeline |
| Text file selection | Bundled Tiny File Dialogs on a dedicated worker. A null native result closes the dialog as a cancellation. Java and native binding exceptions complete the request exceptionally. |

### Verification on Minecraft 26.1.2

| Check | Result |
| --- | --- |
| Offline compilation | Java 25, Fabric Loom 1.15.5, Gradle 9.2.1 |
| Configuration, discard formatter, playlist storage, custom names | 62 + 40 + 21 + 32 checks passed |
| Six-setting GUI | Import and widget synchronization, Esc, six forward changes, Keep Editing, Apply, reset, Back, six reverse changes, explicit discard and reopened disk/runtime baseline |
| Browsing | Single-track and playlist screens opened under both track sources |
| Six enabled resource packs plus vanilla | 4,730 effective OGG files with matching channel counts, sample rates and sample counts. Truncated input and scan cancellation checked. |
| Live client catalog | 4,731 effective OGG resources across nine namespaces including Fabric, and 2,067 registered sound events |
| Playback | Resource-pack event and direct OGG playback, independent volume, native channel pause/resume and playlist skip |
| Pause menu | ON++ title during playback, hidden during manual pause, restored after resume, updated after skip |
| Session lifecycle | Resource reload cleared playback. Menu continuation retained the same native channel through exit and re-entry when enabled and released the channel when disabled. |
| Client commands and playlist transfer | 19 command executions, source switching during playback, skip bounds, independent same-name lists, repeated import and export |
| Native Windows dialogs | Open and Save returned Unicode paths and Cancel returned an empty result. Missing native bindings and requests after shutdown completed exceptionally. |
| 1.5.2 source comparison | 113 files under `src`, including 89 identical files after line-ending normalization |

### Continuous buffering for streaming playback

- Refill direct OGG tracks and streamed sound events on the sound executor while the client waits for a single-player world to close. Each playing stream schedules one check at a time, 100 ms after the preceding check. OpenAL reuses its four-buffer queue.
- Manual pause suspends refills and resume continues on the same channel. A cancelled handle, a released channel or a stopped source ends the refill cycle. The audio stream retains its existing loop and end-of-file behavior.

| Minecraft 26.1.2 client check | Result |
| --- | --- |
| Slow world exit with menu playback enabled | Before the change, all four buffers had drained at 4.00 s. With refills active, the source stayed in the playing state across an 8.64 s exit and retained its channel on re-entry. |
| Natural end during a 9.5 s server shutdown | A 5.96 s direct OGG finished during the wait. The first stopped sample was at 6.08 s, and the session released its channel on return to the menu. |
| Manual pause during an 8.5 s server shutdown | The playback position held at 0.39 s across all 68 samples. Resume advanced the same source from that position. |
| Loop at double speed during a 15 s server shutdown | All 120 samples reported the same source playing across repeated loops of the 5.96 s clip. |

### Final backport verification

| Check | Minecraft 26.1.2 result |
| --- | --- |
| Track browser and playlist editor | With six resource packs enabled, both track sources passed mouse and keyboard checks for namespace selection, dropdown scrolling and literal case-insensitive search. Only the editor row icons added or removed a track. Hovering over a clipped name displayed its full text. |
| Closing chat and inventory | Each screen returned the ordinary sound to playback while the manually paused mod track stayed paused on its channel. |
| Leaving and re-entering a world | World exit released the old ambient sound and cleared a queued sound before it could start. The mod track retained the same playing channel on re-entry. |
| Vanilla music | Starting a mod track stopped the active vanilla song. The music manager resumed normal playback after the mod track stopped. |
| Update selection | Ten offline checks covered the installed beta, release eligibility and mixed game versions. For a stable 26.1.2 installation, the checker selected the compatible Fabric release from a list that also contained newer releases for 26.2 and 26.3. |
| Reference comparison | Compared all 113 source and resource files against 1.5.2. After the streaming change, 88 matched after line-ending normalization. Each language retained all 294 translations from 1.5.2. |

### December 9–10, 2026: backport and release timeline

Times are in UTC+8. The 26.1.2 backport supplied the stream refill that later shipped on 26.4. The two versions reached Modrinth in the opposite order.

| Date and time | Development or release milestone |
| --- | --- |
| Dec 9, 23:31 | Saved the 1.3.5-beta1 backport of 1.5.2 on `mc-26.1.2` (`c2e6f50`), including the sound-executor refill for the current stream during long world saves. |
| Dec 9, 23:32 | Archived the 1.5.2 source for Minecraft 26.3 at `c0d8b6c` on `mc-26.3` and moved development of the 26.4 port to `main`. |
| Dec 10, 00:15 | Published [1.6.1](https://modrinth.com/mod/new-custom-music-client-side-player/version/dtdSSlLz) as the stable 26.4 port of 1.5.2. With **Keep Playing in Game Menu** enabled, the current track continued after disconnecting and the playlist waited for a world before starting the next track. |
| Dec 10, 02:06 | Recorded the 1.6.1 stable source (`a6e93ef`) and the subsequent 1.6.2-snapshot1 changes (`d32e3d2`) in separate commits on `main`. The snapshot brought the 26.1.2 refill to 26.4 and used the client tick to advance playlists at the title screen. The English and Chinese tooltips dropped the old world-entry requirement. |
| Dec 10, 02:13 | Published [1.6.2-snapshot1](https://modrinth.com/mod/new-custom-music-client-side-player/version/18Cv6KWm) for Minecraft 26.4 as an alpha. |
| Dec 10, 02:22 | Published [1.3.5-beta1](https://modrinth.com/mod/new-custom-music-client-side-player/version/B0JVHWSN) for Minecraft 26.1.2 as a beta. Its refill keeps the current stream supplied during a world save. Automatic playlist advancement still waits for world entry, as described in its tooltip. |

### Minecraft 26.1.x compatibility

- Kept the development client and compile target on Minecraft 26.1.2. Gradle now tracks `minecraft_version_range` as a resource input and expands it to `26.1.x` in the Fabric manifest.
- Matched the local 1.3.5-beta1 JAR to the Modrinth download by SHA-512. Only `depends.minecraft` differed when comparing its manifest with the expanded template.
- Checked both declarations with Fabric Loader 0.19.2's version predicate. The published declaration matched only 26.1.2 in the test set. The new range accepted 26.1, 26.1.0, 26.1.1, 26.1.2, 26.1.3, 26.1.5 and 26.1.10, and rejected 26.0, 26.2, 26.2.1 and 26.10.
