package com.tacz.guns.resource.convert;

import cn.sh1rocu.tacz.util.VersionConverter;
import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.resource.GunPackOverlayResolver;
import com.tacz.guns.resource.PackMeta;
import com.tacz.guns.resource.pojo.data.recipe.TableRecipe;
import net.fabricmc.fabric.api.recipe.v1.ingredient.DefaultCustomIngredients;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class UniversalPackConverter {
    public static final String OVERLAY = "compat_26_3";
    private static final String TARGET = "26.3";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int MAX_JSON_BYTES = 16 * 1024 * 1024;
    private static final Map<String, String> DIRECTORIES = Map.ofEntries(
            Map.entry("recipes", "recipe"), Map.entry("loot_tables", "loot_table"),
            Map.entry("advancements", "advancement"), Map.entry("predicates", "predicate"),
            Map.entry("item_modifiers", "item_modifier"), Map.entry("functions", "function"));
    private static final Map<String, String> TAG_DIRECTORIES = Map.of(
            "items", "item", "blocks", "block", "fluids", "fluid", "entity_types", "entity_type",
            "game_events", "game_event", "functions", "function");
    private static final Set<String> EMBEDDED_ATTACHMENTS = java.util.Arrays.stream(AttachmentType.values())
            .filter(type -> type != AttachmentType.NONE).map(type -> "Attachment" + type.name()).collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final Set<String> VANILLA_NBT = Set.of("Damage", "RepairCost", "Unbreakable", "HideFlags", "display",
            "Enchantments", "StoredEnchantments", "AttributeModifiers", "CustomModelData", "CanDestroy", "CanPlaceOn",
            "BlockEntityTag", "BlockStateTag", "EntityTag", "Potion", "CustomPotionEffects", "CustomPotionColor",
            "SkullOwner", "Fireworks", "Explosion", "Trim", "Charged", "ChargedProjectiles", "Items", "map",
            "LodestonePos", "LodestoneDimension", "LodestoneTracked", "pages", "filtered_pages", "author", "title",
            "resolved", "generation", "Decorations", "DebugProperty", "instrument", "Recipes", "ForgeCaps", "BucketVariantTag");
    private static final Set<String> VANILLA_RECIPES = Set.of("minecraft:crafting_shaped", "minecraft:crafting_shapeless",
            "minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking",
            "minecraft:stonecutting", "minecraft:smithing_transform", "minecraft:smithing_trim");
    private final LegacyItemStackUpgrader items;
    private final Map<String, String> installedVersions;
    private final PackConversionRules rules;
    /** Set per pack: the source already uses 1.21.1 formats (its own overlay, or a 1.21.1-only layout). */
    private boolean modern;
    private final List<String> sourceOverlays = new ArrayList<>();

    public UniversalPackConverter(HolderLookup.Provider registries, Map<String, String> installedVersions) {
        this(registries, installedVersions, PackConversionRules.defaults());
    }

    public UniversalPackConverter(HolderLookup.Provider registries, Map<String, String> installedVersions, PackConversionRules rules) {
        items = new LegacyItemStackUpgrader(registries);
        this.installedVersions = Map.copyOf(installedVersions);
        this.rules = rules;
    }

    public record Result(PackConversionPlan report, Path reportPath, Path packPath) {
    }

    public Result convert(Path source, Path outputDirectory, boolean export) throws IOException {
        Path realSource = source.toRealPath();
        if (Files.isDirectory(realSource) && outputDirectory.toAbsolutePath().normalize().startsWith(realSource)) {
            throw new IOException("Conversion output must be outside the source gun pack");
        }
        PackConversionPlan plan = new PackConversionPlan(source.getFileName().toString());
        plan.rulesSource = rules.source();
        Map<String, byte[]> generated = new TreeMap<>();
        String stem = source.getFileName().toString().replaceFirst("(?i)\\.zip$", "");
        Files.createDirectories(outputDirectory);
        if (Files.isDirectory(realSource) && outputDirectory.toRealPath().startsWith(realSource)) {
            throw new IOException("Conversion output resolves inside the source gun pack");
        }
        Path reportPath = outputDirectory.resolve(stem + "-universal.report.json");
        Path packPath = outputDirectory.resolve(stem + "-universal.zip");
        try (GunPackInput input = new GunPackInput(source)) {
            plan.baseFiles = input.files.size();
            JsonObject meta = readObject(required(input, "gunpack.meta.json"));
            Set<String> existingOverlays = prepareMetadata(meta, input, plan);
            plan.sourceVersion = modern ? "1.21.1" : "1.20.1";
            if (plan.isSkipped()) return finish(plan, reportPath, null);
            if (export && Files.exists(packPath)) {
                plan.error("", "$", "OUTPUT_EXISTS", "Output already exists: " + packPath.getFileName());
                return finish(plan, reportPath, null);
            }
            if (!plan.hasErrors()) {
                Map<String, GunPackInput.Opener> effective = new TreeMap<>();
                Set<String> fromOverlay = new java.util.HashSet<>();
                for (var entry : input.files.entrySet()) {
                    String name = entry.getKey();
                    if (name.equals("gunpack.meta.json") || existingOverlays.contains(name.split("/", 2)[0])) continue;
                    if (name.startsWith(OVERLAY + "/")) {
                        plan.error(name, "$", "OVERLAY_CONFLICT", "Target overlay directory already exists");
                        continue;
                    }
                    // 1.21.1 never read the 1.20.1 directory names, so neither does a 1.21.1 conversion
                    if (modern && !targetPath(name).equals(name)) continue;
                    effective.put(name, entry.getValue());
                }
                for (String directory : sourceOverlays) {
                    for (var entry : input.files.entrySet()) {
                        if (!entry.getKey().startsWith(directory + "/")) continue;
                        String name = entry.getKey().substring(directory.length() + 1);
                        effective.put(name, entry.getValue());
                        fromOverlay.add(name);
                    }
                }
                for (var entry : effective.entrySet()) {
                    String name = entry.getKey();
                    try {
                        plan.beginFile(name);
                        String target = targetPath(name);
                        if (!target.equals(name) && effective.containsKey(target)) {
                            throw fail("$", "OUTPUT_COLLISION", "Both old and new resource paths exist: " + target);
                        }
                        convertFile(name, entry.getValue(), generated, plan);
                        // 26.3 does not select the 1.21.1 overlay, so its unchanged files have to be carried over
                        if (fromOverlay.contains(name) && !generated.containsKey(OVERLAY + "/" + target)) {
                            try (InputStream stream = entry.getValue().open()) {
                                putGenerated(generated, target, readLimited(stream));
                            }
                        }
                        if (isRecipe(name)) plan.convertedRecipes++;
                    } catch (MigrationException e) {
                        if (isRecipe(name) && !e.code.equals("OUTPUT_COLLISION"))
                            plan.skipRecipe(name, e.path, e.code, e.getMessage());
                        else if (isOptionalData(name)) plan.warn(name, e.path, e.code, "Left out: " + e.getMessage());
                        else plan.error(name, e.path, e.code, e.getMessage());
                    } catch (Exception e) {
                        if (isRecipe(name)) plan.skipRecipe(name, "$", "INVALID_DATA", message(e));
                        else if (isOptionalData(name)) plan.warn(name, "$", "INVALID_DATA", "Left out: " + message(e));
                        else plan.error(name, "$", "INVALID_DATA", message(e));
                    }
                }
            }
            if (generated.isEmpty() && !plan.hasErrors()) {
                JsonObject overlays = meta.getAsJsonObject("overlays");
                JsonArray entries = overlays.getAsJsonArray("entries");
                entries.remove(entries.size() - 1);
                if (entries.isEmpty()) meta.remove("overlays");
            }
            plan.overlayFiles = generated.size();
            plan.generatedFiles.addAll(generated.keySet());
            plan.targetFormatValidated = !plan.hasErrors();
            if (export && !plan.hasErrors()) {
                writePack(input, meta, generated, packPath);
                plan.output = packPath.getFileName().toString();
                return finish(plan, reportPath, packPath);
            }
        } catch (Exception e) {
            plan.targetFormatValidated = false;
            plan.error("gunpack.meta.json", "$", "PACK_INPUT", message(e));
        }
        return finish(plan, reportPath, null);
    }

    private Set<String> prepareMetadata(JsonObject meta, GunPackInput input, PackConversionPlan plan) throws Exception {
        if (!meta.has("namespace") || meta.get("namespace").getAsString().isBlank()) {
            throw new IllegalArgumentException("Missing gun pack name in namespace metadata");
        }
        Set<String> existing = new HashSet<>();
        modern = false;
        sourceOverlays.clear();
        if (meta.has("overlays")) {
            PackMeta parsed = GSON.fromJson(meta, PackMeta.class);
            GunPackOverlayResolver.resolve(parsed, TARGET);
            boolean hasTargetOverlay = false;
            for (var overlay : parsed.getOverlays().entries()) {
                existing.add(overlay.directory());
                if (overlay.directory().equals(OVERLAY) || GunPackOverlayResolver.matches(overlay.minecraft(), TARGET)) {
                    hasTargetOverlay = true;
                } else if (GunPackOverlayResolver.matches(overlay.minecraft(), "1.21.1")) {
                    sourceOverlays.add(overlay.directory());
                }
            }
            if (hasTargetOverlay) {
                plan.skip("gunpack.meta.json", "$.overlays", "EXISTING_OVERLAY", "Pack already has a Minecraft " + TARGET + " overlay; skipped conversion");
                return existing;
            }
        }
        if (input.files.keySet().stream().anyMatch(name -> name.startsWith(OVERLAY + "/"))) {
            plan.skip("gunpack.meta.json", "$.overlays", "EXISTING_OVERLAY", "Minecraft " + TARGET + " overlay directory already exists; skipped conversion");
            return existing;
        }
        if (!Identifier.isValidNamespace(meta.get("namespace").getAsString())) {
            plan.warn("gunpack.meta.json", "$.namespace", "PACK_NAME_LABEL", "Preserved legacy pack name; resource namespaces are validated independently");
        }
        String declared = meta.has("dependencies") && meta.getAsJsonObject("dependencies").has("minecraft")
                ? meta.getAsJsonObject("dependencies").get("minecraft").getAsString() : null;
        boolean legacyLayout = input.files.keySet().stream().anyMatch(name -> name.matches("data/[^/]+/recipes/.+"));
        if (!sourceOverlays.isEmpty()) {
            modern = true;
        } else if (declared == null) {
            modern = !legacyLayout;
        } else {
            boolean old = GunPackOverlayResolver.matches(declared, "1.20.1");
            boolean newer = GunPackOverlayResolver.matches(declared, "1.21.1");
            if (!old && !newer) {
                plan.error("gunpack.meta.json", "$.dependencies.minecraft", "SOURCE_VERSION", "Pack declares neither 1.20.1 nor 1.21.1");
            }
            modern = newer && (!old || !legacyLayout);
        }
        // A source-version overlay would have to be flattened before converting the effective old pack.
        if (!modern && meta.has("overlays")) {
            PackMeta parsed = GSON.fromJson(meta, PackMeta.class);
            if (!GunPackOverlayResolver.resolve(parsed, "1.20.1").isEmpty()) {
                plan.error("gunpack.meta.json", "$.overlays", "SOURCE_OVERLAY", "Flatten 1.20.1 overlays before converting this pack");
            }
        }
        JsonObject dependencies = meta.has("dependencies") ? meta.getAsJsonObject("dependencies") : new JsonObject();
        for (var dependency : dependencies.entrySet()) {
            if (dependency.getKey().equals("minecraft")) continue;
            String installed = installedVersions.get(dependency.getKey());
            boolean satisfied = false;
            if (installed != null) {
                // a range list such as "[1.0,2.0),[3.0,)" is an OR of intervals
                for (String part : VersionConverter.toList(dependency.getValue().getAsString())) {
                    if (VersionPredicate.parse(part).test(Version.parse(installed))) {
                        satisfied = true;
                        break;
                    }
                }
            }
            if (!satisfied) {
                plan.error("gunpack.meta.json", "$.dependencies." + dependency.getKey(), "DEPENDENCY", "Dependency is unavailable or incompatible on " + TARGET);
            }
        }
        dependencies.addProperty("minecraft", (declared == null ? (modern ? "[1.21.1]" : "[1.20.1]") : declared) + ",[" + TARGET + "]");
        meta.add("dependencies", dependencies);
        JsonObject overlays = meta.has("overlays") ? meta.getAsJsonObject("overlays") : new JsonObject();
        JsonArray entries = overlays.has("entries") ? overlays.getAsJsonArray("entries") : new JsonArray();
        JsonObject entry = new JsonObject();
        entry.addProperty("directory", OVERLAY);
        entry.addProperty("minecraft", "[" + TARGET + "]");
        entries.add(entry);
        overlays.add("entries", entries);
        meta.add("overlays", overlays);
        return existing;
    }

    private void convertFile(String name, GunPackInput.Opener source, Map<String, byte[]> generated, PackConversionPlan plan) throws IOException {
        String target = targetPath(name);
        if (!name.endsWith(".json")) {
            if (name.endsWith(".lua") || name.endsWith(".js")) {
                String script = new String(readLimited(source), StandardCharsets.UTF_8);
                if (Pattern.compile("[.:](?:getTag|getOrCreateTag)\\s*\\(|[a-z0-9_.-]+:[a-z0-9_./-]+\\{").matcher(script).find()) {
                    throw fail("$", "SCRIPT_API", "Script uses old item NBT APIs or commands and requires manual migration");
                }
                plan.warn(name, "$", "SCRIPT_PRESERVED", "Script copied unchanged; review cross-version API compatibility in game");
            }
            if (!target.equals(name)) {
                byte[] bytes = readLimited(source);
                String text = new String(bytes, StandardCharsets.UTF_8);
                if (Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+\\{|\\b(tag|SelectedItem)\\s*:\\s*\\{").matcher(text).find()) {
                    throw fail("$", "COMMAND_SYNTAX", "Old item NBT command syntax requires manual migration");
                }
                putGenerated(generated, target, bytes);
            }
            return;
        }
        if (!name.startsWith("data/") && !name.startsWith("assets/")) return;
        String[] segments = name.split("/", 4);
        if (segments.length < 4) return;
        String local = segments[2] + "/" + segments[3];
        String kind = DIRECTORIES.getOrDefault(segments[2], segments[2]);
        if (name.startsWith("data/") && !Set.of("recipe", "loot_table", "tacz_loot_injectors", "tags", "advancement", "predicate", "item_modifier").contains(kind)
                && !local.startsWith("data/blocks/")) return;
        JsonElement original;
        try (InputStream stream = source.open(); JsonReader reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(readLimited(stream)), StandardCharsets.UTF_8))) {
            original = JsonParser.parseReader(reader);
            try {
                if (reader.peek() != JsonToken.END_DOCUMENT)
                    plan.warn(name, "$", "TRAILING_JSON_CONTENT", "Trailing source content preserved; only the first JSON value is used, as by the legacy loader");
            } catch (IOException e) {
                plan.warn(name, "$", "TRAILING_JSON_CONTENT", "Trailing source content preserved; only the first JSON value is used, as by the legacy loader");
            }
        }
        JsonElement converted = original.deepCopy();
        if (name.startsWith("data/")) {
            if (kind.equals("recipe")) {
                convertRecipe(converted.getAsJsonObject(), plan);
            } else if (local.startsWith("data/blocks/")) {
                convertTabs(converted.getAsJsonObject(), plan);
            } else if (kind.equals("loot_table") || kind.equals("tacz_loot_injectors")) {
                if (!modern) convertOldPredicates(converted, "$", plan);
                convertLoot(converted, null, "$", plan);
                ConversionValidation.validate(LootTable.DIRECT_CODEC, items.ops(), converted, plan, "$");
            } else if (kind.equals("tags")) {
                convertTagFile(converted.getAsJsonObject(), plan);
            } else if (kind.equals("advancement")) {
                JsonObject advancement = converted.getAsJsonObject();
                if (advancement.has("display") && advancement.getAsJsonObject("display").has("icon")) {
                    JsonObject display = advancement.getAsJsonObject("display");
                    display.add("icon", stack(display.getAsJsonObject("icon"), plan, "$.display.icon"));
                    plan.converted("$.display.icon", "upgrade_item_stack");
                }
                if (!modern) convertOldPredicates(converted, "$", plan);
                ConversionValidation.validate(Advancement.CODEC, items.ops(), converted, plan, "$");
            } else if (kind.equals("predicate")) {
                if (!modern) convertOldPredicates(converted, "$", plan);
                ConversionValidation.validate(LootItemCondition.DIRECT_CODEC, items.ops(), converted, plan, "$");
            } else if (kind.equals("item_modifier")) {
                if (!modern) convertOldPredicates(converted, "$", plan);
                JsonObject wrapper = new JsonObject();
                JsonArray functions = converted.isJsonArray() ? converted.getAsJsonArray() : new JsonArray();
                if (!converted.isJsonArray()) functions.add(converted);
                wrapper.add("functions", functions);
                convertLoot(wrapper, null, "$", plan);
                converted = wrapper.get("functions");
                ConversionValidation.validate(LootItemFunctions.DIRECT_CODEC.listOf(), items.ops(), converted, plan, "$");
            }
            if (converted.isJsonObject()) convertConditions(converted.getAsJsonObject(), "$", plan);
            rejectUnconvertedForge(converted, "$");
        } else {
            // No current client POJO declares ItemStack fields. Do not rewrite unrelated objects by shape.
            if (containsField(converted, "nbt")) {
                throw fail("$", "CLIENT_ITEM_ADAPTER", "Client resource contains NBT; its field requires a schema-specific adapter");
            }
        }
        if (!target.equals(name) || !converted.equals(original)) {
            putGenerated(generated, target, GSON.toJson(converted).getBytes(StandardCharsets.UTF_8));
        }
    }

    private void convertRecipe(JsonObject recipe, PackConversionPlan plan) {
        if (!recipe.has("type")) throw fail("$.type", "RECIPE_TYPE", "Recipe is missing its type");
        String type = recipe.get("type").getAsString();
        convertConditions(recipe, "$", plan);
        if (type.equals("tacz:gun_smith_table_crafting")) {
            JsonArray materials = recipe.getAsJsonArray("materials");
            for (int i = 0; i < materials.size(); i++) {
                JsonObject material = materials.get(i).getAsJsonObject();
                normalizeLegacyCount(material, "$.materials[" + i + "].count", plan);
                material.add("item", ingredient(material.get("item"), "$.materials[" + i + "].item", plan));
            }
            JsonObject result = recipe.getAsJsonObject("result");
            if (!result.has("type"))
                throw fail("$.result.type", "RESULT_TYPE", "TACZ recipe result is missing its type");
            String resultType = result.get("type").getAsString();
            if (resultType.equals("custom")) {
                result.add("item", stack(result.getAsJsonObject("item"), plan, "$.result.item"));
                plan.converted("$.result.item", "upgrade_item_stack");
                if (!modern && result.remove("nbt") != null) {
                    plan.warn("", "$.result.nbt", "IGNORED_LEGACY_FIELD", "Removed outer custom-result NBT which 1.20.1 did not apply");
                }
            } else if (Set.of("gun", "ammo", "attachment").contains(resultType)) {
                normalizeLegacyCount(result, "$.result.count", plan);
                String itemId = switch (resultType) {
                    case "gun" -> "tacz:modern_kinetic_gun";
                    case "ammo" -> "tacz:ammo";
                    default -> "tacz:attachment";
                };
                if (modern) {
                    if (result.has("components")) {
                        result.add("components", items.upgradeModernComponents(itemId, result.getAsJsonObject("components"), plan, "$.result"));
                    }
                } else if (result.has("components"))
                    throw fail("$.result.components", "SOURCE_COMPONENTS", "Source recipe already contains 1.21.1 component data");
                if (!modern && result.has("nbt")) {
                    result.add("components", items.upgradeComponents(itemId, result.remove("nbt"), plan, "$.result"));
                    plan.converted("$.result.components", "upgrade_typed_result_components");
                }
            } else throw fail("$.result.type", "RESULT_TYPE", "Unknown TACZ recipe result type: " + resultType);
            ConversionValidation.validate(TableRecipe.CODEC.codec(), items.ops(), recipe, plan, "$");
        } else if (VANILLA_RECIPES.contains(type) || type.startsWith("minecraft:crafting_special_")) {
            if (recipe.has("key")) {
                JsonObject key = recipe.getAsJsonObject("key");
                for (String symbol : new ArrayList<>(key.keySet()))
                    key.add(symbol, ingredient(key.get(symbol), "$.key." + symbol, plan));
            }
            if (recipe.has("ingredients")) {
                JsonArray array = recipe.getAsJsonArray("ingredients");
                for (int i = 0; i < array.size(); i++)
                    array.set(i, ingredient(array.get(i), "$.ingredients[" + i + "]", plan));
            }
            for (String field : List.of("ingredient", "template", "base", "addition")) {
                if (recipe.has(field)) recipe.add(field, ingredient(recipe.get(field), "$." + field, plan));
            }
            if (recipe.has("result")) {
                JsonElement result = recipe.get("result");
                JsonObject oldItem = result.isJsonObject() ? result.getAsJsonObject() : new JsonObject();
                if (result.isJsonPrimitive()) oldItem.addProperty(modern ? "id" : "item", result.getAsString());
                recipe.add("result", stack(oldItem, plan, "$.result"));
                plan.converted("$.result", "upgrade_item_stack");
            }
            ConversionValidation.validate(Recipe.CODEC, items.ops(), recipe, plan, "$");
        } else throw fail("$.type", "RECIPE_ADAPTER", "Recipe serializer requires an adapter: " + type);
    }

// 替换原来的 ingredient(...) 方法。依赖的 fail / rule / upgradeCustomPredicate /
// PackConversionPlan / ConversionValidation 等仍使用你项目里原有的实现。

    /** Fabric API 自定义原料的类型键（原版的 "type" 键不用于 Fabric 自定义原料）。 */
    private static final String FABRIC_TYPE = "fabric:type";

    private JsonObject stack(JsonObject item, PackConversionPlan plan, String path) {
        return modern ? items.upgradeModern(item, plan, path) : items.upgrade(item, plan, path);
    }

    /**
     * Converts an ingredient to the 26.3 shape: {@code "ns:item"}, {@code "#ns:tag"}, a list of item ids, or a
     * Fabric custom ingredient object keyed by {@code fabric:type}.
     */
    private JsonElement ingredient(JsonElement input, String path, PackConversionPlan plan) {
        if (input == null) throw fail(path, "INGREDIENT", "Missing ingredient");
        JsonElement output = modernIngredient(input, path, plan);
        ConversionValidation.validate(Ingredient.CODEC, items.ops(), wrapForValidation(output), plan, path);
        return output;
    }

    /** {@link ConversionValidation} only recognises item ids under an {@code item}/{@code items} key. */
    private JsonElement wrapForValidation(JsonElement ingredient) {
        if (ingredient.isJsonPrimitive()) {
            String value = ingredient.getAsString();
            if (!value.startsWith("#") && !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(Identifier.parse(value))) {
                return new JsonPrimitive("minecraft:stone");
            }
        }
        return ingredient;
    }

    private JsonElement modernIngredient(JsonElement input, String path, PackConversionPlan plan) {
        if (input.isJsonPrimitive()) {
            String value = input.getAsString();
            return value.startsWith("#") ? tagIngredient(value.substring(1), path, plan) : new JsonPrimitive(value);
        }
        if (input.isJsonArray()) {
            JsonArray children = new JsonArray();
            boolean itemsOnly = true;
            for (int i = 0; i < input.getAsJsonArray().size(); i++) {
                JsonElement child = modernIngredient(input.getAsJsonArray().get(i), path + "[" + i + "]", plan);
                itemsOnly &= child.isJsonPrimitive() && !child.getAsString().startsWith("#");
                children.add(child);
            }
            if (children.size() == 1) return children.get(0);
            if (itemsOnly) return children;
            JsonObject any = new JsonObject();
            any.addProperty(FABRIC_TYPE, "fabric:any");
            any.add("ingredients", children);
            return any;
        }
        JsonObject object = input.getAsJsonObject().deepCopy();
        if (object.has(FABRIC_TYPE)) {
            if (object.has("ingredients")) {
                JsonArray children = object.getAsJsonArray("ingredients");
                for (int i = 0; i < children.size(); i++)
                    children.set(i, modernIngredient(children.get(i), path + ".ingredients[" + i + "]", plan));
            }
            for (String field : List.of("base", "subtracted"))
                if (object.has(field)) object.add(field, modernIngredient(object.get(field), path + "." + field, plan));
            return object;
        }
        if (object.has("type")) {
            String type = object.remove("type").getAsString();
            switch (type) {
                case "minecraft:item" -> { }
                case "tacz:nbt" -> {
                    object.addProperty(FABRIC_TYPE, type);
                    return object;
                }
                case "forge:nbt" -> throw fail(path, "STRICT_NBT", "Strict Forge share-tag matching has no verified component equivalent");
                case "forge:partial_nbt" -> {
                    CompoundTag nbt = upgradeCustomPredicate(LegacyItemStackUpgrader.readNbt(object.get("nbt")), path + ".nbt", 0);
                    JsonObject out = new JsonObject();
                    out.addProperty(FABRIC_TYPE, "tacz:nbt");
                    JsonArray accepted = new JsonArray();
                    if (object.has("item")) accepted.add(object.get("item"));
                    else if (object.has("items")) accepted = object.getAsJsonArray("items");
                    else throw fail(path, "INGREDIENT_ITEMS", "Missing item/items for partial NBT ingredient");
                    out.add("items", accepted);
                    out.addProperty("nbt", nbt.toString());
                    out.addProperty("partial", true);
                    plan.converted(path, "convert_partial_nbt_predicate");
                    return out;
                }
                case "forge:intersection" -> {
                    JsonObject out = new JsonObject();
                    out.addProperty(FABRIC_TYPE, "fabric:all");
                    JsonArray children = object.has("children") ? object.getAsJsonArray("children") : new JsonArray();
                    for (int i = 0; i < children.size(); i++)
                        children.set(i, modernIngredient(children.get(i), path + ".children[" + i + "]", plan));
                    out.add("ingredients", children);
                    plan.converted(path, "convert_intersection_to_fabric_all");
                    return out;
                }
                case "forge:difference" -> {
                    JsonObject out = new JsonObject();
                    out.addProperty(FABRIC_TYPE, "fabric:difference");
                    for (String field : List.of("base", "subtracted"))
                        if (object.has(field)) out.add(field, modernIngredient(object.get(field), path + "." + field, plan));
                    plan.converted(path, "convert_difference_to_fabric_difference");
                    return out;
                }
                default -> throw fail(path + ".type", "INGREDIENT_ADAPTER", "Ingredient requires an adapter: " + type);
            }
        }
        plan.converted(path, "flatten_ingredient");
        if (object.has("item")) return object.get("item");
        if (object.has("tag")) return tagIngredient(object.get("tag").getAsString(), path + ".tag", plan);
        throw fail(path, "INGREDIENT", "Ingredient has neither item nor tag");
    }

    private JsonElement tagIngredient(String id, String path, PackConversionPlan plan) {
        PackConversionRules.Rule rule = rule(id, path, plan);
        if (rule == null) return new JsonPrimitive("#" + id);
        plan.converted(path, "apply_item_tag_rule");
        if (rule.tag() != null) return new JsonPrimitive("#" + rule.tag());
        if (rule.item() != null) {
            plan.warn("", path, "TAG_ITEM_FALLBACK", "Mapped " + id + " to the single item " + rule.item());
            return new JsonPrimitive(rule.item());
        }
        JsonObject all = new JsonObject();
        all.addProperty(FABRIC_TYPE, "fabric:all");
        JsonArray children = new JsonArray();
        for (String tag : rule.allOf()) children.add("#" + tag);
        all.add("ingredients", children);
        return all;
    }

    private void convertTabs(JsonObject block, PackConversionPlan plan) {
        if (!block.has("tabs")) return;
        JsonArray tabs = block.getAsJsonArray("tabs");
        for (int i = 0; i < tabs.size(); i++) {
            JsonObject entry = tabs.get(i).getAsJsonObject();
            entry.add("icon", stack(entry.getAsJsonObject("icon"), plan, "$.tabs[" + i + "].icon"));
            plan.converted("$.tabs[" + i + "].icon", "upgrade_item_stack");
        }
    }

    private static void normalizeLegacyCount(JsonObject object, String path, PackConversionPlan plan) {
        if (object.has("count") && object.get("count").getAsInt() < 1) {
            object.addProperty("count", 1);
            plan.converted(path, "preserve_legacy_minimum_count");
        }
    }

    private void convertLoot(JsonElement element, String inheritedItem, String path, PackConversionPlan plan) {
        if (element.isJsonArray()) {
            for (int i = 0; i < element.getAsJsonArray().size(); i++)
                convertLoot(element.getAsJsonArray().get(i), inheritedItem, path + "[" + i + "]", plan);
        } else if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            String item = inheritedItem;
            if (object.has("type") && object.get("type").getAsString().equals("minecraft:item") && object.has("name"))
                item = object.get("name").getAsString();
            for (String key : new ArrayList<>(object.keySet())) {
                if (key.equals("functions")) {
                    JsonArray converted = new JsonArray();
                    for (JsonElement function : object.getAsJsonArray(key)) {
                        JsonObject fn = function.getAsJsonObject();
                        String functionType = fn.get("function").getAsString();
                        if (functionType.equals("minecraft:set_nbt")) {
                            CompoundTag oldTag = LegacyItemStackUpgrader.readNbt(fn.get("tag"));
                            if (oldTag.keySet().stream().anyMatch(VANILLA_NBT::contains)) {
                                throw fail(path + ".functions", "LOOT_NBT_SEMANTICS", "set_nbt with vanilla fields requires a context-preserving component adapter");
                            }
                            JsonObject components = items.upgradeComponents(item == null ? "minecraft:stick" : item, fn.get("tag"), plan, path + ".functions");
                            JsonElement custom = components.remove("minecraft:custom_data");
                            if (!components.isEmpty()) {
                                JsonObject output = fn.deepCopy();
                                output.remove("tag");
                                output.addProperty("function", "minecraft:set_components");
                                output.add("components", components);
                                converted.add(output);
                            }
                            if (custom != null) {
                                JsonObject output = fn.deepCopy();
                                output.addProperty("function", "minecraft:set_custom_data");
                                output.add("tag", custom);
                                converted.add(output);
                            }
                            plan.converted(path + ".functions", "convert_custom_nbt_loot_function");
                        } else {
                            if (functionType.equals("minecraft:copy_nbt"))
                                throw fail(path, "LOOT_FUNCTION", "copy_nbt requires a component-aware adapter");
                            convertLoot(fn, item, path + ".functions", plan);
                            converted.add(fn);
                        }
                    }
                    object.add(key, converted);
                } else convertLoot(object.get(key), item, path + "." + key, plan);
            }
        }
    }

    private static final String FABRIC_KEY = ResourceConditions.CONDITIONS_KEY;
    private static final List<String> SOURCE_KEYS = List.of("forge:conditions", "neoforge:conditions");
    private static final List<String> SOURCE_PREFIXES = List.of("neoforge:", "forge:");
    private static final Set<String> SUPPORTED = Set.of(
            "mod_loaded", "item_exists", "tag_empty", "not", "or", "and", "true", "false");

    private void convertConditions(JsonObject object, String path, PackConversionPlan plan) {
        // 找出存在的来源键
        List<String> present = SOURCE_KEYS.stream().filter(object::has).toList();
        if (present.isEmpty()) return;
        if (object.has(FABRIC_KEY))
            throw fail(path, "CONDITIONS", "Source conditions and Fabric conditions are both present");

        String sourceKey = present.getFirst();
        JsonArray conditions = object.remove(sourceKey).getAsJsonArray();
        for (JsonElement condition : conditions)
            convertCondition(condition.getAsJsonObject(), path + "." + sourceKey, plan);
        object.add(FABRIC_KEY, conditions);
        ConversionValidation.validate(ResourceCondition.CODEC.listOf(), items.ops(), conditions, plan, path + "." + FABRIC_KEY);
    }

    private static String localName(String type) {
        for (String prefix : SOURCE_PREFIXES) {
            if (type.startsWith(prefix)) return type.substring(prefix.length());
        }
        return null;
    }

    private void convertCondition(JsonObject condition, String path, PackConversionPlan plan) {
        String type = condition.get("type").getAsString();
        String name = localName(type);
        if (name == null || !SUPPORTED.contains(name)) {
            throw fail(path, "CONDITION_ADAPTER", "Condition requires an adapter: " + type);
        }

        switch (name) {
            case "mod_loaded" -> {
                String modid = condition.get("modid").getAsString();
                if (modid.equals("forge") || modid.equals("neoforge")) {
                    throw fail(path + ".modid", "LOADER_CONDITION", "Loader-specific condition requires manual migration");
                }
                condition.remove("modid");
                condition.addProperty("type", "fabric:all_mods_loaded");
                condition.add("values", array(modid));
            }
            case "item_exists" -> {
                String item = condition.get("item").getAsString();
                condition.remove("item");
                condition.addProperty("type", "fabric:registry_contains");
                condition.addProperty("registry", "minecraft:item");
                condition.add("values", array(item));
            }
            case "tag_empty" -> {
                String id = condition.get("tag").getAsString();
                PackConversionRules.Rule rule = rule(id, path + ".tag", plan);
                JsonObject inner = new JsonObject();
                if (rule != null && rule.tag() == null) {
                    inner.addProperty("type", "fabric:registry_contains");
                    inner.addProperty("registry", "minecraft:item");
                    inner.add("values", array(fallbackItem(rule, id, path + ".tag", plan)));
                } else {
                    inner.addProperty("type", "fabric:tags_populated");
                    inner.addProperty("registry", "minecraft:item");
                    inner.add("values", array(rule != null ? rule.tag() : id));
                }
                new ArrayList<>(condition.keySet()).forEach(condition::remove);
                condition.addProperty("type", "fabric:not");
                condition.add("value", inner);
            }
            case "not" -> {
                condition.addProperty("type", "fabric:not");
                if (condition.has("value"))
                    convertCondition(condition.getAsJsonObject("value"), path + ".value", plan);
            }
            case "and", "or" -> {
                condition.addProperty("type", "fabric:" + name);
                // 统一输出为 values
                if (condition.has("children") && !condition.has("values"))
                    condition.add("values", condition.remove("children"));
                if (condition.has("values"))
                    for (JsonElement child : condition.getAsJsonArray("values"))
                        convertCondition(child.getAsJsonObject(), path + ".values", plan);
            }
            case "true" -> condition.addProperty("type", "fabric:true");
            case "false" -> {
                JsonObject t = new JsonObject();
                t.addProperty("type", "fabric:true");
                condition.addProperty("type", "fabric:not");
                condition.add("value", t);
            }
        }
    }

    private static JsonArray array(String value) {
        JsonArray a = new JsonArray();
        a.add(value);
        return a;
    }

    private void convertTagFile(JsonObject object, PackConversionPlan plan) {
        JsonArray values = object.getAsJsonArray("values");
        if (values == null) throw fail("$.values", "TAG_VALUES", "Tag file is missing values");
        for (int i = 0; i < values.size(); i++) {
            JsonElement entry = values.get(i);
            String path = "$.values[" + i + "]";
            if (entry.isJsonPrimitive())
                values.set(i, new JsonPrimitive(tagReference(entry.getAsString(), path, plan)));
            else {
                JsonObject reference = entry.getAsJsonObject();
                reference.addProperty("id", tagReference(reference.get("id").getAsString(), path + ".id", plan));
            }
        }
    }

    private String tagReference(String value, String path, PackConversionPlan plan) {
        if (!value.startsWith("#")) {
            Identifier.parse(value);
            return value;
        }
        String id = value.substring(1);
        PackConversionRules.Rule rule = rule(id, path, plan);
        if (rule == null) return value;
        if (rule.tag() != null) return "#" + rule.tag();
        return fallbackItem(rule, id, path, plan);
    }

    private PackConversionRules.Rule rule(String id, String path, PackConversionPlan plan) {
        Identifier.parse(id);
        PackConversionRules.Rule rule = rules.get(id);
        if (rule == null && id.startsWith("forge:")) {
            plan.warn("", path, "UNMAPPED_TAG", "Preserved tag without a mapping; it may be supplied by an optional mod or datapack: " + id);
        }
        return rule;
    }

    private static String fallbackItem(PackConversionRules.Rule rule, String id, String path, PackConversionPlan plan) {
        String item = rule.item() != null ? rule.item() : rule.fallbackItem();
        if (item == null)
            throw fail(path, "TAG_REFERENCE", "This context requires a single tag or an explicit fallback_item: " + id);
        plan.warn("", path, "TAG_ITEM_FALLBACK", "Mapped " + id + " to the single item " + item);
        return item;
    }

    private static boolean isRecipe(String name) {
        return name.matches("data/[^/]+/recipes?/.+\\.json");
    }

    /** Files a pack still works without; one that cannot be converted is left out instead of failing the pack. */
    private static boolean isOptionalData(String name) {
        return name.matches("data/[^/]+/(advancements?|loot_tables?|predicates?|item_modifiers?)/.+");
    }

    public static String targetPath(String source) {
        String[] parts = source.split("/", 5);
        if (parts.length >= 4 && parts[0].equals("data")) {
            parts[2] = DIRECTORIES.getOrDefault(parts[2], parts[2]);
            if (parts[2].equals("tags") && parts.length == 5)
                parts[3] = TAG_DIRECTORIES.getOrDefault(parts[3], parts[3]);
        }
        return String.join("/", parts);
    }

    private static void convertOldPredicates(JsonElement json, String path, PackConversionPlan plan) {
        if (json.isJsonArray()) {
            for (int i = 0; i < json.getAsJsonArray().size(); i++)
                convertOldPredicates(json.getAsJsonArray().get(i), path + "[" + i + "]", plan);
        } else if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            if (object.has("nbt") && object.has("items")) {
                CompoundTag nbt = LegacyItemStackUpgrader.readNbt(object.get("nbt"));
                if (nbt.isEmpty())
                    throw fail(path + ".nbt", "VANILLA_PREDICATE", "Empty legacy NBT presence tests require a dedicated adapter");
                nbt = upgradeCustomPredicate(nbt, path + ".nbt", 0);
                JsonObject predicates = object.has("predicates") ? object.getAsJsonObject("predicates") : new JsonObject();
                if (predicates.has("minecraft:custom_data"))
                    throw fail(path, "PREDICATE_CONFLICT", "Both old and new custom-data predicates are present");
                predicates.addProperty("minecraft:custom_data", nbt.toString());
                object.remove("nbt");
                object.add("predicates", predicates);
                plan.converted(path + ".nbt", "convert_custom_data_item_predicate");
            }
            for (var field : json.getAsJsonObject().entrySet()) {
                if (Set.of("nbt", "durability", "potion", "stored_enchantments").contains(field.getKey())
                        || (Set.of("tag", "enchantments").contains(field.getKey()) && !json.getAsJsonObject().has("function"))) {
                    throw fail(path + "." + field.getKey(), "VANILLA_PREDICATE", "Legacy item predicate requires a component-aware adapter");
                }
                if (!field.getKey().equals("components"))
                    convertOldPredicates(field.getValue(), path + "." + field.getKey(), plan);
            }
        }
    }

    /**
     * Rewrite only specified attachment fields; full-stack DFU would introduce extra predicate constraints.
     */
    private static CompoundTag upgradeCustomPredicate(CompoundTag input, String path, int depth) {
        if (depth > 16) throw fail(path, "NBT_PREDICATE", "Embedded predicate nesting exceeds 16 levels");
        CompoundTag output = input.copy();
        for (String key : input.keySet()) {
            if (VANILLA_NBT.contains(key))
                throw fail(path + "." + key, "NBT_PREDICATE", "Vanilla component fields require a dedicated predicate adapter");
            if (!EMBEDDED_ATTACHMENTS.contains(key)) continue;
            if (!(input.get(key) instanceof net.minecraft.nbt.CompoundTag))
                throw fail(path + "." + key, "NBT_PREDICATE", "Attachment predicate must be a compound");
            CompoundTag oldStack = input.getCompoundOrEmpty(key);
            CompoundTag newStack = new CompoundTag();
            for (String field : oldStack.keySet()) {
                switch (field) {
                    case "id" -> {
                        if (!(oldStack.get(field) instanceof net.minecraft.nbt.StringTag))
                            throw fail(path, "NBT_PREDICATE", "Attachment ID must be a string");
                        Identifier.parse(oldStack.getStringOr(field, ""));
                        newStack.putString("id", oldStack.getStringOr(field, ""));
                    }
                    case "Count" -> {
                        if (!(oldStack.get(field) instanceof net.minecraft.nbt.NumericTag))
                            throw fail(path, "NBT_PREDICATE", "Attachment Count must be numeric");
                        newStack.putInt("count", oldStack.getIntOr(field, 0));
                    }
                    case "tag" -> {
                        if (!(oldStack.get(field) instanceof net.minecraft.nbt.CompoundTag) || oldStack.getCompoundOrEmpty(field).isEmpty()) {
                            throw fail(path, "NBT_PREDICATE", "Attachment NBT presence tests require a dedicated adapter");
                        }
                        CompoundTag components = new CompoundTag();
                        components.put("minecraft:custom_data", upgradeCustomPredicate(oldStack.getCompoundOrEmpty(field), path + "." + key + ".tag", depth + 1));
                        newStack.put("components", components);
                    }
                    default ->
                            throw fail(path + "." + key + "." + field, "NBT_PREDICATE", "Unsupported legacy attachment predicate field");
                }
            }
            output.put(key, newStack);
        }
        return output;
    }

    private static void rejectUnconvertedForge(JsonElement json, String path) {
        if (json.isJsonArray()) {
            for (int i = 0; i < json.getAsJsonArray().size(); i++)
                rejectUnconvertedForge(json.getAsJsonArray().get(i), path + "[" + i + "]");
        } else if (json.isJsonObject()) {
            for (var field : json.getAsJsonObject().entrySet()) {
                if (field.getKey().startsWith("forge:") || (Set.of("type", "condition", "function").contains(field.getKey())
                        && field.getValue().isJsonPrimitive() && field.getValue().getAsString().startsWith("forge:"))) {
                    throw fail(path + "." + field.getKey(), "FORGE_ADAPTER", "Unconverted Forge data requires an adapter");
                }
                rejectUnconvertedForge(field.getValue(), path + "." + field.getKey());
            }
        }
    }

    private static boolean containsField(JsonElement json, String key) {
        if (json.isJsonArray()) {
            for (JsonElement child : json.getAsJsonArray()) if (containsField(child, key)) return true;
        } else if (json.isJsonObject()) {
            if (json.getAsJsonObject().has(key)) return true;
            for (JsonElement child : json.getAsJsonObject().asMap().values())
                if (containsField(child, key)) return true;
        }
        return false;
    }

    private static void putGenerated(Map<String, byte[]> generated, String target, byte[] bytes) {
        if (generated.putIfAbsent(OVERLAY + "/" + target, bytes) != null) {
            throw fail("$", "OUTPUT_COLLISION", "Multiple source files map to " + target);
        }
    }

    private static GunPackInput.Opener required(GunPackInput input, String name) throws IOException {
        GunPackInput.Opener opener = input.files.get(name);
        if (opener == null) throw new IOException("Missing " + name + " at pack root");
        return opener;
    }

    private static JsonObject readObject(GunPackInput.Opener source) throws IOException {
        return JsonParser.parseString(new String(readLimited(source), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] readLimited(GunPackInput.Opener source) throws IOException {
        try (InputStream stream = source.open()) {
            return readLimited(stream);
        }
    }

    private static byte[] readLimited(InputStream source) throws IOException {
        byte[] bytes = source.readNBytes(MAX_JSON_BYTES + 1);
        if (bytes.length > MAX_JSON_BYTES) throw new IOException("Data file exceeds 16 MiB conversion limit");
        return bytes;
    }

    private static void writePack(GunPackInput input, JsonObject meta, Map<String, byte[]> generated, Path output) throws IOException {
        for (String name : generated.keySet())
            if (input.files.containsKey(name)) throw new IOException("Generated file conflicts with source: " + name);
        Path temporary = Files.createTempFile(output.getParent(), ".universal-", ".zip.tmp");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary))) {
                for (var entry : input.files.entrySet()) {
                    ZipEntry file = new ZipEntry(entry.getKey());
                    file.setTime(0);
                    zip.putNextEntry(file);
                    if (entry.getKey().equals("gunpack.meta.json"))
                        zip.write(GSON.toJson(meta).getBytes(StandardCharsets.UTF_8));
                    else try (InputStream stream = entry.getValue().open()) {
                        stream.transferTo(zip);
                    }
                    zip.closeEntry();
                }
                for (var entry : generated.entrySet()) {
                    ZipEntry file = new ZipEntry(entry.getKey());
                    file.setTime(0);
                    zip.putNextEntry(file);
                    zip.write(entry.getValue());
                    zip.closeEntry();
                }
            }
            // No REPLACE_EXISTING: an output created concurrently must also remain untouched.
            Files.move(temporary, output);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Result finish(PackConversionPlan plan, Path report, Path pack) throws IOException {
        plan.finish();
        // Reports are snapshots; choose a new filename so check/export never destroy an earlier report.
        Path destination = report;
        int sequence = 1;
        while (Files.exists(destination))
            destination = report.resolveSibling(report.getFileName().toString().replace(".json", "-" + sequence++ + ".json"));
        Files.writeString(destination, GSON.toJson(plan), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        return new Result(plan, destination, pack);
    }

    private static String message(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private static MigrationException fail(String path, String code, String message) {
        return new MigrationException(path, code, message);
    }

    private static final class MigrationException extends IllegalArgumentException {
        final String path;
        final String code;

        MigrationException(String path, String code, String message) {
            super(message);
            this.path = path;
            this.code = code;
        }
    }
}
