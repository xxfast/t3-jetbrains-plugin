# CLAUDE.md

Guidance for Claude Code when working in this repository.

## What this is

A native JetBrains plugin that is a client for T3 Code's server. Nothing is built yet; this repo holds
the design and the decisions so far. Read `GOALS.md` first (what the project is for and how to
settle a faithful-versus-native call), then `README.md`, then `contracts/README.md`. Work items are
GitHub issues, under one [milestone](https://github.com/xxfast/t3-jetbrains-plugin/milestones)
per release ("Release 0.1" today). When asked to do an issue, its **Done when** is the
acceptance test.

Working an item:

- The issue body has **Goal**, **Done when** and **Notes**. An agent should be able to finish
  from the issue, `README.md`, `CLAUDE.md` and `contracts/README.md` alone.
- Do the lowest-numbered open issue unless the issue says otherwise. One issue, one commit.
- Issues close as they land, with the commit in the close comment.
- Issues name upstream RPC methods (`orchestration.subscribeThread`) and HTTP routes
  (`/api/auth/session`). Those come from `packages/contracts/src/rpc.ts` and `environmentHttp.ts`
  at the tag in `contracts/T3CODE_VERSION`. Verify against that tag, not `main`.
- Scope creep goes to a new issue, not into the item you're on.
- UI items start in the design harness: add or extend a scenario in `harness/scenarios`, design
  against it, then wire the real client. See "Design harness" below.

## Decisions already made

Don't relitigate these. Change them only if the user asks.

- Plugin ID `io.github.xxfast.t3code`, Gradle group `io.github.xxfast`, Marketplace name "T3 Code Client"
  (2026-12-15: T3 Tools never answered about plain "T3 Code", which would read as the official
  plugin next to two other T3 listings. Rename if they ever okay it, the ID stays).
- Native Kotlin client, UI in Jewel (Compose for the IntelliJ Platform). Not a JCEF wrapper, except as an
  escape hatch for views not worth owning.
- Two Gradle modules when the code lands: `:protocol` (plain Kotlin, no IDE dependency, `explicitApi()`)
  and `:plugin` (the IntelliJ Platform plugin, depends on `:protocol`).
- Contracts are generated from upstream's Effect schemas, pinned by `contracts/T3CODE_VERSION`. Never
  hand-port the whole surface.
- Target IntelliJ Platform 2025.3 and later (`sinceBuild = 253`, no `untilBuild`). Jewel is bundled from
  251.2, Android Studio is on 262.
- Phase 1 scope: pair with a server, thread list, thread view, open file and diff. Nothing else.
  Phases went with `ROADMAP.md` on 2026-10-24 (it was version-controlled state about state);
  issues sit under a release milestone now. No public release, and no version numbers, until
  it's ready for other people.
- Visual design happens in the **design harness**: the real plugin, in a sandbox IDE, fed by fixture
  data. Not in HTML mockups, not in Claude Design, not in a Compose Desktop standalone. Int UI is
  the design system and it does most of the design work; what's left is layout and states, and
  those are only honest inside the IDE. See "Design harness" below.

## Design harness

The plugin is design-limited by Int UI, so we prototype in the real material. The harness is the
plugin itself running in a sandbox IDE against canned server state instead of a live T3 server.
Nothing gets built twice: the composables designed in the harness are the composables that ship.

How it fits together:

- `:protocol` exposes a client interface (`T3Client` or whatever #2 names it) with `StateFlow`s
  for connection, projects, threads and thread items. The real client implements it over the
  WebSocket. A `FixtureClient` in `:plugin` implements it from JSON files on disk.
- Fixture mode is switched on by a system property (`-Dt3code.fixtures=<dir>`), never by a build
  flavour. The code ships, inert. The plugin's container picks the client at startup from that
  property and nothing else in the plugin knows which one it got.
- Composables take state, not the client. That's what makes fixture and real interchangeable, and
  it's what makes screenshot tests possible later.
- A scenario is a folder in `harness/scenarios/`; the fixture client merges every `*.json` in it.
  `default/` is the thread list plus one demo thread per thread-level state (`running.json`, whose
  provider thread has a context usage with a cost, so the meter's card shows a Cost line, and
  which links KStore #571 and #570, for the ChatView header's `+2` badge and Thread Details'
  pull request rows,
  `waiting-approval.json`, `waiting-question.json`, `unknown-items.json`, `many-items.json`
  (five runs for the timeline minimap; its file changes 2 to 6 are the diff shapes
  `getTurnItem` answers: a raw add, a raw delete, a patch that omits one of three files, a
  truncated hunk, content without a diff; the fixture client strips diffs from the thread
  stream like the server), `stopped.json` ending in a run the user stopped, `unread.json`,
  `snoozed.json` with one sleeping and one woken, `settled.json` with enough older settled
  threads for "Show N more", `compaction.json` with a user `/compact`, one T3 sent before the
  cache expired, a stopped one, a failed one and an `onReturn` one compacting over `after`
  delays, `background-work.json` with a settled run whose provider still waits on two commands
  and a subagent (the work line at the end of the timeline), and a second thread waiting on one
  subagent whose `progress` moves on over `after` delays, `tasks.json` with `todo_list` updates
  that land as Tasks rows over `after` delays, `subagent-approval.json` with a running parent
  whose subagent waits on an approval (it stays in the inbox, out of the Working shelf),
  `citations.json` with an answer three later prompts quote through `t3-citation://` links: one
  with a comment, one whose offsets drifted (the context finds it), one whose text is gone
  (the "quoted text has changed" balloon), for the sent-message embed and the reveal,
  `code-blocks.json` with Kotlin, TypeScript, JSON, shell, bare and unknown fences and a Kotlin
  block that streams in, `tables.json` with a `PR | State | Next step` table whose PR column
  keeps its word width next to long prose, a `# | Issue` table with one title that wraps and a
  seven column CI table that overflows the lane and scrolls sideways,
  `rich-output.json` with a finished `html_render` whose page is
  `assets/chart.html`, a `demo.show_table` MCP app whose page is `assets/mcp-app.html` (the
  fixture client serves `assets/` and `attachments/` over a local HTTP server with the
  server's CSP header, and answers the app's `tools/call` with an echo), an assistant message
  with a mermaid flowchart, a malformed mermaid fence, a math fence, a `$$` block and an
  inline `$x^2$`, and a streaming message whose mermaid fence closes over `after` delays, `usage-limit.json` with a run a usage limit stopped (the recovery
  banner above the composer; the plain error banner over the timeline is `unread.json`'s
  failed "Run the wasmJs browser tests headless"), `notifications.json` with `transitions`,
  thread-level `after`s that lay fields over a row: "Fix predictive back on iOS 26" completes
  8 s after load and "Benchmark the IndexedDB codec" fails 4 s later, for the "Thread
  completed" and "Thread failed" balloons, `worktree-setup.json` with a first turn whose
  worktree is still being prepared, `permissions.json` with a thread on a model without traits
  (the fixture server's `defaultRuntimeMode` is Supervised, so most threads hide the
  permissions chip, the full access ones show it and this one keeps an icon), `skills.json`
  with provider skills and a
  workspace snapshot for the `$` menu, `files.json` with the files and folders `@` searches,
  `lineage.json` with a fork that has a parent, a fork of its own, running, finished and failed
  subagents and context transfers for T3 Thread Details (its fork merges back),
  `pull-requests.json` with KStore's pull requests for `#`, listed and older ones only
  `pullRequests.detail` finds, and `pullRequestChecks` keyed `<repository>#<number>` for
  `pullRequests.checks` (#571 has one still running); KStore has a repository identity, Decompose-Router doesn't, so
  its `#` says pull requests aren't available; KStore has three scripts in `list.json`, one a
  worktree hook, so T3 Thread Details shows "Run tests", while Decompose-Router inherits the
  fixture server's `defaultProjectScripts` ("Lint") the way `resolveProjectScripts` has it),
  `issues.json` with "Demo: one linked issue" (GitHub #560, the Sidebar badge reads `560`) and
  "Demo: linked issues across trackers" (GitHub, Linear and Jira links, the badge reads `+3`
  and T3 Thread Details folds them after the first),
  `servers.json` with two web servers for the running thread, one a terminal started and one
  the agent did, for T3 Thread Details' Servers (a stop removes the row until the next
  reload), `scheduled-tasks.json` with three scheduled tasks for T3 Sidebar's Scheduled tab
  (every 30 min, weekdays at 09:00, and a paused webhook one whose last run failed; Run now
  goes running, then succeeded 2 s later), the 30 min one bound to `lineage.json`'s parent,
  "Plan the KStore 1.0 release", so its T3 Thread Details shows Automations, `devices.json`
  with a preview tab on the running thread (so "Open preview" is on there and off elsewhere)
  and a device state for the Device panel: a stopped Pixel on this machine and a running
  iPhone on an SSH host, the iPhone's `device.detail` included; scenarios without one read as
  device support off, and its `connection.json` grants the
  operate, terminal and `source-control:write` scopes so every action is live, the branch
  pickers included, advertises `localServerStop` for the servers' stop buttons, and sets the
  server's `settings.snoozePresets` (tomorrow 08:00, 2 h, 20 min, out of order) so the snooze
  menu shows them soonest first. `disconnected/`, `pairing/`, `auth-error/`, `read-only/` (no operate) and
  `empty-server/` cover connection-level states; the ones with threads carry a byte-for-byte copy
  of `default/list.json`. `disconnected/` lists them as the last snapshot, dimmed, read-only and
  marked stale under the banner (`ShellSnapshotCache`, #71). `boring/` is that copy plus
  default's `connection.json` and `waiting-approval.json`, for the boring sidebar: turn it on
  by hand in Settings > Tools > T3 Code > Beta, then close KStore's folder for its attention
  dot. `project-groups/` is that copy plus default's `connection.json` and `laptop.json`, a
  third project "KStore (laptop)" at another root with KStore's `canonicalKey` and two
  archived threads, so the project filter and the Archived tab show one KStore group. Shapes are the same `:protocol` types the real client decodes, so scenarios double as
  test fixtures.
- Items may carry an `after` delay in milliseconds. The fixture client replays them in order so a
  "running" thread visibly grows, which is the only way to design streaming.
- The fixture client watches its directory. Edit a JSON file, the tool window updates. No rebuild
  for data changes; a rebuild for Kotlin changes.
- Tools > "Throw T3 test error" exists only in fixture mode. It brings up the IDE's error dialog
  with "Report to T3 Code" (#64), which opens a prefilled GitHub issue in the browser: trimmed
  trace, plugin version, IDE build, OS and JBR. Nothing is posted and no token is involved.
- A Gradle task `runHarness` (an `intellijPlatformTesting.runIde` registration) launches the
  sandbox on `harness/scenarios/default` (`-Pt3.scenario=pairing` for another folder) with its own
  sandbox dir, so harness state never mixes with `runIde` against a real server.
- `runHarness` launches a locally installed IDE when `t3.localIde` is set (Gradle property or
  `local.properties`), which skips the platform download for the sandbox. The compile target is
  always `intellijIdea("2025.3")` whatever is installed, see "Things learned".
- `runIde` and `runHarness` come up with T3 Sidebar and T3 Thread Details open, plus a Chat View
  tab per thread id in `t3.open` (comma-separated, Gradle property or `local.properties`), e.g.
  `-Pt3.open=thr_01JC4A1F0QWMIGRATE` for the harness's running thread. They pass it as
  `-Dt3code.open`; `LaunchOpen` does nothing without it, so it ships inert.

The loop: pick a scenario, look, change Kotlin or JSON, look again. When a screen settles, its
scenario becomes the test fixture and the PR gets a screenshot from the harness.

### One sandbox at a time

Several agents share this machine's one screen and one mouse, so two sandboxes click over each
other. Hold the harness lock, `/tmp/t3-harness.lock`, from launching a sandbox until it's
killed. `runIde` against a real server counts too.

- Take it with a background command (foreground `sleep` is blocked), which wakes you once it's
  yours: `until mkdir /tmp/t3-harness.lock 2>/dev/null; do sleep 15; done; echo "<thread or
  task> $(date)" > /tmp/t3-harness.lock/owner`.
- Hold it for the whole session: launch, drive, screenshot, kill. A booting IDE grabs focus, so
  booting while someone else clicks breaks their run too.
- Kill your sandbox before letting go, then `rm -rf /tmp/t3-harness.lock`. Release it on
  failure too, never leave it behind.
- Waiting is normal, a session is several minutes. A lock only counts as stale when its `owner`
  is over 45 minutes old and `pgrep -f runHarness` finds nothing. Then remove it and take it.
- Don't click or type in a window you didn't launch.

## Principles

Match T3 Code's own implementation as closely as possible, not just its behaviour. When the
plugin needs a rule the desktop app has (how the sidebar sorts, what a row shows, how a monogram
is derived), port the upstream function from `~/Developer/XXFAST/TS/T3Code` with the same name,
the same precedence and the same edge cases, and say in a comment which upstream file it mirrors.
Upstream drifts; a one-to-one port is a diff away from catching up, a reinterpretation isn't.
Names follow upstream too, down to the tool windows: the thread list is the **Sidebar**
(`Sidebar.tsx`, tool window "T3 Sidebar"), the conversation is the **ChatView** (`ChatView.tsx`,
an editor tab named "T3 Chat View"), the thread's lineage is **Thread Details**
(`ThreadDetailsPanel.tsx`, tool window "T3 Thread Details"). Don't invent friendlier names.
The ChatView was a docked tool window too until 2026-10-22; it went because a split editor
already does side by side, and Thread Details owns the right dock now. Don't bring it back.

The plugin mirrors server state and never reimplements T3 logic. Decode with `ignoreUnknownKeys`, fall
back to a generic renderer for anything unrecognised, and open files, diffs and terminals in the IDE
rather than rebuilding them. Every line of copied T3 logic is a line we maintain when T3 ships a feature.

## Things learned while scaffolding

Hard-won, so recorded here rather than rediscovered.

- `intellijIdeaCommunity(...)` is gone from 2025.3. Use `intellijIdea("2025.3")` in the IntelliJ
  Platform Gradle Plugin (2.19.0 at the time of writing).
- Version catalog: don't name a version `intellij-platform` when a plugin alias `intellij-platform`
  exists. `libs.versions.intellij.platform` becomes ambiguous and the build script fails to compile.
- Jewel comes from the IDE via `bundledModule(...)` for `intellij.platform.jewel.{foundation,ui,
  ideLafBridge,markdown.core,markdown.ideLafBridgeStyling}`, `intellij.libraries.compose.foundation.desktop`
  and `intellij.libraries.skiko`, mirrored as `<module name=.../>` in `plugin.xml`. No Jewel Maven deps.
- Kotlin version tracks what the target IDE bundles, not the newest release. The Compose compiler plugin
  must match the Compose runtime the IDE ships. Check the IDE's `lib/` before bumping.
- Never bundle stdlib or coroutines in the plugin: `kotlin.stdlib.default.dependency=false` plus
  excludes on the plugin's configurations. `:protocol` then needs stdlib as `compileOnly`.
  kotlinx-serialization is the exception: the IDE's `intellij.libraries.kotlinx.serialization.json`
  is an internal module from 2026.3 and the plugin silently fails to load if it depends on it.
  Bundle serialization-json in the plugin instead.
- First plugin build downloads the platform, about 1 GB. On this network that took over 30 minutes and
  was killed. Run it in a terminal, not from an agent with a timeout.
- Local T3 desktop server listens on `127.0.0.1:3773`. `GET /api/auth/session` works unauthenticated
  and is the handshake; it advertises `bearer-access-token` as a session method. `/api/orchestration/
  snapshot` and the rest return 401 `EnvironmentAuthInvalidError` without one. Transport is Effect RPC
  over WebSocket (JSON-RPC and ndjson) plus HTTP routes.
- Auth, from upstream `docs/internals/environment-auth.md`: a non-desktop client pairs with a
  one-time token or pairing link minted in the desktop app, exchanged at `/oauth/token`. Bearer
  clients fetch a short-lived ticket from `/api/auth/websocket-ticket` for the socket upgrade; the
  token never goes in the URL. Every RPC declares a required scope and the server checks it per call.
- Upstream preview tags aren't a linear history. `v0.1.1-preview.20261021.3449` isn't a
  descendant of `.20261019.3339`, and it dropped remote delegation (`delegatedFrom`, `linkOrigin`,
  the `link_request` item). Bumping can remove fields as well as add them; diff the schema first.
- Contracts pin upstream's stable releases (`vX.Y.Z`, `v0.1.17` since 2026-12-20), not previews
  or nightlies. The desktop's default update channel is stable, so that's what users run;
  nightlies ship several times a day and their schemas churn. The drift job tracks the newest
  stable tag too. Nightly users still work through `ignoreUnknownKeys` and the generic renderer.
- The local IDE (`t3.localIde`, Gradle property or `local.properties`) is only the sandbox for
  `runHarness`, via the run task's `localPath`. It used to be the compile target too
  (`local(path)` instead of `intellijIdea(version)`), and a zip built that way linked 262's
  Jewel overloads and crashed Android Studio 261 with `NoSuchMethodError` (#63). Compiling
  against 2025.3 always is what makes a local zip the same as the CI zip. An installed 2026.3 is
  fine to run against; `sinceBuild` is about what we ship, not what we run locally.
- The IDE bundles Jewel's Swing bridge as `org.jetbrains.jewel.bridge.JewelComposePanelWrapper`
  in `intellij.platform.jewel.ideLafBridge.jar`, and `com.intellij.platform.compose.JBComposePanel`
  in `intellij.platform.compose.jar`. The tool window content is one of those.
- Ctrl+V never reaches a Compose key handler inside the IDE. The IDE's `$Paste` action takes
  it first: Jewel's `RootDataProviderNode` sets `PASTE_PROVIDER` to its `ComposePasteProvider`
  for every Compose text field, and a `DataSink` keeps the first value for a key, so a node's
  `provideData` can't offer another provider. Seen in the harness on 2026-10-20: an
  `onPreviewKeyEvent` for Ctrl+V was never called while the text field pasted text fine. The
  way in is an action with `use-shortcut-of="$Paste"` plus an `actionPromoter` that puts it
  first when the composer's data key is in the context (`PasteAttachmentAction`). Expect the
  same for any other shortcut the IDE keymap owns.
- `gradle` isn't installed globally on these machines. Commit the wrapper.
- A Compose library goes in non-transitive (`isTransitive = false`) and must be built against
  the Compose the IDE bundles: `javap -constants` on `androidx.compose.runtime.ComposeVersion` in
  `intellij.libraries.compose.runtime.desktop.jar` says which (13000, Compose 1.10, on 2025.3
  and 2026.3). Haze was tried for the composer's glass on 2026-10-20 and dropped; 1.7.2 was
  the last version on Compose 1.10, 1.7.3 and 2.x need Compose 1.12 and newer Kotlin metadata.
- Upstream is cloned at `~/Developer/XXFAST/TS/T3Code`, checked out at the tag in
  `contracts/T3CODE_VERSION`. When a question is "how does T3 decide X", read the source there
  (`apps/web` for the UI rules, `apps/server` for the wire) instead of inferring from screenshots
  or snapshots. Mirror what it does.
- Wire facts from upstream at `v0.1.1-preview.20261019.3339` (full notes were extracted into
  `docs/wire-notes.md` on 2026-10-19):
  - Transport is Effect's RPC envelope over `GET /ws?orchestrationProtocol=2`, one JSON object
    per text frame. Not JSON-RPC, not ndjson. Request: `{"_tag":"Request","id":"0","tag":...,
    "payload":...,"headers":[]}`. Replies: `Chunk`, `Exit`, `Defect`, `Pong`. The client must
    send `{"_tag":"Ack","requestId":...}` after every `Chunk` or the stream stalls. Ping every 5 s.
  - `Authorization: Bearer` on the upgrade request works; the `wsTicket` dance is for browsers.
  - `bootstrapMethods` is advertised, not enforced. A one-time pairing code works on a
    `desktop-managed-local` server. Codes are 12 chars, last 5 minutes, minted by
    `POST /api/auth/pairing-token` (needs `access:write`) or the desktop app's Settings >
    Connections. Links are `<base>/pair#token=CODE`. `/oauth/token` is form-encoded token
    exchange; the answer has no refresh token and no `permissions`, tokens last 30 days.
  - `projects.list` is a constant upstream but not a registered RPC. Projects and the thread
    list both come from the `orchestration.subscribeShell` snapshot. One thread comes from
    `orchestration.subscribeThread`; render `projection.visibleTurnItems[].item`.
  - `subscribeShell` sends the full snapshot first, then partial snapshots (same sequence,
    `resolvedRepositoryIdentityRoots` set, projects only, zero threads). Upsert those; replacing
    state with them empties the thread list. Seen live on 2026-10-19 with `schemaVersion: 2`.
  - Sidebar rules (`apps/web/src/components/Sidebar.tsx`, `client-runtime/state/threadShell.ts`,
    `threadSort.ts`): settled is `settledOverride == "settled"`, not `settledAt`. Hidden rows are
    `lineage.relationshipToParent == "subagent"` (`navigationThreadShellsAtom`). Pinned sort by `pinOrderKey`; active by `activeOrderKey`, keyless first by
    `max(createdAt, unsettledAt)`; settled by `settledAt` then last activity. Inbox row time is
    `latestUserMessageAt ?: updatedAt`.
  - Row icons (`apps/web/src/components/ProjectFavicon.tsx`): `projectIcon` override first
    (monogram, emoji, lucide), else the favicon via `assets.createUrl` with
    `{_tag:"project-favicon", cwd}` (scope `orchestration:read`) and a GET of the signed
    `relativeUrl` (no auth needed; a filename of `project-favicon-missing` means none), else a
    monogram derived from the title (`projectIdentity.ts`). Favicons are often SVG;
    `Image.makeFromEncoded` can't decode those. `com.intellij.ui.svg.loadSvg` can but it's
    `@ApiStatus.Internal` and `verifyPlugin` fails the build on it. Use skiko's
    `org.jetbrains.skia.svg.SVGDOM` (what Compose Desktop uses for SVG resources) instead.
  - No delta events. Streaming text is repeated `turn-item.updated` events carrying the whole
    item with `streaming: true`; upsert by id. A "turn" is a `Run`; `getTurnDiff` counts run
    ordinals.
  - Dates are ISO strings. Branded ids are plain strings. Optional means absent, `NullOr` means
    present and null.
- Dev loop (full notes in `docs/platform-notes.md`): the Gradle plugin auto-reloads a dynamic
  plugin into a running sandbox after `buildPlugin`, but not under the debugger, and it wants
  `buildSearchableOptions = false`. `runHarness` has its own `prepareSandbox_runHarness`. Sandbox
  log is `plugin/build/harness-sandbox/log_runHarness/idea.log` for the harness; `runIde` prints its own
  `IDE logs:` line. Under the debugger, "Reload Changed Classes" works and JBR 25 allows more
  than method-body swaps; changed composables redraw only when state changes. Compose Hot Reload
  can't run inside the IDE. Installing the zip from disk into a running IDE needs no restart
  while the plugin stays dynamic (no components, only `toolWindow` EP, light services).
  Why Gradle auto-reload fails here (2026-10-19, Windows): `buildPlugin` writes to the sandbox's
  `plugins/`, but a running `runIde` or `runHarness` loads from `plugins_runIde/` or
  `plugins_runHarness/`. The matching `prepareSandbox_<task>` targets the right dir but fails on
  Windows with "user-mapped section open": the sandbox has the jars memory-mapped and the IDE
  only unloads after it sees the file change. Kotlin changes mean restarting the sandbox or
  installing the zip from disk; JSON scenario edits still apply live.
- The JDK `HttpClient` must be built with `version(HTTP_1_1)`. On plain http it otherwise sends
  an h2c `Upgrade` on the first request and the T3 server's WebSocket upgrade handler answers
  with an empty 400. `curl --http2` reproduces it; `curl --http1.1` gets the real answer.
- Newer platforms have APIs 253 doesn't (Jewel `MenuComboBox`, `Icon(iconDescriptor=)`,
  `AnActionEvent.coroutineScope`). Compiling against 2025.3 turns using one into a compile error.
  `verifyPlugin` covers IDEA 2025.3, the newest IDEA EAP, the newest Android Studio and Rider
  releases and Android Studio 2026.1 (261). The other JetBrains IDEs share IDEA's platform build.
  Jewel is experimental and its overloads move between builds, so a product only counts as
  supported once it's in that list.
- Testing tiers: plain JUnit for everything IDE-free (most of it); `com.intellij.testFramework.junit5`
  (`@TestApplication`, `projectFixture()`) for services and `PersistentStateComponent`, which needs
  `opentest4j` and `junit:junit:4.13.2` on the test runtime; Starter + Driver (`testIdeUi`) is a
  full IDE launch, minutes per run, can't click inside a Compose panel, so a smoke test asserts on
  service state via `@Remote` stubs, Linux with `xvfb-run`, nightly at most.
- Claude Design was tried for this project and dropped. It only produces HTML and CSS, doesn't
  know Int UI or Jewel, and the standalone site closes 14 December 2026 (folded into claude.ai
  artifacts). Don't bring it back; the harness replaces it.
- Run `runHarness` from a worktree, not the main checkout (2026-10-20). The main checkout has the
  gitignored `contracts/.upstream` clone, and the sandbox indexes it for 25+ minutes. Worktrees
  need `local.properties` copied in.
- The Compose tool window takes a few seconds to first render in the sandbox. A screenshot right
  after activating it shows nothing. Not a bug.
- `git worktree remove` fails on long paths once a sandbox has run inside the worktree. Use
  `cmd /c rd /s /q <path>`, then `git worktree prune`.
- Pairing grants the requested scopes intersected with the code's grant, and only fails when
  that's empty. `T3Auth.PLUGIN_SCOPES` is what the plugin asks for, so a read-only code still
  pairs. The "IntelliJ IDEA" client under the desktop's Settings > Connections shows how many
  scopes it got. `source-control:write` joined the list on 2026-10-21 for the composer's branch
  picker (`vcs.switchRef`, `vcs.createRef`); a pairing from before lacks it and the picker
  stays locked with a tooltip until the plugin is paired again.
- Generated union discriminators carry `@EncodeDefault(ALWAYS)` because `T3Json` drops defaults,
  and the server rejects a command without `type`.
- `thread.stop` is a client command since `.20261021.3449` (in `v0.1.2`), sent by upstream's interrupt when
  the server advertises `capabilities.threadStop` and there's no run id (`commands.ts:786`).
  The plugin hasn't adopted it yet; stop session still detaches, upstream's `stopThreadSession`.
- Streams only wait for a reconnect when `RpcConnection.closed` is complete. A server `Die` or
  `Fail` ends the flow, so the UI hosts wrap `thread()` in `threadLoad()` to show it with Retry.
- Upstream's model pick is a composer draft applied on the next turn. Mid-run the plugin keeps it
  as a draft too and sends it with the next message.
- A new thread's workspace (current checkout or a new worktree) is picked in the composer, not
  on creation, as upstream's `BranchToolbar` does: `canOverrideServerThreadEnvMode`
  (`ChatView.tsx:4611`) lets a server thread with no message and no worktree choose until its
  first send. That send goes through `orchestration.launchThread` with `reuseExistingThread`
  and a `worktree` strategy (`commands.ts:634`), not `message.dispatch`. The server claims the
  thread with `thread.metadata.update { expectedEmpty: true }` and refuses one that has
  messages. The answer has no command sequence, so the optimistic message only retires once
  the thread stream acknowledges it. `subscribeWorktreeSetup` streams whole snapshots and
  answers `null` once a finished setup's grace period passes; hold the last one, as upstream's
  `useWorktreeSetup` does. `vcs.listRefs` lists the base branches; the fixture client answers
  a canned set and plays a fake setup over a few seconds. The strip only shows in the draft
  hero state (`shouldShowComposerContextStrip`, `persistComposerContextStrip` off), as a
  drawer under the composer box (`ComposerSurface.ContextStrip`). In local mode a branch pick
  is `vcs.switchRef` on the checkout and a `thread.metadata.update { branch }` ahead of the
  next send (`resolveThreadMetadataUpdateForNextTurn`); a ref that has a worktree only sets
  the branch on a server thread, which is upstream's `setThreadBranch` path too.
- T3 Thread Details' Workspace and Version Control sections (2026-10-24) port upstream's row
  rules (`resolveQuickAction`, `buildMenuItems`, `primaryProjectScript`) but not its git RPCs
  (`git.runStackedAction`, `vcs.init`, `project.update` aren't in the protocol yet). The rows
  run the IDE's own actions instead, `ideActionForGitAction`: `CheckinProject`, `Vcs.Push`,
  `Vcs.UpdateProject`, `Github.Create.Pull.Request`, and the Changes row opens the Commit tool
  window. Only when the thread's `gitCwd` is open in this window and the server is local;
  otherwise the rows are disabled with the reason. A script runs in a fresh thread terminal
  (`ThreadTerminals.run`), typed as upstream's `projectScriptTerminalInput`. The scripts menu
  also lists this window's run configurations (`RunManager`, run via `ProgramRunnerUtil`)
  where upstream lists importable `package.json` scripts; a T3 script stays the primary, the
  selected run configuration takes over only when the project has none
  (`resolvePrimaryRunItem`).
- `LiveServerTest` (skipped unless `T3_LIVE_TOKEN` and `T3_LIVE_THREAD` are set) is how wire
  changes get checked against the real server. Last passed 2026-10-20 against the local desktop.
- Jewel's `Markdown(markdownBlocks, ...)` on 2025.3 defaults `blockRenderer` to a bare
  `DefaultMarkdownBlockRenderer(styling)`, not the one `ProvideMarkdownStyling` set, so renderer
  extensions (image renderers for chips and favicons) silently do nothing and an inline image
  prints as its markdown. 263 reads `JewelTheme.markdownBlockRenderer` instead. Pass
  `blockRenderer = JewelTheme.markdownBlockRenderer` by hand (2026-10-24, two hours lost).
  `runHarness` boots the local IDE (263 here) while `runIde` and users run 2025.3, so a
  Jewel-level change only counts once it's seen on 2025.3: drop `t3.localIde` from the
  worktree's `local.properties` for that run.
- Chat View code blocks highlight through Jewel's `CodeHighlighterFactory` (public, a project
  service). Its `LexerBasedCodeHighlighter` is Kotlin `internal`, which `javap` doesn't show;
  only the compiler says. It finds a language by `MimeType.displayName().lowercase()` through
  `LanguageUtil.findRegisteredLanguage` (id or display name, any case), and Jewel's default
  fence recognizer drops `ts`, `tsx` and `zsh` and gives TypeScript a mime that never
  resolves. So the processor carries the fence word as written (`fenceMimeType`) and
  `ChatCodeHighlighter` resolves it the composer's way and hands Jewel the language's id. It
  also captures the global scheme when asked, not when it re-highlights, so the wrapper asks
  again on every `EditorColorsManager.TOPIC`. No flicker while a block streams: Jewel collects
  with `collectAsState(initial = plain)`, and `produceState` keeps the last value across a new
  flow, so only a freshly composed block shows plain for a frame.
- `IntelliJIconKey.fromPlatformIcon` on 2025.3 loads the Swing icon's resource through the
  plugin's classloader, so another plugin's icon (Kotlin, Markdown file types) logs a SEVERE
  per use and draws a square. Paint the `javax.swing.Icon` into a `BufferedImage` at the
  density and show it with `toComposeImageBitmap()` (`MessageChips.kt`).
- Jewel asks only the first renderer extension that has an `imageRendererExtension`, so chips
  and favicons share one (`MessageChipsRendererExtension` wraps the favicon one). An inline
  content placeholder's width goes through `sp` and rounds; give it a whole pixel of slack or
  the label ellipsises.
- Jewel's `CodeHighlighter` gained a second abstract overload on 262, `highlight(code,
  language: String)`, and the markdown renderer calls it for fence words Jewel has no mime type
  for. A class implementing the 2025.3 interface must declare that descriptor by hand, as a
  plain method (`ChatCodeHighlighter`), or it throws `AbstractMethodError` at runtime.
  `verifyPlugin` doesn't catch it; only running on a 2026.x IDE does (2026-10-27).
- The other way round, 263 dropped `MarkdownBlockRendererExtension`'s deprecated default
  `render(..., onTextClick)`. Kotlin's default `-jvm-default=enable` gives every implementing
  class a bridge that `invokespecial`s an inherited interface default, so `ChatTableBlockRenderer`
  and the chips' block renderer referenced a method 263 doesn't have and `verifyPlugin` failed
  on IDEA and Rider 263 (2026-12-21). `:plugin` compiles with `jvmDefault = NO_COMPATIBILITY`,
  which leaves those defaults to the interface.
- A Search Everywhere-shaped chooser is `com.intellij.ide.actions.BigPopupUI` (public, what
  `SearchEverywhereUI` and `RunAnythingPopupUI` extend), shown with `createComponentPopupBuilder`
  and `showCenteredInCurrentWindow`. Learned on the model picker, 2026-10-21:
  - It measures itself without its list (`ViewType.SHORT`) until a subclass calls
    `updateViewType(FULL)`; Search Everywhere does so when its list fills. Setting the popup's
    size from outside loses to that, and a `setDimensionServiceKey` then remembers the short size.
  - Its list pane asks for `BigPopup.maxListHeight()`; override `createListPane()` to cap it.
  - The new-UI header is UI DSL's `tabbedPaneHeader` on a `JBTabbedPane` with
    `ComplexPopup.HEADER_BACKGROUND`, `BigPopup.headerBorder()` and a bottom line in
    `CustomFrameDecorations.separatorForeground()`. `JBTabbedPane` builds its own label per tab
    and drops the icon; an icon-only tab is `setTabComponentAt(index, JBLabel(icon))`.
  - `JBTextField.emptyText` hides while the field has focus unless
    `TextComponentEmptyText.STATUS_VISIBLE_FUNCTION` says otherwise. `TextIcon` is 0x0 (and logs
    SEVERE) until it has a font.
  - `org.jetbrains.jewel.foundation.LocalComponent` (experimental, not internal) is the Swing
    component hosting a composable, for anchoring a `JBPopup` to Compose content.
- The JCEF web view (#22, 2026-10-27) can't use the browser-session cookie.
  `POST /api/auth/browser-session` takes a one-time pairing credential, not an access token,
  and minting one (`POST /api/auth/pairing-token`) needs `access:write`; the live server
  answers the plugin's token with 403 `insufficient_scope`. So `T3WebViewEditor` adds
  `Authorization: Bearer` to every request to the server's origin (`isServerOrigin`, `ws` as
  `http`) in a `CefResourceRequestHandler`; `/api/auth/session` then says authenticated and
  `POST /api/auth/websocket-ticket` answers. The web app's primary socket only sends the
  cookie, so the socket works only if CEF lets the handler touch the upgrade; the handler logs
  each path at debug to tell. The pages render, but saving needs the scopes the plugin
  doesn't ask for (`settings:write`, `providers:manage`). Asking for `access:write` would
  allow the cookie, at the cost of every user pairing again. Unknown GETs serve the SPA, so
  deep links work.
- JCEF left core in 262 for a bundled, OS and arch specific plugin, `com.intellij.modules.jcef`
  (`plugins/jcef-plugin`, `JBCefApp` in its `intellij.platform.ui.jcef` content module). A
  plugin that doesn't depend on it gets `ClassNotFoundException: com.intellij.ui.jcef.JBCefApp`
  at runtime; `verifyPlugin` doesn't catch it, only running on 262 does (2026-10-27). On
  2025.3.0, our compile target, JCEF is in core `app.jar` and the id doesn't exist (the docs
  say the alias came in 2025.3.1), so a required depends would stop the plugin loading there.
  The plugin has it as an optional `<depends>` with an empty `t3code-jcef.xml`, keeps the web
  view in `plugin.xml`, and calls `JBCefApp` first through `isJcefSupported()`, which catches
  `LinkageError` and falls back to the system browser.

## Style

Kotlin: 2-space indent, 100 columns, trailing commas, explicit types where not obvious, no wildcard
imports. Prose: short, casual, no em-dashes.
