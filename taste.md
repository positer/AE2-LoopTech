# Project Taste

可选适配仅作用于本体参与的调用，借用数据按写入顺序逆序回滚。

## 循环工厂积木控件

- 原生面板沿用 AE2 的边框、背包、状态区与按钮层次。语句靠榫卯、作用域靠连续侧梁和回钩、布尔条件靠六角槽、比较靠菱形、数量靠圆角槽区分。颜色用于辅助识别。
- 快捷页以 GUI 像素计，语句节距 16，层进与侧梁均为 11，包尾实体与节距均为 5。上端接最后一条子语句，下端沿父层轴接后续语句。并列循环各自闭合。
- 积木单击只切换选中与总览，双击按落点编辑。按住 320 毫秒并移出 3 个 GUI 像素后才进入拖动。中央互换，上下接缝插入，循环和分支连同子树一起移动。预览和取消均不得修改源程序，成功落下一次只产生一个撤销点。
- 条件编辑使用独立草稿和历史。只有确认后才写回程序。标题验收同时检查原生机器、循环机器与改名机器的实际画面。
- 白槽的绘制、点击、悬停和 JEI 目标共用实际区域。资源图标由游戏渲染明确的物品或可索引族成员。窗口改变时按当前面板和窗口一起生成不可变的 JEI 尺寸快照。

## 世界交互配方与模拟器

- 适配器以服务端当前配方及实际材料数量为准。配方注册类型与 JSON 序列化 ID 分开核对，资源重载后重新索引。
- 模拟器按输入、保留引发物及两类产物的剩余容量一起确定批量，再执行当刻的库存变更。

- Native text-area content hooks run after the parent applies its scroll transform and viewport scissor. Draw text, selections and caret in content coordinates; subtract the precise native scroll only for visibility tests. Never apply a second scroll offset or recreate a screen-space clip inside the translated pose. Verify scrolling and cursor/click coordinates using native framebuffer evidence, not only top-of-document screenshots.

- Highlight complete source after edits, cache spans and intersect native visible-line ranges; never re-lex soft-wrapped fragments or recolor unrelated screens. Keep Unicode symbol discovery, resource tags and recipe references consistent with supported compiler syntax.
- Both factory languages treat unquoted `//` as a physical-line comment. Mask comments for parsing without changing source offsets or persisted source; preserve quoted slash pairs, old comment forms and original error line numbers. Comment scanner and SFM quote escaping must agree.

- Function default-channel logistics inherit the calling channel, including nested calls and suspended/restored MUST transfers; derive scope from persisted call-site return addresses instead of adding a second unsynchronized context stack. Explicit lexical channel blocks retain their own scope. Keep compiler keywords authoritative for native syntax highlighting and reserved names.
- Campaign completion must select explicit final attempts, reconcile source/JAR/runtime identity and preserve failed originals. Restore only known owned test files against the initial byte manifest after all native clients exit; archive changed helpers before replacement. PowerShell 5.1 JSON arrays must not acquire an extra pipeline array wrapper during manifest validation.
- Code ID input reads only the GUI carried stack. Preserve native caret/selection behavior when it is empty; left click selects the item ID, right click selects actual nonempty container contents or the ordinary item ID. Inspect copies through read-only public capabilities, deduplicate contents, and never drain or consume a resource to discover its ID.
- Viewer drop handlers are optional, version-isolated plugins using public typed APIs. All input routes share native caret insertion and atomic selector/source limits. Native GUI callback tests must disclose synthetic input and verify both client/server inventories plus real save acknowledgements.
- Factory scheduling must respect the existing native world's tick eligibility without loading chunks, renewing tickets, or keeping removed hosts alive. A FULL chunk is not sufficient proof that a factory may execute.
- Recipe-bearing factory item previews must delegate to the embedded native encoded pattern, independently of factory code validity or binding. Let AE2 own Shift and resource rendering; prevent nested factory-pattern delegation and stale outputs after recipe removal.
- Unquantified MUST obligations are channel-local. Migrating an old inflated pending remainder must reduce only uncommitted work and must never restart a transfer that already committed.
- On factory removal, cancel execution and preserve only actual owned resources in the original machine item. Keep resource segments separate when their aggregate exceeds `long`, preserve unresolved native records, subtract only accepted ME insertions, and never materialize expected recipe debt or copy cargo through a memory card.
- Do not place arbitrary queued programs into one dropped item's network payload. Minecraft's native component/NBT quota remains a real boundary; compression alone does not remove it.
- Native acceptance requires exact loaded class/resource identity, all planned scenes exactly once, independent conservation evidence and normal process exit. A failed fixture remains failed evidence even if other scenes passed. Distinguish physical inventories, native CPU orders, standalone production jobs, codec round trips, separate-JVM persistence and synthetic input state.
- PowerShell parameter and report names must remain distinct under case-insensitive lookup. Keep launch and postcondition validation separable: revalidate immutable native evidence through the same complete checks, preserve an original launcher failure, and require an explicit verified checkpoint before resuming remaining gates.
- Large native fixtures must establish connected, active storage and a measured finite initial power budget. Do not silently refill test power or treat inaccessible entity sections as proof that resources disappeared.
- Actual chunk unloading requires native lifecycle callbacks and destroyed old nodes, beyond loss of FULL-chunk accessibility. Separate fixture endpoints beyond the pinned ticket dependency radius and keep complete tests beyond every earlier fixture's remaining ticket influence.
- Shutdown queue fairness must preserve every native task, completion condition and final save. Bound only the demonstrated shutdown call site, and explicitly advance native pending tasks when the outer shutdown clock can otherwise prevent progress; never substitute a forced exit or a pre-save for normal shutdown acceptance.

- Resolve pack recipes from the active server recipe manager and refresh on recipe/tag reload. Never use a namespace whitelist or advertised result alone as proof of a craftable recipe.
- Preserve complete AE item keys, nested custom data and numeric tag types. Compare actual selected inputs and assembled output through native recipe rules; classify random tool effects before evaluating remainders.
- Keep native world-output identity credits private to one CPU job and match them only to exact declared inputs. Explicitly persist network-only map markers without changing global item equality.

- A Crafting Ripper accepts an entire job: validate the whole chain before extracting initial stock, then execute all selected recipe layers synchronously and charge 50 AE once per job. One pattern per tick does not satisfy this contract.
- Order compressed batches by dependencies among the selected recipe SCCs. Downstream consumers must not steal the seed before an upstream growth cycle runs; replay regression schedules against actual credited stock, including cycles feeding acyclic outputs.
- Assign the ring terminal and supercomputing interface ownership from recipes actually selected for the order. Unused reversible recipes in the automatic catalog must not make an otherwise acyclic plan require the ring terminal.
- Treat reversible compression/decompression as conversion of existing material, not a source of net growth. Recognize conservation from exact recipe ratios without item-ID exceptions, and preserve mixed plans that consume available compressed stock before crafting the remaining demand.
- Keep gameplay acceptance helpers outside production source sets and JARs. Launch new isolated PCL worlds, verify exact inputs/outputs and real native CPU calls, capture the framebuffer, and preserve existing saves. Cached network power estimates are not an exact per-call energy meter.

- 可更换的磁盘按标称容量为原生合成 CPU 提供资源，换盘只更新贡献值，保留现有集群和订单。
- 定向 FE 验收使用同代原生能力并比较模拟、提交及真实可抽取 AE，聚合储能表读数可能延迟。
- 虚相科技（AE2VE）中枢兼容只以壳体替代固定蓝图，真实方块实体继续执行原生 tick；实体槽位按确定顺序独占分配，跳过已退役自毁方块（`machine_chamber`）。不抢占外部活跃或未加载结构的绑定，但允许接管已失效外部遗留绑定；自加载范围收敛至集成中枢占地，区块卸载不得抹除剥离枢纽运行进度。

- Prefer small, explicit version adapters over conditional branches scattered through feature code.
- Keep registry names stable, lowercase, and namespaced under the final mod ID.
- Treat server state as authoritative; client code renders and requests actions.
- Use data-driven recipes, tags, loot, and world generation where supported.
- Avoid reflection across Minecraft versions when a narrow adapter is possible.
- Add regression tests alongside behavior with meaningful compatibility risk.
- Keep comments focused on version-specific reasons and non-obvious invariants.
- Optimize measured AE2 hot paths only; preserve network semantics and security checks.
- Prefer public AE2 APIs. Isolate any Mixin or internal hook behind a version-specific boundary and a regression benchmark.
- Model recipe computation as integer resource transitions; returned plans must be replayable without negative intermediate inventory.
- Bound graph algorithms by both depth and explored states, and never report budget exhaustion as proof that no solution exists.
- Keep material quantities and compressed plan counts in `long`; state-count limits remain `int` because they bound allocated search memory.
- Version adapters may expose shared solver entry points, but AE2 inventory discovery, security, and crafting-job submission stay server-authoritative and version-local.
- The ring terminal and supercomputing interface remain UI-free AE2 network service nodes. The Crafting Ripper explicitly reuses AE2's pattern-provider menu/screen and configuration controls with a 36-slot visible window over dynamically growing pattern storage; no separate visual language or duplicated priority workflow is introduced.
- Build reverse producer indexes before relevance traversal; never rescan the full recipe list for each newly required resource.
- Compile graph recipes as sparse touched-resource transitions. Dense per-recipe vectors require benchmark evidence before introduction.
- Preserve breadth-first minimum-application semantics and explicit budgets when optimizing; performance claims must name their bounded input and avoid claiming mathematical optimality for Pareto-frontier search.
- Keep responsibilities strict and independently useful: the recipe-ring terminal alone owns cyclic SCC plans and material reserve policy; the supercomputing interface alone owns ordinary acyclic acceleration. When both are online, they cooperate without either becoming a prerequisite for the other's graph class.
- Treat the 16-cycle value as execution metadata for cyclic seed retention; never subtract it from the current order's usable inventory. External inputs are charged exactly to the requested balance.
- Aggregate reachable dependencies with reverse indexes, SCC condensation, checked integer balances, and compressed executable batches. Never recursively expand repeated subtrees or tera/peta-scale pattern applications.
- When multiple producers can satisfy one resource, consume stock-supported batches before selecting another route; never report missing material when a combination of available routes is sufficient.
- Drive connected textures from `IGridNode.isActive()` through the node listener so visual state matches channel and power availability.
- Prefer eliminating work through graph aggregation and compressed arithmetic before considering JNI, handwritten machine code, or other platform-specific execution paths.
- Every internal AE2 fast path must preflight semantics and return control without mutation when qualification fails or checked arithmetic overflows.
- Discover recipes by live recipe type and demonstrated inputs, never by recipe-book visibility or a shaped/shapeless class whitelist. Keep component witnesses local to the supplying grid, coalesce storage refreshes, and preserve witnesses while CPU stock is reserved.
- Keep world-dependent crafting on a CPU-job-local native continuation. Persist actual-output identity credits with physical stock and payment; never alter global AE key matching, advertise fabricated fixed world data, or replay completed steps through AE2 after the provider disappears.
- Force required internal Mixin targets to transform during mod startup and verify exported target bytecode in the release gate; packaging or source-text checks alone do not prove takeover.
- Distinguish quantity scale from distinct-graph scale without turning that distinction into a fixed admission ceiling. P-level counts stay compressed in `long`; distinct keys and nodes retain their unavoidable `Omega(V + E)` traversal cost, but every graph AE2 can enumerate remains eligible and planning capacity scales with the discovered graph.
- Publish block documentation into AE2's existing cross-namespace `ae2guide` resource tree. Use `item_ids` for the native hold-`G` item link, mirror translations under `_zh_cn` at the same page path, and never create a standalone GuideME guide, guide item, screen, or key handler for these UI-free service blocks.
- Express module ownership through one shared takeover policy: acyclic graphs belong only to an active optimizer interface and cyclic graphs belong only to an active ring terminal.
- Keep the no-service gate ahead of graph discovery and the graph-ownership gate ahead of every AE2 calculation-state mutation. A declined hook must not create child state, extract stock, write missing/emitted items or pattern counts, or cancel the callback.
- Keep PCL acceptance instances addon-only and generation-specific. Provision through an explicit dependency whitelist, require PCL independent-instance mode, forbid directory links, and never seed them from ImmortalStorage configs, saves, logs, options, or mod collections.
- Universal cells must advertise preferred storage from a non-mutating capacity probe: a full cell declines the key and the next compatible cell accepts it. Never rely solely on a drive wrapper's fallback pass for multi-cell spillover because optional key-type integrations may select mounts through `isPreferredStorageFor`.
- Treat M and infinite Loop Storage as aggregate DISK-style pools, never as per-key-type partitions. M capacity is exactly 63 times the tier's original single-type ceiling; infinite has no aggregate limit. Only k tiers expose and enforce a type counter.
- Carry every handled plan's compressed schedule into CPU execution. Ring-owned schedules are strict and never skip a blocked cyclic batch; optimizer-owned schedules avoid repeated scans of AE2's unordered task map. Unscheduled jobs must execute exactly as AE2 originally does.
- Persist compressed execution by batch index and remaining `long` count. Never expand batch repetitions for dispatch or save data, and advance only by patterns AE2 reports as successfully pushed.
- Keep optimizer face textures invariant under 90-degree pixel rotation so `cube_all` faces read consistently from every direction. Connected and disconnected states must share geometry while differing clearly in illumination.
- Treat cyclic carrier stock as crafting-CPU-private state from initial extraction until job finalization. Never expose a seed to network storage or the requester while any scheduled ring operation can still consume it.
- Deliver ring final output as net growth, not gross provider output. Persist the initial final-output reserve, flush pre-completion backlog when dispatch completes, and return the reserve through AE2's normal CPU inventory finalization.
- Complete a ring job only when its compressed schedule is finished, requested net output is zero, and no final-output carrier remains in flight. Do not gate completion on unrelated `waitingFor` keys; AE2 finalization owns residual CPU inventory and non-final bookkeeping.
- Treat returned cyclic net output as satisfying `remainingAmount` independently of `CraftingLink` routing. Standalone crafting-terminal jobs intentionally have no requester; zero direct routing must leave output in CPU inventory for native `finishJob -> storeItems`, not hold the CPU busy.
- Keep simultaneous module behavior owner-local and job-local. Ring recycling must require `RING_TERMINAL`; optimizer-owned acyclic jobs must retain AE2's normal final-output path, and no cursor or reserve may be static or network-global.
- Render the optimizer as a readable hash-grid compute core at native 16x16 size. Keep four intersections and eight rail endpoints rotationally paired; state changes may alter illumination but never geometry.
- Use the connected recipe-ring terminal as the mod's visual identity: render its real face texture as three contiguous isometric faces, preserve hard pixel edges, and limit shading to necessary face lighting. Never add a silhouette border, seam stroke, or decorative cyan outline to the cube itself. Inset it inside a complete square PNG viewport frame that occupies all four outer canvas edges, remains visibly separate from the cube, and uses dark steel, metal-grey, cyan signal, and dark inner-edge layers.
- Treat PCL test worlds and runtime state as immutable user data. Deployment may refresh only explicitly managed launch metadata and pinned mod JARs; it must never delete an instance directory, must reject locked worlds, and must prove save manifests unchanged before reporting success.
- Keep AE2-lightoptimizer in its own Git root and GitHub repository. Never add ImmortalStorage as a remote, subtree, submodule, shared worktree, or source dependency; exchange only explicitly published external artifacts when a future integration requires it.
- Build block recipes only from stable AE2 components available in both maintained generations. Preserve identical shaped layouts while using each Minecraft generation's native ingredient JSON form, and expose every recipe through both JEI and the block's GuideME page.
- Recolor-derived Minecraft assets must retain the source PNG dimensions, alpha, pixel geometry, and per-pixel detail. Loop Crystal Block and Powder are deterministic grayscale recolors of AE2's quartz block and Certus Quartz Dust textures; never replace them with enlarged item sprites or invented details.
- Treat the ten Loop Storage core PNGs from `Minecraft Forge Workspace/design/process_core/` as immutable user-authored inputs. Copy their encoded bytes directly, lock their SHA-256 values in tests, and never redraw, resize, recolor, optimize, or re-encode them.
- Limit Loop Storage visual changes to explicit source-RGB-to-target-RGB tables over the matching native AE2 cell PNG. Preserve dimensions, alpha, coordinates, silhouette, and every unmapped pixel; k shells use the approved darker grey table, M shells the approved grey-black table, and only the infinite shell/core use the approved purple tables.
- Reuse each pinned AE2 generation's drive-cell model byte-for-byte. External references to AE2's native `drive_cells` and `storage_cell_led` textures are intentional; never copy, replace, or embellish their geometry or LED details.
- Keep Loop Storage's hard mod prerequisite limited to AE2. Enumerate `AEKeyTypes.getAll()` and consume each registered type's native `getAmountPerByte()` value at runtime; never import optional storage-addon classes or add Botania, Ars Nouveau, FE, Soul Energy, or similar metadata dependencies.
- Account universal-cell capacity by key type: aggregate quotient/remainder state before rounding the final partial byte, use checked arithmetic, and derive both insertion and status boundaries from the same summary. Keep capacities, k-tier type overhead/limits, explicit infinity, and idle drain authoritative in `LoopStorageTier` for both adapters.
- Keep every client model/tint registration behind a `Dist.CLIENT` mod entry point. Common storage registration and dedicated-server class loading must not resolve Minecraft client classes.
- Implement portable Loop Storage by subclassing AE2's `AbstractPortableCell` and sharing the universal tier provider/handler. AE2 must remain authoritative for its terminal, battery, energy-card upgrades, charging, idle drain, and powered insertion/extraction; do not duplicate those systems or implement `IBasicCellItem`, which would let AE2's single-key handler capture the universal cell.
- Build portable textures only from AE2's native four-layer portable-cell assets. Recolor the housing with the approved k/M/infinite LUT, preserve finite side layers byte-for-byte, recolor only the infinite side with the approved light-purple LUT, and continue referencing native AE2 LED/screen layers.
- Express the infinite-cell TNT conversion as data-driven `ae2:transform` with the `explosion` circumstance and an explicit 64-core-plus-housing ingredient list; do not add a custom event handler when AE2 already owns the transform semantic.
- Set `processResources.filteringCharset` explicitly to UTF-8 in every adapter that expands bilingual metadata. Scope template expansion strictly to `META-INF/neoforge.mods.toml`; never filter JSON, GuideME Markdown, PNG, or any other resource. Keep non-ASCII Gradle-property values in Java Properties `\uXXXX` form so platform-default console encodings cannot corrupt the packaged TOML.
- Ship one semantic mod version across both maintained adapters. Name release artifacts with their Minecraft generation, verify embedded metadata before publication, and keep the previous Git tag available as the rollback boundary.
- Keep `CHANGELOG.md` free of all time information. Release headings contain versions only; shared automated contracts reject calendar years, numeric dates, clock times, month or weekday names, relative-time words, and Chinese date/time expressions while permitting semantic and Minecraft version numbers.
- Treat `README.md` as the authoritative current-version public contract. Every release update must keep its bilingual identity, supported-version matrix, complete feature/recipe/integration surface, installation guidance, verification status, release links, and isolation boundaries accurate and internally consistent.
- Structure `CHANGELOG.md` by version group: each version contains only its own changes, with that version's complete English subsection immediately followed by its complete Simplified Chinese subsection. Never group all English versions separately from all Chinese versions, and never copy later-version changes into an earlier version.
- Mod isolation is a release-blocking invariant: source, build outputs, packaged JARs, PCL instances, and GitHub assets must contain only the generation-matched AE2LF artifact and explicitly pinned runtime dependencies. Optional Create/Mekanism compatibility remains conditional data-only integration; never bundle their classes, JARs, configs, saves, or directories, and never copy or reference ImmortalStorage state.
- Crafting Ripper execution preflights the complete selected chain against live recipe semantics and detached CPU stock before committing. Keep all repeated quantities in checked signed 64-bit arithmetic and consume compressed ring schedules without expanding repetitions; preserve remainders, cyclic seeds, cancellation and requester backpressure.
- Charge Crafting Ripper idle and active work at 5 AE/t, plus exactly 50 AE per committed whole-chain rip. Retrying delivery must not charge or calculate again.
- 2026-11-10：循环卡不再禁用手动样板。按完整产物键（含组件）排除被手动样板覆盖的全部自动配方，缺料不得自动换方；其他产物继续发布真实配方。样板库存按最后占用行扩容并保留一整行空槽；原生菜单只同步四行窗口，翻页确认前拦截旧窗口操作。不得给动态配方编造静态产物。
- Loop Card uses the pinned native AE2 acceleration-card PNG as the immutable shell. Change only the central emblem; preserve dimensions, alpha, cyan side contacts and red status pixels exactly. Its recipe uses the user-confirmed advanced card, not the basic card.
- Portable FE-to-AE charging uses AE2's configured unit conversion and native charge limits. FE capability simulations are read-only; the 26.1.2 transactional adapter must commit both energy amounts and inventory components atomically. Refresh cached portable inventories after external component changes to prevent stale FE resurrection.

- Product branding is AE2-LoopFactory (AE2LF). Preserve the existing ae2lightoptimizer mod ID, registry/resource namespace, Java packages, artifact prefix and managed PCL instance identifiers for compatibility; use the new GitHub repository URL in current documentation.
- Factory blocking admits one recipe invocation at a time until that invocation returns its full primary output through its own provider source interface. Persist remaining output debt with the immutable recipe. Byproducts, unrelated main-network stock, empty machine inventories and stopped code cannot release this gate. Once paid, allow the next invocation while older code finishes; never preflight machine contents as a blocking-mode condition.
- Loop Factory provider art replaces only the native yellow/orange palette with neutral grey; preserve the native grey shell and pixel geometry. Keep the handheld encoder a grey-black smartphone with separated blue code rows. Retain editable Blockbench projects and deterministic source palettes.

- Provider arrow geometry uses an up-facing base model with arrows on exactly four lateral faces; front and rear are arrow-free. Rotate the whole model using the pinned AE2 oriented-provider direction table. Keep Blockbench source, exporter and runtime blockstates consistent.
- Invisible runtime QA suppresses window creation visibility before startup and captures actual framebuffers. Model review screens are labelled as test views, and nonexistent gameplay never receives a fabricated UI screenshot.

- UI language resolves on the receiving client. Keep `en_us` and `zh_cn` strings separate; never concatenate bilingual labels, statuses or tooltips. Program code and user-defined names remain verbatim.
- Recipe-page, upload and save actions use distinct native AE2 icons (crafting, upward arrow, return). Match tooltip and narration to the action; leave sufficient title width and disable unavailable actions.
- After language reload, real UI capture must wait for both resource completion and overlay fade-out. A loading overlay screenshot cannot establish final visual acceptance.


- Never treat a fixture's finished flag as success. Aggregate independent report status, row assertions, invisible-window state, normal shutdown and process exit; preserve failed intermediate evidence.
- Test shared-world operations against exact initial balances, including stock left by previous fixtures. Do not assume an empty destination or erase stock to make an assertion pass.
- Bound user-code nesting and avoid backtracking regex for wildcard selectors. Preserve source-declaration budgets across continuation without introducing a virtual physical inventory.
- Long code must survive C2S actions, S2C sync, UTF-8 encoding and binary NBT. Split on Unicode-safe boundaries and read legacy single-string saved data.
- SFM timers and pulse edges use persistent machine state. Never reset elapsed time or replay a held redstone signal during item inventory loading or process restart.
- Report measured audit-body time separately from full server tick time. A bounded world stress pass does not prove arbitrary addon or infinite-load compatibility.

- Treat a tag as a set of machines and quantities as group-wide limits. Preserve endpoint identity independently of wrappers, and cap a PUT source group by per-key initial availability so received resources are not re-exported in that same operation. These are numeric ceilings, never new physical buffers.
- Function definitions have program scope regardless of textual or nested placement; resolve forward references after parsing, skip bodies at declaration sites, and reject name collisions and mismatched end markers.


2026-09-09 loop timing update: recipe programs must complete one round and reject unconditional loops even with waits; only recipe-free programs may run continuous yielding loops. The finite recipe lifetime budget remains. Ordinary instructions execute in the current tick, with explicit wait/redstone suspension and visible watchdog errors. Native English and Simplified Chinese Loop Factory guides now separately cover setup, editor icons, binding, group quotas, selectors, Pn, functions, blocking and supported SFM clauses.

2026-09-09 循环时序更新：有配方必须完成一轮，即使带等待也禁止无条件循环并保留有限指令预算；只有无配方允许实际经过正时长等待/红石的持续循环。普通指令在当前 tick 执行，等待/红石显式暂停，执行保护以错误呈现。中英文原生工厂指南分别补全搭建、图标、绑定、组额度、选择器、Pn、函数、阻挡模式与 SFM 支持范围。

Ordinary quantities advance after partial or zero transfer; must quantities require full completion. Tasks wait independently. 普通数量完全受阻时跳过，部分成功也可继续；must 要求足量完成，各任务独立等待。


2026-09-09 latest accepted contract (supersedes earlier zero-transfer waiting and primary-return-only rules): ordinary PUT advances even when zero is accepted and after partial success; must quantities accumulate in the owning task until complete. GET must declares the corresponding output obligation. Concurrent tasks retain separate continuations. Blocking now waits for complete code execution and physical resource settlement, not merely primary return.

2026-09-09 最新确认规则（覆盖旧的零搬运等待及仅主产物放行规则）：普通 put 完全受阻跳过、部分成功可继续，must 数量在本任务中累计足量才继续；get must 声明对应输出义务。并行任务各持有流程。阻挡模式等待代码完整结束及实物结清，不再仅凭主产物返回放行。


Recipe output references: O1, O2, ... select native recipe outputs in order, independently of P1, P2 inputs. They support transfers, HAS, exclusions and must; missing recipes and out-of-range output indexes are errors. 配方输出引用 O1、O2 等按原生配方产物顺序编号，与 P1、P2 输入独立，支持物流、has、反选和 must；无配方与越界输出编号报错。

- GuideME 21.1.1 wraps only at whitespace. Chinese guide prose must provide break opportunities at natural punctuation boundaries; preserve inline/fenced code and YAML identifiers. Verify native screenshots rather than treating a loaded GuideScreen as proof of readable text. Modern GuideME already handles CJK more gracefully; resources remain equivalent across generations.

## Guide and native flow conventions

- Keep runnable guide examples in `tools/runtime-factory-probe/examples/catalog.json`; `sync-guide-examples.py` synchronizes both native language trees. FactoryGuideExamplesTest checks compilation in the declared recipe mode and exact code identity across all four guides.
- GuideME pages are MDX: comments use `{/* ... */}`, not HTML comments. Native guide checks must inspect compiled document content, not merely the screen class/page id; an error screen can retain both.
- Restore every source-declaration field, including must, before a later PUT. Waiting before the first transfer and waiting after partial transfer are separate persistence cases.
- Test complex crafting through actual AE2 calculation/submission and real furnace processing; output appearance alone does not prove complete execution or buffer settlement.

- For the pinned modern GuideME, reset the explicit-newline width accumulator in a client-only compatibility mixin. Native validation checks rendered text bounds and short-code height in both languages; no production dependency on the probe or decompiled debugging sources.


## Cross-generation native factory transport

- Synchronize factory semantics across both generations, but implement native capabilities against each generation's API. Legacy handlers use simulation, bounded extraction and recoverable remainder handling; modern handlers share one transaction and abort on changed acceptance. Never copy an old dependency JAR into the modern runtime.
- Treat FE identity as both AE key family and exact key id (`appflux:flux` / `appflux:fe`); GTEU is not FE. Reuse PortableEnergyMath instead of classifying the whole Flux family. Native resource identity remains `neoforge::fe`.
- Every nonblocking order owns its VM and MUST remainder. Audit per-order admission minus completion equals activity on every tick, including returned-output code tails; a shared concurrency cap is not a per-pattern cap. Ordinary zero acceptance skips, while inherited GET MUST obligations still wait.
- Describe real external-mod tests separately from registered capability fixtures. A passing interface fixture does not establish compatibility with every uninstalled mod. Keep immutable failed attempts and artifact manifests; acceptance requires the actual final build.


- Factory transport performance: resolve fallback capability faces lazily within one operation, snapshot origins before mutation and never snapshot destinations unnecessarily. Keep no cross-tick inventory/handler/membership cache without explicit invalidation. Batch membership uses one live grid traversal per tag; preserve deterministic packed-position order and same-endpoint/overlapping-label semantics.
- Performance assertions must separate deterministic work reduction from noisy elapsed timing. Compare old/new membership in the same world with alternating sample order and verify equal results around removal/replacement. Full stress timing includes compiler/codec overhead and is diagnostic, not a universal TPS estimate. Do not improve measured throughput by reducing MUST requirements, wait/redstone semantics, job independence or concurrency correctness.

- Validate the complete logistics destination token sequence; an explicit `on` must have a valid face. Recipe unconditional-loop checks use constant expression evaluation without querying the world, preserving dynamic conditions and recipe-free yielding loops.

## AE2 terminal rendering and save compatibility

- AE2 multipart terminals must compose the native `display_base` housing with transparent status masks. Never bake an opaque terminal face into the custom texture: the custom asset owns only the lit pixels and must use the native tint indices so part dyeing remains authoritative.
- Item models for AE2 terminal-like parts must expose the same `front_base`/`front_bright`/`front_medium`/`front_dark` layers as the placed multipart. A working placed part does not prove the inventory model is correct; capture the registered item model through the native item renderer.
- A block-state property is save data. When narrowing placement choices, keep the old property domain available for existing worlds, force the new placement choice in `getStateForPlacement`, and make legacy vertical states render without flipping the intended top face. Never remove a property that an existing saved state may contain.
- Verify pattern-slot compatibility with a real client container action (`QUICK_MOVE`) against the unmodified AE2 menu. Direct block-entity inventory insertion or a source-text check is not acceptance evidence.
- The hidden-client shutdown path must wait for the integrated server to reach `isShutdown()` across ticks. Throwing immediately after an asynchronous disconnect leaves the test process alive and invalidates the “normal shutdown” gate.
- A code editor screen must consume the configured inventory key before `AbstractContainerScreen.keyPressed`; otherwise typing `E` closes the menu. Escape remains the only close key.
- Pattern-panel masks carry shape only. Preserve AE2's native 100-pixel mask union as the colored face footprint on the first rendered layer, then overlay the 32-pixel Recipe Ring Solver core on the last rendered layer with alpha 96/160/255. Discard source colors and let AE2's tint indices color both layers. The item model must be AE2's native pattern-terminal `display_base` structure with only `front_bright` / `front_medium` / `front_dark` substituted; never add a custom item base or GUI lighting override. 1.21.1 must explicitly supply opaque fluix variants for non-`AEItems` PartItems.
- The factory pattern panel exposes only the processing page. Force `EncodingMode.PROCESSING`, disable unsupported slots where possible, move remaining unsupported slots/widgets off-screen, and place the factory-page button at the original crafting tab coordinate.
- Use AE2's native `TabButton` with `Style.HORIZONTAL`, the `TAB_CRAFTING` icon and the standard 22×22 message tooltip for the code-page switch. Do not substitute a generic `IconButton` where a native tab is required.
- Keep code editing inside the native `MultiLineEditBox`: expose only cursor/text-field operations, use four-space Tab/Shift+Tab indentation, preserve the current line indent on Enter, and render syntax colors from the editor's own text pass rather than a screen overlay.
- Do not add predictive completion or a completion popup to the code editor. Keep Tab / Shift+Tab indentation, indentation-preserving newline behavior, and syntax highlighting only.
- The handheld encoder displays every tag of each visible machine through blocks at the machine's projected screen position. Shift+right-click removes the selected tag from one machine; Ctrl+Shift+right-click removes it from directly connected same-type machines.


### Terminal execution refresh contract (2026-09-13)

- Terminal redstone inputs restart on a rising edge, never on each powered tick. Installed-program changes cancel old runs immediately and defer one fresh start until an eligible owner tick. Compare program/binding content so same-code saves and unsaved drafts preserve progress.
- Before cancelling any run, transfer only physically owned input/output and native recovery records to durable recovery. Never turn source quotas or expected debts into cargo, merge long-sized recovery segments, undo already delivered transfers, or leave old pulse/call/wait/MUST state running.
- Persist pending restarts. Suppress edit callbacks during NBT pattern loading and reconstruct the installed-program comparison baseline; ordinary chunk loading is not a code edit. Keep provider order lifecycle separate.
- Diagnose routing against actual saved code and label membership. Channel isolation scopes declarations and quotas; physical tags may overlap, and shared machine inventories are not partitioned by channel. Keep the original player world read-only during reconstruction.
- Report native fixture boundaries explicitly: synchronous server-thread lifecycle calls, binary NBT and seeded cargo do not prove physical mouse input or a new unload/full-stress campaign.

### README documentation contract (2026-09-13)

- Keep the public README a current product and implementation description, not a chronological dump of every development run. Put detailed measurements, failed attempts, hashes and raw observations in dated archive reports and link them from the README.
- Always distinguish the public GitHub release from local PCL development builds. A verified local JAR is not a release claim.
- Keep English and Simplified Chinese sections behaviorally aligned, including supported versions, installation, compatibility boundaries, and known saved-world corrections.


## 2026-11-10 AE2 视觉对齐

- 2026-11-16：工厂网络终端侧面、背面独立表达散热与接口，手持终端采用同系金属／代码屏；像素源集中于 `align_ae2_visuals.py`，Blockbench 内嵌贴图必须与产品 PNG 字节相同。只调整侧背或手持外观时用 `--only-terminal`，保护正面、顶底、历史朝向、碰撞和物品变换；不得因贴图工作擅自提高产品版本号。

- 接口线缆按用户裁定始终为完整立方体；视觉优化不得擅自改成细线缆、连接臂或改变碰撞与网络连接。
- 使用各世代固定 AE2 依赖中的实际外壳与原生 UI 控件。机器核心图案及状态辨识保留；存储核心和面板透明遮罩保持原始字节。
- 面板运行时直接组合 AE2 外壳／状态层；Blockbench 源文件必须反映其真实 12px 外壳和 8px 后部连接结构，不再以单片方盒冒充完整模型。
- 既有资源生成或 Blockbench 导出后运行 `tools/align_ae2_visuals.py` 收口，重复生成必须一致；不得让旧的 SFM 外观覆盖新的 AE2 外壳。
- 上传页使用 `BackgroundGenerator` 与 `AE2Button`，配方切换用横向 `TabButton`；保留服务器列表、UUID、原生编辑器与完整名称提示。

- 1.21.1 的 `Screen.render` 会先执行背景模糊；自定义窗口与标题必须放在 `renderBackground` 的原生背景之后。渲染通过与视觉清晰是两项验收，保留模糊反例并比较原生边框像素。


## 2026-11-10 编码终端 UI 对齐

- 原版 `crafting_grid_title` 是所有编码模式共用的“样板编码”标题，不能在仅加工的面板上隐藏。
- 编辑页复用原生标题与背包锚点（top 6；left 8；bottom 84／26／95），避免另写偏移制造风格漂移。
- 打开代码页沿用原生工作台图标；返回仅加工配方页使用加工图标。22px 水平页签与边框重叠 3px，并与编辑区域对齐。
- UI 对齐需与同语言下实际打开的原版页面比较槽位和标题像素，不能只证明继承了同一个 Screen。

- 2026-11-10：合成撕裂者显式使用 AE2 样板管理终端的 `Scrollbar.BIG` 皮肤与原生拖动／滚轮处理；不要将默认构造器对应的创造背包滑块误认为 AE2 专用皮肤。

- 2026-11-10：超算频道容量按当前网络接入节点判定，不依赖活动状态，避免超频道与启动阶段的自锁。只乘原生有限容量，保留零、无限和已有倍率；不改全局频道模式，不持久化临时加成，多个终端不叠加。
- 2026-11-10：网络节点容量、连接容量和无控制器总限制必须一起验收；原有无环计算所有权与频道增益相互独立。对原生线缆的邻接识别读取 AE2 节点宿主能力，不能只判断方块实体是否实现接口。重复终端需跨多个选举周期持续稳定。
- GuideME 手工维护页面保留 UTF-8 与 LF，保持原生资源、现有文档门禁和生成结果一致。

## 2026-11-10 工厂性能与原生拆解

- 批量网络查询允许在单次调用内建立负责人映射；不跨调用缓存世界成员、区块或网络归属。单节点查询保持直接读取。选举继续遵守供应器优先与坐标顺序。
- 不改变续体存储格式来换取解释器性能。指令参数缓存必须受当前程序大小约束；循环检测中的调用栈快照保持不可变，并在 CALL／RETURN 时更新。零提交不能消耗来源预算。
- 机器拆解沿用 AE2 原生扳手、权限与库存回收流程，避免新增绕过保护的破坏事件。切换方块实体基类时保留既有节点 NBT 键，使用该基类的序列化回调。
- 原生验收包含拆后再放与再次拆除，以及尾部稀疏样板、升级卡和实际物料守恒；测试夹具写入样板后再装载任务，不能无意触发编辑取消。
- 报告微基准时明确调用深度、指令数、预热与计数方式；分配下降比例不能当作整服 TPS 或吞吐提升。

## 2026-11-10 网络样板导入

- 导入按钮只发送意图，由服务器从 ME 与同网络真实样板库存提取物品；不得把循环卡自动发布的配方或执行器的临时配方当作真实样板复制。分子装配室只读取原生菜单对应的手动样板槽，不读取材料／产物槽。
- 重用 AE2 的 `IconButton`、图标、提示和原生背景，不绘制一套外观近似的按钮。按钮与已有标题、优先级、升级槽和滚动条之间须留出空间。
- 分批移动时保留当前机器槽位，批量触发目标库存更新，服务器逐步复核网络和来源状态；关闭菜单只取消未提交工作。高索引库按占用索引访问，不能按逻辑容量扫描所有空槽。
- 视觉验收以实际渲染的中英文、多缩放、悬停和禁用帧为准。记录窗口实际 GUI 比例，不把请求的比例当作生效比例；同步字段更新或资源重载完成后等待稳定渲染，再截取当前状态。

- 全向连接器以原生 AE2 单个虚拟枢纽承载同频道的星形网络，节点和虚拟边不另建频道分配器。卸载／移除即销毁对应边，最后一个端点离开时销毁枢纽，禁止为连接而强载区块。白色适配只在依赖贴图的同一像素坐标变换色板，外壳模型、UV 和放置形状直接引用原生无线访问点。

- 全向连接器粒子只在客户端渲染，沿用服务端同步的 AE2 原生在线状态与频道绑定状态；不新增耗能门槛。轨迹与粒子尺寸必须在自身方块内，越界前移除，解绑／离线／卸载时终止。

- 工厂网络线缆保持完整立方体；按用户最新修正，使用 0.0.5 初版低色差浅灰纹理，禁止风格收口或 Blockbench 导出重新覆盖为高对比金属网格。原始 PNG、运行贴图与编辑源内嵌纹理必须一致。

## 2026-11-12 全向连接器拆除与状态写回

- 方块实体被移除时，坐标上的方块已经变成空气；凡是“由实体派生方块状态”的函数（本模组的 `updateBlockStateFromBlockEntity`），必须先在方块仍位于该坐标时才计算，否则 AE2 的 `markForUpdate` 会在拆除过程中把空气写回连接器，表现为首次破坏被挡回、频道丢失。
- 这类缺陷只能在真实服务端复现：`detach → GridConnection.destroy → validateGrid → Grid.create → setGrid → notifyStatusChange(POWER)` 是同步链，静态阅读看不出；诊断要先抓完整堆栈再改代码。
- 反向对照是必需证据：新增的“一次性破坏”断言必须用回退修复的制品跑一次并确认失败，再用通过版跑一次；两代各自留档。
- 方块实体的移除路径（`setRemoved`／`onChunkUnloaded`）不得写方块状态；区块卸载/重载与拆除共用该路径，改动要在两代同时验证。

## 2026-11-17 循环机器的原生复用与验收

- 继承非网络 AE2 方块实体时，网络能力注册不能替代 `clearRemoved → scheduleInit → onReady` 的初始化调度。节点销毁后不得用同一个 managed-node holder 重新 `create`；离线探针用真实隔离机器。
- 原生 `getUsedChannels()` 包含下游转送量；验收机器占 1 频道时按原生 controller route 区分本地需求与下游需求。零待机、零自身频道能耗与频道分配分别观察，不能用 idle=0 替代完整能耗结论。
- 网络转换遵循原生单位与额度，但不能复用会夹紧容量、填充实体输出槽的路径；只有网络实际接受的产物才扣余额。模板必须是已标记循环磁盘，反相卡需要真实持久化升级库存。
- 精确复用贴图以像素与几何合同验收：聚合器只改核心，进刻器区分世界与物品坐标模型。菜单沿用原生组件、升级面板与槽位背景，资源引用和 schema 验证不能替代真实窗口检查。
- 追加 tick 不修改世界时间、不取消第三方调度；每次重新取目标状态/实体并用 finally 释放重入保护。倍率按卡片倍数归一化保存，默认跟随最大值，玩家选择通过真实客户端消息验收。
- 进刻器页面只呈现输入框中的一份倍率数字，原生滑条不再单独显示当前值、范围或端点数字。拖动时立即更新同一个输入框，即使输入框仍聚焦；输入数字同步原生滑块位置。禁止重新引入 Minecraft 通用黑色滑条；AETextField 必须关闭原版 EditBox 边框，避免覆盖其原生 AE2 绘制。
- 进刻器滑轨固定横向；原生滑块旋转时必须连同事件坐标变换一起处理。界面高度压到 136px，控制行与背包标题仅保留约 4px，不以额外说明或重复数字填充留白。

## 2026-11-18 注册域与水晶科技

游戏注册域和主加载器 ID 使用 ae2lpt，AE2LpT 保留为品牌名。旧域仅用于兼容读取。跨模组同款材质优先使用运行时调色板，保留上游透明度与轮廓。

## README 展示页

仓库 README.md 是可直接粘贴到独立 Markdown 展示页的单文件玩法指南。英文在前，中文在后，两部分均须完整覆盖核心玩法和操作说明。README 省略合成表和水晶科技兼容说明。所需示例、表格和操作步骤直接写入正文，避免依赖其他文件、图片或链接。正文仅含玩法，不含版本号、部署、编译、开发过程、实现细节、验证记录或 changelog。

## 手持工厂样板编码终端

使用透明底 16×16 像素图，保留浅灰金属机身、蓝色代码屏和阶梯倒角。采用整像素色块，编辑源与产品贴图同步。只改此物品时使用 `tools/align_ae2_visuals.py --only-handheld`。

## Changelog 发布说明

沿用版本号标题、English 和简体中文小节。只记录相对上一公开版本的玩家可见变化，英文与中文逐项对应。编译、部署和验收过程写入归档。

## 0.1.7 庞加莱回归熵

- 计量以实际执行的追加刻或配方次数为准。进刻在网络入库成功后执行，撕裂在配方提交后持久化单次产物的待入库余额。
- 发电机的被动输入输出独立于主动物流、红石和 ME 开关。FE 缓存用长整数保存，界面最左侧以和流体槽等高的纵条显示，悬停显示精确储量与上限。
- 对外送电先处理六面主动输出。向 ME 送电先存入 Applied Flux FE 键，剩余部分再转为 AE，留存未接收的余量。发电机换色保留对应档位的色系，配方使用同档循环存储核心。

## 2026-12-23 世界模拟器可选协议与成员管理页行为

- 可选模组（JDT / Just Dyna Things / 兼容矩阵水晶模组）没有稳定编译期 API 时：ID、等级、产出与输入映射归共享纯规则类并单测；版本适配器只读实际已加载的配方、方块标签与注册表，不建立硬依赖、不复制上游素材。
- 配方注册类型 ID（`justdirethings:goospreadrecipe`、`_tag`）与 JSON serializer ID（`justdirethings:goospread`、`_tag`）分开核对；`allow`/`deny` 按配方类型与原始配方 ID，生成变体 ID 只用于展示唯一性。
- 世界模拟器所有输入流体按每份 `fluidInputAmount` 结算（默认 1000 mB；FE 凝胶 10 mB），`Entry.plan` 的份数上限、`finish` 的扣除量、JEI/EMI 显示共用该字段；新增适配器优先级必须低于既有配方，避免在输入重叠时抢占旧行为。
- 水晶母岩从运行时 `#c:budding_blocks` 枚举，再按家族映射到终态晶簇方块（每份 4 个；已由 2026-12-23 后续追加取代：产物改为成熟簇普通破坏基础掉落物，按家族数量），母岩级要求 `consumed=false` 保留当前等级，不实现退化。
- 远程打开成员 UI 时，客户端只发动作与编码成员键；服务端重新校验当前是否为该频道管理页、成员仍绑定、机器仍在线可发现、原生菜单存在，再以打开者的方块实体为锚点、成员为目标建立租约（锚点 8 格内、方块实体身份与成员一致，失效即关闭）。
- 「不准添改UI」按不改屏幕布局、控件、图标与语言键执行：已有 `[移除]` 徽章区域继续解绑，成员行其余区域改为打开原生 UI；不新增按钮或界面。

## 2026-12-23 追加：整合包配方注入自动对齐与不冲突并行

- 整合包/数据包通过 KubeJS 或覆盖注入、删除、改写配方（包括输入/标签、输出、`tierRequirement`）时，适配器必须在运行时从 `RecipeManager` 重建并让缓存随配方管理器实例/数据包同步失效；不得把上游配方列表或产出写死到代码。`tierRequirement` ≤0 表示任意凝胶可执行，高等级催化只能由自身等级与对应食物/FE 成本驱动；输出推断先精确表后按已注册物品校验通用粗矿命名，未命中保持 1:1 或跳过，客户端展示与服务端逻辑共用同一纯规则。
- 世界模拟器同轮并行调度以资源账本定义「不冲突」：消耗品与输入流体逐计划扣减，保留型催化剂不扣减可复用；非直连模式累计可见输出槽/罐同产物容量（不同类型互斥），直连 ME 允许多产物进入 `pendingOutputs`；多个可行性配方共享输入流体时用共享 `fairFluidBudgets` 按批量最大最小公平分配（0 配额候选跳过），其余冲突按既有排序先到先得。`prepareResult` 异常仅回滚当前计划新增输出，不吞掉同轮其他计划产物。
- 自动对齐的配套测试应包含：实时配方管理器缓存身份断言、注入输出动态推断、0/负等级凝胶边界、公平预算纯算法行为测试与双代契约测试；版本继续固定 `0.1.10` 未发布，不改 UI 资源/语言键。

## 2026-12-23 追加：混凝土每轮固定水与同 tick 直送 ME

- 「每次处理消耗 1,000 mB 水 + 全量粉末 → 1,000 mB 水 + 全量混凝土」属于**每轮固定量**配方而非逐份乘水量：用 `Entry.fluidPerCycle=true` 区分固定每轮与普通逐份流体；`plan` 只要求本轮输入槽≥1,000 mB，结算只扣一次/返一次、非直连只校验一次输出罐空间，`findPlans` 账本扣一次并累计一次，`fairFluidCaps` 以 1 个预算单位参与公平分配；JEI/EMI 显示 1,000 mB 水进出。
- 直连 ME 输出不排队、不占可见槽：`finish` 将每个计划产物（含返回水）通过 `deliver` 直接 `MEStorage.insert`，仅拒绝余量才写入 `pendingOutputs`；`process` 接收 `MEStorage`，`tick` 保持「同 tick 先 ME 补货→处理→直送」的顺序；`flushOutputs` 对积压输出优先重试 ME，再允许面/可见槽。只有 ME 接受全部产物时才能宣称极限 1 tick 不阻塞。
- 矩阵新增行必须写明双代核对来源与范围；PCL 部署必须先验证基线哈希/构建哈希、备份旧包、原子替换并回读新包/旧包哈希与其余模组、saves、实例根不变；部署结果与未实机边界写入新归档与 `pcl-verify.txt`。

## 2026-12-23 实机探针纪律：固定水量/直送ME与issue#2优化器栈

- 新增功能实机验收优先用测试专用独立 JAR 挂在隔离 fixture，不污染生产 JAR/PCL；验证时用真实方块实体与真实 AE2 Drive/存储元件/能量单元，按实际服务器 tick 记录 ME 库存、输入/输出罐、可见输出槽和输入槽，必须覆盖 1 tick 极限加速连续多轮且可见槽为空，才能声称「同 tick 补入+直出、不阻塞」。
- 流体返还边界要明示：只有物品存储元件的 ME 夹具中，物品直送 ME，返回水进入输出罐；不要把此说成已测流体 ME 存储。探针自身状态机清理（每色输出清槽）和日志通道（stdout vs latest.log）也要验证，探针失败先区分探针 bug 与产品 bug。
- issue 回归复用历史最小复现栈与原生探针，但只替换为当前 PCL 部署哈希一致的被测 JAR；每例检查 160 tick 实际方块状态、优化器 Force-disabling 规则日志、无 Mixin FAILED/crash-reports、正常保存退出；7/7 全过后才报告回归通过，并注明本机 NeoForge 版本与 issue 报告的差异。

## 2026-12-23 追加：水晶母岩产出为成熟簇基础掉落与全模组环境防崩溃

- 母岩水晶生长产物必须是**破坏成熟簇后的基础掉落物**，不是晶簇方块本身：每个 `CrystalFamily` 明确 `outputItemId + outputCount`，按上游 `loot_tables` 无精准采集/时运基础数量逐族配置（固定数量按表；`grette_cluster` 原随机 2–4 取保底 2，需在文档和测试明示）；禁止再加统一 4 个方块/物品假设。改掉落时同步共享映射、双代目录 `family.outputCount()`、共享单测与文档/JEI/EMI（显示自动来自 `Entry.result`）。
- 配方发现必须防御第三方数据：`BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType())` 可能为 null（未注册的原版注册表类型/其他模组自定义持有者），在调用 `type.toString()`、`permits` 或解析前 `continue`；契约测试锁住该防护。最小夹具永远无法替代完整 PCL 模组集的实机启动/探针，完整环境更早暴露此类 NPE。
- 部署 JDT 必须使用官方发布包并记录真实版本与哈希：1.21.1 当前 PCL 用官方 1.5.6（1.5.7 CDN 403/404 不可得；矩阵区分源码核对版本与实机部署版本），26.1.2 用官方 1.6.11；实机探针记录 `ModList` 实际加载版本与已注册 JDT 配方类型数量，Just Dyna Things 为可选附属未部署不冒充。

## 2026-12-23 追加：凝胶流体源块转化建模

- JDT `goospread` 的流体源块配方输入/输出方块是 `LiquidBlock`（无物品形态），不能复用固体物品 `gooInputRequirement`/`optionalItem`；`gooSpread` 必须先把源/目标 `FluidState.isSource()` 分支为流体→流体条目：普通达标凝胶催化剂保留、对应等级食物消耗 1、1,000 mB 源液→1,000 mB 目标液、结果物品为空，并让 JEI/EMI 通过既有 fluidInputs/fluidOutputs 显示 1,000 mB。
- 流体转化同样受等级/gel 规则约束：低于配方所需等级的凝胶不得转化，探针必须验证低阶拒绝、源液消耗、目标液量与类型、催化剂保留与食物消耗；同时对既有 `fluiddroprecipe` 做回归。FE 凝胶流体→流体因单输入罐不能同时放源液和 10 mB 熵不支持时，要在文档/矩阵/归档明确边界，不宣称全 FE。

## 2026-12-23 追加：JEI / GuideME 写全与双语验收

- 每代 JEI/EMI 世界模拟器共用 `WorldSimulatorRecipeViews.get()`；运行态探针必须分别核对混凝土 16、水晶已装族数、凝胶流体变体 8、fluiddrop 6 等显示条目，不能只查插件类存在。26.1.2 客户端全量配方经 AE2 `AppEngClient.getRecipeMapForType(level, type).byType(type)` 获取；移植 JEI 插件不能只保留最小分类，须与另一代对齐压印器/爆炸转化/拆解等全部循环配方类别与催化剂、注册键。
- 新 JEI 分类必须同时给 `en_us.json` 与 `zh_cn.json` 补键（本轮 26.1.2 的 `jei.ae2lpt.inscriber`/`explosion` 就是漏项）；语言文件键集合与空值用契约测试锁住，GuideME 每个页面必须有中英镜像、同结构标题与最新玩法内容，旧版「相邻输出优先于 ME」等过时文案必须删除或改写。
- GuideME 不能只检查文件存在：要用真实客户端的 GuideME 页面集合在 `en_us` 与 `zh_cn` 两种语言下检查页面加载数量、模拟器页面 parsed/compiled ok；新增界面行为（如成员行点击打开原生 UI）同步写进对应中英指南并加断言。

- 新增转化必须用完整 PCL 模组集（实际 JDT 已部署）实机探针验证并重新构建、部署、`deploy.py verify`；旧与中间包备份，JDT 保留哈希校验，探针只存归档/fixture。

## 2026-12-23 追加：同一世界交互配方的双实现同步（物质球→奇点）

- 回归熵浸入同时存在于双代 `EntropyContent.entityTick`（世界物品实体交互）与 `WorldRecipeCatalog.discover`（模拟器/JEI/EMI）；修改任一输入/产物时必须两处同 tick 同步，并同步 `README.md` 英中、`docs/world-simulator.md`、双代中英四份 GuideME 指南与 `CHANGELOG.md` 中英文条目（历史条目加注 superseded 而非静默改写）。
- 配方改动验收必须包含旧输入拒绝：世界探针同时放物质球与旧奇点到各自熵源，验证只有物质球转化（源块变空气、生成 1 个实体恰含 4 奇点），旧奇点物品+熵源保留且不产出；模拟器验证物质球+1,000 mB 回归熵产 4 奇点，旧奇点输入不产出且材料保留；JEI/EMI 共用视图用反射核对 `ae2lpt:singularity_recurrence` 的 inputItems/inputFluids/amount/output/count。
- 模拟器自定义条目修改无需新增 JEI/EMI 代码，展示数据自动跟随 `Display`；但必须实机核对两代 view 数据、跑全量测试并重新部署 PCL (`deploy.py verify` 全 PASS、JDT 保留、旧包备份)。

## 2026-12-23 追加：固定每轮水耗下保留型催化剂必须按批限制

- 将配方改为 `fluidPerCycle=true` 后，水不再限制批次数；若保留型催化剂仍按 `retained` 单次计数，一个母岩会被 `BatchAllocation` 重复用于多批直至输出槽满（实测 1 母岩+1000mB 水产出 64 个而非 10 个）。必须区分「每计划只需一份、可跨批复用」的 retained（凝胶方块等）与「每批需要一件、但用后不消耗」的 `retainedPerBatch`（母岩：`Requirement(..., false, 1, true)` / `Demand.retainedPerBatch`，allocate 中 `retained + retainedPerBatch*batches`）。
- 母岩生长的正确语义：每个家族计划每轮固定只扣 1,000 mB 水（`incoming>=1000`，不按批次数倍增），库存每件母岩支撑本轮 1 批且母岩保留；批次数 = min(母岩库存、输出容量/直连 ME 上限)。探针必须同时验证单母岩产 4、多母岩（4 件）同轮产 4 批且只耗 1,000 mB、其他家族同样固定水、水量 <1000 拒绝、JEI/EMI 输出×4 与 fluid 1000。
- 发现初始固定水改动导致 64 输出的中间缺陷时，先修算法/语义并重建测试部署，保留中间包与失败报告在 `evidence/` 与 `intermediate-pcl/`；文档/GuideME/README/CHANGELOG 英中同步写明「每件母岩支撑一批」「固定 1,000 mB 水」，不得只写「每轮 1,000 mB」而漏掉批次上限来源。

## 2026-12-23 追加：世界合成模拟器三类投入（原材料/燃料/催化剂）

- 投入角色统一由 `ConsumptionRole` 定义并同时用于物品槽与流体槽：原材料 `RAW_MATERIAL` 按批次数整倍率消耗；燃料 `FUEL` 每个计划一次结算只扣一次固定量（不随批次数倍增）；催化剂 `CATALYST` 只校验存在永不扣除。禁止再引入 `fluidPerCycle`/`returnFluid`/`retainedPerBatch` 之类散落布尔标志；新配方必须在 `Requirement`/`FluidInput` 显式标角色，输出按 `OutputTiming.PER_BATCH|PER_SETTLEMENT` 声明。
- 分配与结算分工：`BatchAllocation` 只处理物品角色（raw×batches + fuel一次；共享 catalyst 一次、每批 catalyst×batches且不计入 consumed）；`Entry.plan` 用原材料流体限制批量、校验燃料/催化剂流体存在，输出容量按 PER_BATCH/PER_SETTLEMENT 限制，产物 `Plan.fluidOutput` 存本轮总量，`finish` 仅按 `consumedFor(count)` 扣输入并按总量交付，不得在实体里再写死 1000 倍率。
- 当前燃料归属：混凝土水（1,000 mB/轮，同轮只返还 1,000 mB 一次、不增水）、水晶水（1,000 mB/轮/家族）、凝胶普通食物（1 个/轮，不随转化批次数倍增；FE 凝胶熵仍为每批 10 mB 原材料）、AE2/引力科技爆炸物标签 TNT/迷你 TNT（1 个/轮）、过载 TNT 神秘元件配方的过载 TNT（1 个/轮）。流体滴落配方字段名为 catalyst 的物品实际按批消耗，归原材料而非催化剂。
- 迁移验收：全目录反射审计按谓词核对所有物品燃料（食物/TNT/过载 TNT）与流体燃料（16 混凝土+已装水晶族）、无旧 flags；实机同时跑固体凝胶多批（4 批只扣 1 食物+保留凝胶）、混凝土多批（4 批返还 1,000 mB 不增水）、水晶多批、流体滴落按批、凝胶流体转化按批+固定食物、爆炸转化 4 批只扣 1 TNT；GuideME 双语/README/docs/CHANGELOG/兼容矩阵同步。

## 2026-12-24 追加：加速取料-处理-输出与 UI 规则指示验收

- 加速验收必须使用真实 `LoopTickerBlockEntity`（FACING 指向模拟器、真实 rate 与正常块实体 tick 并存），而非只手动重复调用 tick：四张加速卡（周期1）在直接 ME + 预设缓存下每个服务端 tick 应产出 `(1+rate) × 单次产出`（本轮 rate4 → 每 tick 5 批×4=20 粗核源铁且各 tick 增量 20）；非极限两张加速卡（周期5）配 rate4 时 1 正常+4 追加=5 次调用/tick，应恰好每 tick 一批（+4/粗核源铁每 tick）且不丢累计进度。探针还须核对原材料/燃料实际扣量、共享催化剂保留、可见输出槽为空；进刻器每次追加调用会向 ME 存入 1 mB 回归熵（不是消耗）。
- 样板任务结算验收需搭真实 AE2 控制器+驱动/存储元+致密能源+合成存储 CPU+朝向正确的样板供应器（注意 AE2 Drive 的正面不提供网络连接，布局不可让相邻能量元件落在其正面）：编码处理样板并提交真实合成计划，确认 CPU 从 busy/requesting 变为空闲、产物在 ME 中、可见输出槽未使用。直连输出必须保持使用 `grid.getStorageService().getInventory()`（挂载 `CraftingServiceStorage`），不得绕过改用裸驱动器存储，否则任务无法结算。
- UI 投入规则需同时可发现且双语：世界模拟器左侧工具栏加独立图标规则按钮（不要与 GuideME `?` 重复）、输入罐悬浮提示追加同一组规则，重结晶器界面不显示；语言键英中成对新增并由契约测试锁定精确文字，GuideME 写明同一入口及加速/样板任务行为。

## 2026-12-24 追加：模拟器流体产出量展示不得写死 1000mB

- 新增/修改任何非 1,000 mB 流体产出的模拟器配方时，必须把实际每次结算量放入 `Display.fluidOutputAmount`，JEI `setFluidRenderer`/`addFluidStack` 与 EMI `EmiStack.of(fluid, amount)` 都读取该字段；禁止在插件里继续写死 1000。契约测试要同时断言配方声明、Display 字段与两个插件使用 `recipe.fluidOutputAmount()` 且不再含 old 1000 硬编码。
- 岩浆再生配方按三类角色归属：岩浆 1,000 mB/批为原材料流体（`FluidInput.raw`），滴水石锥与炼药锅各 1 个为共享催化剂（`Requirement.catalyst`，不消耗），岩浆 1,250 mB/批为按批流体产出（`FluidOutput.perBatch`），无物品产出；ID/过滤类型 `ae2lpt:lava_renewal`、优先级 -1。GuideME 双语、docs/README/CHANGELOG 同步；实机必须核对多批/单批数量、两催化剂保留、缺任一催化剂或不足 1,000 mB 拒绝、JEI/EMI 视图 fluidOutputAmount=1250 与显示计数增量。


## 2026-12-24 追加：0.1.10 发布与 Changelog 归并规则

- 版本 Changelog 必须按玩家可感知的主题重排，不按 Agent 任务流水账堆叠：每个条目只讲一件事，中英逐条镜像；禁止把新配方、机制、UI、JEI、修复混在同一条，也禁止把仅验证无行为变更的内容写成新功能而不说明。发布前对照上一版本 release/tag 与全部归档条目核对漏记项（本次补入循环样板供应器供应器与 Issue #2）；曾因开工时版本号仍为 0.1.9 而误排除的功能，不能据此判定属于 0.1.9 已发布内容。
- 发布提交必须建立在 `origin/main` 最新提交之上（不能直接在旧的 `codex/*` 基线上提交造成非快进历史）；推送后回读 `ls-remote`、附注 tag 解引用提交、GitHub Release JSON、重新下载附件哈希并与本地构建/PCL 已部署包三方核对；保留发布前旧分支指针备份。发布后仅文档留痕另作 docs 提交，不改写已发布 tag/Release。


## 2026-12-24 追加：工厂调试中确认的语义与回归约束

- 函数声明可位于循环/条件/其他函数内且程序级作用域；编译函数体必须隔离外层 `loopBreaks`，`break` 只跳出函数自身词法内的循环，函数顶层 `break` 等同 `done`；不能把外层循环的跳转表带进函数体。
- 「缩进使用空格、禁用 Tab」只针对非空代码行的缩进/代码；注释（行首/行尾 `#`、`//`、`--`）和空白行的 Tab 必须忽略。
- 机器标签 `A&B` 与裸 `has resource` 在所有需要成员位置/计数的路径（native 与 storage/source 通用转运、条件计数）必须按位置并集去重，同一机器挂多个标签只计一次；双代实现必须逐项对齐，不能只在 26.1.2 修复。
- MUST 欠额重叠判断不能把 `!` 右侧排除项当成可匹配资源；具体选择器应精确求交，通配/标签/参数/配方全集才用保守回退。
- 共享可变 `FactoryTags` 以 owner 对象引用为默认；网络分裂后新 owner 必须先脱离旧 owner 的别名对象再继续，避免断开网络互相污染；owner 身份追踪字段不持久化，加载时复位。


## 2026-12-24 追加：任务退休/恢复、输出数、标签运算符、端口聚合与广播容错

- 任何已接受任务一旦 machine 停止（含错误或提前 done）就必须在当 tick 退出 jobs：错误/未返还 expected 且有输出时等输出排空，output 空后转 `terminalProblem`；正常停止时即便 input 残留也先 `takeRecovery` 入 host 持久恢复队列再移除。错误保留在 provider `lastError`，不得用无限占槽代替错误报告；不得为回收不存在的产物伪造 CPU 返回值。
- `FactoryJob.Saved.outputs` 必存真实 pattern 输出数；旧存档缺字段时在关卡附加后的首次 tick 解码配方并按真实数量重新编译，失败调用 `FactoryMachine.fail` 转可回收错误；不要长期以 `Integer.MAX_VALUE` 作为输出数量编译持久化恢复任务。
- 标签名允许 `&` 仅用于复合表达式（A&B）；单绑定名、引号标签、存储恢复键必须拒绝 `&`；`validBindingName` 与 `SfmCompiler.bindingTag` 是绑定入口防线。
- 未指定面库存计数要遍历全部面，别名安全地按资源聚合（面内求和、跨面取最大）；禁止仅读首面或用直接求和重复计算别名。
- 广播代理不得等待自身无法收到的 RESULT 锁；分发异常必须局限于出错成员并继续轮询其他成员；频道名先折叠空白再纳入长度上限。


## 2026-12-24 追加：0.1.10-fix1 发布记录

- hotfix 发布沿用独立版本/标签（`0.1.10-fix1` / `v0.1.10-fix1`），Changelog 在原 0.1.10 之前新增 fix 段而不改写既有 0.1.10；部署脚本需支持旧/新包名不同（旧 `...-0.1.10.jar` 归档进 `_superseded/<TAG>/`，新 `...-0.1.10-fix1.jar` 活跃）；发布后附件从 GitHub 重新下载核对哈希。

## 2026-12-28 原生样板与兼容

- 订单表达成品新增数量。物品、配方层数、输入数和产量取自实际样板。测试数据留在测试代码。用真实 AE2 键验证替代、工具归还和余物，出错前保持库存不变。
- 格式适配依据注册的序列化器和数据结构。避免以样例配方名或附属清单决定通用功能。外部 API 符号、配方类型和注册键应注明用途。
- 视觉更新只允许操作常驻区块内身份一致的方块实体。断网卸载不能为了刷新外观重新加载区块。
