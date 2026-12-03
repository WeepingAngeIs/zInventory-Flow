package dev.anya.inventoryflow.parity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.ModList;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

/** Read-only physical-package proof for the separate hosted diagnostic driver. */
final class ParityProvenance {
    private static final String CANDIDATE_CLASS = "dev.anya.inventoryflow.InventoryFlow";
    private static final Set<String> LEGACY = Set.of("mousetweaks", "mousetweaks_x_accessories_fix", "invmove", "invmove_compat");
    private static final Set<String> NATIVE = Set.of("accessories", "anyastorage", "owo", "accessories_compat_layer", "cloth_config");
    private static final Map<String, String> PREFERRED_CLASSES = Map.of(
            "inventoryflow", CANDIDATE_CLASS,
            "accessories", "io.wispforest.accessories.Accessories",
            "anyastorage", "dev.anya.storage.Client",
            "owo", "io.wispforest.owo.Owo",
            "mousetweaks", "yalter.mousetweaks.Main",
            "mousetweaks_x_accessories_fix", "com.stalemated.mtxaccfix.mixin.MtxAccFixMixinPlugin",
            "invmove", "me.pieking1215.invmove.InvMove",
            "invmove_compat", "me.pieking1215.invmove_compat.InvMoveCompats",
            "cloth_config", "me.shedaniel.autoconfig.AutoConfig",
            "accessories_compat_layer", "io.wispforest.accessories_compat.AccessoriesCompatInit"
    );

    private ParityProvenance() {}

    static Map<String, Object> capture(String variant) throws Exception {
        require(Set.of("candidate", "legacy").contains(variant), "Unexpected parity variant");
        require("true".equals(System.getenv("GITHUB_ACTIONS"))
                        && "github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT"))
                        && "WeepingAngeIs/zInventory-Flow".equals(System.getenv("GITHUB_REPOSITORY"))
                        && "inventory-flow/client-prototype-20261130".equals(System.getenv("GITHUB_REF_NAME")),
                "Packaged parity belongs to the authorized free hosted workflow");
        Path workspace = Path.of(System.getenv("GITHUB_WORKSPACE")).toRealPath();
        Path evidence = Path.of(System.getProperty("flowparity.evidence")).toRealPath();
        require(evidence.equals(workspace.resolve("parity-evidence")), "Unexpected evidence location");
        JsonObject fixture = JsonParser.parseString(Files.readString(evidence.resolve("fixture-provenance.json"))).getAsJsonObject();
        require("prepared".equals(fixture.get("status").getAsString()), "Fixture preparation did not complete");
        Map<String, JsonObject> pins = new LinkedHashMap<>();
        for (JsonElement value : fixture.getAsJsonArray("fixtures")) {
            JsonObject pin = value.getAsJsonObject();
            require(pins.put(pin.get("mod_id").getAsString(), pin) == null, "Duplicate fixture pin");
        }
        Path modsDirectory = workspace.resolve("parity-harness").resolve("run-" + variant).resolve("mods").toRealPath();
        Set<String> expectedInputs = variant.equals("candidate") ? Set.of("inventoryflow") : LEGACY;
        Set<String> forbiddenInputs = variant.equals("candidate") ? LEGACY : Set.of("inventoryflow");
        for (String id : expectedInputs) require(ModList.get().isLoaded(id), "Missing expected controller: " + id);
        for (String id : forbiddenInputs) require(!ModList.get().isLoaded(id), "Mixed controller fixtures: " + id);
        for (String id : NATIVE) require(ModList.get().isLoaded(id), "Missing native dependency: " + id);

        List<Map<String, Object>> loaded = new ArrayList<>();
        Map<String, Map<String, Object>> records = new LinkedHashMap<>();
        for (var mod : ModList.get().getMods()) {
            String id = mod.getModId();
            var fileInfo = ModList.get().getModFileById(id);
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("id", id);
            record.put("version", mod.getVersion().toString());
            if (fileInfo == null) {
                require(!NATIVE.contains(id) && !expectedInputs.contains(id), "Expected package has no mod-file metadata: " + id);
                record.put("module_name", "No mod-file metadata");
                record.put("source_path", "No mod-file metadata");
                require(records.put(id, record) == null, "Duplicate loaded mod ID: " + id);
                loaded.add(record);
                continue;
            }
            record.put("module_name", fileInfo.moduleName());
            Path physical = fileInfo.getFile().getFilePath().toAbsolutePath().normalize();
            record.put("source_path", physical.toString());
            // The diagnostic source directory and engine files are identified,
            // but only fixture packages participate in the pinned hash proof.
            if (NATIVE.contains(id) || expectedInputs.contains(id)) {
                require(Files.isRegularFile(physical) && !Files.isSymbolicLink(physical), "Non-file packaged origin: " + id);
                JsonObject pin = pins.get(id);
                require(pin != null, "Missing fixture pin: " + id);
                Path real = physical.toRealPath();
                require(real.getParent().equals(modsDirectory)
                                && real.getFileName().toString().equals(pin.get("filename").getAsString()),
                        "Package did not load from its variant mods directory: " + id);
                require(record.get("version").equals(pin.get("version").getAsString()), "Loaded version differs: " + id);
                String digest = sha256(real);
                require(digest.equals(pin.get("sha256").getAsString()), "Loaded physical JAR hash differs: " + id);
                record.put("source_path", real.toString());
                record.put("sha256", digest);
            }
            require(records.put(id, record) == null, "Duplicate loaded mod ID: " + id);
            loaded.add(record);
        }
        loaded.sort(Comparator.comparing(record -> String.valueOf(record.get("id"))));
        require(records.containsKey("minecraft") && "1.21.1".equals(records.get("minecraft").get("version")),
                "Runtime Minecraft version differs from 1.21.1");
        require(records.containsKey("neoforge") && "21.1.249".equals(records.get("neoforge").get("version")),
                "Runtime NeoForge version differs from 21.1.249");
        require(Runtime.version().feature() == 21, "Runtime Java major version differs from 21");
        Map<String, Object> origins = new LinkedHashMap<>();
        List<String> primaryIds = new ArrayList<>(NATIVE);
        primaryIds.addAll(expectedInputs);
        primaryIds.sort(String::compareTo);
        for (String id : primaryIds) {
            Map<String, Object> record = records.get(id);
            Path physical = Path.of((String) record.get("source_path"));
            String moduleName = (String) record.get("module_name");
            Class<?> representative = representativeClass(id, physical, moduleName);
            require(moduleName.equals(representative.getModule().getName()), "Representative class module differs: " + id);
            require(representative.getProtectionDomain() != null
                            && representative.getProtectionDomain().getCodeSource() != null
                            && representative.getProtectionDomain().getCodeSource().getLocation() != null,
                    "Representative class has no CodeSource: " + id);
            Map<String, Object> origin = new LinkedHashMap<>();
            origin.put("source_path", record.get("source_path"));
            origin.put("sha256", record.get("sha256"));
            origin.put("module_name", moduleName);
            origin.put("module_matches", true);
            origin.put("loaded_class", representative.getName());
            origin.put("loaded_class_module", representative.getModule().getName());
            origin.put("loaded_class_code_source", representative.getProtectionDomain().getCodeSource().getLocation().toExternalForm());
            origin.put("class_initialization_requested", false);
            origins.put(id, origin);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("loaded_mods", loaded);
        result.put("package_origins", origins);
        result.put("runtime_versions", Map.of(
                "minecraft", records.get("minecraft").get("version"),
                "neoforge", records.get("neoforge").get("version"),
                "java_major", Runtime.version().feature(),
                "java_runtime", Runtime.version().toString(),
                "java_vendor", System.getProperty("java.vendor")));
        if (variant.equals("candidate")) {
            Map<String, Object> candidate = records.get("inventoryflow");
            JsonObject deliverable = fixture.getAsJsonObject("candidate_deliverable");
            String sourceCommit = System.getenv("GITHUB_SHA"), sourceRun = System.getenv("GITHUB_RUN_ID");
            boolean settingsUi = Boolean.getBoolean("flowparity.settingsUi");
            boolean uiInventory = Boolean.getBoolean("flowparity.uiInventoryRegression");
            boolean distribution = Boolean.getBoolean("flowparity.nativeDistribution");
            boolean normalSort = Boolean.getBoolean("flowparity.normalInventorySort");
            boolean chestSort = Boolean.getBoolean("flowparity.chestSort");
            boolean storageMovement = Boolean.getBoolean("flowparity.storageMovement");
            boolean chestWheel = Boolean.getBoolean("flowparity.chestWheel");
            boolean chestWheelUp = Boolean.getBoolean("flowparity.chestWheelUp");
            boolean chestWheelFull = Boolean.getBoolean("flowparity.chestWheelFull");
            boolean normalSortOff = Boolean.getBoolean("flowparity.normalInventorySortOff");
            boolean normalSortRepeat = Boolean.getBoolean("flowparity.normalInventorySortRepeat");
            boolean chestWheelNamed = Boolean.getBoolean("flowparity.chestWheelNamed");
            boolean chestWheelScreenOff = Boolean.getBoolean("flowparity.chestWheelScreenOff");
            require((settingsUi ? 1 : 0) + (uiInventory ? 1 : 0) + (distribution ? 1 : 0) + (normalSort ? 1 : 0) + (chestSort ? 1 : 0) + (storageMovement ? 1 : 0) + (chestWheel ? 1 : 0) + (chestWheelUp ? 1 : 0) + (chestWheelFull ? 1 : 0) + (normalSortOff ? 1 : 0) + (normalSortRepeat ? 1 : 0) + (chestWheelNamed ? 1 : 0) + (chestWheelScreenOff ? 1 : 0) <= 1, "Conflicting diagnostic scopes");
            boolean remaining = !settingsUi && !uiInventory && !distribution && !normalSort && !chestSort && !storageMovement && !chestWheel && !chestWheelUp && !chestWheelFull && !normalSortOff && !normalSortRepeat && !chestWheelNamed && !chestWheelScreenOff && (Boolean.getBoolean("flowparity.remainingGuards")
                    || Boolean.getBoolean("flowparity.nativeDedicated"));
            if (settingsUi) {
                require(fixture.get("settings_ui_only").getAsBoolean() && fixture.get("candidate_rebuilt").getAsBoolean()
                        && !fixture.get("candidate_reused").getAsBoolean(), "UI audit must use its exact rebuilt packaged candidate");
                JsonObject equivalence = JsonParser.parseString(Files.readString(evidence.resolve("jar-equivalence.json"))).getAsJsonObject();
                require("only_owned_settings_and_version_changed".equals(equivalence.get("status").getAsString())
                        && equivalence.get("all_non_ui_entries_identical").getAsBoolean()
                        && candidate.get("sha256").equals(equivalence.get("current_sha256").getAsString()),
                        "UI audit changed non-UI packaged bytes");
                JsonObject reuse = JsonParser.parseString(Files.readString(evidence.resolve("settings-ui-reuse.json"))).getAsJsonObject();
                require("verified_ui_only_rebuild".equals(reuse.get("status").getAsString())
                        && sourceCommit.equals(reuse.get("assembly_commit").getAsString())
                        && sourceRun.equals(reuse.get("assembly_run").getAsString()), "Retained gameplay evidence identity differs");
            }
            if (uiInventory || distribution || normalSort || chestSort || storageMovement || chestWheel || chestWheelUp || chestWheelFull || normalSortOff || normalSortRepeat || chestWheelNamed || chestWheelScreenOff) {
                sourceCommit = "e94ac847dd42e1e2373abb2238509ad007e3007d";
                sourceRun = "46940166133";
                require(fixture.get(chestWheelScreenOff ? "chest_wheel_screen_off" : chestWheelNamed ? "chest_wheel_named" : normalSortRepeat ? "normal_inventory_sort_repeat" : normalSortOff ? "normal_inventory_sort_off" : chestWheelFull ? "chest_wheel_full" : chestWheelUp ? "chest_wheel_up" : chestWheel ? "chest_wheel" : storageMovement ? "storage_movement" : chestSort ? "chest_sort" : normalSort ? "normal_inventory_sort" : distribution ? "native_distribution" : "ui_inventory_regression").getAsBoolean()
                        && !fixture.get("settings_ui_only").getAsBoolean()
                        && fixture.get("candidate_reused").getAsBoolean() && !fixture.get("candidate_rebuilt").getAsBoolean()
                        && "eb600446b5c29c95ab22acc24646d002ef24a7899cf4ea7835a5712285b88956".equals(candidate.get("sha256"))
                        && "15637987463".equals(deliverable.get("source_artifact_id").getAsString()),
                        "Inventory regression must reuse the exact ui.1 package");
                JsonObject reuse = JsonParser.parseString(Files.readString(evidence.resolve(chestWheelScreenOff ? "chest-wheel-screen-off-reuse.json" : chestWheelNamed ? "chest-wheel-named-reuse.json" : normalSortRepeat ? "normal-sort-repeat-reuse.json" : normalSortOff ? "normal-sort-off-reuse.json" : chestWheelFull ? "chest-wheel-full-reuse.json" : chestWheelUp ? "chest-wheel-up-reuse.json" : chestWheel ? "chest-wheel-reuse.json" : storageMovement ? "storage-movement-reuse.json" : chestSort ? "chest-sort-reuse.json" : normalSort ? "normal-sort-reuse.json" : distribution ? "native-distribution-reuse.json" : "ui-inventory-reuse.json"))).getAsJsonObject();
                require((chestWheelScreenOff ? "verified_reused_ui1_chest_wheel_screen_off" : chestWheelNamed ? "verified_reused_ui1_chest_wheel_named" : normalSortRepeat ? "verified_reused_ui1_normal_sort_repeat" : normalSortOff ? "verified_reused_ui1_normal_sort_off" : chestWheelFull ? "verified_reused_ui1_chest_wheel_full" : chestWheelUp ? "verified_reused_ui1_chest_wheel_up" : chestWheel ? "verified_reused_ui1_chest_wheel" : storageMovement ? "verified_reused_ui1_storage_movement" : chestSort ? "verified_reused_ui1_chest_sort" : normalSort ? "verified_reused_ui1_normal_sort" : distribution ? "verified_reused_ui1_distribution" : "verified_reused_ui1").equals(reuse.get("status").getAsString())
                        && sourceCommit.equals(reuse.get("source_commit").getAsString())
                        && System.getenv("GITHUB_SHA").equals(reuse.get("assembly_commit").getAsString())
                        && System.getenv("GITHUB_RUN_ID").equals(reuse.get("assembly_run").getAsString()),
                        "UI candidate/evidence reuse was not verified for this launch");
            }
            if (remaining) {
                sourceCommit = "8e12ffb370a04637dd7768b6cd64a794b5a1971f";
                sourceRun = "46842852072";
                require(fixture.has("candidate_reused") && fixture.get("candidate_reused").getAsBoolean()
                        && !fixture.get("candidate_rebuilt").getAsBoolean()
                        && "77fe81dcf00120fac11206b3ddfb309178993924738bb3e19e59c7508647c3c7".equals(candidate.get("sha256"))
                        && "15585439866".equals(deliverable.get("source_artifact_id").getAsString()),
                        "Remaining guards require the original hash-pinned beta.2 package");
                JsonObject reuse = JsonParser.parseString(Files.readString(evidence.resolve("native-resume.json"))).getAsJsonObject();
                require("verified_reused".equals(reuse.get("status").getAsString())
                        && sourceCommit.equals(reuse.get("source_commit").getAsString())
                        && System.getenv("GITHUB_SHA").equals(reuse.get("assembly_commit").getAsString())
                        && System.getenv("GITHUB_RUN_ID").equals(reuse.get("assembly_run").getAsString()),
                        "Source and completed-evidence reuse was not verified for this launch");
            }
            require(deliverable.get("sha256").getAsString().equals(candidate.get("sha256")), "Tested JAR differs from deliverable");
            require(sourceCommit.equals(fixture.get("candidate_commit").getAsString())
                            && sourceCommit.equals(deliverable.get("source_commit").getAsString())
                            && sourceRun.equals(deliverable.get("source_run_id").getAsString()), "Wrong hosted candidate provenance");
            require((remaining || uiInventory || distribution || normalSort || chestSort || storageMovement || chestWheel || chestWheelUp || chestWheelFull || normalSortOff || normalSortRepeat || chestWheelNamed || chestWheelScreenOff || fixture.get("candidate_rebuilt").getAsBoolean())
                    && (settingsUi || uiInventory || distribution || normalSort || chestSort || storageMovement || chestWheel || chestWheelUp || chestWheelFull || normalSortOff || normalSortRepeat || chestWheelNamed || chestWheelScreenOff ? "0.1.0-beta.2-ui.1" : "0.1.0-beta.2").equals(candidate.get("version")),
                    "Unexpected packaged candidate version for this diagnostic scope");
            Path delivered = evidence.resolve(deliverable.get("path").getAsString()).toRealPath();
            require(delivered.getParent().equals(evidence.resolve("jar"))
                    && sha256(delivered).equals(candidate.get("sha256")), "Delivered and loaded physical JAR bytes differ");
            Map<String, Object> packaged = new LinkedHashMap<>();
            packaged.put("file", Path.of((String) candidate.get("source_path")).getFileName().toString());
            packaged.put("source_path", candidate.get("source_path"));
            packaged.put("sha256", candidate.get("sha256"));
            packaged.put("loaded_from_mods", true);
            packaged.put("candidate_commit", sourceCommit);
            packaged.put("candidate_build_run", sourceRun);
            packaged.put("candidate_artifact_scope", uiInventory || distribution || normalSort || chestSort || storageMovement || chestWheel || chestWheelUp || chestWheelFull || normalSortOff || normalSortRepeat || chestWheelNamed || chestWheelScreenOff ? "Unchanged exact ui.1 from run 46940166133, artifact 15637987463"
                    : remaining ? "Unchanged original JAR from run 46842852072, artifact 15585439866"
                    : settingsUi ? "This run's consolidated settings UI artifact; gameplay evidence retains original identities"
                    : "This run's consolidated native-parity evidence artifact");
            packaged.put("production_class", CANDIDATE_CLASS);
            result.put("packaged_candidate", packaged);
        }
        result.put("runtime_launch", "Separate NeoForge ModDevGradle client: diagnostic driver sourceSet and external packaged input/native mods");
        return result;
    }

    private static Class<?> representativeClass(String id, Path jar, String moduleName) throws Exception {
        String preferred = PREFERRED_CLASSES.get(id);
        if (preferred != null) {
            Class<?> found = matchingClass(preferred, moduleName);
            if (found != null) return found;
        }
        // Inventory Flow must prove its actual production entry class, never an
        // arbitrary neighbor class that happens to share a module.
        require(!id.equals("inventoryflow"), "Inventory Flow production entry class does not belong to its packaged module");
        try (ZipFile archive = new ZipFile(jar.toFile())) {
            List<String> classes = archive.stream().map(entry -> entry.getName())
                    .filter(name -> name.endsWith(".class") && !name.startsWith("META-INF/")
                            && !name.endsWith("module-info.class") && !name.endsWith("package-info.class")
                            && !name.toLowerCase(java.util.Locale.ROOT).contains("mixin") && !name.contains("$"))
                    .map(name -> name.substring(0, name.length() - 6).replace('/', '.')).sorted().toList();
            for (String name : classes) {
                Class<?> found = matchingClass(name, moduleName);
                if (found != null) return found;
            }
        }
        throw new IllegalStateException("No representative class in loaded packaged module: " + id);
    }

    private static Class<?> matchingClass(String name, String moduleName) {
        try {
            Class<?> type = Class.forName(name, false, ParityProvenance.class.getClassLoader());
            return moduleName.equals(type.getModule().getName()) ? type : null;
        } catch (ClassNotFoundException | LinkageError | SecurityException unavailable) {
            return null;
        }
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) >= 0) if (count != 0) digest.update(buffer, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
