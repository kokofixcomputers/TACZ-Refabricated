# TACZ-Refabricated 1.21.1 -> 26.3 port status

Layout: `tacz/` (this mod, branch `26.3`) + sibling `sbm/` (SimpleBedrockModel, branch `26.3`), wired via `includeBuild('../sbm')`.
Build: Loom 1.19-SNAPSHOT, Gradle 9.8.2, Java 25, unobfuscated Mojang names, no mappings/remap.
Helper: `sh ce.sh .` compiles and prints a compact error list. `-Pstage1=off` disables the source excludes.

## Stage 1 (current): server/data/network/gameplay
- sbm: **compiles** with rendering-dependent packages excluded (see build.gradle `stage1`).
  Excluded: v1/v2 `client/**`, `particle/**`, Sodium/AcceleratedRendering compat, client mixins, render events.
  Model classes now take `VertexConsumer quadConsumer, VertexConsumer triangleConsumer` instead of `MultiBufferSource + RenderType`.
- tacz: ~2000 errors remaining (javac phase-limited, real number higher). Excluded for now: client renderer/gui/tooltip/particle/model/event, client mixins, all compat.

## Mechanical renames already applied (both repos)
ResourceLocation->Identifier; PayloadTypeRegistry playS2C/playC2S->clientboundPlay/serverboundPlay;
NeoForgeConfigRegistry (v4)->ConfigRegistry (v5); FriendlyByteBuf read/writeResourceLocation->read/writeIdentifier;
CompoundTag getters -> get*Or(key, default)/getCompoundOrEmpty/getListOrEmpty; contains(k, type)->contains(k);
CustomData.getUnsafe()->copyTag() (**review: any code that mutated the live tag must use CustomData.update/set**);
ItemInteractionResult->InteractionResult; DirectionProperty->EnumProperty<Direction>; Level.isClientSide()/getRandom().

## Known structural work (not mechanical)
- Recipes (CustomRecipe/Recipe now need recipeBookCategory/serializer shape), fabric CustomIngredient/NBTIngredient
- BlockEntity save/load -> ValueInput/ValueOutput; CCA 8 components (writeData(ValueOutput))
- PreparableReloadListener.reload(SharedState,...); pack resources (DelegatingPackResources, GunPackLoader ResourcesSupplier.openResources(PackLocationInfo, Metadata))
- Advancement criteria (critereon package moved), creative tabs (FabricItemGroup), TargetMinecart/AbstractMinecart, damage-type registry access
- Item handler wrappers (cn/sh1rocu/tacz/util/itemhandler) reference Inventory.items/armor/offhand (now private / EquipmentSlot-based)
- Whole client side: GuiGraphics -> GuiGraphicsExtractor, MultiBufferSource/RenderType/ShaderInstance/GlStateManager gone,
  ItemInHandRenderer -> FirstPersonHandsAndItemsRenderer, PlayerRenderer -> AvatarRenderer, BEWLR/BuiltinItemRendererRegistry removed,
  render goes through SubmitNodeCollector / RenderPipeline. sbm GPU-mesh (v2/client/mesh), particles, Sodium/AR compat need redesign.
- Optional compat modules (JEI/REI/EMI/Cloth/ModMenu/Sodium/Iris/CarryOn/PlayerAnimator/...) are off; most have 26.3 builds.
- Mixins/refmap/accesswidener entries untested; client mixin lists emptied in sbm.

## Progress log
### Session 2 (2082 -> 1412 errors, stage 1)
Done: recipes (GunSmithTable/AmmoStorageUpgrade/GunPegboardDye + RecipeSerializer records), NBTIngredient (Fabric CustomIngredient 26 API),
registration with pending registry ids (`init/ModProps`; blocks/items now built via `register(name, () -> new X())`),
blocks (codec removal, updateShape signature, drops moved to loot tables / BlockEntity.collectImplicitComponents,
onRemove -> BlockEntity.preRemoveSideEffects), all BlockEntities to ValueInput/ValueOutput, menu API (ExtendedMenuProvider/Type),
creative tab builder, Fabric/ForgeConfigApiPort v5 events, Serializers (Tag accessors, ItemStack codecs), appendHoverText/inventoryTick signatures,
`fiximports.py` (auto-fixes moved vanilla imports), new loot tables for ammo_storage*.
Behaviour changes to verify in game: Item.verifyComponentsAfterLoad hook no longer exists (methods kept, must be called manually, e.g. from inventoryTick);
inventoryTick body still uses removed `slot`/`selected` params; PushReaction.DESTROY mapped to POPPED; BlockItem custom renderers (BEWLR) removed.
### Next up (common side)
DelegatingPackResources / GunPackLoader / OverlayPackResources (pack API), TargetMinecart, EntityKineticBullet, ProjectileExplosion + ExplodeUtil (Explosion API),
LegacyItemStackUpgrader / UniversalPackConverter / GunItemDataAccessor (NBT Optional API), GunSmithTableMenu (recipe manager/keys), Inventory wrappers,
ModEntitiesRender, config keys, network handlers referencing client classes, CCA 8 DataHolderCapabilityProvider.
Then: client side per STAGE notes above.


## Progress log — session 3 (common/server half)

Compile errors 1,356 -> 840 (the 840 are all in client-side packages; see below). Done this session:

- Pack loading (`DelegatingPackResources`, `OverlayPackResources`, `GunPackLoader`) ported to the 26.3 `PackResources` API.
- Entities: `TargetMinecart` (new minecart API, `hurtServer`, `ResolvableProfile.createUnresolved`), `EntityKineticBullet`
  (entity-type `ResourceKey`, `hurtServer`, tag checks via `builtInRegistryHolder()`); `invulnerableTime` made accessible via the accesswidener.
- Explosions: `ProjectileExplosion` now extends `ServerExplosion` and returns the block count from `explode()`;
  `ExplodeUtil` builds the new `ClientboundExplodePacket`. Mixins `BlockBehaviourMixin` / `IBlockExtension` retargeted at the
  `ServerLevel` versions of `wasExploded` / `setBlockAndUpdate`.
- NBT: `Optional`-returning getters fixed in the upgraders/accessors (script: `../fixnbt.py`).
- Item-handler layer: `Inventory` slot layout (36 items + 4 armour + offhand) mapped onto the old wrappers; the
  `loom:injected_interfaces` entry now uses the official `LivingEntity` name (works, `tacz$getItemHandler` resolves).
- Cardinal Components 8: `DataHolderCapabilityProvider` implements `readData(ValueInput)` / `writeData(ValueOutput)`.
- Reload listeners: `AddReloadListenerEvent` wrapper and the `CommonAssetsManager` lambda use the new
  `reload(SharedState, Executor, PreparationBarrier, Executor)` shape.
- Loot injection: `LootTableMixin` now hooks `LootTable.getRandomItemsRaw(LootContext, Consumer)` (loot tables stream into a
  consumer in 26.x). Behaviour change: injections also apply to tables rolled as nested tables.
- Sable / Simulated compat is stubbed to vanilla behaviour (neither mod has a 26.3 build).
- Cauldron washing for the pegboard is now data-driven (`data/minecraft/tags/item/cauldron_can_remove_dye.json`).

### Still open on the common side (behaviour to re-check, not compile errors)
- `inventoryTick` bodies that used removed parameters; `verifyComponentsAfterLoad` is never called.
- `AmmoStorageBlockItem.getTooltipImage` and the `IItem.getCustomRenderer` hook are client features; `getCustomRenderer` was removed.
- `HandshakeNetworking` / config-phase sync, mixin targets other than the ones named above are NOT yet verified against 26.3 names.
- Nothing has been run. Mixins and the accesswidener are only checked once the game boots.

### Next: client half (stage 2)
Remaining errors are in `com.tacz.guns.client.*` (input, animation state machine, resource indexes, sound) and `cn.sh1rocu.tacz.client.*`,
all of which depend on the rendering rewrite (`RenderHelper`, `GunDisplayInstance`, key mappings, `ClientSetupEvent`, etc.).
`-Pcommononly=true` excludes the whole client tree, but the common code still references `client.resource.*` pojo/index classes,
so those need to be compiled together with common code first.

### Client port: what I found (session 3, end)
Un-excluding `client/model` gives ~1,226 errors, and they are not mechanical. The chain is
SBM render/mesh -> `client.model.*` (BedrockGunModel, BedrockAttachmentModel...) -> `client.resource.index.*` -> input/animation/gui.
`BedrockAttachmentModel` alone drives scope lenses through raw GL stencil/depth/colour-mask calls and `Tesselator`/`BufferUploader`,
none of which exist in 26.x (GlStateManager moved to `com.mojang.renderpearl`, rendering goes through `RenderPipeline` + `SubmitNodeCollector`).
So the client half starts with a rendering design, not with compile fixes. Build left with `client/model` excluded again (838 errors).

### Client port, step 1 (rendering foundation) — done so far
- **Buffer bridge** (`client/render/TaczBufferSource`, `RecordingBufferSource`): `MultiBufferSource` is gone in 26.x. All TACZ code that took a
  `MultiBufferSource` now takes `TaczBufferSource` (same `getBuffer(RenderType)` shape). `RecordingBufferSource` records the CPU-transformed vertices
  and replays them into `SubmitNodeCollector.submitCustomGeometry(new PoseStack(), renderType, ...)`. An entry point (special-model renderer,
  first-person hook) calls `RenderHelper.begin(recorder)` ... draw ... `recorder.flush(collector)` ... `RenderHelper.end()`.
- `client/model/**` and most of `client/renderer/**` are now compiled (they were excluded). The `client/model/bedrock` classes (BedrockPart, BedrockModel,
  cubes, UnshadedVertexConsumer) compile. `SlotModel` is a plain class now.
- `RenderHelper` rewritten: stencil/blit/hand-buffer code removed; first-person arm rendering is a stub (STAGE2).
- `ARCompat` / `IrisCompat` are no-op stubs (their real code stays in git history).
- **Scopes**: the 26.x public `DepthStencilState` has depth only, no stencil ops. Stencil lens rendering in `BedrockGunModel` / `BedrockAttachmentModel` was
  removed (`SCOPE-TODO` markers); lens, ocular and division parts are currently not drawn. Needs a decision: depth-trick or render-to-texture.
- Still excluded for now: `renderer/scope/ScopeLens*`, `ScopeThermal*`, `renderer/block/**`, `renderer/external/**`, and gui/tooltip/particle/event.

### Next blocker
`GunItemRendererWrapper` / `AnimateGeoItemRenderer` extend SBM's `IFPGeoItemRenderer`, and use SBM's `FirstPersonRenderHandler`, camera/viewport events
and the first-person particle system. SBM's whole `v1/client` tree is still excluded, so the next step is porting that SBM client layer
(animation clocks, event hooks, first-person handler), then replacing `renderByItem` with a `SpecialModelRenderer` entry (client item definition
`type: tacz:gun`).

## Session 4: SBM client layer + gun item entry point

SBM (`sbm/`): **compiles clean (0 errors)** with `v1/client` (handlers, events, models, IFP renderers) and `v1/particle` (first-person particle system) enabled.
- `v1/client/render/SbmBufferSource` + `RecordingBufferSource` (moved here from TACZ): stand-in for the removed `MultiBufferSource`. Model code writes CPU-transformed vertices; `flush(SubmitNodeCollector)` replays them through `submitCustomGeometry`.
- `v1/client/renderer/GeoItemRenderers`: replaces `BuiltinItemRendererRegistry` (item -> `IFPGeoItemRenderer` lookup used by the hand handler / camera handler).
- `mixin/client/FirstPersonHandsAndItemsRendererMixin`: replaces the old `ItemInHandRenderer#renderArmWithItem` hook. Fires `RenderHandEvent` from `submitArmWithItem`, flushes recorded geometry on cancel. Registered in `simplebedrockmodel.fabric.mixins.json` (client).
- STAGE2 stubs in SBM: `v1/util/RenderHelper` (hand arm drawing), `ClientSetupEvent` (Sodium/Epic Fight compat), world-space SnowStorm particles (`v1/particle/world`, `debug` excluded), `ParticleRenderType` additive/emissive map to `eyes` / `entityTranslucentEmissive` (no custom blend pipeline yet), `BedrockModelRenderTypes.polyMeshCutout` maps to `entityCutout`, armor renderers + `v1/mixin/client/**` + `CameraMixin`, `GameRendererMixin`, `LevelRendererMixin`, `MinecraftMixin`, `PlayerRendererMixin`, `FabricItemMixin`, `RenderTypeMixin` (all excluded and not yet ported).

TACZ:
- `client/renderer/item/GeoItemModel` registers client item model type `tacz:geo` in `ItemModels.ID_MAPPER` (call `GeoItemModel.register()` from client init). It is a `minecraft:special`-style model whose argument carries `ItemDisplayContext`, which `SpecialModelRenderer` doesn't get. `TaczItemRenderers.register()` fills the per-item draw table (guns, ammo, attachment, smith tables) and `GeoItemRenderers`.
- `assets/tacz/items/*.json` created (none existed). `ammo_box` (`tacz:ammo_statue` predicate) and the two pegboards (`tacz:dyed` predicate) are plain models for now: STAGE2.
- Input: GLFW is gone. Keys use `InputConstants.KEY_*` (SDL scancodes) + `KeyMappingHelper`; category is `client/input/TaczKeyCategory` (lang key `key.category.tacz.tacz` added next to the old one). `KeyboardHandlerMixin`/`MouseHandlerMixin` (excluded) still need porting to feed `InputEvent`.
- `mixin/client/ItemInHandRendererMixin` rewritten: fires `BeforeRenderHandEvent` at the head of `FirstPersonHandsAndItemsRenderer.submitHandsWithItems`. `KeepingItemRenderer` is now a plain impl (upstream already had the keep logic disabled).
- Item-renderer classes no longer extend `BlockEntityWithoutLevelRenderer`.
- `client/event` and `client/particle` are un-excluded. TACZ client errors: **738** (was 820 at start of session; 1344 -> ... earlier).

Remaining client work (rough order): GUI (`client/gui`, 3.6k lines; `GuiGraphics` -> `GuiGraphicsExtractor`, `render` -> `extractRenderState`), tooltips, `BeamRenderer` (needs a RenderType/pipeline), `TextShowRender` (`drawInBatch`), entity renderers (`EntityRenderState` model), player model / `RenderLivingEvent` / `RenderPlayerEvent`, block-entity renderers, scope lens/thermal (needs decision, see below), client mixins (`mixin/client`), `cn/sh1rocu/tacz/client` entry point + `compat`.

**Decision pending: scope lens rendering.** The old approach used the stencil buffer. 26.x pipelines (`DepthStencilState`) expose only depth, no stencil. Options: (a) a depth-based trick, (b) render the scope view to a texture and draw it on the lens. (b) changes the look/perf of scopes; (a) may not give the same masking.

Nothing has been run. Mixins, accesswidener and the new item model type are all untested at runtime.

## Session 5: GUI, renderers, client mixins, client entry point

**State: `./gradlew build` succeeds (TACZ 0 errors, SBM 0 errors, access-widener validation passes). Nothing has been run in-game.**

Done (compiles):
- GUI: `GuiGraphics` -> `GuiGraphicsExtractor`, widgets, toasts, smith table (recipes via new `SmithRecipeCache` + S2C `ServerMessageSyncSmithRecipes`, since 26.x clients no longer receive full recipes), refit screen, config screen, creative filters. Overlays are `HudElement`s registered with `HudElementRegistry`.
- Tooltips: `ClientTooltipComponentMixin` hooks `ClientTooltipComponent.create` -> `ClientSetupEvent.createTooltip` (could switch to Fabric's `ClientTooltipComponentCallback`).
- Block entity / entity / minecart renderers go through shims (`TaczBlockEntityRenderer`, `TaczEntityRenderer`) that record into `RecordingBufferSource` and flush to the submit collector. `TaczRenderTypes` has the custom pipelines (laser beam additive, no-depth lines).
- Beams, rangefinder, text-show, bullet-hole particle (`SingleQuadParticle`), hit-marker crosshair, block highlight + head-shot AABB (`LevelRenderEvents`).
- Client entry point `TaCZFabricClient` re-enabled. Client mixins ported: Minecraft (click events), Mouse/Keyboard (InputEvent), SoundEngine/ChannelHandle, ClientLevel, ClientPacketListener, CreateWorldScreen, TextureAtlas, AbstractPlayer (FOV modifier), GameRenderer (bob hurt/view; hand vs level detected through `renderItemInHand`), PlayerModel, AbstractButton, CreativeModeInventoryScreen, SoundManager.Preparations, LocalPlayer.
- SBM `CameraMixin` (camera angles/roll + world FOV + hand FOV events) and `MinecraftMixin` (render-frame events) rewritten for the 26.x `Camera`.

**Scope lenses (decision applied): simplified, not render-to-texture.** TACZ zooms scopes through the world FOV (`CameraSetupEvent`), so the ocular surface is simply left undrawn and the reticle (`division`) parts are drawn directly. The stencil/experimental-lens renderers (`ScopeLensRenderer`, `ScopeThermalRenderer`, `ScopeLensContour`) are excluded; thermal vision, scope-lens contour and the "experimental scope lens" option do nothing yet.

Stubbed / excluded (STAGE2/3), roughly by importance:
- Third-person: `HumanoidModelMixin` (gun arm pose), `ItemInHandLayerMixin` (third-person gun layer, muzzle flash, offhand gun), `PlayerRendererMixin`, world particle emitters. These need an entity<->render-state mapping.
- 3D gun preview in the smith table (flat item only), `DisplayGun*` mesh fast path, `ExternalGunItemVboRenderer`.
- Data-driven tints: pegboard dye, `tacz:dyed` predicate, ammo box variant/tint, display case cutout layer.
- Compat mods (all excluded): JEI/REI/EMI (their transfer handlers still pass `RecipeManager`; use `SmithRecipeCache`/lookup function), Cloth/ModMenu, Sodium, Iris, Carry On, PlayerAnimator, ShoulderSurfing, Controllable, Zoomify, ImmediatelyFast, Sable.
- `RenderSystemAccessor` and the `Gui`/`PlayerRenderer`/`RenderTarget` mixins were deleted (no 26.x equivalent).

Unverified at runtime: every mixin target (checked only by name/descriptor against decompiled sources), the `tacz:geo` item model type and item JSONs, `TaczRenderTypes` pipelines, shim transforms, recipe sync, bullet-hole orientation.

## Session 5b: third-person layer
Render states no longer reference entities, so `LivingEntityRendererMixin` stores the entity in the state (`LivingEntityRenderStateMixin` + `RenderStateEntity` duck interface) at the end of `extractRenderState`.
- `HumanoidModelMixin` -> `HumanoidModel.setupAnim(state)` TAIL: third-person gun hold/aim arm pose (`InnerThirdPersonManager`).
- `ItemInHandLayerMixin` -> `ItemInHandLayer.submit` / `submitArmWithItem`: sets `currentEntity` + muzzle/shell `isSelf` flags, cancels the left arm item when a gun is in the main hand, then draws offhand/hotbar guns (`HumanoidOffhandRender`, now via `RecordingBufferSource` -> `SubmitNodeCollector`).
- The held gun itself is drawn by the `tacz:geo` item model through the normal `ItemStackRenderState`.
- Still open: `PlayerRendererMixin` (RenderPlayerEvent, only PlayerAnimator uses it), world particle emitters. Untested at runtime.

## Session 6: first server launch (dev server reaches "Done", no errors)
- fabric.mod.json: `fabric-api` dep, `~26.3` minecraft range; Iris/AR mixin configs unregistered.
- Mixins reworked for 26.x: EntityMixin (ValueInput/ValueOutput), itemhandler PlayerMixin ctor, LivingEntityMixin (swing/actuallyHurt/knockback), ReloadableResourcesMixin (lambda ModifyArg). Removed AbstractMinecart/ArmorStand/RecipeManager mixins (TargetMinecart overrides isRideable). Lost: NBT custom-ingredient `type` handling for smith recipes.
- Data: recipes use string ingredients, JSON-object custom_data, `#tag` form; advancements converted (recipes list, entity_properties, all_of/match_tool); armor_dye criterion dropped (recipe gone in 26.3).
- ItemStacks can't be built during data load: GunSmithTableResult uses ItemStackTemplate + lazy init; TabConfig icons are lazy.
- LenientJson for pack files with comments; GunPackOverlayResolver ORs version ranges (UniversalPackConverter:192 still has the AND bug).
- @Environment(CLIENT) misplaced on AttachmentItem.getType stripped it on server (fixed).
- Known: ~204 "Recipe ... can't be placed due to empty ingredients" warnings (smith-table recipes in vanilla recipe registry; cosmetic so far).
- Not yet tested: client launch, networking, gameplay, rendering.

## Session 7: rendering pass
- Scope lens: ocular parts now write depth-only (`TaczRenderTypes.OCULAR_DEPTH`) before the scope body so the zoomed world shows through.
- Ammo box variants: `tacz:ammo_statue` is a registered range-select item property (`GunPegboardColors.setup`), `items/ammo_box.json` is a `range_dispatch` with the dye tint. Pegboard items use a `has_component dyed_color` condition + dye tint; the pegboard block tint is a `BlockTintSource` reading the block entity colour.
- World particles (SnowStorm): `SnowStormParticle` is no longer a vanilla `Particle`. `WorldEmitterManager` ticks them and submits quads from `LevelRenderEvents.COLLECT_SUBMITS` (RecordingBufferSource -> entity-format render types; additive materials use the `eyes` type). Wired to muzzle flash/smoke (third person), child particle events and the first-person hand-off.
- Not ported (by decision): `ScopeLensRenderer` / `ScopeThermalRenderer` (experimental render-to-texture lens + thermal, raw GL + custom shaders), `DisplayGun*` / `ExternalGun*` mesh fast paths (pegboard/display case use the regular renderers), `PlayerRendererMixin` (PlayerAnimator only).

## Session 8: compat + gameplay/data
- `UniversalPackConverter`: dependency ranges are now an OR of intervals (`VersionConverter.toList`).
- `GunSmithTableRecipe.isSpecial()` = true, which silences the ~204 vanilla "can't be placed due to empty ingredients" warnings.
- Compat ported (compile-only deps from Modrinth maven, see build.gradle `portedCompat`): Cloth Config (+ `MenuIntegration`, config key opens it), ModMenu, JEI (smith recipes via `SmithRecipeCache`, ammo-storage upgrade recipes built client-side), Carry On blacklist mixin, Shoulder Surfing (crosshair + "holding a gun = aiming" via `ComputePlayerAimStateEvent`), Zoomify.
- Dev runtime includes only Cloth Config + ModMenu (JEI's `mezz_config` dependency has no 26.3 build on Modrinth maven, so JEI is compile-checked but not run).
- Not ported: REI (needs `me.shedaniel.math` + fluid API migration), EMI (no 26.3 build found), PlayerAnimator, Controllable, ImmediatelyFast, Sodium/Iris/AR, KubeJS. REI/EMI entrypoints were removed from fabric.mod.json.
- Still lost: NBT custom-ingredient `type` handling for third-party smith recipes.

## Session 9 (2026-12-12): in-game test fixes
- Wired: crosshair/hit marker (HudMixin), draw/put-away sounds, bullet impact effects, ammo trail particles,
  smith table count refresh, refit screen redraw, hotbar hiding in TACZ screens.
- Fixed: direction-dependent gun shake (identity matrix passed where the model-view matrix was needed), table item
  centring (ItemTransform.apply already translates -0.5), pegboard/statue/carried gun offset (renderStatic lacked
  translate -0.5), target minecart invisible (model drawn without a buffer).
- Data change: gun_pegboard, glow_gun_pegboard, gun_display_case added to tacz:interact_key/whitelist.
- Still open: server_gun_draw decode kick (needs the "Failed to decode" log line), [diag] logging cleanup,
  Shoulder Surfing recoil branch, thermal/RTT scopes, remaining compat mods.

## Session 10 (2026-12-12)
- Render-to-texture scope lens and thermal scopes ported to the 26.3 render pass API (no stencil: ocular mask
  target + eye-box test in shader; heat sources re-submitted into a depth-tested mask). Not yet verified in game.
  Original 1.21.1 stencil/raw-GL sources replaced.
- Smith recipe materials with `"type"` custom ingredients (e.g. tacz:nbt) decode again. Not yet tested with a pack.
- First-person bedrock particles: clock/ticker/camera-state registrations from the excluded SBM client
  initializer are now made in TaCZFabricClient. Not yet verified in game.

## Session 11 (2026-12-12)
- `/tacz convert universal` now outputs a `compat_26_3` overlay from 1.20.1 or 1.21.1 packs (string ingredients,
  data-fixed item components, 1.21.1 overlay merged). Tested on a dev server with two synthetic packs: both
  converted and loaded. Not tested with a real third-party pack, and no crafting was done in game.
- Fixed: `tacz:nbt` ingredients built ItemStacks during recipe loading ("Components not bound yet"), which
  stopped the server from loading.

## Session 12 (2026-12-12): Minecraft 26.4 (branch `26.4`)

- Dependencies moved to 26.4 (both this repo and `sbm`).
- Ported: pipeline construction and render passes, screen/widget/HUD signatures, command argument types
  (26.4 rejects Brigadier's own types when a world loads), block sounds, slots, explosion knockback,
  mouse button numbering (left is now 1), particle parsing, client registries.
- Gun packs declaring `[26.3]` are also accepted on 26.4; the old-pack converter still writes 26.3 data.
- Carry On and Shoulder Surfing have no 26.4 builds yet; their integration compiles against the 26.3 jars.
- Checked: compiles, dev server reaches "Done", client starts and `TACZ_MIXIN_AUDIT=1` reports no errors.
  In-game spot check on 26.4: things still work (not every feature was checked one by one).
